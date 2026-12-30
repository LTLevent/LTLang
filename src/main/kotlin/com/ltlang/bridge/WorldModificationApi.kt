package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeCoercion
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.bridge.EditShapes.Box
import com.ltlang.runtime.*
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.structure.StructureRotation
import kotlin.math.*

class BlockFilter {
    var mode = "WHITELIST"
    val include = LinkedHashSet<Material>()
    val exclude = LinkedHashSet<Material>()

    fun matches(block: Block): Boolean {
        val m = block.type
        if (m in exclude) return false
        val listed = include.isEmpty() || m in include
        return when (mode) {
            "WHITELIST" -> m in include
            "BLACKLIST" -> m !in include
            "CUSTOM" -> listed
            "AIR_ONLY" -> m.isAir && listed
            "NON_AIR" -> !m.isAir && listed
            "SOLID_ONLY" -> m.isSolid && listed
            "LIQUID_ONLY" -> (m == Material.WATER || m == Material.LAVA) && listed
            "TRANSPARENT" -> !m.isOccluding && listed
            "PASSABLE" -> block.isPassable && listed
            "NATURAL" -> m.name in NATURAL && listed
            "ORES" -> (m.name.endsWith("_ORE") || m == Material.ANCIENT_DEBRIS) && listed
            else -> false
        }
    }

    companion object {
        val MODES = setOf("WHITELIST", "BLACKLIST", "AIR_ONLY", "NON_AIR", "SOLID_ONLY", "LIQUID_ONLY",
            "TRANSPARENT", "PASSABLE", "NATURAL", "ORES", "CUSTOM")
        private val NATURAL = setOf("STONE", "DIRT", "GRASS_BLOCK", "SAND", "RED_SAND", "GRAVEL", "CLAY",
            "ANDESITE", "DIORITE", "GRANITE", "DEEPSLATE", "TUFF", "SANDSTONE", "BEDROCK", "NETHERRACK",
            "END_STONE", "SNOW_BLOCK", "ICE", "PODZOL", "MYCELIUM", "COARSE_DIRT", "WATER", "LAVA")
    }
}

class BlockMask(private val test: (Block) -> Boolean = { true }) {
    private val conditions = LinkedHashMap<Any, (Block) -> Boolean>()
    fun add(key: Any, condition: (Block) -> Boolean) { conditions[key] = condition }
    fun remove(key: Any) { conditions.remove(key) }
    fun matches(block: Block): Boolean = test(block) && conditions.values.all { it(block) }

    // Operands are copied so that later add()/remove() calls do not alter combined masks.
    private fun copy(): BlockMask = BlockMask(test).also { it.conditions.putAll(conditions) }
    fun and(other: BlockMask): BlockMask { val a = copy(); val b = other.copy(); return BlockMask { a.matches(it) && b.matches(it) } }
    fun or(other: BlockMask): BlockMask { val a = copy(); val b = other.copy(); return BlockMask { a.matches(it) || b.matches(it) } }
    fun not(): BlockMask { val a = copy(); return BlockMask { !a.matches(it) } }
}

class FillBuilder(val world: World) {
    var region: List<Int>? = null
    var blocks: Any? = null
    val options = LinkedHashMap<String, Any?>()
}

object WorldModificationApi {

    private val MODES = setOf("REPLACE", "OUTLINE", "HOLLOW", "RANDOM", "CHECKERBOARD", "NOISE", "LAYERED",
        "GRADIENT", "PYRAMID", "INVERTED_PYRAMID", "DIAMOND", "SPIRAL", "RING", "WALL", "FLOOR", "CEILING")

    private val OPTIONS = setOf("blocks", "mode", "replace", "filter", "filterMode", "mask", "ignoreAir",
        "keepAir", "ignoreBlocks", "includeBlocks", "physics", "maxBlocks", "batchSize", "async", "seed",
        "rotation", "offset", "center", "hollow", "thickness", "noiseScale", "threshold",
        "respectWorldBorder", "ignoreUnloadedChunks", "loadChunks", "preserveContainers", "preserveBlockData",
        "dryRun", "delay", "ticksPerBatch", "progressInterval", "onProgress", "onComplete", "onCancel", "onError", "priority", "session")

    internal class Spec(
        val world: World,
        val context: ExecutionContext,
        val options: Map<String, Any?>
    )

    fun register(plugin: LTLangPlugin) {
        registerTypes(plugin)
        registerFill(plugin)
        registerShapes(plugin)
        registerTasks(plugin)
        RegionClipboardApi.register(plugin)
        WorldExtrasApi.register(plugin)
    }

    // ---------- argument helpers ----------

    internal fun unwrap(v: Any?): Any? = if (v is WrappedObject) v.handle else v

    internal fun world(v: Any?): World =
        TypeCoercion.coerceToWorld(v) ?: throw RuntimeError("Expected a world")

    private fun num(v: Any?, what: String): Double {
        val d = (v as? Number)?.toDouble() ?: throw RuntimeError("$what must be a number")
        if (!d.isFinite() || abs(d) > 30_000_000) throw RuntimeError("$what is out of range")
        return d
    }

    internal fun int(args: List<Any?>, i: Int, what: String): Int = floor(num(args.getOrNull(i), what)).toInt()

