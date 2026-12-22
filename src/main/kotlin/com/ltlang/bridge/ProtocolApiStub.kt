package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.RuntimeError

object ProtocolApiStub {
    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("isProtocolLibAvailable") { _, _ ->
            plugin.server.pluginManager.getPlugin("ProtocolLib") != null
        }

        r.registerGlobalFunction("getProtocolLibVersion") { _, _ ->
            plugin.server.pluginManager.getPlugin("ProtocolLib")?.description?.version
                ?: throw RuntimeError("getProtocolLibVersion() requires the ProtocolLib plugin to be installed")
        }

        r.registerGlobalFunction("getServerProtocolVersion") { _, _ ->
            plugin.server.version
        }

        r.registerGlobalFunction("getServerBukkitVersion") { _, _ ->
            plugin.server.bukkitVersion
        }

        r.registerGlobalFunction("isPlaceholderApiAvailable") { _, _ ->
            plugin.server.pluginManager.getPlugin("PlaceholderAPI") != null
        }

        r.registerGlobalFunction("isVaultAvailable") { _, _ ->
            plugin.server.pluginManager.getPlugin("Vault") != null
        }

        r.registerGlobalFunction("getInstalledPlugins") { _, _ ->
            com.ltlang.runtime.LTArray(plugin.server.pluginManager.plugins.map { it.name as Any? }.toMutableList())
        }
    }
}
