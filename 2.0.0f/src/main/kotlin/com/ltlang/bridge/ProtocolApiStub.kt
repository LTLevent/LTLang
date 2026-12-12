package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry

object ProtocolApiStub {
    fun register(plugin: LTLangPlugin) {
        LTLangRegistry.registerGlobalFunction("isProtocolLibAvailable") { _, _ ->
            plugin.server.pluginManager.getPlugin("ProtocolLib") != null
        }
    }
}
