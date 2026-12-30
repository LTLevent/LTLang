package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.*
import org.bukkit.HeightMap
import org.bukkit.NamespacedKey
import org.bukkit.Registry
import org.bukkit.World
import org.bukkit.block.Biome
import org.bukkit.block.Block
import java.io.File
import java.util.Random

/** Edits made with `session = s` between begin() and commit() form one undo unit. */
class EditSession(val world: World) {
    var active = false
        private set
    private var incomplete = false
    private val pending = ArrayList<Change>()
    private val done = ArrayDeque<List<Change>>()
    private val undone = ArrayDeque<List<Change>>()

    fun record(changes: List<Change>, changedCount: Long) {
        if (changes.size.toLong() < changedCount || pending.size + changes.size > EditHistory.MAX_PER_OPERATION) {
            incomplete = true
        } else pending.addAll(changes)
    }

    fun begin() {
        if (active) throw RuntimeError("Session already started")
        active = true
        incomplete = false
        pending.clear()
    }

    fun commit() {
        requireActive()
        if (incomplete) throw RuntimeError("Transaction is too large for undo; call rollback() for the recorded part")
        if (pending.isNotEmpty()) {
            done.addLast(pending.toList())
            undone.clear()
            while (done.size > 20 || done.sumOf { it.size } > 1_000_000) done.removeFirst()
        }
        pending.clear()
        active = false
    }

    /** Returns the changes to revert, newest first, and whether some could not be recorded. */
    fun rollback(): Pair<List<Change>, Boolean> {
        requireActive()
        val result = pending.asReversed().toList() to incomplete
        pending.clear()
        active = false
        return result
    }

    fun undo(): List<Change> {
        if (active) throw RuntimeError("commit() or rollback() first")
        val entry = done.removeLastOrNull() ?: return emptyList()
        undone.addLast(entry)
        return entry.asReversed()
    }

    fun redo(): List<Change> {
        if (active) throw RuntimeError("commit() or rollback() first")
        val entry = undone.removeLastOrNull() ?: return emptyList()
        done.addLast(entry)
        return entry
    }

    fun changes(): List<Change> = done.flatten() + pending
    private fun requireActive() { if (!active) throw RuntimeError("Session is not started") }
}

object WorldExtrasApi {
    private val api = WorldModificationApi

    private fun number(a: List<Any?>, i: Int): Double =
        (a.getOrNull(i) as? Number)?.toDouble()?.takeIf { it.isFinite() } ?: throw RuntimeError("Expected a number")
    private fun seed(v: Any?): Long = (v as? Number)?.toLong() ?: 0L
    private fun region(v: Any?): Region = api.unwrap(v) as? Region ?: throw RuntimeError("Expected a region")
    private fun block(v: Any?): Block = api.unwrap(v) as? Block ?: throw RuntimeError("Expected a block")

    private fun biome(v: Any?): Biome {
        val name = v?.toString()?.lowercase() ?: throw RuntimeError("Expected a biome name")
        return Registry.BIOME.get(NamespacedKey.minecraft(name)) ?: throw RuntimeError("Unknown biome '$name'")
    }

    fun register(plugin: LTLangPlugin) {
        registerNoiseAndRandom(plugin)
        registerBlocksAndBiomes(plugin)
        registerSessions(plugin)
    }

