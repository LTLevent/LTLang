package com.ltlang.runtime

import com.ltlang.LTLangPlugin
import org.bukkit.Bukkit
import org.bukkit.scheduler.BukkitTask
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class TaskKind { DELAYED, REPEATING, ASYNC, SYNC, IMMEDIATE }

enum class TaskStatus { SCHEDULED, RUNNING, COMPLETED, CANCELLED, FAILED }

class ScheduledTask(
    val id: Long,
    val kind: TaskKind,
    val scriptName: String,
    val callbackName: String,
    @Volatile var status: TaskStatus = TaskStatus.SCHEDULED
) {
    @Volatile var bukkitTask: BukkitTask? = null
    @Volatile var runCount: Long = 0
    @Volatile var lastError: String? = null

    fun cancel() {
        if (status == TaskStatus.COMPLETED || status == TaskStatus.CANCELLED) return
        bukkitTask?.cancel()
        status = TaskStatus.CANCELLED
    }
}

class Scheduler(private val plugin: LTLangPlugin) {

    private val nextId = AtomicLong(1)
    private val tasks = ConcurrentHashMap<Long, ScheduledTask>()

    fun listTasks(scriptName: String? = null): List<ScheduledTask> {
        val all = tasks.values.toList()
        return if (scriptName == null) all else all.filter { it.scriptName == scriptName }
    }

    fun taskStatus(id: Long): TaskStatus? = tasks[id]?.status

    fun cancel(id: Long): Boolean {
        val task = tasks[id] ?: return false
        task.cancel()
        return true
    }

    fun cancelAllForScript(scriptName: String) {
        for (task in tasks.values) {
            if (task.scriptName == scriptName) task.cancel()
        }
    }

    fun forget(id: Long) {
        tasks.remove(id)
    }

    private fun newGuardedInvoker(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String
    ): () -> Unit = {
        val guard = script.newGuard()
        val guardedContext = ExecutionContext(
            globalScope = context.globalScope,
            registry = context.registry,
            userFunctionInvoker = context.userFunctionInvoker,
            valueInvoker = context.valueInvoker,
            guard = guard,
            script = script,
            scriptDirectory = context.scriptDirectory
        )
        try {
            guardedContext.callUserFunction(callback)
        } finally {
            script.releaseGuard(guard)
        }
    }

    fun runOnce(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String,
        delayTicks: Long,
        kind: TaskKind = TaskKind.DELAYED
    ): ScheduledTask {
        val id = nextId.getAndIncrement()
        val task = ScheduledTask(id, kind, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        val runnable = Runnable {
            if (task.status == TaskStatus.CANCELLED) return@Runnable
            task.status = TaskStatus.RUNNING
            val result = runCatching { invoke() }
            task.runCount++
            result.onFailure { task.lastError = it.message; task.status = TaskStatus.FAILED }
                .onSuccess { task.status = TaskStatus.COMPLETED }
            onCallbackFinished(script.name, callback, result)
        }
        task.bukkitTask = if (kind == TaskKind.ASYNC) {
            Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, runnable, delayTicks)
        } else {
            Bukkit.getScheduler().runTaskLater(plugin, runnable, delayTicks)
        }
        return task
    }

    fun runImmediate(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String,
        async: Boolean
    ): ScheduledTask {
        val id = nextId.getAndIncrement()
        val kind = if (async) TaskKind.ASYNC else TaskKind.IMMEDIATE
        val task = ScheduledTask(id, kind, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        val runnable = Runnable {
            if (task.status == TaskStatus.CANCELLED) return@Runnable
            task.status = TaskStatus.RUNNING
            val result = runCatching { invoke() }
            task.runCount++
            result.onFailure { task.lastError = it.message; task.status = TaskStatus.FAILED }
                .onSuccess { task.status = TaskStatus.COMPLETED }
            onCallbackFinished(script.name, callback, result)
        }
        task.bukkitTask = if (async) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable)
        } else {
            Bukkit.getScheduler().runTask(plugin, runnable)
        }
        return task
    }

    fun runRepeating(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String,
        times: Long,
        periodTicks: Long = 1L,
        initialDelayTicks: Long = 0L
    ): ScheduledTask {
        val id = nextId.getAndIncrement()
        val task = ScheduledTask(id, TaskKind.REPEATING, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        val runnable = Runnable {
            if (task.status == TaskStatus.CANCELLED) {
                task.bukkitTask?.cancel()
                return@Runnable
            }
            val isForever = times <= 0L
            if (!isForever && task.runCount >= times) {
                task.status = TaskStatus.COMPLETED
                task.bukkitTask?.cancel()
                return@Runnable
            }
            task.status = TaskStatus.RUNNING
            val result = runCatching { invoke() }
            task.runCount++
            result.onFailure { task.lastError = it.message }
            onCallbackFinished(script.name, callback, result)
            if (!isForever && task.runCount >= times) {
                task.status = TaskStatus.COMPLETED
                task.bukkitTask?.cancel()
            } else if (task.status == TaskStatus.RUNNING) {
                task.status = TaskStatus.SCHEDULED
            }
        }
        task.bukkitTask = Bukkit.getScheduler().runTaskTimer(plugin, runnable, initialDelayTicks, periodTicks)
        return task
    }

    private fun onCallbackFinished(scriptName: String, callback: String, result: Result<Any?>) {
        if (!plugin.isScriptManagerInitialized) return
        com.ltlang.bridge.ProgrammaticEvents.dispatch(
            plugin,
            plugin.scriptManager,
            if (result.isSuccess) "on_task_complete" else "on_task_error",
            if (result.isSuccess) mapOf("task" to callback) else mapOf("task" to callback, "error" to (result.exceptionOrNull()?.message ?: "unknown error"))
        )
    }
}
