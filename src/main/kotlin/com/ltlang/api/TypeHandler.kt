package com.ltlang.api

import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.RuntimeError

fun interface PropertyGetter {
    fun get(context: ExecutionContext, instance: Any): Any?
}

fun interface PropertySetter {
    fun set(context: ExecutionContext, instance: Any, value: Any?)
}

fun interface MethodHandler {
    fun invoke(context: ExecutionContext, instance: Any, args: List<Any?>): Any?
}

class MethodOverload(
    val minArgs: Int,
    val maxArgs: Int,
    val handler: MethodHandler
) {
    fun accepts(argCount: Int): Boolean = argCount in minArgs..maxArgs
}

class MethodGroup(val name: String) {
    val overloads = mutableListOf<MethodOverload>()

    fun add(overload: MethodOverload) {
        overloads.add(overload)
    }

    fun resolve(argCount: Int): MethodOverload? {
        val exact = overloads.filter { it.accepts(argCount) }
        if (exact.isEmpty()) return null
        val narrowest = exact.minOf { it.maxArgs - it.minArgs }
        return exact.lastOrNull { it.maxArgs - it.minArgs == narrowest }
    }

    fun describeArities(): String =
        overloads.joinToString(", ") { if (it.minArgs == it.maxArgs) "${it.minArgs}" else "${it.minArgs}-${it.maxArgs}" }
}

class TypeHandler(val typeName: String) {
    val properties = HashMap<String, PropertyGetter>()
    val setters = HashMap<String, PropertySetter>()
    val methodGroups = HashMap<String, MethodGroup>()
    var parent: TypeHandler? = null
    var boundClass: Class<*>? = null

    fun bound(type: Class<*>): TypeHandler {
        boundClass = type
        return this
    }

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
        methodGroups.getOrPut(name) { MethodGroup(name) }.add(MethodOverload(0, Int.MAX_VALUE, handler))
        return this
    }

    fun methodArity(name: String, argCount: Int, handler: MethodHandler): TypeHandler {
        methodGroups.getOrPut(name) { MethodGroup(name) }.add(MethodOverload(argCount, argCount, handler))
        return this
    }

    fun methodOverload(name: String, minArgs: Int, maxArgs: Int, handler: MethodHandler): TypeHandler {
        methodGroups.getOrPut(name) { MethodGroup(name) }.add(MethodOverload(minArgs, maxArgs, handler))
        return this
    }

    fun findProperty(name: String): PropertyGetter? =
        properties[name] ?: parent?.findProperty(name)

    fun findSetter(name: String): PropertySetter? =
        setters[name] ?: parent?.findSetter(name)

    fun findMethodGroup(name: String): MethodGroup? =
        methodGroups[name] ?: parent?.findMethodGroup(name)

    fun hasMethod(name: String): Boolean = findMethodGroup(name) != null

    fun resolveMethod(name: String, argCount: Int): MethodHandler? {
        val group = findMethodGroup(name) ?: return null
        return group.resolve(argCount)?.handler
    }

    fun invokeMethod(name: String, argCount: Int, context: ExecutionContext, instance: Any, args: List<Any?>): Any? {
        val group = findMethodGroup(name)
        if (group == null) {
            val coerced = invokeViaCoercion(name, argCount, context, instance, args)
                ?: throw RuntimeError("No method '$name' on type '$typeName'")
            return coerced.value
        }
        val overload = group.resolve(argCount)
            ?: throw RuntimeError(
                "Method '$name' on type '$typeName' does not accept $argCount argument(s); " +
                "expected ${group.describeArities()}"
            )
        return overload.handler.invoke(context, instance, args)
    }

    private fun invokeViaCoercion(name: String, argCount: Int, context: ExecutionContext, instance: Any, args: List<Any?>): CoercedResult? {
        for (candidateName in TypeCoercion.fallbackTypeNames(typeName)) {
            val candidateHandler = LTLangRegistry.type(candidateName) ?: continue
            val candidateGroup = candidateHandler.findMethodGroup(name) ?: continue
            val overload = candidateGroup.resolve(argCount) ?: continue
            val coercedInstance = TypeCoercion.coerce(instance, candidateName) ?: continue
            return CoercedResult(overload.handler.invoke(context, coercedInstance, args))
        }
        return null
    }

    fun findPropertyWithCoercion(name: String): Pair<TypeHandler, String>? {
        findProperty(name)?.let { return this to typeName }
        for (candidateName in TypeCoercion.fallbackTypeNames(typeName)) {
            val candidateHandler = LTLangRegistry.type(candidateName) ?: continue
            if (candidateHandler.findProperty(name) != null) return candidateHandler to candidateName
        }
        return null
    }
}

private class CoercedResult(val value: Any?)
