package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import io.papermc.paper.event.player.AsyncChatEvent
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.entity.Player

object BukkitTypes {
    fun register(plugin: LTLangPlugin) {
        // Core "player" type and the on_message/broadcast pair that shipped
        // with the original core. Left in place exactly as before.
        val playerType = TypeHandler("player")
            .property("name") { _, instance -> (instance as Player).name }
            .property("uuid") { _, instance -> (instance as Player).uniqueId.toString() }
            .property("isOnline") { _, instance -> (instance as Player).isOnline }
            .method("sendMessage") { _, instance, args ->
                val player = instance as Player
                val message = args.firstOrNull()?.toString() ?: "null"
                runOnMain(plugin) { if (player.isOnline) player.sendMessage(message) }
                null
            }
        LTLangRegistry.registerType(playerType)
        LTLangRegistry.registerTypeResolver { value -> if (value is Player) "player" else null }

        val messageType = TypeHandler("message")
            .property("content") { _, instance ->
                PlainTextComponentSerializer.plainText().serialize(instance as net.kyori.adventure.text.Component)
            }
        LTLangRegistry.registerType(messageType)

        LTLangRegistry.registerGlobalFunction("broadcast") { _, args ->
            val message = args.firstOrNull()?.toString() ?: "null"
            runOnMain(plugin) { Bukkit.broadcastMessage(message) }
            null
        }

        LTLangRegistry.registerEvent(
            EventDefinition(
                "on_message",
                listOf(
                    EventParamSpec("message", "message") { raw -> WrappedObject("message", (raw as AsyncChatEvent).message()) },
                    EventParamSpec("player", "player") { raw -> (raw as AsyncChatEvent).player }
                ),
                true,
                AsyncChatEvent::class.java
            )
        ) { raw -> (raw as AsyncChatEvent).isCancelled = true }

        // Everything from the spec list (functions, HTTP, the API family,
        // events) registers here. The player/message/on_message/broadcast
        // registrations above are intentionally duplicated by
        // GameTypeHandlers' own richer "player" TypeHandler and
        // GlobalFunctions' own "broadcast" — the later registerType/
        // registerGlobalFunction calls below simply replace them in the
        // registry's maps, so the richer versions win.
        GlobalFunctions.register(plugin)
        HttpApi.register(plugin)
        DatabaseApi.register(plugin)
        ConfigApi.register(plugin)
        GameTypeHandlers.register(plugin)
        GameEvents.register(plugin)
        ScoreboardApi.register(plugin)
        EconomyApi.register(plugin)
        PlaceholderApiBridge.register(plugin)
        WorldGuardApi.register(plugin)
        ProtocolApiStub.register(plugin)
        SerializationApi.register(plugin)
        FileApi.register(plugin)
        LocationVectorApi.register(plugin)
        ItemApi.register(plugin)
        EffectsApi.register(plugin)
        ExtendedEntityBlockApi.register(plugin)
        GeneralUtilApi.register(plugin)
        InventoryExtendedApi.register(plugin)
        CommandApi.register(plugin)
        HashApi.register(plugin)
    }

    private fun runOnMain(plugin: LTLangPlugin, action: () -> Unit) {
        if (Bukkit.isPrimaryThread()) action() else Bukkit.getScheduler().runTask(plugin, Runnable(action))
    }
}
