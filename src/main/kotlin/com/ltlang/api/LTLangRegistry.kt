package com.ltlang.api

import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.NativeFunction

object LTLangRegistry {

    private val types = HashMap<String, TypeHandler>()
    private val events = HashMap<String, EventDefinition>()
    private val eventCancelHandlers = HashMap<String, EventCancelHandler>()
    private val globalFunctions = HashMap<String, NativeFunction>()
    private val typeResolvers = mutableListOf<(Any) -> String?>()

    fun registerType(handler: TypeHandler) {
        types[handler.typeName] = handler
    }

    fun type(name: String): TypeHandler? = types[name]

    fun registerTypeResolver(resolver: (Any) -> String?) {
        typeResolvers.add(resolver)
    }

    fun resolveTypeName(instance: Any): String? {
        for (resolver in typeResolvers) {
            val result = resolver(instance)
            if (result != null) return result
        }
        return null
    }

    fun registerEvent(definition: EventDefinition, cancelHandler: EventCancelHandler? = null) {
        events[definition.name] = definition
        if (cancelHandler != null) {
            eventCancelHandlers[definition.name] = cancelHandler
        }
    }

    fun event(name: String): EventDefinition? = events[name]

    fun allEvents(): Collection<EventDefinition> = events.values

    fun cancelHandlerFor(name: String): EventCancelHandler? = eventCancelHandlers[name]

    fun registerGlobalFunction(name: String, function: NativeFunction) {
        globalFunctions[name] = function
    }

    fun globalFunction(name: String): NativeFunction? = globalFunctions[name]

    fun hasGlobalFunction(name: String): Boolean = globalFunctions.containsKey(name)
}