    private fun size(args: List<Any?>, i: Int, what: String, max: Int = 512): Int =
        int(args, i, what).also { if (it < 1 || it > max) throw RuntimeError("$what must be between 1 and $max") }

    internal fun materials(v: Any?): List<Material> = when (val u = unwrap(v)) {
        null -> emptyList()
        is String -> listOf(EditEngine.material(u))
        is Material -> listOf(u)
        is LTArray -> u.items.flatMap { materials(it) }
        is LTSet -> u.items.flatMap { materials(it) }
        else -> throw RuntimeError("Expected a block name or a list of block names")
    }

    private fun weighted(v: Any?): List<Pair<Material, Double>> {
        val list = if (v is LTMap) v.entries.map { (k, w) ->
            EditEngine.material(k.toString()) to num(w, "Block weight").also {
                if (it <= 0) throw RuntimeError("Block weights must be positive")
            }
        } else materials(v).map { it to 1.0 }
        if (list.isEmpty()) throw RuntimeError("No blocks given")
        return list
    }

    private fun pick(blocks: List<Pair<Material, Double>>, unit: Double): Material {
        var left = unit.coerceIn(0.0, 0.999999) * blocks.sumOf { it.second }
        for ((material, weight) in blocks) {
            left -= weight
            if (left < 0) return material
        }
        return blocks.last().first
    }

    private fun flag(o: Map<String, Any?>, key: String, default: Boolean): Boolean {
        val v = o[key] ?: return default
        return v as? Boolean ?: throw RuntimeError("Option '$key' must be true or false")
    }

    private fun whole(o: Map<String, Any?>, key: String, default: Long, min: Long): Long {
        val v = o[key] ?: return default
        val n = (v as? Number)?.toLong() ?: throw RuntimeError("Option '$key' must be a number")
        if (n < min) throw RuntimeError("Option '$key' must be at least $min")
        return n
    }

    /** Splits positional arguments from options (named arguments or a trailing options map). */
    internal fun split(raw: List<Any?>, positional: Int): Pair<List<Any?>, LinkedHashMap<String, Any?>> {
        val options = LinkedHashMap<String, Any?>()
        var args = raw
        (args.lastOrNull() as? NamedArgs)?.let { options.putAll(it.values); args = args.dropLast(1) }
        if (args.size > positional) {
            val extra = args[positional] as? LTMap
            if (extra == null || args.size > positional + 1) throw RuntimeError("Too many arguments")
            extra.entries.forEach { options.putIfAbsent(it.key.toString(), it.value) }
            args = args.take(positional)
        }
        options.keys.firstOrNull { it !in OPTIONS }?.let { throw RuntimeError("Unknown or unsupported option '$it'") }
        return args to options
    }

    // ---------- shared pipeline ----------

    private fun callback(context: ExecutionContext, value: Any?, argument: () -> Any?): (() -> Unit)? {
        if (value == null) return null
        val script = context.script ?: throw RuntimeError("Callbacks require a loaded script")
        return {
            val guard = script.newGuard()
            try {
                synchronized(script.lock) {
                    lateinit var fresh: ExecutionContext
                    fresh = ExecutionContext(
                        globalScope = context.globalScope,
                        userFunctionInvoker = { n, a -> script.interpreter.callUserFunction(n, a, fresh) },
                        valueInvoker = { c, a -> script.interpreter.callValue(c, a, fresh) },
                        guard = guard,
                        script = script,
                        scriptDirectory = context.scriptDirectory
                    )
                    script.interpreter.callValue(value, listOf(argument()), fresh)
                }
            } finally {
                script.releaseGuard(guard)
            }
        }
    }

    internal fun settings(spec: Spec, argument: () -> Any?): EditSettings {
        val o = spec.options
        if (flag(o, "ignoreUnloadedChunks", false) && flag(o, "loadChunks", false))
            throw RuntimeError("'ignoreUnloadedChunks' and 'loadChunks' cannot both be true")
        if (!flag(o, "preserveBlockData", true))
            throw RuntimeError("'preserveBlockData = false' is not supported")
        return EditSettings().apply {
            physics = flag(o, "physics", true)
            batchSize = whole(o, "batchSize", 4096, 1).coerceAtMost(50_000).toInt()
            ticksPerBatch = whole(o, "ticksPerBatch", 1, 1)
            delay = whole(o, "delay", 0, 0)
            progressInterval = whole(o, "progressInterval", 20, 1)
            maxBlocks = whole(o, "maxBlocks", Long.MAX_VALUE, 1)
            async = flag(o, "async", false)
            dryRun = flag(o, "dryRun", false)
            loadChunks = if (flag(o, "ignoreUnloadedChunks", false)) false else flag(o, "loadChunks", true)
            respectWorldBorder = flag(o, "respectWorldBorder", true)
            preserveContainers = flag(o, "preserveContainers", true)
            priority = whole(o, "priority", 0, -1000)
            session = o["session"]?.let { value ->
                val s = unwrap(value) as? EditSession ?: throw RuntimeError("'session' must be an edit session")
                if (s.world.uid != spec.world.uid) throw RuntimeError("The session belongs to another world")
                if (!s.active) throw RuntimeError("Call session.begin() before editing with a session")
                if (!preserveContainers) throw RuntimeError("Sessions require 'preserveContainers'")
                s
            }
            onProgress = callback(spec.context, o["onProgress"], argument)
            onComplete = callback(spec.context, o["onComplete"], argument)
            onCancel = callback(spec.context, o["onCancel"], argument)
            onError = callback(spec.context, o["onError"], argument)
        }
    }

