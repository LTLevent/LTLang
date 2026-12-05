package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry

/**
 * Minimal stub for the ProtocolAPI entry of the API list.
 *
 * ProtocolLib's real API (packet construction/sending/interception) is
 * low-level and its classes differ in shape across versions; wrapping it
 * meaningfully needs a real compiler and a real server to test against,
 * which this environment doesn't have. Rather than guess at packet-level
 * bindings that might be subtly wrong, this only exposes a single
 * isProtocolLibAvailable() check so scripts can detect whether it's safe
 * to rely on protocol-level behavior elsewhere, and so the ProtocolAPI name
 * from the spec resolves to something real rather than nothing at all.
 *
 * TODO: a real packet-level ProtocolAPI (sendPacket, onPacket, etc.) should
 * be implemented and compiled against an actual ProtocolLib jar before
 * being trusted in production.
 */
object ProtocolApiStub {
    fun register(plugin: LTLangPlugin) {
        LTLangRegistry.registerGlobalFunction("isProtocolLibAvailable") { _, _ ->
            plugin.server.pluginManager.getPlugin("ProtocolLib") != null
        }
    }
}
