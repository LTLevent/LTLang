package com.ltlang.api

class EventParamSpec(val name: String, val typeName: String, val wrap: (Any) -> Any?)

class EventDefinition(
    val name: String,
    val params: List<EventParamSpec>,
    val cancellable: Boolean,
    val bukkitEventClass: Class<*>
)

fun interface EventCancelHandler {
    fun cancel(rawEvent: Any)
}

fun interface EventResultApplier {
    fun apply(rawEvent: Any, scopeSnapshot: Map<String, Any?>)
}