    /** `choose` returns the material for a position, or null to leave the position alone. */
    private fun run(
        plugin: LTLangPlugin, spec: Spec, box: Box, positions: Sequence<Pt>,
        volume: Long, start: Boolean = true, choose: (Pt) -> Material?
    ): WrappedObject {
        val o = spec.options
        val include = materials(o["includeBlocks"]).toSet() + materials(o["replace"])
        val ignore = materials(o["ignoreBlocks"]).toSet()
        if (include.any { it in ignore }) throw RuntimeError("A block is both included and ignored")
        val rawFilter = unwrap(o["filter"])
        val filterMode = o["filterMode"]?.toString()?.uppercase()
        if (filterMode != null && filterMode !in BlockFilter.MODES) throw RuntimeError("Unknown filter mode '$filterMode'")
        if (rawFilter is BlockFilter && filterMode != null)
            throw RuntimeError("Set the mode on the filter object, not with 'filterMode'")
        val filter = rawFilter as? BlockFilter
            ?: if (rawFilter != null || filterMode != null) BlockFilter().also {
                it.mode = filterMode ?: "WHITELIST"
                it.include.addAll(materials(rawFilter))
            } else null
        val mask = unwrap(o["mask"])?.let { it as? BlockMask ?: throw RuntimeError("'mask' must be a mask object") }
        val ignoreAir = flag(o, "ignoreAir", false)
        val keepAir = flag(o, "keepAir", false)

        val turns = whole(o, "rotation", 0, -3600).let {
            if (it % 90 != 0L) throw RuntimeError("'rotation' must be a multiple of 90")
            Math.floorMod(it / 90, 4L).toInt()
        }
        val rotation = when (turns) {
            1 -> StructureRotation.CLOCKWISE_90
            2 -> StructureRotation.CLOCKWISE_180
            3 -> StructureRotation.COUNTERCLOCKWISE_90
            else -> StructureRotation.NONE
        }
        val offset = o["offset"]?.let { point(it) } ?: Pt(0, 0, 0)
        val center = o["center"]?.let { point(it) }
        val cx = (box.x1 + box.x2) / 2
        val cz = (box.z1 + box.z2) / 2
        val shiftX = (center?.let { it.x - cx } ?: 0) + offset.x
        val shiftY = (center?.let { it.y - (box.y1 + box.y2) / 2 } ?: 0) + offset.y
        val shiftZ = (center?.let { it.z - cz } ?: 0) + offset.z

        val steps = positions.map { p ->
            val material = choose(p)
            if (material == null) Step(null, null) else {
                var x = p.x - cx
                var z = p.z - cz
                repeat(turns) { val t = x; x = -z; z = t }
                Step(Pt(cx + x + shiftX, p.y + shiftY, cz + z + shiftZ)) { block ->
                    val type = block.type
                    if ((include.isNotEmpty() && type !in include) || type in ignore ||
                        (keepAir && type.isAir) || (ignoreAir && material.isAir) ||
                        filter?.matches(block) == false || mask?.matches(block) == false) null
                    else Snapshot(material.createBlockData().also { if (turns != 0) it.rotate(rotation) }, null)
                }
            }
        }.iterator()

        var handle: WrappedObject? = null
        val job = EditEngine.onMain(plugin) {
            val s = settings(spec) { handle }
            val created = EditEngine.create(plugin, spec.world, spec.context.script?.name, steps, volume, s)
            handle = WrappedObject("edittask", created)
            if (start) created.start()
            created
        }
        return handle ?: WrappedObject("edittask", job)
    }

    internal fun point(v: Any?): Pt {
        val u = unwrap(v)
        if (u is Location) return Pt(u.blockX, u.blockY, u.blockZ)
        val items = (u as? LTArray)?.items ?: (u as? LTTuple)?.items
            ?: throw RuntimeError("Expected a location or [x, y, z]")
        if (items.size != 3) throw RuntimeError("A point needs exactly three numbers")
        return Pt(int(items, 0, "x"), int(items, 1, "y"), int(items, 2, "z"))
    }

    // ---------- fill ----------

