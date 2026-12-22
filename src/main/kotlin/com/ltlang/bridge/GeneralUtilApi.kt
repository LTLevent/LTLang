package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.entity.Entity
import org.bukkit.entity.EntityType
import java.util.UUID

object GeneralUtilApi {

    private val startTime = System.currentTimeMillis()

    fun register(plugin: LTLangPlugin) {
        registerGeneral(plugin)
        registerPlayerWorld(plugin)
        registerInventoryConstructors(plugin)
    }

    private fun registerGeneral(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("uuid") { _, _ -> UUID.randomUUID().toString() }
        r.registerGlobalFunction("now") { _, _ -> System.currentTimeMillis() / 1000 }
        r.registerGlobalFunction("formatTime") { _, args ->
            val totalSeconds = (args.getOrNull(0) as? Number)?.toLong() ?: throw RuntimeError("formatTime() expects a number of seconds")
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            when {
                hours > 0 -> "%02d:%02d:%02d".format(hours, minutes, seconds)
                else -> "%02d:%02d".format(minutes, seconds)
            }
        }
        r.registerGlobalFunction("color") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: ""
            translateColorCodes(text)
        }
        r.registerGlobalFunction("stripColor") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: ""
            org.bukkit.ChatColor.stripColor(translateColorCodes(text)) ?: text
        }
        r.registerGlobalFunction("randomUUID") { _, _ -> UUID.randomUUID().toString() }
        r.registerGlobalFunction("formatDuration") { _, args ->
            val totalSeconds = (args.getOrNull(0) as? Number)?.toLong() ?: throw RuntimeError("formatDuration() expects a number of seconds")
            val days = totalSeconds / 86400
            val hours = (totalSeconds % 86400) / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            buildString {
                if (days > 0) append("${days}d ")
                if (hours > 0 || days > 0) append("${hours}h ")
                if (minutes > 0 || hours > 0 || days > 0) append("${minutes}m ")
                append("${seconds}s")
            }.trim()
        }
        r.registerGlobalFunction("isValidUUID") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction false
            runCatching { UUID.fromString(text) }.isSuccess
        }
        r.registerGlobalFunction("formatNumber") { _, args ->
            val number = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("formatNumber() expects a number")
            java.text.NumberFormat.getNumberInstance(java.util.Locale.US).format(number)
        }
        r.registerGlobalFunction("randomString") { _, args ->
            val length = (args.getOrNull(0) as? Number)?.toInt() ?: 8
            val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
            (1..length).map { chars.random() }.joinToString("")
        }
        r.registerGlobalFunction("timestampToDate") { _, args ->
            val seconds = (args.getOrNull(0) as? Number)?.toLong() ?: throw RuntimeError("timestampToDate() expects a unix timestamp")
            val pattern = args.getOrNull(1)?.toString() ?: "yyyy-MM-dd HH:mm:ss"
            java.text.SimpleDateFormat(pattern).format(java.util.Date(seconds * 1000))
        }
    }

    private fun translateColorCodes(text: String): String =
        org.bukkit.ChatColor.translateAlternateColorCodes('&', text)

    private fun registerPlayerWorld(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("spawnEntity") { _, args ->
            val world = worldArg(args, 0, "spawnEntity")
            val typeName = args.getOrNull(1)?.toString()?.uppercase() ?: throw RuntimeError("spawnEntity() expects an entity type")
            val location = GlobalFunctions.locationFromValue(args.getOrNull(2)) ?: throw RuntimeError("spawnEntity() expects a location")
            val entityType = runCatching { EntityType.valueOf(typeName) }.getOrNull() ?: throw RuntimeError("Unknown entity type '$typeName'")
            var spawned: Entity? = null
            GlobalFunctions.runOnMain(plugin) { spawned = world.spawnEntity(location, entityType) }
            spawned?.let { WrappedObject("entity", it) }
        }
        r.registerGlobalFunction("getNearbyEntities") { _, args ->
            val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("getNearbyEntities() expects a location")
            val radius = (args.getOrNull(1) as? Number)?.toDouble() ?: 5.0
            val world = location.world ?: throw RuntimeError("Location has no world")
            LTArray(world.getNearbyEntities(location, radius, radius, radius).map { WrappedObject("entity", it) as Any? }.toMutableList())
        }
        r.registerGlobalFunction("getNearbyPlayers") { _, args ->
            val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("getNearbyPlayers() expects a location")
            val radius = (args.getOrNull(1) as? Number)?.toDouble() ?: 5.0
            val world = location.world ?: throw RuntimeError("Location has no world")
            val nearby = world.getNearbyEntities(location, radius, radius, radius)
                .filterIsInstance<org.bukkit.entity.Player>()
            LTArray(nearby.toMutableList<Any?>())
        }
        r.registerGlobalFunction("getTargetBlock") { _, args ->
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("getTargetBlock() expects a player")
            val distance = (args.getOrNull(1) as? Number)?.toInt() ?: 100
            val block = player.getTargetBlockExact(distance) ?: return@registerGlobalFunction null
            WrappedObject("block", block)
        }
        r.registerGlobalFunction("getOnlinePlayers") { _, _ -> LTArray(Bukkit.getOnlinePlayers().toMutableList<Any?>()) }
        r.registerGlobalFunction("getServerName") { _, _ -> Bukkit.getServer().name }
        r.registerGlobalFunction("getServerMemory") { _, _ ->
            val runtime = Runtime.getRuntime()
            val map = com.ltlang.runtime.LTMap()
            map.entries["used"] = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
            map.entries["free"] = runtime.freeMemory() / (1024 * 1024)
            map.entries["total"] = runtime.totalMemory() / (1024 * 1024)
            map.entries["max"] = runtime.maxMemory() / (1024 * 1024)
            map
        }
        r.registerGlobalFunction("getServerUptime") { _, _ -> (System.currentTimeMillis() - startTime) / 1000 }
    }

    private fun registerInventoryConstructors(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("createInventory") { _, args ->
            val size = (args.getOrNull(0) as? Number)?.toInt() ?: 27
            val title = args.getOrNull(1)?.toString() ?: "Inventory"
            val rounded = ((size + 8) / 9) * 9
            WrappedObject("inventory", Bukkit.createInventory(null, rounded.coerceIn(9, 54), net.kyori.adventure.text.Component.text(title)))
        }
    }

    private fun worldArg(args: List<Any?>, index: Int, methodName: String): org.bukkit.World = when (val value = args.getOrNull(index)) {
        is org.bukkit.World -> value
        is WrappedObject -> value.handle as? org.bukkit.World ?: throw RuntimeError("$methodName() expects a world")
        is String -> Bukkit.getWorld(value) ?: throw RuntimeError("Unknown world '$value'")
        else -> throw RuntimeError("$methodName() expects a world")
    }
}
