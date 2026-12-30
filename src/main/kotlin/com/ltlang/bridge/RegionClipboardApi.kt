package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.bridge.EditShapes.Box
import com.ltlang.runtime.*
import org.bukkit.Bukkit
import org.bukkit.World
import org.bukkit.block.data.Bisected
import org.bukkit.block.data.BlockData
import org.bukkit.block.data.type.Slab
import org.bukkit.block.structure.Mirror
import org.bukkit.block.structure.StructureRotation
import java.io.File
import kotlin.math.*

/** Immutable: expand/shift/etc. return new regions. */
class Region(val world: World, val box: Box)

class Cell(val pos: Pt, val snapshot: Snapshot)

/** Cell positions are relative to the minimum corner; `offset` is added when pasting. */
class Clipboard(val source: Region?) {
    var cells: List<Cell> = emptyList()
    var size = Pt(0, 0, 0)
    var offset = Pt(0, 0, 0)
    val warnings = LinkedHashSet<String>()
}

object RegionClipboardApi {
    private const val MAX_COPY = 200_000L
    private const val MAX_LIST = 32_768L
    private val api = WorldModificationApi

    private fun axis(v: Any?): String = v?.toString()?.uppercase()?.takeIf { it in setOf("X", "Y", "Z") }
        ?: throw RuntimeError("Axis must be \"X\", \"Y\" or \"Z\"")

    private fun turns(v: Any?): Int {
        val d = (v as? Number)?.toInt() ?: throw RuntimeError("Degrees must be a number")
        if (d % 90 != 0) throw RuntimeError("Degrees must be a multiple of 90")
        return Math.floorMod(d / 90, 4)
    }

    private fun rotation(turns: Int) = when (turns) {
        1 -> StructureRotation.CLOCKWISE_90
        2 -> StructureRotation.CLOCKWISE_180
        3 -> StructureRotation.COUNTERCLOCKWISE_90
        else -> StructureRotation.NONE
    }

    private fun region(v: Any?): Region = api.unwrap(v) as? Region ?: throw RuntimeError("Expected a region")
    private fun clip(v: Any?): Clipboard = api.unwrap(v) as? Clipboard ?: throw RuntimeError("Expected a clipboard")
    private fun coords(a: List<Any?>, from: Int): Box {
        val c = (from until from + 6).map { api.int(a, it, "coordinate") }
        return Box.of(c[0], c[1], c[2], c[3], c[4], c[5])
    }
    private fun triple(a: List<Any?>, from: Int) =
        Pt(api.int(a, from, "x"), api.int(a, from + 1, "y"), api.int(a, from + 2, "z"))
    private fun list(p: Pt) = LTArray(mutableListOf<Any?>(p.x.toLong(), p.y.toLong(), p.z.toLong()))
    private fun wrap(r: Region) = WrappedObject("region", r)

    /** Must run on the main thread. */
    private fun read(world: World, box: Box): List<Cell> {
        if (box.volume > MAX_COPY) throw RuntimeError("Copy, move and transform are limited to $MAX_COPY blocks")
        if (box.y1 < world.minHeight || box.y2 >= world.maxHeight) throw RuntimeError("Region is outside the world height")
        return box.positions().map { p ->
            Cell(Pt(p.x - box.x1, p.y - box.y1, p.z - box.z1),
                EditJob.snapshot(world.getBlockAt(p.x, p.y, p.z), true))
        }.toList()
    }

    private fun sizeOf(box: Box) = Pt(box.w, box.h, box.d)

    private fun rotateY(cells: List<Cell>, size: Pt, turns: Int): Pair<List<Cell>, Pt> {
        var result = cells
        var s = size
        repeat(turns) {
            val depth = s.z
            result = result.map { c ->
                val data = c.snapshot.data.clone().also { it.rotate(StructureRotation.CLOCKWISE_90) }
                Cell(Pt(depth - 1 - c.pos.z, c.pos.y, c.pos.x), Snapshot(data, c.snapshot.items))
            }
            s = Pt(s.z, s.y, s.x)
        }
        return result to s
    }

