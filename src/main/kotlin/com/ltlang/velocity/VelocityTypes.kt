package com.ltlang.velocity

import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.runtime.LTArray
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import com.velocitypowered.api.proxy.server.RegisteredServer
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer

object VelocityTypes {
    fun register(proxy: ProxyServer) {
        val playerType = TypeHandler("player")
            .property("name") { _, instance -> (instance as Player).username }
            .property("uuid") { _, instance -> (instance as Player).uniqueId.toString() }
            .property("isOnline") { _, instance -> (instance as Player).isActive }
            .property("ping") { _, instance -> (instance as Player).ping }
            .property("currentServer") { _, instance ->
                (instance as Player).currentServer.map { it.serverInfo.name }.orElse(null)
            }
            .method("sendMessage") { _, instance, args ->
                val player = instance as Player
                val message = args.firstOrNull()?.toString() ?: "null"
                player.sendMessage(toComponent(message))
                null
            }
            .method("disconnect") { _, instance, args ->
                val player = instance as Player
                val reason = args.firstOrNull()?.toString() ?: "Disconnected"
                player.disconnect(toComponent(reason))
                null
            }
            .method("kick") { _, instance, args ->
                val player = instance as Player
                val reason = args.firstOrNull()?.toString() ?: "Kicked"
                player.disconnect(toComponent(reason))
                null
            }
            .method("connectTo") { _, instance, args ->
                val player = instance as Player
                val serverName = args.firstOrNull()?.toString() ?: return@method false
                val server = proxy.getServer(serverName).orElse(null) ?: return@method false
                player.createConnectionRequest(server).fireAndForget()
                true
            }
        LTLangRegistry.registerType(playerType, Player::class.java)

        val serverType = TypeHandler("proxyServer")
            .property("name") { _, instance -> (instance as RegisteredServer).serverInfo.name }
            .property("playerCount") { _, instance -> (instance as RegisteredServer).playersConnected.size.toLong() }
            .method("broadcast") { _, instance, args ->
                val server = instance as RegisteredServer
                val message = args.firstOrNull()?.toString() ?: ""
                val component = toComponent(message)
                for (player in server.playersConnected) player.sendMessage(component)
                null
            }
        LTLangRegistry.registerType(serverType, RegisteredServer::class.java)

        LTLangRegistry.registerGlobalFunction("broadcast") { _, args ->
            val message = args.firstOrNull()?.toString() ?: ""
            val component = toComponent(message)
            for (player in proxy.allPlayers) player.sendMessage(component)
            null
        }
        LTLangRegistry.registerGlobalFunction("getServer") { _, args ->
            val name = args.firstOrNull()?.toString() ?: return@registerGlobalFunction null
            proxy.getServer(name).orElse(null)
        }
        LTLangRegistry.registerGlobalFunction("listServers") { _, _ ->
            LTArray(proxy.allServers.map { it.serverInfo.name as Any? }.toMutableList())
        }
        LTLangRegistry.registerGlobalFunction("getPlayer") { _, args ->
            val name = args.firstOrNull()?.toString() ?: return@registerGlobalFunction null
            proxy.getPlayer(name).orElse(null)
        }
        LTLangRegistry.registerGlobalFunction("onlinePlayerCount") { _, _ ->
            proxy.playerCount.toLong()
        }
    }

    private fun toComponent(message: String): Component =
        if (message.contains('&')) LegacyComponentSerializer.legacyAmpersand().deserialize(message)
        else Component.text(message)
}
