package com.ltlang.runtime

import com.ltlang.api.LTLangRegistry
import com.ltlang.api.EventDefinition

class ExecutionContext(
    val globalScope: Scope,
    val registry: LTLangRegistry = LTLangRegistry,
    val currentEvent: EventDefinition? = null,
    val rawEvent: Any? = null,
    val userFunctionInvoker: ((String, List<Any?>) -> Any?)? = null,
    val guard: ExecutionGuard = ExecutionGuard(),
    val script: LoadedScript? = null,
    val valueInvoker: ((Any?, List<Any?>) -> Any?)? = null,
    val scriptDirectory: java.io.File? = null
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

    fun callUserFunction(name: String, args: List<Any?> = emptyList()): Any? =
        userFunctionInvoker?.invoke(name, args)

    fun callValue(callee: Any?, args: List<Any?> = emptyList()): Any? =
        if (callee is String) callUserFunction(callee, args)
        else valueInvoker?.invoke(callee, args) ?: throw RuntimeError("Cannot call this value in the current context")

    fun forNestedCall(): ExecutionContext = this
}

sealed class ControlSignal : RuntimeException() {
    object Break : ControlSignal()
    object Continue : ControlSignal()
    class Return(val value: Any?) : ControlSignal()
}
