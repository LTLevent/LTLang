package com.ltlang.bungee

import com.ltlang.api.LTLangLog
import com.ltlang.ast.EventDeclStmt
import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.LoadedScript
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.ScriptManager
import com.ltlang.runtime.ScriptStoppedException
import net.md_5.bungee.api.event.PlayerDisconnectEvent
import net.md_5.bungee.api.event.PostLoginEvent
import net.md_5.bungee.api.event.ProxyReloadEvent
import net.md_5.bungee.api.event.ServerSwitchEvent
import net.md_5.bungee.api.plugin.Listener
import net.md_5.bungee.event.EventHandler

class BungeeEventBridge(
    private val scripts: ScriptManager,
    private val log: LTLangLog
) : Listener {

    @EventHandler
    fun onPostLogin(event: PostLoginEvent) {
        dispatch("on_player_connect", mapOf("player" to event.player))
    }

    @EventHandler
    fun onPlayerDisconnect(event: PlayerDisconnectEvent) {
        dispatch("on_player_disconnect", mapOf("player" to event.player))
    }

    @EventHandler
    fun onServerSwitch(event: ServerSwitchEvent) {
        dispatch(
            "on_server_switch",
            mapOf(
                "player" to event.player,
                "server" to event.player.server?.info?.name,
                "previousServer" to event.from?.name
            )
        )
    }

    @EventHandler
    fun onProxyReload(event: ProxyReloadEvent) {
        dispatch("on_proxy_reload", emptyMap())
    }

    private fun matchingHandlers(eventName: String): List<Pair<LoadedScript, EventDeclStmt>> {
        val result = mutableListOf<Pair<LoadedScript, EventDeclStmt>>()
        for (script in scripts.snapshot()) {
            for (handler in script.handlers) {
                val handlerEvent = handler.aliasOf ?: handler.eventName
                if (handlerEvent == eventName) result.add(script to handler)
            }
        }
        return result.sortedBy { it.second.priority.ordinal }
    }

    private fun dispatch(eventName: String, values: Map<String, Any?>) {
        for ((script, handler) in matchingHandlers(eventName)) {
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
                log.error("Runtime error in '${script.name}' event '$eventName': ${e.withScriptName(script.name).describe()}")
            } catch (e: ScriptStoppedException) {
                log.error("Script '${script.name}' stopped during '$eventName': ${e.reason}")
            } catch (e: Exception) {
                log.error("Unexpected error in '${script.name}' event '$eventName': ${e.message}", e)
            } finally {
                script.releaseGuard(guard)
            }
        }
    }
}