    private fun flipData(data: BlockData, axis: String): BlockData {
        val copy = data.clone()
        when (axis) {
            "X" -> copy.mirror(Mirror.FRONT_BACK)
            "Z" -> copy.mirror(Mirror.LEFT_RIGHT)
            else -> {
                if (copy is Bisected) copy.half =
                    if (copy.half == Bisected.Half.TOP) Bisected.Half.BOTTOM else Bisected.Half.TOP
                if (copy is Slab && copy.type != Slab.Type.DOUBLE) copy.type =
                    if (copy.type == Slab.Type.TOP) Slab.Type.BOTTOM else Slab.Type.TOP
            }
        }
        return copy
    }

    private fun flip(cells: List<Cell>, size: Pt, axis: String): List<Cell> = cells.map { c ->
        val p = c.pos
        val pos = when (axis) {
            "X" -> Pt(size.x - 1 - p.x, p.y, p.z)
            "Y" -> Pt(p.x, size.y - 1 - p.y, p.z)
            else -> Pt(p.x, p.y, size.z - 1 - p.z)
        }
        Cell(pos, Snapshot(flipData(c.snapshot.data, axis), c.snapshot.items))
    }

    private fun at(origin: Pt, cells: List<Cell>): Map<Pt, Snapshot> =
        cells.associate { Pt(origin.x + it.pos.x, origin.y + it.pos.y, origin.z + it.pos.z) to it.snapshot }

    private fun origin(box: Box) = Pt(box.x1, box.y1, box.z1)

    /**
     * Writes `placed` and turns every other position of `cleared` into air, as ONE job (one undo step).
     * Must run on the main thread.
     */
    private fun edit(
        plugin: LTLangPlugin, world: World, context: ExecutionContext, options: Map<String, Any?>,
        cleared: Box?, placed: Map<Pt, Snapshot>
    ): WrappedObject {
        val allowed = setOf("physics", "async", "batchSize", "delay", "ticksPerBatch", "progressInterval", "maxBlocks",
            "dryRun", "ignoreAir", "loadChunks", "respectWorldBorder", "onProgress", "onComplete", "onCancel", "onError", "priority", "session")
        options.keys.firstOrNull { it !in allowed }?.let { throw RuntimeError("Option '$it' is not supported here") }
        val ignoreAir = options["ignoreAir"] == true
        val air = Snapshot(Bukkit.createBlockData("minecraft:air"), null)
        val all = ArrayList<Pair<Pt, Snapshot>>()
        cleared?.positions()?.filter { it !in placed }?.forEach { all.add(it to air) }
        all.sortByDescending { it.first.y }
        placed.entries.filter { !(ignoreAir && it.value.data.material.isAir) }
            .sortedBy { it.key.y }.forEach { all.add(it.key to it.value) }

        // Physics is off by default so torches, doors etc. survive until their support is placed.
        val merged = LinkedHashMap<String, Any?>(options)
        merged.putIfAbsent("physics", false)
        var handle: WrappedObject? = null
        val settings = api.settings(WorldModificationApi.Spec(world, context, merged)) { handle }
        val steps = all.asSequence().map { (pos, snapshot) -> Step(pos) { snapshot } }.iterator()
        val job = EditEngine.create(plugin, world, context.script?.name, steps, all.size.toLong(), settings)
        val result = WrappedObject("edittask", job)
        handle = result
        job.start()
        return result
    }

    private fun paste(
        plugin: LTLangPlugin, context: ExecutionContext, clipboard: Clipboard, world: World, to: Pt,
        options: Map<String, Any?>
    ): WrappedObject = EditEngine.onMain(plugin) {
        if (clipboard.cells.isEmpty()) throw RuntimeError("Clipboard is empty; call copy() or load() first")
        val o = clipboard.offset
        val result = edit(plugin, world, context, options, null,
            at(Pt(to.x + o.x, to.y + o.y, to.z + o.z), clipboard.cells))
        (result.handle as EditJob).warnings.addAll(clipboard.warnings)
        result
    }

    private fun copy(plugin: LTLangPlugin, c: Clipboard) {
        val source = c.source ?: throw RuntimeError("This clipboard has no source region")
        EditEngine.onMain(plugin) {
            c.cells = read(source.world, source.box)
            c.size = sizeOf(source.box)
            c.offset = Pt(0, 0, 0)
            c.warnings.clear()
        }
    }

