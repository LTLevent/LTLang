package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.RuntimeError
import org.bukkit.OfflinePlayer

/**
 * Implements the PlaceholderAPI entry of the API list: a single
 * setPlaceholders(player, text) function that resolves %placeholder%
 * patterns in text via the real PlaceholderAPI plugin, if installed.
 *
 * PlaceholderAPI is a soft dependency (see plugin.yml / build.gradle.kts).
 * If it is not installed, setPlaceholders() throws instead of silently
 * returning the text unchanged, so scripts notice the missing dependency
 * rather than silently showing raw %placeholder% text to players.
 */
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
    }
}