    private fun registerNoiseAndRandom(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        r.registerGlobalFunction("simplexNoise") { _, a ->
            ExtraNoise.simplex(number(a, 0), number(a, 1), number(a, 2), seed(a.getOrNull(3)))
        }
        r.registerGlobalFunction("cellularNoise") { _, a ->
            ExtraNoise.cellular(number(a, 0), number(a, 1), number(a, 2), seed(a.getOrNull(3)))
        }
        r.registerGlobalFunction("fractalNoise") { _, a ->
            val octaves = number(a, 3).toInt()
            if (octaves !in 1..16) throw RuntimeError("octaves must be between 1 and 16")
            val persistence = number(a, 4)
            if (persistence <= 0) throw RuntimeError("persistence must be positive")
            ExtraNoise.fractal(number(a, 0), number(a, 1), number(a, 2), octaves, persistence, number(a, 5), seed(a.getOrNull(6)))
        }
        r.registerGlobalFunction("randomBlock") { _, a ->
            val source = a.getOrNull(0)
            val weights = if (source is LTMap) source.entries.map { (k, w) ->
                EditEngine.material(k.toString()) to ((w as? Number)?.toDouble()?.takeIf { it > 0 }
                    ?: throw RuntimeError("Block weights must be positive"))
            } else api.materials(source).map { it to 1.0 }
            if (weights.isEmpty()) throw RuntimeError("No blocks given")
            val random = if (a.size > 1) Random(seed(a[1])) else Random()
            var left = random.nextDouble() * weights.sumOf { it.second }
            (weights.firstOrNull { left -= it.second; left < 0 } ?: weights.last()).first.name
        }
        r.registerGlobalFunction("randomPosition") { _, a ->
            val box = region(a.getOrNull(0)).box
            val random = if (a.size > 1) Random(seed(a[1])) else Random()
            LTArray(mutableListOf<Any?>(
                (box.x1 + random.nextInt(box.w)).toLong(),
                (box.y1 + random.nextInt(box.h)).toLong(),
                (box.z1 + random.nextInt(box.d)).toLong()
            ))
        }
        for (name in listOf("randomFill", "noiseFill")) {
            val count = if (name == "noiseFill") 4 else 3
            r.registerNamedFunction(name) { context, raw ->
                val (args, options) = api.split(raw, count)
                if (args.size != count) throw RuntimeError("$name() expects $count arguments")
                if (options.containsKey("mode")) throw RuntimeError("$name() sets the mode itself")
                options["mode"] = if (name == "noiseFill") "NOISE" else "RANDOM"
                if (name == "noiseFill") options["noiseScale"] = args[3]
                val world = api.world(args[0])
                val target = region(args[1])
                if (target.world.uid != world.uid) throw RuntimeError("The region is in another world")
                val b = target.box
                api.doFill(plugin, WorldModificationApi.Spec(world, context, options),
                    listOf(b.x1, b.y1, b.z1, b.x2, b.y2, b.z2), args[2])
            }
        }
    }

    private fun registerBlocksAndBiomes(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        r.registerGlobalFunction("updateBlock") { _, a ->
            val b = block(a.getOrNull(0))
            val physics = a.getOrNull(1) as? Boolean ?: true
            EditEngine.onMain(plugin) { b.state.update(true, physics) }
        }
        r.registerGlobalFunction("getBlockNeighbors") { _, a ->
            val b = block(a.getOrNull(0))
            val diagonal = a.getOrNull(1) as? Boolean ?: false
            EditEngine.onMain(plugin) {
                val out = mutableListOf<Any?>()
                for (x in -1..1) for (y in -1..1) for (z in -1..1) {
                    val distance = kotlin.math.abs(x) + kotlin.math.abs(y) + kotlin.math.abs(z)
                    if (distance == 0 || (!diagonal && distance != 1)) continue
                    if (b.y + y < b.world.minHeight || b.y + y >= b.world.maxHeight) continue
                    out.add(WrappedObject("block", b.getRelative(x, y, z)))
                }
                LTArray(out)
            }
        }
        r.registerGlobalFunction("getGroundLevel") { _, a ->
            val world = api.world(a.getOrNull(0))
            val x = api.int(a, 1, "x")
            val z = api.int(a, 2, "z")
            EditEngine.onMain(plugin) { world.getHighestBlockYAt(x, z, HeightMap.OCEAN_FLOOR).toLong() }
        }
        r.registerGlobalFunction("getSurfaceBlocks") { _, a ->
            val world = api.world(a.getOrNull(0))
            val target = region(a.getOrNull(1))
            if (target.world.uid != world.uid) throw RuntimeError("The region is in another world")
            val b = target.box
            if (b.w.toLong() * b.d > 4096) throw RuntimeError("getSurfaceBlocks() is limited to 4096 columns")
            EditEngine.onMain(plugin) {
                val out = mutableListOf<Any?>()
                val top = minOf(b.y2, world.maxHeight - 1)
                val bottom = maxOf(b.y1, world.minHeight)
                for (x in b.x1..b.x2) for (z in b.z1..b.z2) {
                    for (y in top downTo bottom) {
                        val candidate = world.getBlockAt(x, y, z)
                        if (candidate.type.isAir) continue
                        if (y + 1 >= world.maxHeight || world.getBlockAt(x, y + 1, z).isPassable) {
                            out.add(WrappedObject("block", candidate))
                            break
                        }
                    }
                }
                LTArray(out)
            }
        }
        for (name in listOf("setBiome", "replaceBiome")) {
            r.registerGlobalFunction(name) { _, a ->
                val world = api.world(a.getOrNull(0))
                val target = region(a.getOrNull(1))
                if (target.world.uid != world.uid) throw RuntimeError("The region is in another world")
                val from = if (name == "replaceBiome") biome(a.getOrNull(2)) else null
                val to = biome(a.getOrNull(if (name == "replaceBiome") 3 else 2))
                val b = target.box
                if (b.volume > 500_000) throw RuntimeError("$name() is limited to 500,000 blocks")
                EditEngine.onMain(plugin) {
                    var changed = 0L
                    val chunks = HashSet<Pair<Int, Int>>()
                    for (p in b.positions()) {
                        if (p.y < world.minHeight || p.y >= world.maxHeight) continue
                        val current = world.getBiome(p.x, p.y, p.z)
                        if ((from != null && current != from) || current == to) continue
                        world.setBiome(p.x, p.y, p.z, to)
                        changed++
                        chunks.add((p.x shr 4) to (p.z shr 4))
                    }
                    chunks.forEach { (x, z) -> world.refreshChunk(x, z) }
                    changed
                }
            }
        }
    }

