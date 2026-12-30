package com.ltlang.api

import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.NativeFunction
import java.util.concurrent.ConcurrentHashMap

object LTLangRegistry {

    private val types = HashMap<String, TypeHandler>()
    private val typesByClass = HashMap<Class<*>, TypeHandler>()
    private val events = HashMap<String, EventDefinition>()
    private val eventCancelHandlers = HashMap<String, EventCancelHandler>()
    private val eventAliases = HashMap<String, String>()
    private val globalFunctions = HashMap<String, NativeFunction>()
    private val typeResolvers = mutableListOf<(Any) -> String?>()
    private val resolutionCache = ConcurrentHashMap<Class<*>, String>()
    private val unresolvedCache = ConcurrentHashMap.newKeySet<Class<*>>()

    fun registerType(handler: TypeHandler) {
        val existing = types[handler.typeName]
        if (existing == null) {
            types[handler.typeName] = handler
        } else {
            existing.properties.putAll(handler.properties)
            existing.setters.putAll(handler.setters)
            for ((name, group) in handler.methodGroups) {
                val existingGroup = existing.methodGroups.getOrPut(name) { MethodGroup(name) }
                existingGroup.overloads.addAll(group.overloads)
            }
            if (handler.parent != null) existing.parent = handler.parent
            if (handler.boundClass != null) existing.boundClass = handler.boundClass
        }
        val boundClass = handler.boundClass
        if (boundClass != null) {
            typesByClass[boundClass] = types[handler.typeName]!!
            resolutionCache.clear()
            unresolvedCache.clear()
        }
    }

    fun registerType(handler: TypeHandler, boundClass: Class<*>) {
        handler.bound(boundClass)
        registerType(handler)
    }

    fun type(name: String): TypeHandler? = types[name]

    fun registerTypeResolver(resolver: (Any) -> String?) {
        typeResolvers.add(resolver)
        resolutionCache.clear()
        unresolvedCache.clear()
    }

    fun resolveTypeName(instance: Any): String? {
        val cls = instance.javaClass
        resolutionCache[cls]?.let { return it }
        if (unresolvedCache.contains(cls)) return legacyResolve(instance)

        val hierarchyMatch = resolveByHierarchy(cls)
        if (hierarchyMatch != null) {
            resolutionCache[cls] = hierarchyMatch
            return hierarchyMatch
        }

        val legacy = legacyResolve(instance)
        if (legacy != null) {
            resolutionCache[cls] = legacy
            return legacy
        }

        unresolvedCache.add(cls)
        return null
    }

    private fun legacyResolve(instance: Any): String? {
        for (resolver in typeResolvers) {
            val result = resolver(instance)
            if (result != null) return result
        }
        return null
    }

    private fun resolveByHierarchy(cls: Class<*>): String? {
        if (typesByClass.isEmpty()) return null

        var bestName: String? = null
        var bestDistance = Int.MAX_VALUE

        for ((registeredClass, handler) in typesByClass) {
            if (!registeredClass.isAssignableFrom(cls)) continue
            val distance = distanceBetween(cls, registeredClass)
            if (distance < bestDistance) {
                bestDistance = distance
                bestName = handler.typeName
            }
        }
        return bestName
    }

    private fun distanceBetween(from: Class<*>, to: Class<*>): Int {
        if (from == to) return 0
        var distance = 0
        var current: Class<*>? = from
        while (current != null) {
            if (current == to) return distance
            current = current.superclass
            distance++
        }
        if (to.isInterface) {
            return interfaceDistance(from, to) ?: Int.MAX_VALUE / 2
        }
        return Int.MAX_VALUE / 2
    }

    private fun interfaceDistance(from: Class<*>, target: Class<*>, depth: Int = 1): Int? {
        var current: Class<*>? = from
        var best: Int? = null
        while (current != null) {
            for (iface in current.interfaces) {
                if (iface == target) {
                    val candidate = depth
                    if (best == null || candidate < best) best = candidate
                } else if (target.isAssignableFrom(iface)) {
                    val nested = interfaceDistance(iface, target, depth + 1)
                    if (nested != null && (best == null || nested < best)) best = nested
                }
            }
            current = current.superclass
        }
        return best
    }

    fun registerEvent(definition: EventDefinition, cancelHandler: EventCancelHandler? = null) {
        events[definition.name] = definition
        if (cancelHandler != null) {
            eventCancelHandlers[definition.name] = cancelHandler
        }
    }

    fun registerEventAlias(alias: String, canonicalName: String) {
        if (alias == canonicalName) return
        eventAliases[alias] = canonicalName
    }

    fun canonicalEventName(name: String): String {
        var current = name
        var hops = 0
        while (eventAliases.containsKey(current) && hops < 8) {
            current = eventAliases.getValue(current)
            hops++
        }
        return current
    }

    fun event(name: String): EventDefinition? = events[canonicalEventName(name)]

    fun allEvents(): Collection<EventDefinition> = events.values

    fun cancelHandler(name: String): EventCancelHandler? = eventCancelHandlers[canonicalEventName(name)]

    fun registerGlobalFunction(name: String, function: NativeFunction) {
        globalFunctions[name] = function
    }

    private val namedArgFunctions = HashSet<String>()

    /** Named arguments of these functions arrive as one trailing NamedArgs value. */
    fun registerNamedFunction(name: String, function: NativeFunction) {
        namedArgFunctions.add(name)
        globalFunctions[name] = function
    }

    fun acceptsNamedArgs(name: String): Boolean = name in namedArgFunctions

    fun globalFunction(name: String): NativeFunction? = globalFunctions[name]

    fun hasGlobalFunction(name: String): Boolean = globalFunctions.containsKey(name)
    fun allGlobalFunctionNames(): Set<String> = globalFunctions.keys.toSet()
    fun registeredTypeCount(): Int = types.size
    fun registeredEventCount(): Int = events.size
}