    internal fun doFill(plugin: LTLangPlugin, spec: Spec, c: List<Int>, blockValue: Any?, start: Boolean = true): WrappedObject {
        val box = Box.of(c[0], c[1], c[2], c[3], c[4], c[5])
        val o = spec.options
        val blocks = weighted(blockValue ?: o["blocks"])
        val hollow = flag(o, "hollow", false)
        var mode = o["mode"]?.toString()?.uppercase() ?: if (blocks.size > 1) "RANDOM" else "REPLACE"
        if (mode !in MODES) throw RuntimeError("Unknown fill mode '$mode'")
        if (hollow) {
            if (mode != "REPLACE" && mode != "HOLLOW") throw RuntimeError("'hollow' conflicts with mode $mode")
            mode = "HOLLOW"
        }
        if (mode in setOf("CHECKERBOARD", "GRADIENT") && blocks.size < 2)
            throw RuntimeError("Mode $mode needs at least two blocks")
        val t = whole(o, "thickness", 1, 1).coerceAtMost(256).toInt()
        val seed = whole(o, "seed", System.nanoTime(), Long.MIN_VALUE)
        val scale = o["noiseScale"]?.let { num(it, "noiseScale") } ?: 0.1
        val threshold = o["threshold"]?.let { num(it, "threshold") }
        val first = blocks.first().first

        fun choose(p: Pt): Material? {
            val x = p.x - box.x1
            val y = p.y - box.y1
            val z = p.z - box.z1
            val side = x < t || x >= box.w - t || z < t || z >= box.d - t
            val surface = side || y < t || y >= box.h - t
            // Normalised coordinates: -1..1 across each axis.
            val nx = if (box.w == 1) 0.0 else x * 2.0 / (box.w - 1) - 1
            val nz = if (box.d == 1) 0.0 else z * 2.0 / (box.d - 1) - 1
            val ny = if (box.h == 1) 0.0 else y * 2.0 / (box.h - 1) - 1
            val up = if (box.h == 1) 0.0 else y.toDouble() / box.h
            val random = pick(blocks, EditShapes.hash(seed, p.x, p.y, p.z))
            return when (mode) {
                "OUTLINE" -> if (surface) first else null
                "HOLLOW" -> if (surface) first else Material.AIR
                "RANDOM" -> random
                "CHECKERBOARD" -> blocks[(x + y + z) % blocks.size].first
                "NOISE" -> {
                    val v = (EditShapes.perlin(p.x * scale, p.y * scale, p.z * scale, seed) + 1) / 2
                    if (threshold != null && v < threshold) null else pick(blocks, (v - 0.5) * 1.6 + 0.5)
                }
                "LAYERED" -> blocks[(y / t) % blocks.size].first
                "GRADIENT" -> {
                    val pos = if (box.h == 1) 0.0 else y.toDouble() / (box.h - 1) * (blocks.size - 1)
                    val low = pos.toInt()
                    val next = if (EditShapes.hash(seed, p.x, p.y, p.z) < pos - low) low + 1 else low
                    blocks[next.coerceAtMost(blocks.size - 1)].first
                }
                "PYRAMID" -> if (max(abs(nx), abs(nz)) <= 1 - up) random else null
                "INVERTED_PYRAMID" -> if (max(abs(nx), abs(nz)) <= up + 1.0 / box.h) random else null
                "DIAMOND" -> if (abs(nx) + abs(ny) + abs(nz) <= 1.0001) random else null
                "SPIRAL" -> {
                    val r = hypot(nx, nz)
                    val turn = (atan2(nz, nx) / (2 * PI) + 1) % 1
                    if (r <= 1 && (r * 3 - turn + 1) % 1 < 0.35) random else null
                }
                "RING" -> {
                    val inner = 1 - 2.0 * t / max(1, min(box.w, box.d))
                    val r = hypot(nx, nz)
                    if (r <= 1.0001 && r >= inner) random else null
                }
                "WALL" -> if (side) random else null
                "FLOOR" -> if (y < t) random else null
                "CEILING" -> if (y >= box.h - t) random else null
                else -> random
            }
        }
        return run(plugin, spec, box, box.positions(), box.volume, start, ::choose)
    }

    private fun registerFill(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerNamedFunction("fill") { context, raw ->
            val named = raw.lastOrNull() as? NamedArgs
            val plain = if (named != null) raw.dropLast(1) else raw
            if (plain.size < 7 || (plain.size < 8 && named?.values?.containsKey("blocks") != true))
                throw RuntimeError("fill() expects world, 6 coordinates and a block or blocks =")
            val (args, options) = split(raw, if (plain.size >= 9 && plain[8] is String) 9 else min(plain.size, 8))
            args.getOrNull(8)?.let { options["mode"] = it }
            val spec = Spec(world(args.getOrNull(0)), context, options)
            doFill(plugin, spec, (1..6).map { int(args, it, "coordinate") }, args.getOrNull(7))
        }

        r.registerNamedFunction("setBlocks") { context, raw ->
            val (args, options) = split(raw, 3)
            val items = (args.getOrNull(1) as? LTArray)?.items ?: throw RuntimeError("setBlocks() expects a list of positions")
            val points = items.map { point(it) }
            if (points.isEmpty()) throw RuntimeError("setBlocks() needs at least one position")
            val material = weighted(args.getOrNull(2)).first().first
            val box = Box.of(points.minOf { it.x }, points.minOf { it.y }, points.minOf { it.z },
                points.maxOf { it.x }, points.maxOf { it.y }, points.maxOf { it.z })
            val spec = Spec(world(args.getOrNull(0)), context, options)
            run(plugin, spec, box, points.asSequence(), points.size.toLong()) { material }
        }

        r.registerGlobalFunction("countBlocks") { _, args ->
            val world = world(args.getOrNull(0))
            val c = (1..6).map { int(args, it, "coordinate") }
            val box = Box.of(c[0], c[1], c[2], c[3], c[4], c[5])
            if (box.volume > 1_000_000) throw RuntimeError("countBlocks() is limited to 1,000,000 blocks")
            val wanted = unwrap(args.getOrNull(7))
            val filter = wanted as? BlockFilter
            val list = if (filter == null) materials(wanted).toSet() else emptySet()
            EditEngine.onMain(plugin) {
                box.positions().count { p ->
                    val block = world.getBlockAt(p.x, p.y, p.z)
                    filter?.matches(block) ?: (list.isEmpty() || block.type in list)
                }.toLong()
            }
        }

        r.registerGlobalFunction("perlinNoise") { _, a ->
            EditShapes.perlin(num(a.getOrNull(0), "x"), num(a.getOrNull(1), "y"), num(a.getOrNull(2), "z"),
                (a.getOrNull(3) as? Number)?.toLong() ?: 0L)
        }

        r.registerGlobalFunction("createFill") { _, a -> WrappedObject("fillbuilder", FillBuilder(world(a.getOrNull(0)))) }
        r.registerGlobalFunction("createFilter") { _, _ -> WrappedObject("blockfilter", BlockFilter()) }
        r.registerGlobalFunction("createMask") { _, _ -> WrappedObject("blockmask", BlockMask()) }
    }

