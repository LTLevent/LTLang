package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.ast.EventDeclStmt
import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.ScriptManager

/**
 * Dispatches the events that have no corresponding Bukkit event class and so
 * cannot go through EventBridge/GameEvents: on_server_start, on_server_stop,
 * on_enable, on_http_response, on_http_error, on_task_complete and on_task_error.
 *
 * These are fired programmatically — on_server_start/on_enable/on_server_stop
 * from LTLangPlugin.onEnable/onDisable, and the HTTP and task events pair from
 * HttpApi and GlobalFunctions' scheduler functions — directly into every
 * loaded script's matching "event on_xxx(...)" handler, bypassing Bukkit's
 * event bus entirely since there is nothing there to hook into.
 *
 * on_script_load is different: it fires only for the one script that was
 * just (re)loaded, not broadcast to every script, so it is dispatched
 * directly from ScriptManager.loadFile() instead of through this object.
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
                plugin.ltLogger.error("Runtime error in event '$eventName': ${e.withScriptName(script.name).describe()}")
            } catch (e: Exception) {
                plugin.ltLogger.error("Unexpected error in '${script.name}' event '$eventName': ${e.message}", e)
            }
        }
    }
}
