package com.ltlang.velocity

import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.LoadedScript
import com.ltlang.runtime.TaskKind
import com.ltlang.runtime.TaskStatus
import com.velocitypowered.api.proxy.ProxyServer
import com.velocitypowered.api.scheduler.ScheduledTask
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class VelocityScheduledTask(
    val id: Long,
    val kind: TaskKind,
    val scriptName: String,
    val callbackName: String,
    @Volatile var status: TaskStatus = TaskStatus.SCHEDULED
) {
    @Volatile var velocityTask: ScheduledTask? = null
    @Volatile var runCount: Long = 0
    @Volatile var lastError: String? = null

    fun cancel() {
        if (status == TaskStatus.COMPLETED || status == TaskStatus.CANCELLED) return
        velocityTask?.cancel()
        status = TaskStatus.CANCELLED
    }
}

class VelocityScheduler(
    private val proxy: ProxyServer,
    private val pluginInstance: Any,
    private val onCallbackFinished: (scriptName: String, callback: String, result: Result<Any?>) -> Unit
) {
    private val nextId = AtomicLong(1)
    private val tasks = ConcurrentHashMap<Long, VelocityScheduledTask>()

    fun listTasks(scriptName: String? = null): List<VelocityScheduledTask> {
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

    private fun runTracked(task: VelocityScheduledTask, invoke: () -> Unit) {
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
    ): VelocityScheduledTask {
        val id = nextId.getAndIncrement()
        val task = VelocityScheduledTask(id, kind, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        val delayMillis = delayTicks * 50L
        task.velocityTask = proxy.scheduler.buildTask(pluginInstance, Runnable { runTracked(task, invoke) })
            .delay(Duration.ofMillis(delayMillis))
            .schedule()
        return task
    }

    fun runImmediate(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String,
        async: Boolean
    ): VelocityScheduledTask {
        val id = nextId.getAndIncrement()
        val kind = if (async) TaskKind.ASYNC else TaskKind.IMMEDIATE
        val task = VelocityScheduledTask(id, kind, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        task.velocityTask = proxy.scheduler.buildTask(pluginInstance, Runnable { runTracked(task, invoke) })
            .schedule()
        return task
    }

    fun runRepeating(
        script: LoadedScript,
        context: ExecutionContext,
        callback: String,
        times: Long,
        periodTicks: Long = 1L,
        initialDelayTicks: Long = 0L
    ): VelocityScheduledTask {
        val id = nextId.getAndIncrement()
        val task = VelocityScheduledTask(id, TaskKind.REPEATING, script.name, callback)
        tasks[id] = task
        val invoke = newGuardedInvoker(script, context, callback)
        val periodMillis = (if (periodTicks <= 0) 1 else periodTicks) * 50L
        val initialDelayMillis = initialDelayTicks * 50L
        val isForever = times <= 0L
        task.velocityTask = proxy.scheduler.buildTask(pluginInstance, Runnable {
            if (task.status == TaskStatus.CANCELLED) {
                task.velocityTask?.cancel()
                return@Runnable
            }
            if (!isForever && task.runCount >= times) {
                task.status = TaskStatus.COMPLETED
                task.velocityTask?.cancel()
                return@Runnable
            }
            runTracked(task, invoke)
            if (!isForever && task.runCount >= times) {
                task.status = TaskStatus.COMPLETED
                task.velocityTask?.cancel()
            } else if (task.status == TaskStatus.RUNNING || task.status == TaskStatus.COMPLETED) {
                task.status = TaskStatus.SCHEDULED
            }
        })
            .delay(Duration.ofMillis(initialDelayMillis))
            .repeat(Duration.ofMillis(periodMillis))
            .schedule()
        return task
    }
}