    /** Only paths inside the plugin data folder are accepted. */
    private fun file(plugin: LTLangPlugin, v: Any?): File {
        val name = v?.toString() ?: throw RuntimeError("Expected a file path")
        val root = File(plugin.dataFolder, "clipboards").canonicalFile
        val target = File(root, name).canonicalFile
        if (!target.path.startsWith(root.path + File.separator)) throw RuntimeError("Path escapes the clipboards folder")
        return target
    }

    private fun save(c: Clipboard, target: File) {
        if (c.cells.any { s -> s.snapshot.items?.any { it != null } == true })
            c.warnings.add("Container contents are not written to clipboard files")
        target.parentFile.mkdirs()
        target.bufferedWriter().use { out ->
            out.write("LTCLIP 1 ${c.size.x} ${c.size.y} ${c.size.z} ${c.offset.x} ${c.offset.y} ${c.offset.z}\n")
            for (cell in c.cells) out.write("${cell.pos.x} ${cell.pos.y} ${cell.pos.z} ${cell.snapshot.data.asString}\n")
        }
    }

    private fun load(c: Clipboard, source: File) {
        if (!source.isFile) throw RuntimeError("Clipboard file not found")
        source.bufferedReader().use { input ->
            val h = input.readLine()?.split(" ")
            if (h == null || h.size != 8 || h[0] != "LTCLIP" || h[1] != "1") throw RuntimeError("Not a clipboard file")
            val cells = ArrayList<Cell>()
            while (true) {
                val line = input.readLine() ?: break
                if (cells.size >= MAX_COPY) throw RuntimeError("Clipboard file is too large")
                val p = line.split(" ", limit = 4)
                cells.add(Cell(Pt(p[0].toInt(), p[1].toInt(), p[2].toInt()),
                    Snapshot(Bukkit.createBlockData(p[3]), null)))
            }
            c.size = Pt(h[2].toInt(), h[3].toInt(), h[4].toInt())
            c.offset = Pt(h[5].toInt(), h[6].toInt(), h[7].toInt())
            c.cells = cells
            c.warnings.clear()
        }
    }

    fun register(plugin: LTLangPlugin) {
        registerRegion(plugin)
        registerClipboard(plugin)
        registerGlobals(plugin)
    }

