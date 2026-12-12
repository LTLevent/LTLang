package com.ltlang.runtime

import com.ltlang.ast.EventDeclStmt
import com.ltlang.ast.Script
import java.io.File
import java.util.Collections

class LoadedScript(
    val file: File,
    val script: Script,
    val interpreter: Interpreter,
    val globalScope: Scope,
    val handlers: List<EventDeclStmt>
) {
    val lock = Any()
    val name: String get() = file.name

    var maxSteps: Long = 2_000_000L
    var maxCallDepth: Int = 256
    var timeoutMillis: Long = 5_000L

    @Volatile var stopRequested: Boolean = false
        private set
    private var stopReason: String? = null

    private val activeGuards: MutableSet<ExecutionGuard> =
        Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap())

    fun newGuard(): ExecutionGuard {
        val guard = ExecutionGuard(maxSteps, maxCallDepth, timeoutMillis)
        if (stopRequested) {
            guard.stop(stopReason ?: "script was stopped")
        } else {
            activeGuards.add(guard)
        }
        return guard
    }

    fun releaseGuard(guard: ExecutionGuard) {
        activeGuards.remove(guard)
    }

    fun requestStop(reason: String = "stopped by administrator") {
        stopRequested = true
        stopReason = reason
        for (guard in activeGuards) guard.stop(reason)
    }

    fun resume() {
        stopRequested = false
        stopReason = null
    }
}
