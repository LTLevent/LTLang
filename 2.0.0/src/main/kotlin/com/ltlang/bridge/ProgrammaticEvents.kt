package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.ast.EventDeclStmt
import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.LTThrow
import com.ltlang.runtime.LoadedScript
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.ScriptManager
import com.ltlang.runtime.ScriptStoppedException

object ProgrammaticEvents {

    fun dispatch(plugin: LTLangPlugin, scripts: ScriptManager, eventName: String, values: Map<String, Any?> = emptyMap()) {
        val canonical = LTLangRegistry.canonicalEventName(eventName)
        val allMatches = mutableListOf<Pair<LoadedScript, EventDeclStmt>>()
        for (script in scripts.snapshot()) {
            for (handler in script.handlers) {
                val handlerEvent = handler.aliasOf ?: handler.eventName
                if (LTLangRegistry.canonicalEventName(handlerEvent) == canonical) {
                    allMatches.add(script to handler)
                }
            }
        }
        val orderedMatches = allMatches.sortedBy { it.second.priority.ordinal }
        for ((script, handler) in orderedMatches) {
            val guard = script.newGuard()
            try {
                synchronized(script.lock) {
                    lateinit var context: ExecutionContext
                    context = ExecutionContext(
                        globalScope = script.globalScope,
                        userFunctionInvoker = { fnName, fnArgs -> script.interpreter.callUserFunction(fnName, fnArgs, context) },
                        valueInvoker = { callee, callArgs -> script.interpreter.callValue(callee, callArgs, context) },
                        guard = guard,
                        script = script,
                        scriptDirectory = script.interpreter.scriptDirectory
                    )
                    script.interpreter.runEventHandler(handler, context, values)
                }
            } catch (e: RuntimeError) {
                if (plugin.configManager.getBoolean("settings.log-runtime-errors", true)) {
                    plugin.ltLogger.error("Runtime error in event '$eventName': ${e.withScriptName(script.name).describe()}")
                }
            } catch (e: ScriptStoppedException) {
                if (plugin.configManager.getBoolean("settings.log-runtime-errors", true)) {
                    plugin.ltLogger.error("Script '${script.name}' stopped while handling event '$eventName': ${e.reason}")
                }
            } catch (e: LTThrow) {
                if (plugin.configManager.getBoolean("settings.log-runtime-errors", true)) {
                    plugin.ltLogger.error("Unhandled throw in '${script.name}' event '$eventName': ${e.message}")
                }
            } catch (e: Exception) {
                plugin.ltLogger.error("Unexpected error in '${script.name}' event '$eventName': ${e.message}", e)
            } finally {
                script.releaseGuard(guard)
            }
        }
    }
}