    private fun registerGlobals(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        fun global(name: String, count: Int,
                   run: (ExecutionContext, List<Any?>, MutableMap<String, Any?>) -> Any?) {
            r.registerNamedFunction(name) { context, raw ->
                val (args, options) = api.split(raw, count)
                if (args.size != count) throw RuntimeError("$name() expects $count arguments")
                run(context, args, options)
            }
        }

        global("createRegion", 7) { _, a, _ -> wrap(Region(api.world(a[0]), coords(a, 1))) }
        global("getRegion", 3) { _, a, _ ->
            val p = api.point(a[1])
            val q = api.point(a[2])
            wrap(Region(api.world(a[0]), Box.of(p.x, p.y, p.z, q.x, q.y, q.z)))
        }
        global("createClipboard", 1) { _, a, _ -> WrappedObject("clipboard", Clipboard(region(a[0]))) }
        global("copyRegion", 7) { _, a, _ ->
            val clipboard = Clipboard(Region(api.world(a[0]), coords(a, 1)))
            copy(plugin, clipboard)
            WrappedObject("clipboard", clipboard)
        }
        global("pasteRegion", 5) { context, a, o ->
            paste(plugin, context, clip(a[1]), api.world(a[0]), triple(a, 2), o)
        }
        global("cloneRegion", 3) { context, a, o ->
            val world = api.world(a[0])
            val source = region(a[1])
            val to = api.point(a[2])
            EditEngine.onMain(plugin) { edit(plugin, world, context, o, null, at(to, read(source.world, source.box))) }
        }
        global("moveRegion", 10) { context, a, o ->
            val world = api.world(a[0])
            val box = coords(a, 1)
            val d = triple(a, 7)
            EditEngine.onMain(plugin) {
                val to = Pt(box.x1 + d.x, box.y1 + d.y, box.z1 + d.z)
                edit(plugin, world, context, o, box, at(to, read(world, box)))
            }
        }
        global("swapRegions", 3) { context, a, o ->
            val world = api.world(a[0])
            val first = region(a[1])
            val second = region(a[2])
            val x = first.box
            val y = second.box
            if (first.world.uid != world.uid || second.world.uid != world.uid)
                throw RuntimeError("Both regions must be in the given world")
            if (sizeOf(x) != sizeOf(y)) throw RuntimeError("Regions must have the same size")
            if (overlap(x, y) != null) throw RuntimeError("Regions must not overlap")
            EditEngine.onMain(plugin) {
                edit(plugin, world, context, o, null, at(origin(y), read(world, x)) + at(origin(x), read(world, y)))
            }
        }
        global("rotateRegion", 4) { context, a, o ->
            val world = api.world(a[0])
            val box = region(a[1]).box
            if (axis(a[3]) != "Y")
                throw RuntimeError("Only rotation around Y is supported: Bukkit cannot rotate BlockData around X or Z")
            val n = turns(a[2])
            EditEngine.onMain(plugin) {
                val (cells, _) = rotateY(read(world, box), sizeOf(box), n)
                edit(plugin, world, context, o, box, at(origin(box), cells))
            }
        }
        global("flipRegion", 3) { context, a, o ->
            val world = api.world(a[0])
            val box = region(a[1]).box
            val ax = axis(a[2])
            EditEngine.onMain(plugin) {
                edit(plugin, world, context, o, null, at(origin(box), flip(read(world, box), sizeOf(box), ax)))
            }
        }
        global("mirrorRegion", 3) { context, a, o ->
            val world = api.world(a[0])
            val box = region(a[1]).box
            val ax = axis(a[2])
            val to = when (ax) {
                "X" -> Pt(box.x2 + 1, box.y1, box.z1)
                "Y" -> Pt(box.x1, box.y2 + 1, box.z1)
                else -> Pt(box.x1, box.y1, box.z2 + 1)
            }
            EditEngine.onMain(plugin) {
                edit(plugin, world, context, o, null, at(to, flip(read(world, box), sizeOf(box), ax)))
            }
        }
        global("scaleRegion", 3) { context, a, o ->
            val world = api.world(a[0])
            val box = region(a[1]).box
            val f = (a[2] as? Number)?.toDouble() ?: throw RuntimeError("Scale factor must be a number")
            if (f < 0.1 || f > 8.0) throw RuntimeError("Scale factor must be between 0.1 and 8")
            val w = max(1, (box.w * f).roundToInt())
            val h = max(1, (box.h * f).roundToInt())
            val d = max(1, (box.d * f).roundToInt())
            if (w.toLong() * h * d > MAX_COPY) throw RuntimeError("Scaled result exceeds $MAX_COPY blocks")
            EditEngine.onMain(plugin) {
                val source = read(world, box).associate { it.pos to it.snapshot }
                val cells = Box(0, 0, 0, w - 1, h - 1, d - 1).positions().map { p ->
                    val from = Pt((p.x * box.w) / w, (p.y * box.h) / h, (p.z * box.d) / d)
                    Cell(p, source.getValue(from))
                }.toList()
                // Container items are dropped from the copies so scaling up cannot duplicate them.
                val safe = cells.map { Cell(it.pos, Snapshot(it.snapshot.data, null)) }
                edit(plugin, world, context, o, box, at(origin(box), safe))
            }
        }
        global("transformBlockData", 3) { _, a, _ ->
            val text = a[0]?.toString() ?: throw RuntimeError("Expected a block data string")
            val mirror = a[2]?.toString()?.uppercase()
            var data = Bukkit.createBlockData(text.lowercase())
            if (mirror != null && mirror != "NONE") data = flipData(data, axis(mirror))
            data.rotate(rotation(turns(a[1])))
            data.asString
        }
    }

