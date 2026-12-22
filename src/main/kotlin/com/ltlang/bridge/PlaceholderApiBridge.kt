package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.RuntimeError
import org.bukkit.OfflinePlayer

object PlaceholderApiBridge {

    private var available: Boolean? = null

    private fun isAvailable(plugin: LTLangPlugin): Boolean {
        available?.let { return it }
        val found = plugin.server.pluginManager.getPlugin("PlaceholderAPI") != null
        available = found
        return found
    }

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("setPlaceholders") { _, args ->
            if (!isAvailable(plugin)) throw RuntimeError("setPlaceholders() requires the PlaceholderAPI plugin to be installed")
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) as OfflinePlayer?
            val text = args.getOrNull(1)?.toString() ?: ""
            me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, text)
        }

        r.registerGlobalFunction("isPlaceholderAPIAvailable") { _, _ ->
            isAvailable(plugin)
        }

        r.registerGlobalFunction("isPlaceholderRegistered") { _, args ->
            if (!isAvailable(plugin)) throw RuntimeError("isPlaceholderRegistered() requires the PlaceholderAPI plugin to be installed")
            val identifier = args.getOrNull(0)?.toString() ?: throw RuntimeError("isPlaceholderRegistered() expects an expansion identifier")
            me.clip.placeholderapi.PlaceholderAPI.isRegistered(identifier)
        }

        r.registerGlobalFunction("containsPlaceholders") { _, args ->
            if (!isAvailable(plugin)) throw RuntimeError("containsPlaceholders() requires the PlaceholderAPI plugin to be installed")
            val text = args.getOrNull(0)?.toString() ?: ""
            me.clip.placeholderapi.PlaceholderAPI.containsPlaceholders(text)
        }
        r.registerGlobalFunction("setBracketPlaceholders") { _, args ->
            if (!isAvailable(plugin)) throw RuntimeError("setBracketPlaceholders() requires the PlaceholderAPI plugin to be installed")
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) as OfflinePlayer?
            val text = args.getOrNull(1)?.toString() ?: ""
            me.clip.placeholderapi.PlaceholderAPI.setBracketPlaceholders(player, text)
        }
        r.registerGlobalFunction("setRelationalPlaceholders") { _, args ->
            if (!isAvailable(plugin)) throw RuntimeError("setRelationalPlaceholders() requires the PlaceholderAPI plugin to be installed")
            val one = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("setRelationalPlaceholders() expects a first player")
            val two = GlobalFunctions.resolvePlayer(args.getOrNull(1)) ?: throw RuntimeError("setRelationalPlaceholders() expects a second player")
            val text = args.getOrNull(2)?.toString() ?: ""
            me.clip.placeholderapi.PlaceholderAPI.setRelationalPlaceholders(one, two, text)
        }
        r.registerGlobalFunction("setPlaceholdersForOnline") { _, args ->
            if (!isAvailable(plugin)) throw RuntimeError("setPlaceholdersForOnline() requires the PlaceholderAPI plugin to be installed")
            val text = args.getOrNull(0)?.toString() ?: ""
            val map = com.ltlang.runtime.LTMap()
            for (online in org.bukkit.Bukkit.getOnlinePlayers()) {
                map.entries[online.name] = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(online, text)
            }
            map
        }
    }
}