    private fun registerSessions(plugin: LTLangPlugin) {
        LTLangRegistry.registerGlobalFunction("createEditSession") { _, a ->
            WrappedObject("editsession", EditSession(api.world(a.getOrNull(0))))
        }
        val type = TypeHandler("editsession")

        /** Reverts (or re-applies) recorded changes as a batched job. */
        fun apply(context: ExecutionContext, session: EditSession, changes: List<Change>, revert: Boolean): WrappedObject {
            val settings = EditSettings().apply {
                physics = false
                recordHistory = false
                respectWorldBorder = false
            }
            val steps = changes.asSequence()
                .map { c -> Step(c.pos) { if (revert) c.before else c.after } }.iterator()
            val job = EditEngine.create(plugin, session.world, context.script?.name, steps, changes.size.toLong(), settings)
            job.start()
            return WrappedObject("edittask", job)
        }
        fun method(name: String, run: (ExecutionContext, EditSession) -> Any?) {
            type.methodArity(name, 0) { context, i, _ ->
                val session = i as EditSession
                EditEngine.onMain(plugin) {
                    EditEngine.requireIdle(session.world)
                    run(context, session)
                }
            }
        }
        method("begin") { _, s -> s.begin(); WrappedObject("editsession", s) }
        method("commit") { _, s -> s.commit(); WrappedObject("editsession", s) }
        method("rollback") { c, s ->
            val (changes, incomplete) = s.rollback()
            val result = apply(c, s, changes, true)
            if (incomplete) (result.handle as EditJob).warnings.add("Some changes were too large to record")
            result
        }
        method("undo") { c, s -> apply(c, s, s.undo(), true) }
        method("redo") { c, s -> apply(c, s, s.redo(), false) }
        type.methodArity("getChanges", 0) { _, i, _ ->
            EditEngine.onMain(plugin) {
                val all = (i as EditSession).changes()
                if (all.size > 32_768) throw RuntimeError("Too many changes to list; use saveHistory()")
                LTArray(all.map {
                    LTMap(linkedMapOf<Any?, Any?>(
                        "x" to it.pos.x.toLong(), "y" to it.pos.y.toLong(), "z" to it.pos.z.toLong(),
                        "before" to it.before.data.asString, "after" to it.after.data.asString
                    )) as Any?
                }.toMutableList())
            }
        }
        type.methodArity("getChangedBlocks", 0) { _, i, _ ->
            EditEngine.onMain(plugin) { (i as EditSession).changes().size.toLong() }
        }
        type.methodArity("saveHistory", 1) { _, i, a ->
            val root = File(plugin.dataFolder, "history").canonicalFile
            val target = File(root, a[0]?.toString() ?: throw RuntimeError("Expected a file name")).canonicalFile
            if (!target.path.startsWith(root.path + File.separator)) throw RuntimeError("Path escapes the history folder")
            EditEngine.onMain(plugin) {
                val changes = (i as EditSession).changes()
                target.parentFile.mkdirs()
                target.bufferedWriter().use { out ->
                    for (c in changes) out.write(
                        "${c.pos.x} ${c.pos.y} ${c.pos.z} ${c.before.data.asString} ${c.after.data.asString}\n"
                    )
                }
                changes.size.toLong()
            }
        }
        LTLangRegistry.registerType(type, EditSession::class.java)
    }
}