    private fun overlap(a: Box, b: Box): Box? {
        val x1 = max(a.x1, b.x1); val y1 = max(a.y1, b.y1); val z1 = max(a.z1, b.z1)
        val x2 = min(a.x2, b.x2); val y2 = min(a.y2, b.y2); val z2 = min(a.z2, b.z2)
        return if (x1 > x2 || y1 > y2 || z1 > z2) null else Box(x1, y1, z1, x2, y2, z2)
    }

    /** Splits `a` minus `b` into at most six non-overlapping boxes. */
    private fun difference(a: Box, b: Box): List<Box> {
        val i = overlap(a, b) ?: return listOf(a)
        val out = ArrayList<Box>()
        if (a.x1 < i.x1) out.add(Box(a.x1, a.y1, a.z1, i.x1 - 1, a.y2, a.z2))
        if (a.x2 > i.x2) out.add(Box(i.x2 + 1, a.y1, a.z1, a.x2, a.y2, a.z2))
        if (a.y1 < i.y1) out.add(Box(i.x1, a.y1, a.z1, i.x2, i.y1 - 1, a.z2))
        if (a.y2 > i.y2) out.add(Box(i.x1, i.y2 + 1, a.z1, i.x2, a.y2, a.z2))
        if (a.z1 < i.z1) out.add(Box(i.x1, i.y1, a.z1, i.x2, i.y2, i.z1 - 1))
        if (a.z2 > i.z2) out.add(Box(i.x1, i.y1, i.z2 + 1, i.x2, i.y2, a.z2))
        return out
    }

    private fun registerRegion(plugin: LTLangPlugin) {
        val type = TypeHandler("region")
        fun method(name: String, count: Int, run: (Region, List<Any?>) -> Any?) {
            type.methodArity(name, count) { _, i, a -> run(i as Region, a) }
        }
        fun other(r: Region, a: List<Any?>): Box {
            val o = region(a[0])
            if (o.world.uid != r.world.uid) throw RuntimeError("Regions are in different worlds")
            return o.box
        }
        fun resize(r: Region, x: Int, y: Int, z: Int): Any {
            val b = r.box
            if (b.x1 - x > b.x2 + x || b.y1 - y > b.y2 + y || b.z1 - z > b.z2 + z)
                throw RuntimeError("Region would become empty")
            return wrap(Region(r.world, Box(b.x1 - x, b.y1 - y, b.z1 - z, b.x2 + x, b.y2 + y, b.z2 + z)))
        }
        method("getSize", 0) { r, _ -> list(sizeOf(r.box)) }
        method("getVolume", 0) { r, _ -> r.box.volume }
        method("getCenter", 0) { r, _ ->
            val b = r.box
            LTArray(mutableListOf<Any?>((b.x1 + b.x2) / 2.0, (b.y1 + b.y2) / 2.0, (b.z1 + b.z2) / 2.0))
        }
        method("getMinimum", 0) { r, _ -> list(origin(r.box)) }
        method("getMaximum", 0) { r, _ -> list(Pt(r.box.x2, r.box.y2, r.box.z2)) }
        method("contains", 1) { r, a ->
            val p = api.point(a[0])
            val b = r.box
            p.x in b.x1..b.x2 && p.y in b.y1..b.y2 && p.z in b.z1..b.z2
        }
        method("expand", 3) { r, a -> val d = triple(a, 0); resize(r, d.x, d.y, d.z) }
        method("contract", 3) { r, a -> val d = triple(a, 0); resize(r, -d.x, -d.y, -d.z) }
        method("shift", 3) { r, a ->
            val d = triple(a, 0)
            val b = r.box
            wrap(Region(r.world, Box(b.x1 + d.x, b.y1 + d.y, b.z1 + d.z, b.x2 + d.x, b.y2 + d.y, b.z2 + d.z)))
        }
        method("intersects", 1) { r, a -> overlap(r.box, other(r, a)) != null }
        method("intersection", 1) { r, a -> overlap(r.box, other(r, a))?.let { wrap(Region(r.world, it)) } }
        method("union", 1) { r, a ->
            val x = r.box
            val y = other(r, a)
            wrap(Region(r.world, Box(min(x.x1, y.x1), min(x.y1, y.y1), min(x.z1, y.z1),
                max(x.x2, y.x2), max(x.y2, y.y2), max(x.z2, y.z2))))
        }
        method("subtract", 1) { r, a ->
            LTArray(difference(r.box, other(r, a)).map { wrap(Region(r.world, it)) as Any? }.toMutableList())
        }
        method("getBlocks", 0) { r, _ ->
            if (r.box.volume > MAX_LIST) throw RuntimeError("getBlocks() is limited to $MAX_LIST blocks")
            EditEngine.onMain(plugin) {
                LTArray(r.box.positions().map {
                    WrappedObject("block", r.world.getBlockAt(it.x, it.y, it.z)) as Any?
                }.toMutableList())
            }
        }
        method("getChunks", 0) { r, _ ->
            val b = r.box
            val count = ((b.x2 shr 4) - (b.x1 shr 4) + 1L) * ((b.z2 shr 4) - (b.z1 shr 4) + 1L)
            if (count > MAX_LIST) throw RuntimeError("Region covers too many chunks")
            val out = mutableListOf<Any?>()
            for (x in (b.x1 shr 4)..(b.x2 shr 4)) for (z in (b.z1 shr 4)..(b.z2 shr 4))
                out.add(LTArray(mutableListOf<Any?>(x.toLong(), z.toLong())))
            LTArray(out)
        }
        method("getHighestBlocks", 0) { r, _ ->
            val b = r.box
            if (b.w.toLong() * b.d > 4096) throw RuntimeError("getHighestBlocks() is limited to 4096 columns")
            EditEngine.onMain(plugin) {
                val out = mutableListOf<Any?>()
                for (x in b.x1..b.x2) for (z in b.z1..b.z2)
                    out.add(WrappedObject("block", r.world.getHighestBlockAt(x, z)))
                LTArray(out)
            }
        }
        LTLangRegistry.registerType(type, Region::class.java)
    }

