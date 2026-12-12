package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventDefinition
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.LTThrow
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.ScriptManager
import com.ltlang.runtime.ScriptStoppedException
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener

class EventBridge(
    private val plugin: LTLangPlugin,
    private val scripts: ScriptManager
) : Listener {
    private val registered = linkedSetOf<Class<out Event>>()

    private val definitionsByBukkitClass = HashMap<Class<out Event>, MutableList<EventDefinition>>()

    @Suppress("UNCHECKED_CAST")
    fun registerBuiltInEvents() {
        definitionsByBukkitClass.clear()
        for (definition in LTLangRegistry.allEvents()) {
            val eventClass = definition.bukkitEventClass as? Class<out Event> ?: continue
            definitionsByBukkitClass.getOrPut(eventClass) { mutableListOf() }.add(definition)
        }
        for (eventClass in definitionsByBukkitClass.keys) {
            if (!registered.add(eventClass)) continue
            plugin.server.pluginManager.registerEvent(
                eventClass,
                this,
                EventPriority.NORMAL,
                { _, raw -> for (definition in definitionsByBukkitClass[eventClass].orEmpty()) dispatch(definition, raw) },
                plugin,
                false
            )
        }
    }

    private fun isCancelled(rawEvent: Event): Boolean =
        rawEvent is org.bukkit.event.Cancellable && rawEvent.isCancelled

    private fun matchingHandlers(definition: EventDefinition): List<Pair<com.ltlang.runtime.LoadedScript, com.ltlang.ast.EventDeclStmt>> {
        val canonical = LTLangRegistry.canonicalEventName(definition.name)
        val result = mutableListOf<Pair<com.ltlang.runtime.LoadedScript, com.ltlang.ast.EventDeclStmt>>()
        for (script in scripts.snapshot()) {
            for (handler in script.handlers) {
                val handlerEvent = handler.aliasOf ?: handler.eventName
                if (LTLangRegistry.canonicalEventName(handlerEvent) == canonical) {
                    result.add(script to handler)
                }
            }
        }
        return result.sortedBy { it.second.priority.ordinal }
    }

    private fun dispatch(definition: EventDefinition, rawEvent: Event) {
        if (!definition.bukkitEventClass.isInstance(rawEvent)) return
        val values = linkedMapOf<String, Any?>()
        for (param in definition.params) {
            values[param.name] = param.wrap(rawEvent)
        }
        for ((script, handler) in matchingHandlers(definition)) {
            run {
                if (handler.ignoreCancelled && definition.cancellable && isCancelled(rawEvent)) return@run
                val guard = script.newGuard()
                try {
                    synchronized(script.lock) {
                        lateinit var context: ExecutionContext
                        context = ExecutionContext(
                            globalScope = script.globalScope,
                            currentEvent = definition,
                            rawEvent = rawEvent,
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
                        plugin.ltLogger.error("Runtime error in event '${handler.eventName}': ${e.withScriptName(script.name).describe()}")
                    }
                } catch (e: ScriptStoppedException) {
                    if (plugin.configManager.getBoolean("settings.log-runtime-errors", true)) {
                        plugin.ltLogger.error("Script '${script.name}' stopped while handling event '${handler.eventName}': ${e.reason}")
                    }
                } catch (e: LTThrow) {
                    if (plugin.configManager.getBoolean("settings.log-runtime-errors", true)) {
                        plugin.ltLogger.error("Unhandled throw in '${script.name}' event '${handler.eventName}': ${e.message}")
                    }
                } catch (e: Exception) {
                    plugin.ltLogger.error("Unexpected error in '${script.name}' event '${handler.eventName}': ${e.message}", e)
                } finally {
                    script.releaseGuard(guard)
                }
            }
        }
    }

    fun unregister() {
        HandlerList.unregisterAll(this)
        registered.clear()
        definitionsByBukkitClass.clear()
    }
}
