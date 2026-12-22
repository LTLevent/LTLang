package com.ltlang.bungee

import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.LoadedScript
import com.ltlang.runtime.TaskKind
import com.ltlang.runtime.TaskStatus
import net.md_5.bungee.api.ProxyServer
import net.md_5.bungee.api.plugin.Plugin
import net.md_5.bungee.api.scheduler.ScheduledTask
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class BungeeScheduledTask(
    val id: Long,
    val kind: TaskKind,
    val scriptName: String,
    val callbackName: String,
    @Volatile var status: TaskStatus = TaskStatus.SCHEDULED
) {
    @Volatile var bungeeTask: ScheduledTask? = null
    @Volatile var runCount: Long = 0
    @Volatile var lastError: String? = null

    fun cancel() {
        if (status == TaskStatus.COMPLETED || status == TaskStatus.CANCELLED) return
        bungeeTask?.cancel()
        status = TaskStatus.CANCELLED
    }
}

class BungeeScheduler(
    private val proxy: ProxyServer,
    private val pluginInstance: Plugin,
    private val onCallbackFinished: (scriptName: String, callback: String, result: Result<Any?>) -> Unit
) {
    private val nextId = AtomicLong(1)
    private val tasks = ConcurrentHashMap<Long, BungeeScheduledTask>()

    fun listTasks(scriptName: String? = null): List<BungeeScheduledTask> {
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

    private fun runTracked(task: BungeeScheduledTask, invoke: () -> Unit) {
        if (task.status == TaskStatus.CANCELLED) return
        task.status = TaskStatus.RUNNING
        val result = runCatching { invoke() }
        task.runCount++
        result.onFailure { task.lastError = it.message; task.status = TaskStatus.FAILED }
            .onSuccess { if (task.status != TaskStatus.CANCELLED) task.status = TaskStatus.COMPLETED }
        onCallbackFinished(task.scriptName, task.callbackName, result)
    }

    fun runOnce(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String,
        delayTicks: Long,
        kind: TaskKind = TaskKind.DELAYED
    ): BungeeScheduledTask {
        val id = nextId.getAndIncrement()
        val task = BungeeScheduledTask(id, kind, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        val delayMillis = delayTicks * 50L
        task.bungeeTask = proxy.scheduler.schedule(
            pluginInstance,
            Runnable { runTracked(task, invoke) },
            delayMillis,
            TimeUnit.MILLISECONDS
        )
        return task
    }

    fun runImmediate(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String,
        async: Boolean
    ): BungeeScheduledTask {
        val id = nextId.getAndIncrement()
        val kind = if (async) TaskKind.ASYNC else TaskKind.IMMEDIATE
        val task = BungeeScheduledTask(id, kind, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        task.bungeeTask = proxy.scheduler.runAsync(pluginInstance, Runnable { runTracked(task, invoke) })
        return task
    }

    fun runRepeating(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String,
        times: Long,
        periodTicks: Long = 1L,
        initialDelayTicks: Long = 0L
    ): BungeeScheduledTask {
        val id = nextId.getAndIncrement()
        val task = BungeeScheduledTask(id, TaskKind.REPEATING, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        val periodMillis = (if (periodTicks <= 0) 1 else periodTicks) * 50L
        val initialDelayMillis = initialDelayTicks * 50L
        val isForever = times <= 0L
        task.bungeeTask = proxy.scheduler.schedule(
            pluginInstance,
            Runnable {
                if (task.status == TaskStatus.CANCELLED) {
                    task.bungeeTask?.cancel()
                    return@Runnable
                }
                if (!isForever && task.runCount >= times) {
                    task.status = TaskStatus.COMPLETED
                    task.bungeeTask?.cancel()
                    return@Runnable
                }
                runTracked(task, invoke)
                if (!isForever && task.runCount >= times) {
                    task.status = TaskStatus.COMPLETED
                    task.bungeeTask?.cancel()
                } else if (task.status == TaskStatus.RUNNING || task.status == TaskStatus.COMPLETED) {
                    task.status = TaskStatus.SCHEDULED
                }
            },
            initialDelayMillis,
            periodMillis,
            TimeUnit.MILLISECONDS
        )
        return task
    }
}
