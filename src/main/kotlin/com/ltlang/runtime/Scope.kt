package com.ltlang.runtime

class Scope(val parent: Scope? = null) {

    private val values = HashMap<String, Any?>()
    private val constants = HashSet<String>()

    fun define(name: String, value: Any?) {
        values[name] = value
        constants.remove(name)
    }

    /** Defines `name` as a constant in this scope: future assign() calls to it will fail. */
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

    /** Walks to the outermost (root) scope, used by `global x = value` declarations. */
    fun root(): Scope {
        var scope = this
        while (scope.parent != null) scope = scope.parent!!
        return scope
    }

    fun child(): Scope = Scope(this)
}

/**
 * A runtime error raised while executing a script. `line`/`column` are
 * filled in by the interpreter's statement/expression dispatch (see
 * Interpreter.execute/evaluate) when the error is raised from code that
 * knows which AST node it was evaluating, so error messages can point at
 * "script.ltlang:12" instead of only a bare message. `scriptName` is filled
 * in by whatever caught the error at the top level (ScriptManager,
 * EventBridge, ProgrammaticEvents), since the interpreter itself doesn't
 * know which file it's running.
 */
class RuntimeError(
    message: String,
    var line: Int = 0,
    var column: Int = 0,
    var scriptName: String? = null
) : RuntimeException(message) {

    /** Returns a copy of this error with position info filled in, if it isn't already set. */
    fun withPosition(line: Int, column: Int): RuntimeError {
        if (this.line != 0) return this
        return RuntimeError(message ?: "", line, column, scriptName)
    }

    fun withScriptName(name: String): RuntimeError {
        if (this.scriptName != null) return this
        return RuntimeError(message ?: "", line, column, name)
    }

    /** A formatted, human-readable description: "script.ltlang:12:4: message". */
    fun describe(): String {
        val location = when {
            scriptName != null && line != 0 -> "$scriptName:$line:$column: "
            scriptName != null -> "$scriptName: "
            line != 0 -> "line $line: "
            else -> ""
        }
        return "$location${message ?: "Unknown error"}"
    }
}
