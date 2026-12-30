package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.Container
import org.bukkit.block.data.BlockData
import org.bukkit.inventory.ItemStack
import org.bukkit.scheduler.BukkitTask
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class Pt(val x: Int, val y: Int, val z: Int)

class Snapshot(val data: BlockData, val items: Array<ItemStack?>?)

class Change(val pos: Pt, val before: Snapshot, val after: Snapshot)

/** One unit of work. pos == null means "scanned, but outside the shape". */
class Step(val pos: Pt?, val target: ((Block) -> Snapshot?)?)

class EditSettings {
    var physics = true
    var batchSize = 4096
    var ticksPerBatch = 1L
    var delay = 0L
    var progressInterval = 20L
    var maxBlocks = Long.MAX_VALUE
    var async = false
    var dryRun = false
    var loadChunks = true
    var respectWorldBorder = true
    var preserveContainers = true
    var recordHistory = true
    var priority = 0L
    var session: EditSession? = null
    var onProgress: (() -> Unit)? = null
    var onComplete: (() -> Unit)? = null
    var onCancel: (() -> Unit)? = null
    var onError: (() -> Unit)? = null
}

enum class JobState { PENDING, RUNNING, PAUSED, COMPLETED, CANCELLED, FAILED }

/** Both the live task handle and the result object. Mutated on the main thread only. */
class EditJob(
    val id: Long,
    val world: World,
    val scriptName: String?,
    private val steps: Iterator<Step>,
    val volume: Long,
    val settings: EditSettings,
    private val plugin: LTLangPlugin,
    private val onFinish: (EditJob, List<Change>) -> Unit
) {
    @Volatile var state = JobState.PENDING
        private set
    @Volatile var scanned = 0L
        private set
    @Volatile var processed = 0L
        private set
    @Volatile var changed = 0L
        private set
    @Volatile var skipped = 0L
        private set
    @Volatile var failed = 0L
        private set
    @Volatile var error: String? = null
        private set
    val warnings: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf<String>())

    private var bukkitTask: BukkitTask? = null
    private val changes = ArrayList<Change>()
    private var historyOverflow = false
    private var startedAt = 0L
    private var endedAt = 0L
    private var activeNanos = 0L
    private var ticks = 0L

    val finished get() = state == JobState.COMPLETED || state == JobState.CANCELLED || state == JobState.FAILED
    val success get() = state == JobState.COMPLETED && failed == 0L
    val total get() = if (finished && state == JobState.COMPLETED) processed else volume
    val remaining get() = if (finished) 0L else (volume - scanned).coerceAtLeast(0)
    val percentage get() = when {
        state == JobState.COMPLETED -> 100.0
        volume == 0L -> 0.0
        else -> scanned * 100.0 / volume
    }
    val elapsedMillis get() = if (startedAt == 0L) 0L else (if (finished) endedAt else System.currentTimeMillis()) - startedAt
    val estimatedMillis get() = if (finished || scanned == 0L) 0L else (elapsedMillis.toDouble() / scanned * remaining).toLong()

    fun start() {
        if (state != JobState.PENDING) return
        state = JobState.RUNNING
        startedAt = System.currentTimeMillis()
        if (settings.async) {
            bukkitTask = Bukkit.getScheduler().runTaskTimer(plugin, Runnable { tick() }, settings.delay, settings.ticksPerBatch)
        } else {
            while (state == JobState.RUNNING) runBatch(Int.MAX_VALUE, Long.MAX_VALUE)
        }
    }

    fun pause() { if (state == JobState.RUNNING) state = JobState.PAUSED }
    fun resume() { if (state == JobState.PAUSED) state = JobState.RUNNING }
    fun cancel() { if (!finished) finish(JobState.CANCELLED) }

    private fun tick() {
        if (state != JobState.RUNNING) return
        if (EditEngine.outranked(this)) return
        runBatch(settings.batchSize, TimeUnit.MILLISECONDS.toNanos(30))
        ticks += settings.ticksPerBatch
        if (!finished && ticks >= settings.progressInterval) {
            ticks = 0
            callback(settings.onProgress)
        }
    }

    private fun runBatch(limit: Int, budgetNanos: Long) {
        val begin = System.nanoTime()
        var count = 0
        try {
            while (count < limit) {
                if (!steps.hasNext()) return finish(JobState.COMPLETED)
                if (processed >= settings.maxBlocks) {
                    warnings.add("maxBlocks (${settings.maxBlocks}) reached; remaining blocks were not processed")
                    return finish(JobState.COMPLETED)
                }
                val step = steps.next()
                scanned++
                count++
                if (step.pos != null) apply(step)
                if (count % 256 == 0 && System.nanoTime() - begin > budgetNanos) break
            }
        } catch (t: Throwable) {
            error = t.message ?: t.javaClass.simpleName
            finish(JobState.FAILED)
        } finally {
            activeNanos += System.nanoTime() - begin
        }
    }

    private fun apply(step: Step) {
        val p = step.pos ?: return
        processed++
        if (p.y < world.minHeight || p.y >= world.maxHeight) { skipped++; return }
        if (settings.respectWorldBorder &&
            !world.worldBorder.isInside(Location(world, p.x + 0.5, p.y.toDouble(), p.z + 0.5))) { skipped++; return }
        if (!settings.loadChunks && !world.isChunkLoaded(p.x shr 4, p.z shr 4)) { skipped++; return }
        try {
            val block = world.getBlockAt(p.x, p.y, p.z)
            val target = step.target?.invoke(block)
            if (target == null) { skipped++; return }
            if (target.items == null && block.blockData == target.data) { skipped++; return }
            if (settings.dryRun) { changed++; return }
            val before = snapshot(block, settings.preserveContainers)
            write(block, target, settings.physics)
            changed++
            if (settings.recordHistory && !historyOverflow) {
                if (changes.size >= EditHistory.MAX_PER_OPERATION) {
                    historyOverflow = true
                    changes.clear()
                    warnings.add("Operation too large for undo history; it cannot be undone")
                } else changes.add(Change(p, before, target))
            }
        } catch (e: Exception) {
            failed++
            if (error == null) error = e.message ?: e.javaClass.simpleName
        }
    }

    private fun finish(end: JobState) {
        state = end
        endedAt = System.currentTimeMillis()
        bukkitTask?.cancel()
        onFinish(this, changes.toList())
        changes.clear()
        callback(when (end) {
            JobState.COMPLETED -> settings.onComplete
            JobState.CANCELLED -> settings.onCancel
            else -> settings.onError
        })
    }

    private fun callback(action: (() -> Unit)?) {
        if (action == null) return
        try { action() } catch (e: Exception) {
            warnings.add("Callback failed: ${e.message}")
            plugin.ltLogger.error("World edit callback failed: ${e.message}", e)
        }
    }

    companion object {
        fun snapshot(block: Block, containers: Boolean): Snapshot {
            val state = if (containers) block.state as? Container else null
            val items = state?.snapshotInventory?.contents?.map { it?.clone() }?.toTypedArray()
            return Snapshot(block.blockData.clone(), items)
        }

        fun write(block: Block, snapshot: Snapshot, physics: Boolean) {
            val old = block.state
            if (old is Container && block.type != snapshot.data.material) {
                // Empty first so that replacing a container does not spill its items.
                old.inventory.clear()
            }
            block.setBlockData(snapshot.data, physics)
            val items = snapshot.items ?: return
            val state = block.state as? Container ?: return
            state.snapshotInventory.contents = items.map { it?.clone() }.toTypedArray()
            state.update(true, false)
        }
    }
}

