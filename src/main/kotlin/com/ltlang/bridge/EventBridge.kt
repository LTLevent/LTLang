package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventDefinition
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.ScriptManager
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener

class EventBridge(
    private val plugin: LTLangPlugin,
    private val scripts: ScriptManager
) : Listener {
    private val registered = linkedSetOf<Class<out Event>>()

    // Several EventDefinitions can share the same underlying Bukkit event
    // class (e.g. on_interact and on_block_interact both wrap
    // PlayerInteractEvent). Only one listener can be attached per Bukkit
    // event class, so that listener must dispatch every LTLang
    // EventDefinition registered against that class, not just the first.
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

    private fun dispatch(definition: EventDefinition, rawEvent: Event) {
        if (!definition.bukkitEventClass.isInstance(rawEvent)) return
        val values = linkedMapOf<String, Any?>()
        for (param in definition.params) {
            values[param.name] = param.wrap(rawEvent)
        }
        for (script in scripts.snapshot()) {
            for (handler in script.handlers.filter { it.eventName == definition.name }) {
                try {
                    synchronized(script.lock) {
                        lateinit var context: ExecutionContext
                        context = ExecutionContext(
                            globalScope = script.globalScope,
                            currentEvent = definition,
                            rawEvent = rawEvent,
                            userFunctionInvoker = { fnName, fnArgs -> script.interpreter.callUserFunction(fnName, fnArgs, context) }
                        )
                        script.interpreter.runEventHandler(handler, context, values)
                    }
                } catch (e: RuntimeError) {
                    if (plugin.configManager.getBoolean("settings.log-runtime-errors", true)) {
                        plugin.ltLogger.error("Runtime error in event '${handler.eventName}': ${e.withScriptName(script.name).describe()}")
                    }
                } catch (e: Exception) {
                    plugin.ltLogger.error("Unexpected error in '${script.name}' event '${handler.eventName}': ${e.message}", e)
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
