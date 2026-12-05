package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.ast.EventDeclStmt
import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.ScriptManager

/**
 * Dispatches the events that have no corresponding Bukkit event class and so
 * cannot go through EventBridge/GameEvents: on_server_start, on_server_stop,
 * on_http_response, on_http_error, on_task_complete and on_task_error.
 *
 * These are fired programmatically — on_server_start/stop from
 * LTLangPlugin.onEnable/onDisable, and the on_http_* and on_task_* pair from
 * HttpApi and GlobalFunctions' scheduler functions — directly into every
 * loaded script's matching "event on_xxx(...)" handler, bypassing Bukkit's
 * event bus entirely since there is nothing there to hook into.
 */
object ProgrammaticEvents {

    fun dispatch(plugin: LTLangPlugin, scripts: ScriptManager, eventName: String, values: Map<String, Any?> = emptyMap()) {
        for (script in scripts.snapshot()) {
            val handler: EventDeclStmt = script.handlers.firstOrNull { it.eventName == eventName } ?: continue
            try {
                synchronized(script.lock) {
                    lateinit var context: ExecutionContext
                    context = ExecutionContext(
                        globalScope = script.globalScope,
                        userFunctionInvoker = { fnName, fnArgs -> script.interpreter.callUserFunction(fnName, fnArgs, context) }
                    )
                    script.interpreter.runEventHandler(handler, context, values)
                }
            } catch (e: RuntimeError) {
                plugin.ltLogger.error("Runtime error in '${script.name}' event '$eventName': ${e.message}")
            } catch (e: Exception) {
                plugin.ltLogger.error("Unexpected error in '${script.name}' event '$eventName': ${e.message}", e)
            }
        }
    }
}
