package com.ltlang.runtime

typealias NativeFunction = (ExecutionContext, List<Any?>) -> Any?

class LTArray(val items: MutableList<Any?> = mutableListOf())

class LTMap(val entries: MutableMap<Any?, Any?> = linkedMapOf())

class LTFunction(
    val name: String,
    val params: List<String>,
    val closure: Scope,
    val body: List<com.ltlang.ast.Stmt>
)

/** A value produced by a `lambda(...)` expression: callable, closes over the defining scope. */
class LTLambda(
    val params: List<String>,
    val body: List<com.ltlang.ast.Stmt>,
    val closure: Scope
)

/** The runtime definition of a `class` declaration: fields/methods plus an optional superclass link. */
class LTClass(
    val name: String,
    val superclass: LTClass?,
    val fields: List<com.ltlang.ast.FieldDeclStmt>,
    val methods: Map<String, com.ltlang.ast.MethodDeclStmt>,
    val staticScope: Scope
) {
    /** Looks up a method by name, walking up the superclass chain. */
    fun findMethod(name: String): Pair<com.ltlang.ast.MethodDeclStmt, LTClass>? {
        methods[name]?.let { return it to this }
        return superclass?.findMethod(name)
    }

    fun isSubclassOf(other: LTClass): Boolean {
        var current: LTClass? = this
        while (current != null) {
            if (current === other) return true
            current = current.superclass
        }
        return false
    }
}

/** A live instance of an `LTClass`: its own field scope, plus a reference back to its class for method lookup. */
class LTInstance(val ltClass: LTClass) {
    val fields = LinkedHashMap<String, Any?>()
    override fun toString(): String = "<${ltClass.name} instance>"
}

/** A method read off an instance as a value (e.g. `var f = instance.method`), callable later with `f(args)`. */
class BoundMethod(val instance: LTInstance, val ownerClass: LTClass, val methodDecl: com.ltlang.ast.MethodDeclStmt)

/** A user-thrown value from `throw expr`, carrying the thrown value (string, map, instance, ...) up the Kotlin call stack. */
class LTThrow(val value: Any?) : RuntimeException(null, null, false, false)

/** The result of calling an `async function`: resolved immediately if the call already finished, or pending until a background task completes. Read with `await`. */
class LTFuture {
    @Volatile var isDone: Boolean = false
        private set
    @Volatile var result: Any? = null
        private set
    @Volatile var error: Throwable? = null
        private set
    private val lock = Object()

    fun complete(value: Any?) {
        synchronized(lock) {
            result = value
            isDone = true
            lock.notifyAll()
        }
    }

    fun completeExceptionally(error: Throwable) {
        synchronized(lock) {
            this.error = error
            isDone = true
            lock.notifyAll()
        }
    }

    /** Blocks the calling thread until the future resolves, then returns its value or rethrows its error. */
    fun awaitBlocking(): Any? {
        synchronized(lock) {
            while (!isDone) lock.wait()
        }
        error?.let { throw it }
        return result
    }
}
