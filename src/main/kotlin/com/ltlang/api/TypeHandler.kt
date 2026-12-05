package com.ltlang.api

import com.ltlang.runtime.ExecutionContext

fun interface PropertyGetter {
    fun get(context: ExecutionContext, instance: Any): Any?
}

fun interface PropertySetter {
    fun set(context: ExecutionContext, instance: Any, value: Any?)
}

fun interface MethodHandler {
    fun invoke(context: ExecutionContext, instance: Any, args: List<Any?>): Any?
}

class TypeHandler(val typeName: String) {
    val properties = HashMap<String, PropertyGetter>()
    val setters = HashMap<String, PropertySetter>()
    val methods = HashMap<String, MethodHandler>()
    var parent: TypeHandler? = null

    fun property(name: String, getter: PropertyGetter): TypeHandler {
        properties[name] = getter
        return this
    }

    fun mutableProperty(name: String, getter: PropertyGetter, setter: PropertySetter): TypeHandler {
        properties[name] = getter
        setters[name] = setter
        return this
    }

    fun method(name: String, handler: MethodHandler): TypeHandler {
        methods[name] = handler
        return this
    }

    fun findProperty(name: String): PropertyGetter? =
        properties[name] ?: parent?.findProperty(name)

    fun findSetter(name: String): PropertySetter? =
        setters[name] ?: parent?.findSetter(name)

    fun findMethod(name: String): MethodHandler? =
        methods[name] ?: parent?.findMethod(name)
}
