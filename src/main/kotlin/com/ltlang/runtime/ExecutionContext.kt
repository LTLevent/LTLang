package com.ltlang.runtime

import com.ltlang.api.LTLangRegistry
import com.ltlang.api.EventDefinition

class ExecutionContext(
    val globalScope: Scope,
    val registry: LTLangRegistry = LTLangRegistry,
    val currentEvent: EventDefinition? = null,
    val rawEvent: Any? = null,
    val userFunctionInvoker: ((String, List<Any?>) -> Any?)? = null
) {
    var eventCancelled: Boolean = false
        private set

    fun cancelEvent() {
        if (currentEvent == null || rawEvent == null) {
            throw RuntimeError("'event.cancel' can only be used inside an event handler")
        }
        if (!currentEvent.cancellable) {
            throw RuntimeError("Event '${currentEvent.name}' is not cancellable")
        }
        eventCancelled = true
        registry.cancelHandlerFor(currentEvent.name)?.cancel(rawEvent)
    }

    /**
     * Calls a script-defined function by name from native code (e.g. a scheduler
     * callback). Returns null if no user function invoker is attached to this
     * context or the function does not exist.
     */
    fun callUserFunction(name: String, args: List<Any?> = emptyList()): Any? =
        userFunctionInvoker?.invoke(name, args)

    fun forNestedCall(): ExecutionContext = this
}

sealed class ControlSignal : RuntimeException() {
    object Break : ControlSignal()
    object Continue : ControlSignal()
    class Return(val value: Any?) : ControlSignal()
}
