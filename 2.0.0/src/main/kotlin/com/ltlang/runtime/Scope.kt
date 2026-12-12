package com.ltlang.runtime

class Scope(val parent: Scope? = null) {

    private val values = HashMap<String, Any?>()
    private val constants = HashSet<String>()

    fun define(name: String, value: Any?) {
        values[name] = value
        constants.remove(name)
    }

    fun defineConst(name: String, value: Any?) {
        values[name] = value
        constants.add(name)
    }

    fun get(name: String): Any? {
        var scope: Scope? = this
        while (scope != null) {
            if (scope.values.containsKey(name)) return scope.values[name]
            scope = scope.parent
        }
        throw RuntimeError("Undefined variable '$name'")
    }

    fun has(name: String): Boolean {
        var scope: Scope? = this
        while (scope != null) {
            if (scope.values.containsKey(name)) return true
            scope = scope.parent
        }
        return false
    }

    fun assign(name: String, value: Any?) {
        var scope: Scope? = this
        while (scope != null) {
            if (scope.values.containsKey(name)) {
                if (scope.constants.contains(name)) {
                    throw RuntimeError("Cannot reassign const '$name'")
                }
                scope.values[name] = value
                return
            }
            scope = scope.parent
        }
        throw RuntimeError("Undefined variable '$name'")
    }

    fun root(): Scope {
        var scope = this
        while (scope.parent != null) scope = scope.parent!!
        return scope
    }

    fun child(): Scope = Scope(this)
}

class StackFrame(val functionName: String, var line: Int, var column: Int)

class RuntimeError(
    message: String,
    var line: Int = 0,
    var column: Int = 0,
    var scriptName: String? = null
) : RuntimeException(message) {

    val callStack: MutableList<StackFrame> = mutableListOf()

    fun withPosition(line: Int, column: Int): RuntimeError {
        if (this.line != 0) return this
        val copy = RuntimeError(message ?: "", line, column, scriptName)
        copy.callStack.addAll(callStack)
        return copy
    }

    fun withScriptName(name: String): RuntimeError {
        if (this.scriptName != null) return this
        val copy = RuntimeError(message ?: "", line, column, name)
        copy.callStack.addAll(callStack)
        return copy
    }

    fun withFrame(frame: StackFrame): RuntimeError {
        callStack.add(frame)
        return this
    }

    fun describe(): String {
        val location = when {
            scriptName != null && line != 0 -> "$scriptName:$line:$column: "
            scriptName != null -> "$scriptName: "
            line != 0 -> "line $line: "
            else -> ""
        }
        val base = "$location${message ?: "Unknown error"}"
        if (callStack.isEmpty()) return base
        val trace = callStack.joinToString("\n") { "    at ${it.functionName} (line ${it.line}:${it.column})" }
        return "$base\n$trace"
    }
}

class ScriptStoppedException(val reason: String) : RuntimeException(reason, null, false, false)

class ExecutionGuard(
    val maxSteps: Long = 2_000_000L,
    val maxCallDepth: Int = 256,
    val timeoutMillis: Long = 5_000L
) {
    private var steps: Long = 0
    private var depth: Int = 0
    private val startedAt: Long = System.nanoTime()
    @Volatile var stopped: Boolean = false
        private set
    @Volatile var stopReason: String? = null
        private set

    fun stop(reason: String) {
        stopped = true
        stopReason = reason
    }

    fun tickStep() {
        if (stopped) throw ScriptStoppedException(stopReason ?: "stopped")
        steps++
        if (steps > maxSteps) {
            stop("execution step limit ($maxSteps) exceeded; the script likely has an infinite loop")
            throw ScriptStoppedException(stopReason!!)
        }
        if (steps % 4096L == 0L) {
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            if (elapsedMs > timeoutMillis) {
                stop("execution time limit (${timeoutMillis}ms) exceeded")
                throw ScriptStoppedException(stopReason!!)
            }
        }
    }

    fun enterCall(): Int {
        if (stopped) throw ScriptStoppedException(stopReason ?: "stopped")
        depth++
        if (depth > maxCallDepth) {
            depth--
            throw RuntimeError("Call depth limit ($maxCallDepth) exceeded; check for unbounded recursion")
        }
        return depth
    }

    fun exitCall() {
        if (depth > 0) depth--
    }
}