    // ---------- shapes ----------

    /** `params` is the number of shape arguments between world and block. */
    private fun shape(
        plugin: LTLangPlugin, name: String, params: Int, forcedHollow: Boolean = false,
        build: (List<Any?>, Int) -> Pair<Box, (Int, Int, Int) -> Boolean>
    ) {
        LTLangRegistry.registerNamedFunction(name) { context, raw ->
            val (args, options) = split(raw, params + 2)
            if (args.size != params + 2) throw RuntimeError("$name() expects ${params + 2} arguments")
            val thickness = whole(options, "thickness", 1, 1).coerceAtMost(64).toInt()
            val (box, inside) = build(args.subList(1, params + 1), thickness)
            if (box.volume > 50_000_000) throw RuntimeError("$name() is too large")
            val blocks = weighted(args[params + 1])
            val hollow = forcedHollow || flag(options, "hollow", false)
            val seed = whole(options, "seed", System.nanoTime(), Long.MIN_VALUE)
            if (options.keys.any { it == "mode" || it == "blocks" || it == "noiseScale" || it == "threshold" })
                throw RuntimeError("$name() does not support mode/blocks/noise options; pass blocks as an argument")
            val spec = Spec(world(args[0]), context, options)
            run(plugin, spec, box, box.positions(), box.volume) { p ->
                if (!inside(p.x, p.y, p.z)) null
                else if (hollow && !EditShapes.shell(inside, p.x, p.y, p.z, thickness)) Material.AIR
                else pick(blocks, EditShapes.hash(seed, p.x, p.y, p.z))
            }
        }
    }

    private fun around(x: Int, y: Int, z: Int, rx: Int, down: Int, up: Int, rz: Int) =
        Box(x - rx, y - down, z - rz, x + rx, y + up, z + rz)

    private fun sq(v: Double) = v * v

