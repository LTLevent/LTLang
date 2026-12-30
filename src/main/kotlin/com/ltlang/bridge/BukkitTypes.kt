package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import io.papermc.paper.event.player.AsyncChatEvent
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.entity.Player

object BukkitTypes {
    fun register(plugin: LTLangPlugin) {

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
            .method("sendActionBar") { _, instance, args ->
                val player = instance as Player
                val message = args.firstOrNull()?.toString() ?: ""
                runOnMain(plugin) { if (player.isOnline) player.sendActionBar(net.kyori.adventure.text.Component.text(message)) }
                null
            }
            .method("kick") { _, instance, args ->
                val player = instance as Player
                val reason = args.firstOrNull()?.toString() ?: "Kicked"
                runOnMain(plugin) { if (player.isOnline) player.kick(net.kyori.adventure.text.Component.text(reason)) }
                null
            }
            .method("getPing") { _, instance, _ -> (instance as Player).ping.toLong() }
        LTLangRegistry.registerType(playerType, Player::class.java)

        val messageType = TypeHandler("message")
            .property("content") { _, instance ->
                PlainTextComponentSerializer.plainText().serialize(instance as net.kyori.adventure.text.Component)
            }
            .method("isEmpty") { _, instance, _ ->
                PlainTextComponentSerializer.plainText().serialize(instance as net.kyori.adventure.text.Component).isEmpty()
            }
            .method("length") { _, instance, _ ->
                PlainTextComponentSerializer.plainText().serialize(instance as net.kyori.adventure.text.Component).length.toLong()
            }
            .method("toUpperCase") { _, instance, _ ->
                PlainTextComponentSerializer.plainText().serialize(instance as net.kyori.adventure.text.Component).uppercase()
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
                    EventParamSpec("player", "player") { raw -> (raw as AsyncChatEvent).player },
                    EventParamSpec("rawMessage", "string") { raw -> PlainTextComponentSerializer.plainText().serialize((raw as AsyncChatEvent).message()) },
                    EventParamSpec("originalMessage", "message") { raw -> WrappedObject("message", (raw as AsyncChatEvent).originalMessage()) },
                    EventParamSpec("isAsynchronous", "boolean") { raw -> (raw as AsyncChatEvent).isAsynchronous },
                    EventParamSpec("viewers", "array") { raw -> LTArray((raw as AsyncChatEvent).viewers().filterIsInstance<Player>().toMutableList<Any?>()) },
                    EventParamSpec("signedMessage", "string") { raw -> (raw as AsyncChatEvent).signedMessage().message() }
                ),
                true,
                AsyncChatEvent::class.java
            )
        ) { raw -> (raw as AsyncChatEvent).isCancelled = true }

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
        WorldModificationApi.register(plugin)
    }

    private fun runOnMain(plugin: LTLangPlugin, action: () -> Unit) {
        if (Bukkit.isPrimaryThread()) action() else Bukkit.getScheduler().runTask(plugin, Runnable(action))
    }
}