object EditHistory {
    const val MAX_PER_OPERATION = 200_000
    private const val MAX_TOTAL = 1_000_000
    private const val MAX_OPERATIONS = 20

    private val undo = HashMap<UUID, ArrayDeque<List<Change>>>()
    private val redo = HashMap<UUID, ArrayDeque<List<Change>>>()

    fun push(world: World, changes: List<Change>) {
        if (changes.isEmpty()) return
        val stack = undo.getOrPut(world.uid) { ArrayDeque() }
        stack.addLast(changes)
        redo.remove(world.uid)
        while (stack.size > MAX_OPERATIONS || stack.sumOf { it.size } > MAX_TOTAL) stack.removeFirst()
    }

    fun take(world: World, isUndo: Boolean, amount: Int): List<List<Change>> {
        val from = (if (isUndo) undo else redo)[world.uid] ?: return emptyList()
        val to = (if (isUndo) redo else undo).getOrPut(world.uid) { ArrayDeque() }
        val result = ArrayList<List<Change>>()
        repeat(amount) {
            val entry = from.removeLastOrNull() ?: return result
            to.addLast(entry)
            result.add(entry)
        }
        return result
    }

    fun clear(world: World) { undo.remove(world.uid); redo.remove(world.uid) }
}

object EditEngine {
    private const val KEEP_FINISHED = 100
    /** Above this volume an operation is always batched, so the server does not freeze. */
    const val SYNC_LIMIT = 32_768L

    private val nextId = AtomicLong(1)
    private val jobs = ConcurrentHashMap<Long, EditJob>()

    fun <T> onMain(plugin: LTLangPlugin, action: () -> T): T {
        if (Bukkit.isPrimaryThread()) return action()
        return Bukkit.getScheduler().callSyncMethod(plugin) { action() }.get(10, TimeUnit.SECONDS)
    }

    fun create(
        plugin: LTLangPlugin, world: World, scriptName: String?, steps: Iterator<Step>,
        volume: Long, settings: EditSettings
    ): EditJob {
        if (volume > SYNC_LIMIT && !settings.async) settings.async = true
        val forced = settings.async && volume > SYNC_LIMIT
        val job = EditJob(nextId.getAndIncrement(), world, scriptName, steps, volume, settings, plugin) { done, changes ->
            if (done.settings.recordHistory && !done.settings.dryRun) {
                EditHistory.push(done.world, changes)
                done.settings.session?.record(changes, done.changed)
            }
        }
        if (forced) job.warnings.add("Operation runs in batches; use success/completed after it finishes")
        jobs.values.filter { it.finished }.sortedBy { it.id }.dropLast(KEEP_FINISHED).forEach { jobs.remove(it.id) }
        jobs[job.id] = job
        return job
    }

    /** Strict priority: a batched job waits while a higher-priority batched job is running. */
    fun outranked(job: EditJob): Boolean = jobs.values.any {
        it.settings.async && it.state == JobState.RUNNING && it.settings.priority > job.settings.priority
    }

    fun job(id: Long): EditJob = jobs[id] ?: throw RuntimeError("No fill task with id $id")

    fun requireIdle(world: World) {
        if (jobs.values.any { it.world.uid == world.uid && !it.finished && it.state != JobState.PENDING })
            throw RuntimeError("Cannot undo/redo while an edit is still running in this world")
    }

    fun cancelForScript(scriptName: String) {
        jobs.values.filter { it.scriptName == scriptName && !it.finished }.forEach {
            it.settings.onCancel = null
            it.settings.onComplete = null
            it.cancel()
        }
    }

    fun shutdown() {
        jobs.values.filter { !it.finished }.forEach {
            it.settings.onCancel = null
            it.cancel()
        }
        jobs.clear()
    }

    fun material(name: String): Material =
        Material.matchMaterial(name)?.takeIf { it.isBlock } ?: throw RuntimeError("Unknown block material '$name'")
}