    private fun registerShapes(plugin: LTLangPlugin) {
        fun xyz(a: List<Any?>) = Triple(int(a, 0, "x"), int(a, 1, "y"), int(a, 2, "z"))

        for (name in listOf("sphere", "hollowSphere", "dome")) {
            shape(plugin, name, 4, name == "hollowSphere") { a, _ ->
                val (cx, cy, cz) = xyz(a)
                val r = size(a, 3, "radius", 180)
                around(cx, cy, cz, r, if (name == "dome") 0 else r, r, r) to { x: Int, y: Int, z: Int ->
                    (name != "dome" || y >= cy) &&
                        sq((x - cx).toDouble()) + sq((y - cy).toDouble()) + sq((z - cz).toDouble()) <= sq(r + 0.5)
                }
            }
        }
        shape(plugin, "ellipsoid", 6) { a, _ ->
            val (cx, cy, cz) = xyz(a)
            val rx = size(a, 3, "rx", 180)
            val ry = size(a, 4, "ry", 180)
            val rz = size(a, 5, "rz", 180)
            around(cx, cy, cz, rx, ry, ry, rz) to { x: Int, y: Int, z: Int ->
                sq((x - cx) / (rx + 0.5)) + sq((y - cy) / (ry + 0.5)) + sq((z - cz) / (rz + 0.5)) <= 1
            }
        }
        for (name in listOf("cylinder", "hollowCylinder", "cone")) {
            shape(plugin, name, 5, name == "hollowCylinder") { a, _ ->
                val (cx, cy, cz) = xyz(a)
                val r = size(a, 3, "radius", 256)
                val h = size(a, 4, "height")
                around(cx, cy, cz, r, 0, h - 1, r) to { x: Int, y: Int, z: Int ->
                    val at = if (name == "cone") r * (1 - (y - cy).toDouble() / h) else r.toDouble()
                    y in cy until cy + h && sq((x - cx).toDouble()) + sq((z - cz).toDouble()) <= sq(at + 0.5)
                }
            }
        }
        shape(plugin, "pyramid", 5) { a, _ ->
            val (cx, cy, cz) = xyz(a)
            val half = size(a, 3, "size", 256)
            val h = size(a, 4, "height")
            around(cx, cy, cz, half, 0, h - 1, half) to { x: Int, y: Int, z: Int ->
                y in cy until cy + h && max(abs(x - cx), abs(z - cz)) <= half * (1 - (y - cy).toDouble() / h)
            }
        }
        shape(plugin, "torus", 5) { a, _ ->
            val (cx, cy, cz) = xyz(a)
            val major = size(a, 3, "radius", 200)
            val tube = size(a, 4, "tubeRadius", 64)
            around(cx, cy, cz, major + tube, tube, tube, major + tube) to { x: Int, y: Int, z: Int ->
                sq(hypot((x - cx).toDouble(), (z - cz).toDouble()) - major) + sq((y - cy).toDouble()) <= sq(tube + 0.5)
            }
        }
        shape(plugin, "disk", 4) { a, _ ->
            val (cx, cy, cz) = xyz(a)
            val r = size(a, 3, "radius")
            around(cx, cy, cz, r, 0, 0, r) to { x: Int, y: Int, z: Int ->
                y == cy && hypot((x - cx).toDouble(), (z - cz).toDouble()) <= r + 0.5
            }
        }
        shape(plugin, "ring", 5) { a, _ ->
            val (cx, cy, cz) = xyz(a)
            val r = size(a, 3, "radius")
            val width = size(a, 4, "thickness")
            around(cx, cy, cz, r, 0, 0, r) to { x: Int, y: Int, z: Int ->
                val d = hypot((x - cx).toDouble(), (z - cz).toDouble())
                y == cy && d <= r + 0.5 && d > r + 0.5 - width
            }
        }
        for (name in listOf("cuboid", "rectangle")) {
            shape(plugin, name, 6) { a, _ ->
                val c = (0..5).map { int(a, it, "coordinate") }
                val box = Box.of(c[0], c[1], c[2], c[3], c[4], c[5])
                if (name == "rectangle" && box.w > 1 && box.h > 1 && box.d > 1)
                    throw RuntimeError("rectangle() needs one flat axis (equal x, y or z)")
                box to { x: Int, y: Int, z: Int -> x in box.x1..box.x2 && y in box.y1..box.y2 && z in box.z1..box.z2 }
            }
        }
        fun surface(points: Set<Pt>): Pair<Box, (Int, Int, Int) -> Boolean> {
            val box = Box.of(points.minOf { it.x }, points.minOf { it.y }, points.minOf { it.z },
                points.maxOf { it.x }, points.maxOf { it.y }, points.maxOf { it.z })
            return box to { x: Int, y: Int, z: Int -> Pt(x, y, z) in points }
        }
        fun triangles(vertices: List<Pt>): Set<Pt> {
            if (vertices.size < 3) throw RuntimeError("At least 3 points are needed")
            if (vertices.any { abs(it.x - vertices[0].x) > 256 || abs(it.y - vertices[0].y) > 256 || abs(it.z - vertices[0].z) > 256 })
                throw RuntimeError("Points must be within 256 blocks of the first point")
            val out = HashSet<Pt>()
            for (i in 1 until vertices.size - 1) EditShapes.triangle(vertices[0], vertices[i], vertices[i + 1], out)
            return out
        }
        shape(plugin, "triangle", 3) { a, _ -> surface(triangles(a.map { point(it) })) }
        shape(plugin, "polygon", 1) { a, _ ->
            val list = (a[0] as? LTArray)?.items ?: throw RuntimeError("polygon() expects a list of points")
            surface(triangles(list.map { point(it) }))
        }
        shape(plugin, "star", 5) { a, _ ->
            val (cx, cy, cz) = xyz(a)
            val r = size(a, 3, "radius", 256)
            val n = size(a, 4, "points", 64)
            if (n < 3) throw RuntimeError("A star needs at least 3 points")
            val outline = (0 until n * 2).map { i ->
                val angle = PI * i / n - PI / 2
                val len = if (i % 2 == 0) r + 0.5 else r * 0.45
                (cx + cos(angle) * len) to (cz + sin(angle) * len)
            }
            around(cx, cy, cz, r, 0, 0, r) to { x: Int, y: Int, z: Int ->
                y == cy && EditShapes.pointInPolygon(x.toDouble(), z.toDouble(), outline)
            }
        }
        shape(plugin, "helix", 6) { a, _ ->
            val (cx, cy, cz) = xyz(a)
            val r = size(a, 3, "radius", 128)
            val h = size(a, 4, "height")
            val turns = num(a[5], "turns")
            if (turns <= 0 || turns > 128) throw RuntimeError("turns must be between 0 and 128")
            val steps = ceil(max(h.toDouble(), 2 * PI * r * turns) * 2).toInt()
            surface((0..steps).map { i ->
                val f = i.toDouble() / steps
                val angle = 2 * PI * turns * f
                Pt(cx + (cos(angle) * r).roundToInt(), cy + (f * (h - 1)).roundToInt(), cz + (sin(angle) * r).roundToInt())
            }.toSet())
        }
        shape(plugin, "wave", 7) { a, _ ->
            val (x0, y0, z0) = xyz(a)
            val width = size(a, 3, "width")
            val length = size(a, 4, "length")
            val amplitude = abs(num(a[5], "amplitude"))
            val frequency = num(a[6], "frequency")
            if (amplitude > 128) throw RuntimeError("amplitude must be at most 128")
            val rise = ceil(amplitude).toInt()
            Box(x0, y0 - rise, z0, x0 + width - 1, y0 + rise, z0 + length - 1) to { x: Int, y: Int, z: Int ->
                x in x0 until x0 + width && z in z0 until z0 + length &&
                    y == y0 + (sin((x - x0) * frequency) * amplitude).roundToInt()
            }
        }
        shape(plugin, "stairs", 6) { a, _ ->
            val (x0, y0, z0) = xyz(a)
            val width = size(a, 3, "width", 256)
            val height = size(a, 4, "height", 256)
            val depth = size(a, 5, "depth", 64)
            Box(x0, y0, z0, x0 + width - 1, y0 + height - 1, z0 + height * depth - 1) to { x: Int, y: Int, z: Int ->
                x in x0 until x0 + width && z in z0 until z0 + height * depth && y >= y0 && y - y0 <= (z - z0) / depth
            }
        }
    }

