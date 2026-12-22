package com.ltlang.velocity

import com.ltlang.api.LTLangLog
import com.ltlang.ast.EventDeclStmt
import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.LoadedScript
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.ScriptManager
import com.ltlang.runtime.ScriptStoppedException
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.connection.PostLoginEvent
import com.velocitypowered.api.event.player.ServerConnectedEvent
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent
import com.velocitypowered.api.proxy.ProxyServer

class VelocityEventBridge(
    private val proxy: ProxyServer,
    private val scripts: ScriptManager,
    private val log: LTLangLog
) {
    @Subscribe
    fun onPostLogin(event: PostLoginEvent) {
        dispatch("on_player_connect", mapOf("player" to event.player))
    }

    @Subscribe
    fun onDisconnect(event: DisconnectEvent) {
        dispatch("on_player_disconnect", mapOf("player" to event.player))
    }

    @Subscribe
    fun onServerConnected(event: ServerConnectedEvent) {
        dispatch(
            "on_server_switch",
            mapOf(
                "player" to event.player,
                "server" to event.server.serverInfo.name,
                "previousServer" to event.previousServer.map { it.serverInfo.name }.orElse(null)
            )
        )
    }

    @Subscribe
    fun onProxyShutdown(event: ProxyShutdownEvent) {
        dispatch("on_proxy_shutdown", emptyMap())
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
