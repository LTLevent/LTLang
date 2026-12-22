package com.ltlang.bungee

import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.runtime.LTArray
import net.md_5.bungee.api.ChatColor
import net.md_5.bungee.api.ProxyServer
import net.md_5.bungee.api.chat.TextComponent
import net.md_5.bungee.api.config.ServerInfo
import net.md_5.bungee.api.connection.ProxiedPlayer

object BungeeTypes {
    fun register(proxy: ProxyServer) {
        val playerType = TypeHandler("player")
            .property("name") { _, instance -> (instance as ProxiedPlayer).name }
            .property("uuid") { _, instance -> (instance as ProxiedPlayer).uniqueId.toString() }
            .property("ping") { _, instance -> (instance as ProxiedPlayer).ping }
            .property("currentServer") { _, instance ->
                (instance as ProxiedPlayer).server?.info?.name
            }
            .method("sendMessage") { _, instance, args ->
                val player = instance as ProxiedPlayer
                val message = args.firstOrNull()?.toString() ?: "null"
                player.sendMessage(*toComponent(message))
                null
            }
            .method("disconnect") { _, instance, args ->
                val player = instance as ProxiedPlayer
                val reason = args.firstOrNull()?.toString() ?: "Disconnected"
                player.disconnect(*toComponent(reason))
                null
            }
            .method("kick") { _, instance, args ->
                val player = instance as ProxiedPlayer
                val reason = args.firstOrNull()?.toString() ?: "Kicked"
                player.disconnect(*toComponent(reason))
                null
            }
            .method("connectTo") { _, instance, args ->
                val player = instance as ProxiedPlayer
                val serverName = args.firstOrNull()?.toString() ?: return@method false
                val server = proxy.getServerInfo(serverName) ?: return@method false
                player.connect(server)
                true
            }
        LTLangRegistry.registerType(playerType, ProxiedPlayer::class.java)

        val serverType = TypeHandler("proxyServer")
            .property("name") { _, instance -> (instance as ServerInfo).name }
            .property("playerCount") { _, instance -> (instance as ServerInfo).players.size.toLong() }
            .method("broadcast") { _, instance, args ->
                val server = instance as ServerInfo
                val message = args.firstOrNull()?.toString() ?: ""
                val component = toComponent(message)
                for (player in server.players) player.sendMessage(*component)
                null
            }
        LTLangRegistry.registerType(serverType, ServerInfo::class.java)

        LTLangRegistry.registerGlobalFunction("broadcast") { _, args ->
            val message = args.firstOrNull()?.toString() ?: ""
            proxy.broadcast(*toComponent(message))
            null
        }
        LTLangRegistry.registerGlobalFunction("getServer") { _, args ->
            val name = args.firstOrNull()?.toString() ?: return@registerGlobalFunction null
            proxy.getServerInfo(name)
        }
        LTLangRegistry.registerGlobalFunction("listServers") { _, _ ->
            LTArray(proxy.servers.keys.map { it as Any? }.toMutableList())
        }
        LTLangRegistry.registerGlobalFunction("getPlayer") { _, args ->
            val name = args.firstOrNull()?.toString() ?: return@registerGlobalFunction null
            proxy.getPlayer(name)
        }
        LTLangRegistry.registerGlobalFunction("onlinePlayerCount") { _, _ ->
            proxy.players.size.toLong()
        }
    }

    private fun toComponent(message: String): Array<net.md_5.bungee.api.chat.BaseComponent> =
        TextComponent.fromLegacyText(ChatColor.translateAlternateColorCodes('&', message))
}