    // ---------- tasks and history ----------

    private fun progress(job: EditJob) = LTMap(linkedMapOf<Any?, Any?>(
        "percentage" to job.percentage, "processed" to job.processed, "total" to job.total,
        "remaining" to job.remaining, "state" to job.state.name
    ))

    private fun registerTasks(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        fun job(a: List<Any?>) = EditEngine.job((a.getOrNull(0) as? Number)?.toLong() ?: throw RuntimeError("Expected a task id"))

        r.registerNamedFunction("createFillTask") { context, raw ->
            val (args, options) = split(raw, 3)
            val region = (args.getOrNull(1) as? LTArray)?.items?.takeIf { it.size == 6 }
                ?: throw RuntimeError("createFillTask() region is [x1, y1, z1, x2, y2, z2]")
            options["async"] = true
            val spec = Spec(world(args.getOrNull(0)), context, options)
            doFill(plugin, spec, (0..5).map { int(region, it, "coordinate") }, args.getOrNull(2), false)
        }
        r.registerGlobalFunction("getFillTask") { _, a -> WrappedObject("edittask", job(a)) }
        r.registerGlobalFunction("getFillProgress") { _, a -> progress(job(a)) }
        r.registerGlobalFunction("cancelFill") { _, a -> val j = job(a); EditEngine.onMain(plugin) { j.cancel() }; null }
        r.registerGlobalFunction("pauseFill") { _, a -> val j = job(a); EditEngine.onMain(plugin) { j.pause() }; null }
        r.registerGlobalFunction("resumeFill") { _, a -> val j = job(a); EditEngine.onMain(plugin) { j.resume() }; null }

        for (name in listOf("undo", "redo")) {
            r.registerGlobalFunction(name) { context, a ->
                val world = world(a.getOrNull(0))
                val amount = if (a.size > 1) size(a, 1, "amount", 20) else 1
                EditEngine.onMain(plugin) {
                    EditEngine.requireIdle(world)
                    val isUndo = name == "undo"
                    val entries = EditHistory.take(world, isUndo, amount)
                    val steps = entries.asSequence().flatMap { entry ->
                        (if (isUndo) entry.asReversed() else entry).asSequence()
                    }.map { change -> Step(change.pos) { if (isUndo) change.before else change.after } }
                    val settings = EditSettings().apply {
                        physics = false
                        recordHistory = false
                        respectWorldBorder = false
                    }
                    val job = EditEngine.create(plugin, world, context.script?.name, steps.iterator(),
                        entries.sumOf { it.size.toLong() }, settings)
                    job.start()
                    WrappedObject("edittask", job)
                }
            }
        }
        r.registerGlobalFunction("clearHistory") { _, a ->
            val world = world(a.getOrNull(0))
            EditEngine.onMain(plugin) { EditHistory.clear(world) }
            null
        }
    }

    // ---------- object types ----------