    private fun registerClipboard(plugin: LTLangPlugin) {
        val type = TypeHandler("clipboard")
        fun change(name: String, count: Int, run: (Clipboard, List<Any?>) -> Unit) {
            type.methodArity(name, count) { _, i, a ->
                EditEngine.onMain(plugin) { run(i as Clipboard, a) }
                WrappedObject("clipboard", i)
            }
        }
        change("copy", 0) { c, _ -> copy(plugin, c) }
        change("rotate", 1) { c, a ->
            val (cells, size) = rotateY(c.cells, c.size, turns(a[0]))
            c.cells = cells
            c.size = size
        }
        change("flip", 1) { c, a -> c.cells = flip(c.cells, c.size, axis(a[0])) }
        change("move", 3) { c, a ->
            val d = triple(a, 0)
            c.offset = Pt(c.offset.x + d.x, c.offset.y + d.y, c.offset.z + d.z)
        }
        change("replace", 2) { c, a ->
            val targets = api.materials(a[0]).toSet()
            val replacement = Snapshot((api.materials(a[1]).firstOrNull()
                ?: throw RuntimeError("Expected a replacement block")).createBlockData(), null)
            c.cells = c.cells.map { if (it.snapshot.data.material in targets) Cell(it.pos, replacement) else it }
        }
        change("clear", 0) { c, _ -> c.cells = emptyList(); c.size = Pt(0, 0, 0); c.offset = Pt(0, 0, 0) }
        change("save", 1) { c, a -> save(c, file(plugin, a[0])) }
        change("load", 1) { c, a -> load(c, file(plugin, a[0])) }
        type.methodOverload("paste", 4, 5) { context, i, a ->
            val options = LinkedHashMap<String, Any?>()
            if (a.size == 5) (a[4] as? LTMap ?: throw RuntimeError("paste() options must be a map"))
                .entries.forEach { options[it.key.toString()] = it.value }
            paste(plugin, context, i as Clipboard, api.world(a[0]), triple(a, 1), options)
        }
        type.methodArity("getBlockCount", 0) { _, i, _ -> (i as Clipboard).cells.size.toLong() }
        type.methodArity("getSize", 0) { _, i, _ -> list((i as Clipboard).size) }
        LTLangRegistry.registerType(type, Clipboard::class.java)
    }
}
