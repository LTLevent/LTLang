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

class RuntimeError(message: String) : RuntimeException(message)
