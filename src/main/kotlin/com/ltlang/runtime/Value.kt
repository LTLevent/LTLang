package com.ltlang.runtime

typealias NativeFunction = (ExecutionContext, List<Any?>) -> Any?

class LTArray(val items: MutableList<Any?> = mutableListOf())

class LTMap(val entries: MutableMap<Any?, Any?> = linkedMapOf())

class LTSet(val items: LinkedHashSet<Any?> = LinkedHashSet()) {
    override fun equals(other: Any?): Boolean = other is LTSet && other.items == items
    override fun hashCode(): Int = items.hashCode()
}

class LTTuple(val items: List<Any?>) {
    override fun equals(other: Any?): Boolean = other is LTTuple && other.items == items
    override fun hashCode(): Int = items.hashCode()
}

class LTEnum(val name: String, val constants: List<String>) {
    fun constant(value: String): LTEnumValue? =
        if (constants.contains(value)) LTEnumValue(this, value, constants.indexOf(value)) else null
}

class LTEnumValue(val enumType: LTEnum, val name: String, val ordinal: Int) {
    override fun equals(other: Any?): Boolean =
        other is LTEnumValue && other.enumType === enumType && other.name == name
    override fun hashCode(): Int = enumType.name.hashCode() * 31 + name.hashCode()
    override fun toString(): String = "${enumType.name}.$name"
}

class LTFunction(
    val name: String,
    val params: List<com.ltlang.ast.Param>,
    val closure: Scope,
    val body: List<com.ltlang.ast.Stmt>
)

class LTLambda(
    val params: List<com.ltlang.ast.Param>,
    val body: List<com.ltlang.ast.Stmt>,
    val closure: Scope
)

class LTClass(
    val name: String,
    val superclass: LTClass?,
    val fields: List<com.ltlang.ast.FieldDeclStmt>,
    val methods: Map<String, com.ltlang.ast.MethodDeclStmt>,
    val staticScope: Scope,
    val interfaces: List<String> = emptyList(),
    val isAbstract: Boolean = false,
    val isInterface: Boolean = false,
    val isData: Boolean = false,
    val isFinal: Boolean = false
) {

    fun findMethod(name: String): Pair<com.ltlang.ast.MethodDeclStmt, LTClass>? {
        methods[name]?.let { return it to this }
        return superclass?.findMethod(name)
    }

    fun isSubclass(other: LTClass): Boolean {
        var current: LTClass? = this
        while (current != null) {
            if (current === other) return true
            if (current.interfaces.contains(other.name)) return true
            current = current.superclass
        }
        return false
    }
}

class LTInstance(val ltClass: LTClass) {
    val fields = LinkedHashMap<String, Any?>()

    override fun toString(): String =
        if (ltClass.isData) "${ltClass.name}(" + fields.entries.joinToString(", ") { "${it.key}=${stringify(it.value)}" } + ")"
        else "<${ltClass.name} instance>"

    override fun equals(other: Any?): Boolean {
        if (!ltClass.isData) return this === other
        return other is LTInstance && other.ltClass === ltClass && other.fields == fields
    }

    override fun hashCode(): Int = if (ltClass.isData) fields.hashCode() else System.identityHashCode(this)
}

class BoundMethod(val instance: LTInstance, val ownerClass: LTClass, val methodDecl: com.ltlang.ast.MethodDeclStmt)

class LTThrow(val value: Any?) : RuntimeException(stringify(value), null, false, false)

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

    fun awaitBlocking(): Any? {
        synchronized(lock) {
            while (!isDone) lock.wait()
        }
        error?.let { throw it }
        return result
    }
}

class NamedArgs(val values: Map<String, Any?>)