    private fun registerTypes(plugin: LTLangPlugin) {
        val task = TypeHandler("edittask")
        val values: Map<String, (EditJob) -> Any?> = mapOf(
            "success" to { j: EditJob -> j.success }, "cancelled" to { j: EditJob -> j.state == JobState.CANCELLED },
            "completed" to { j: EditJob -> j.state == JobState.COMPLETED }, "changedBlocks" to { j: EditJob -> j.changed },
            "skippedBlocks" to { j: EditJob -> j.skipped }, "failedBlocks" to { j: EditJob -> j.failed },
            "totalBlocks" to { j: EditJob -> j.total }, "processedBlocks" to { j: EditJob -> j.processed },
            "elapsedTime" to { j: EditJob -> j.elapsedMillis }, "estimatedTime" to { j: EditJob -> j.estimatedMillis },
            "taskId" to { j: EditJob -> j.id }, "error" to { j: EditJob -> j.error },
            "warnings" to { j: EditJob -> LTArray(synchronized(j.warnings) { j.warnings.toMutableList<Any?>() }) }
        )
        for ((name, get) in values) task.property(name) { _, i -> get(i as EditJob) }
        fun action(name: String, run: (EditJob) -> Unit) {
            task.methodArity(name, 0) { _, i, _ -> EditEngine.onMain(plugin) { run(i as EditJob) }; WrappedObject("edittask", i) }
        }
        action("start") { it.start() }
        action("pause") { it.pause() }
        action("resume") { it.resume() }
        action("cancel") { it.cancel() }
        val getters: Map<String, (EditJob) -> Any?> = mapOf(
            "isRunning" to { j: EditJob -> j.state == JobState.RUNNING }, "isPaused" to { j: EditJob -> j.state == JobState.PAUSED },
            "isCompleted" to { j: EditJob -> j.state == JobState.COMPLETED }, "getProgress" to { j: EditJob -> j.percentage },
            "getProcessedBlocks" to { j: EditJob -> j.processed }, "getRemainingBlocks" to { j: EditJob -> j.remaining },
            "getTotalBlocks" to { j: EditJob -> j.total }, "getElapsedTime" to { j: EditJob -> j.elapsedMillis },
            "getEstimatedTime" to { j: EditJob -> j.estimatedMillis }, "getId" to { j: EditJob -> j.id }
        )
        for ((name, get) in getters) task.methodArity(name, 0) { _, i, _ -> get(i as EditJob) }
        LTLangRegistry.registerType(task, EditJob::class.java)

        val filter = TypeHandler("blockfilter")
        fun edit(name: String, run: (BlockFilter, List<Any?>) -> Unit) {
            filter.method(name) { _, i, a -> run(i as BlockFilter, a); WrappedObject("blockfilter", i) }
        }
        edit("include") { f, a -> f.include.addAll(materials(a.getOrNull(0))) }
        edit("add") { f, a -> f.include.addAll(materials(a.getOrNull(0))) }
        edit("exclude") { f, a -> f.exclude.addAll(materials(a.getOrNull(0))) }
        edit("remove") { f, a -> f.include.removeAll(materials(a.getOrNull(0)).toSet()) }
        edit("clear") { f, _ -> f.include.clear(); f.exclude.clear() }
        edit("setMode") { f, a ->
            val mode = a.getOrNull(0)?.toString()?.uppercase()
            if (mode == null || mode !in BlockFilter.MODES) throw RuntimeError("Unknown filter mode '$mode'")
            f.mode = mode
        }
        filter.methodArity("match", 1) { _, i, a ->
            val block = unwrap(a[0]) as? Block ?: throw RuntimeError("match() expects a block")
            EditEngine.onMain(plugin) { (i as BlockFilter).matches(block) }
        }
        LTLangRegistry.registerType(filter, BlockFilter::class.java)

        val mask = TypeHandler("blockmask")
        fun other(a: List<Any?>) = unwrap(a.getOrNull(0)) as? BlockMask ?: throw RuntimeError("Expected a mask")
        mask.methodArity("add", 1) { _, i, a ->
            val condition = unwrap(a[0])
            val test: (Block) -> Boolean = when (condition) {
                is BlockFilter -> ({ b: Block -> condition.matches(b) })
                else -> {
                    val set = materials(condition).toSet()
                    ({ b: Block -> b.type in set })
                }
            }
            (i as BlockMask).add(condition ?: "null", test)
            WrappedObject("blockmask", i)
        }
        mask.methodArity("remove", 1) { _, i, a -> (i as BlockMask).remove(unwrap(a[0]) ?: "null"); WrappedObject("blockmask", i) }
        mask.methodArity("and", 1) { _, i, a -> WrappedObject("blockmask", (i as BlockMask).and(other(a))) }
        mask.methodArity("or", 1) { _, i, a -> WrappedObject("blockmask", (i as BlockMask).or(other(a))) }
        mask.methodArity("not", 0) { _, i, _ -> WrappedObject("blockmask", (i as BlockMask).not()) }
        mask.methodOverload("match", 1, 2) { _, i, a ->
            val block = unwrap(a[0]) as? Block ?: throw RuntimeError("match() expects a block")
            EditEngine.onMain(plugin) { (i as BlockMask).matches(block) }
        }
        LTLangRegistry.registerType(mask, BlockMask::class.java)

        val builder = TypeHandler("fillbuilder")
        fun set(name: String, run: (FillBuilder, List<Any?>) -> Unit) {
            builder.method(name) { _, i, a -> run(i as FillBuilder, a); WrappedObject("fillbuilder", i) }
        }
        set("setRegion") { b, a -> b.region = (0..5).map { int(a, it, "coordinate") } }
        set("setBlock") { b, a -> b.blocks = a.getOrNull(0) }
        set("setBlocks") { b, a -> b.blocks = a.getOrNull(0) }
        for ((method, key) in listOf("setMode" to "mode", "setFilter" to "filter", "setMask" to "mask",
                "setReplace" to "replace", "setPhysics" to "physics", "setBatchSize" to "batchSize",
                "setMaxBlocks" to "maxBlocks", "setSeed" to "seed", "setRotation" to "rotation",
                "setAsync" to "async", "setDryRun" to "dryRun")) {
            set(method) { b, a -> b.options[key] = a.getOrNull(0) }
        }
        set("setOffset") { b, a -> b.options["offset"] = LTArray(a.toMutableList()) }
        set("reset") { b, _ -> b.region = null; b.blocks = null; b.options.clear() }

        fun launch(context: ExecutionContext, b: FillBuilder, dry: Boolean?, start: Boolean): WrappedObject {
            val options = LinkedHashMap(b.options)
            if (dry != null) options["dryRun"] = dry
            val region = b.region ?: throw RuntimeError("Call setRegion() first")
            return doFill(plugin, Spec(b.world, context, options), region, b.blocks, start)
        }
        builder.methodArity("validate", 0) { context, i, _ ->
            val handle = launch(context, i as FillBuilder, true, false)
            EditEngine.onMain(plugin) { (handle.handle as EditJob).also { it.settings.onCancel = null }.cancel() }
            true
        }
        builder.methodArity("preview", 0) { context, i, _ -> launch(context, i as FillBuilder, true, true) }
        builder.methodArity("execute", 0) { context, i, _ -> launch(context, i as FillBuilder, null, true) }
        LTLangRegistry.registerType(builder, FillBuilder::class.java)
    }
}
