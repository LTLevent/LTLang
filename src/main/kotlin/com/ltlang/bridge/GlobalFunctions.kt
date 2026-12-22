package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.stringify
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.Effect
import org.bukkit.World
import org.bukkit.boss.BarColor
import org.bukkit.boss.BarStyle
import org.bukkit.boss.BossBar
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.util.UUID
import kotlin.random.Random

object GlobalFunctions {

    private val bossBars = HashMap<String, BossBar>()

    fun register(plugin: LTLangPlugin) {
        registerCore(plugin)
        registerPlayerLookup(plugin)
        registerCommandFunctions(plugin)
        registerMediaFunctions(plugin)
        registerVariableFunctions(plugin)
        registerSchedulerFunctions(plugin)
        registerServerInfoFunctions(plugin)
        StandardLibrary.register()
        MinecraftModulesApi.register(plugin)
        ControlApi.register(plugin)
        SystemApi.register(plugin)
        VillagerDispatchApi.register(plugin)
        registerCleanupListener(plugin)
    }

    private fun registerCleanupListener(plugin: LTLangPlugin) {
        plugin.server.pluginManager.registerEvents(object : org.bukkit.event.Listener {
            @org.bukkit.event.EventHandler
            fun onQuit(event: org.bukkit.event.player.PlayerQuitEvent) {
                clearBossBar(event.player.uniqueId)
            }
        }, plugin)
    }

    private fun registerCore(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("print") { _, args -> plugin.ltLogger.info(joinArgs(args)); null }
        r.registerGlobalFunction("log") { _, args -> plugin.ltLogger.info(joinArgs(args)); null }
        r.registerGlobalFunction("warn") { _, args -> plugin.ltLogger.warn(joinArgs(args)); null }
        r.registerGlobalFunction("error") { _, args -> plugin.ltLogger.error(joinArgs(args)); null }
        r.registerGlobalFunction("cancelEvent") { context, _ -> context.cancelEvent(); null }
        r.registerGlobalFunction("isEventCancelled") { context, _ -> context.eventCancelled }

        r.registerGlobalFunction("emit") { _, args ->
            val eventName = args.getOrNull(0) as? String
                ?: throw RuntimeError("emit(name, [data]) expects a string event name as the first argument")
            val dataArg = args.getOrNull(1)
            val values: Map<String, Any?> = when (dataArg) {
                null -> emptyMap()
                is com.ltlang.runtime.LTMap -> dataArg.entries.entries.associate { (k, v) -> stringify(k) to v }
                else -> throw RuntimeError("emit(name, data) expects 'data' to be a map")
            }
            ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, eventName, values)
            null
        }

        r.registerGlobalFunction("debug") { _, args ->
            if (plugin.configManager.getBoolean("settings.debug", false)) plugin.ltLogger.info("[debug] " + joinArgs(args))
            null
        }

        r.registerGlobalFunction("type") { _, args -> typeName(args.getOrNull(0)) }
        r.registerGlobalFunction("str") { _, args -> stringify(args.getOrNull(0)) }
        r.registerGlobalFunction("int") { _, args -> toLongValue(args.getOrNull(0)) }
        r.registerGlobalFunction("float") { _, args -> toDoubleValue(args.getOrNull(0)) }
        r.registerGlobalFunction("bool") { _, args -> com.ltlang.runtime.truthy(args.getOrNull(0)) }
        r.registerGlobalFunction("len") { context, args -> length(args.getOrNull(0), context) }

        r.registerGlobalFunction("range") { _, args ->
            val start = (args.getOrNull(0) as? Number)?.toLong() ?: throw RuntimeError("range() expects numbers")
            val end = (args.getOrNull(1) as? Number)?.toLong() ?: throw RuntimeError("range() expects numbers")
            val items = mutableListOf<Any?>()
            if (start <= end) { var i = start; while (i < end) { items.add(i); i++ } }
            else { var i = start; while (i > end) { items.add(i); i-- } }
            LTArray(items)
        }

        r.registerGlobalFunction("random") { _, args ->
            val min = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0
            val max = (args.getOrNull(1) as? Number)?.toDouble() ?: 1.0
            if (args.getOrNull(0) is Long && args.getOrNull(1) is Long) {
                Random.nextLong(min.toLong(), max.toLong() + 1)
            } else {
                min + Random.nextDouble() * (max - min)
            }
        }

        r.registerGlobalFunction("round") { _, args ->
            val value = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("round() expects a number")
            Math.round(value)
        }
        r.registerGlobalFunction("min") { _, args ->
            val a = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("min() expects numbers")
            val b = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("min() expects numbers")
            if (a <= b) args[0] else args[1]
        }
        r.registerGlobalFunction("max") { _, args ->
            val a = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("max() expects numbers")
            val b = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("max() expects numbers")
            if (a >= b) args[0] else args[1]
        }
        r.registerGlobalFunction("abs") { _, args ->
            when (val v = args.getOrNull(0)) {
                is Long -> Math.abs(v)
                is Number -> Math.abs(v.toDouble())
                else -> throw RuntimeError("abs() expects a number")
            }
        }
        r.registerGlobalFunction("clamp") { _, args ->
            val value = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("clamp() expects numbers")
            val lo = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("clamp() expects numbers")
            val hi = (args.getOrNull(2) as? Number)?.toDouble() ?: throw RuntimeError("clamp() expects numbers")
            value.coerceIn(lo, hi)
        }
    }

    private fun registerPlayerLookup(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("isOnline") { _, args -> resolvePlayer(args.getOrNull(0))?.isOnline ?: false }
        r.registerGlobalFunction("getPlayer") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            Bukkit.getPlayerExact(name)
        }
        r.registerGlobalFunction("getPlayerByUUID") { _, args ->
            val raw = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            runCatching { Bukkit.getPlayer(UUID.fromString(raw)) }.getOrNull()
        }
        r.registerGlobalFunction("getPlayers") { _, _ ->
            LTArray(Bukkit.getOnlinePlayers().toMutableList<Any?>())
        }
        r.registerGlobalFunction("getWorld") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            WrappedObject("world", Bukkit.getWorld(name) ?: return@registerGlobalFunction null)
        }
        r.registerGlobalFunction("getWorlds") { _, _ ->
            LTArray(Bukkit.getWorlds().map { WrappedObject("world", it) as Any? }.toMutableList())
        }
    }

    private fun registerCommandFunctions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("send") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val message = args.getOrNull(1)?.toString() ?: "null"
            runOnMain(plugin) { if (player.isOnline) player.sendMessage(message) }
            null
        }
        r.registerGlobalFunction("kick") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val reason = args.getOrNull(1)?.toString() ?: "Kicked"
            runOnMain(plugin) { player.kick(net.kyori.adventure.text.Component.text(reason)) }
            null
        }
        r.registerGlobalFunction("ban") { _, args ->
            val target = args.getOrNull(0)
            val player = resolvePlayer(target)
            val name = player?.name ?: target?.toString() ?: throw RuntimeError("ban() expects a player or player name")
            val reason = args.getOrNull(1)?.toString()
            runOnMain(plugin) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "ban name " + (reason ?: "Banned").toString().replace("\n", " "))
                player?.kick(net.kyori.adventure.text.Component.text(reason ?: "Banned"))
            }
            null
        }
        r.registerGlobalFunction("unban") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: throw RuntimeError("unban() expects a name")
            runOnMain(plugin) { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "pardon " + name) }
            null
        }
        r.registerGlobalFunction("execute") { _, args ->
            val command = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            runOnMain(plugin) { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command) }
            null
        }
        r.registerGlobalFunction("dispatchCommand") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val command = args.getOrNull(1)?.toString() ?: return@registerGlobalFunction null
            runOnMain(plugin) { Bukkit.dispatchCommand(player, command) }
            null
        }
    }

    private fun registerMediaFunctions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("playSound") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val soundName = args.getOrNull(1)?.toString() ?: return@registerGlobalFunction null
            val sound = sound(soundName)
            runOnMain(plugin) {
                if (sound != null) player.playSound(player.location, sound, 1f, 1f)
                else player.playSound(player.location, soundName.lowercase(), 1f, 1f)
            }
            null
        }
        r.registerGlobalFunction("stopSound") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val sound = sound(args.getOrNull(1)?.toString())
            runOnMain(plugin) { if (sound != null) player.stopSound(sound) else player.stopAllSounds() }
            null
        }
        r.registerGlobalFunction("playEffect") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val effect = runCatching { Effect.valueOf(args.getOrNull(1)?.toString()?.uppercase() ?: "") }.getOrNull()
                ?: return@registerGlobalFunction null
            runOnMain(plugin) { player.playEffect(player.location, effect, null) }
            null
        }
        r.registerGlobalFunction("playParticle") { _, args ->
            val location = locationFromValue(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val particle = runCatching { Particle.valueOf(args.getOrNull(1)?.toString()?.uppercase() ?: "") }.getOrNull()
                ?: return@registerGlobalFunction null
            runOnMain(plugin) { location.world?.spawnParticle(particle, location, 10) }
            null
        }
        r.registerGlobalFunction("sendTitle") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val title = args.getOrNull(1)?.toString() ?: ""
            val subtitle = args.getOrNull(2)?.toString() ?: ""
            runOnMain(plugin) {
                player.showTitle(
                    net.kyori.adventure.title.Title.title(
                        net.kyori.adventure.text.Component.text(title),
                        net.kyori.adventure.text.Component.text(subtitle)
                    )
                )
            }
            null
        }
        r.registerGlobalFunction("actionBar") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val message = args.getOrNull(1)?.toString() ?: ""
            runOnMain(plugin) { player.sendActionBar(net.kyori.adventure.text.Component.text(message)) }
            null
        }
        r.registerGlobalFunction("sendBossBar") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val title = args.getOrNull(1)?.toString() ?: ""
            val progress = (args.getOrNull(2) as? Number)?.toDouble() ?: 1.0
            runOnMain(plugin) {
                val key = player.uniqueId.toString()
                val existing = bossBars[key]
                val bar = if (existing != null && existing.players.any { it.uniqueId == player.uniqueId }) {
                    existing
                } else {
                    existing?.removeAll()
                    Bukkit.createBossBar(title, BarColor.WHITE, BarStyle.SOLID).apply { addPlayer(player) }.also { bossBars[key] = it }
                }
                bar.setTitle(title)
                bar.progress = progress.coerceIn(0.0, 1.0)
            }
            null
        }
        r.registerGlobalFunction("removePlayerBossBar") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            runOnMain(plugin) { bossBars.remove(player.uniqueId.toString())?.removeAll() }
            null
        }
    }

    internal fun clearBossBar(playerId: java.util.UUID) {
        bossBars.remove(playerId.toString())?.removeAll()
    }

    private fun registerVariableFunctions(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        val playerVars = HashMap<UUID, MutableMap<String, Any?>>()
        val globalVars = LinkedHashMap<String, Any?>()
        val serverVars = LinkedHashMap<String, Any?>()
        val tempVars = LinkedHashMap<String, Any?>()

        fun vars(player: Player) = playerVars.getOrPut(player.uniqueId) { LinkedHashMap() }

        r.registerGlobalFunction("setPlayerVar") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("setPlayerVar() expects a player")
            val key = args.getOrNull(1)?.toString() ?: throw RuntimeError("setPlayerVar() expects a key")
            vars(player)[key] = args.getOrNull(2)
            null
        }
        r.registerGlobalFunction("getPlayerVar") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val key = args.getOrNull(1)?.toString() ?: return@registerGlobalFunction null
            vars(player)[key]
        }
        r.registerGlobalFunction("hasPlayerVar") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction false
            val key = args.getOrNull(1)?.toString() ?: return@registerGlobalFunction false
            vars(player).containsKey(key)
        }
        r.registerGlobalFunction("removePlayerVar") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val key = args.getOrNull(1)?.toString() ?: return@registerGlobalFunction null
            vars(player).remove(key)
        }
        r.registerGlobalFunction("clearPlayerVars") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            vars(player).clear()
            null
        }
        r.registerGlobalFunction("savePlayerVars") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            PlayerDataStore.save(plugin, player.uniqueId, vars(player))
            null
        }
        r.registerGlobalFunction("loadPlayerVars") { _, args ->
            val player = resolvePlayer(args.getOrNull(0)) ?: return@registerGlobalFunction null
            val loaded = PlayerDataStore.load(plugin, player.uniqueId)
            playerVars[player.uniqueId] = loaded
            null
        }

        r.registerGlobalFunction("setGlobalVar") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("setGlobalVar() expects a key")
            globalVars[key] = args.getOrNull(1)
            null
        }
        r.registerGlobalFunction("getGlobalVar") { _, args -> globalVars[args.getOrNull(0)?.toString()] }
        r.registerGlobalFunction("hasGlobalVar") { _, args -> globalVars.containsKey(args.getOrNull(0)?.toString()) }
        r.registerGlobalFunction("removeGlobalVar") { _, args -> globalVars.remove(args.getOrNull(0)?.toString()) }
        r.registerGlobalFunction("clearGlobalVars") { _, _ -> globalVars.clear(); null }

        r.registerGlobalFunction("setServerVar") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("setServerVar() expects a key")
            serverVars[key] = args.getOrNull(1)
            null
        }
        r.registerGlobalFunction("getServerVar") { _, args -> serverVars[args.getOrNull(0)?.toString()] }

        r.registerGlobalFunction("setTempVar") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("setTempVar() expects a key")
            tempVars[key] = args.getOrNull(1)
            null
        }
        r.registerGlobalFunction("getTempVar") { _, args -> tempVars[args.getOrNull(0)?.toString()] }
        r.registerGlobalFunction("deleteTempVar") { _, args -> tempVars.remove(args.getOrNull(0)?.toString()) }

        fun isFloating(value: Number) = value is Double || value is Float

        fun appendTo(key: String, amount: Number, sign: Int): Any {
            return synchronized(globalVars) {
                val current = globalVars[key]
                if (current != null && current !is Number) throw RuntimeError("Value at '$key' is not a number")
                val base: Number = (current as? Number) ?: 0L
                val updated: Any = if (isFloating(base) || isFloating(amount)) {
                    base.toDouble() + sign * amount.toDouble()
                } else {
                    base.toLong() + sign * amount.toLong()
                }
                globalVars[key] = updated
                updated
            }
        }

        fun valuesMatch(a: Any?, b: Any?): Boolean = when {
            a is Number && b is Number -> a.toDouble() == b.toDouble()
            else -> a == b
        }

        r.registerGlobalFunction("getOrDefault") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("getOrDefault() expects a key")
            synchronized(globalVars) {
                if (globalVars.containsKey(key)) globalVars[key] else args.getOrNull(1)
            }
        }
        r.registerGlobalFunction("hasKey") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("hasKey() expects a key")
            synchronized(globalVars) { globalVars.containsKey(key) }
        }
        r.registerGlobalFunction("deleteKey") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("deleteKey() expects a key")
            synchronized(globalVars) {
                val existed = globalVars.containsKey(key)
                globalVars.remove(key)
                existed
            }
        }
        r.registerGlobalFunction("getKeys") { _, _ ->
            synchronized(globalVars) { LTArray(globalVars.keys.toMutableList<Any?>()) }
        }
        r.registerGlobalFunction("increment") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("increment() expects a key")
            appendTo(key, (args.getOrNull(1) as? Number) ?: 1L, 1)
        }
        r.registerGlobalFunction("decrement") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("decrement() expects a key")
            appendTo(key, (args.getOrNull(1) as? Number) ?: 1L, -1)
        }
        r.registerGlobalFunction("compareAndSet") { _, args ->
            val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("compareAndSet() expects a key")
            val expected = args.getOrNull(1)
            val replacement = args.getOrNull(2)
            synchronized(globalVars) {
                if (valuesMatch(globalVars[key], expected)) {
                    globalVars[key] = replacement
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun requireScript(context: com.ltlang.runtime.ExecutionContext): com.ltlang.runtime.LoadedScript {
        return context.script ?: throw RuntimeError(
            "This scheduler function can only be called from within a loaded script's own execution"
        )
    }

    private fun registerSchedulerFunctions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("wait") { _, args ->
            val ticks = (args.getOrNull(0) as? Number)?.toLong() ?: 0L
            if (Bukkit.isPrimaryThread()) {
                throw RuntimeError(
                    "wait() blocks the thread it runs on. Calling it on the main server thread " +
                    "(e.g. directly inside on_server_start, or any non-async event/function) would " +
                    "freeze the entire server. Use wait() only inside an 'async function' " +
                    "(called via runAsync), or use delay(ticks, callbackName) / repeat(times, callbackName) " +
                    "instead, which schedule work without blocking."
                )
            }
            Thread.sleep(ticks * 50)
            null
        }
        r.registerGlobalFunction("delay") { context, args ->
            val ticks = (args.getOrNull(0) as? Number)?.toLong() ?: 0L
            val callback = args.getOrNull(1)?.toString() ?: return@registerGlobalFunction null
            val script = requireScript(context)
            plugin.scheduler.runOnce(script, context, callback, ticks).id
        }
        r.registerGlobalFunction("repeat") { context, args ->
            val times = (args.getOrNull(0) as? Number)?.toLong() ?: 0L
            val callback = args.getOrNull(1)?.toString() ?: return@registerGlobalFunction null
            val script = requireScript(context)
            plugin.scheduler.runRepeating(script, context, callback, times).id
        }
        r.registerGlobalFunction("runAsync") { context, args ->
            val callback = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            val script = requireScript(context)
            plugin.scheduler.runImmediate(script, context, callback, async = true).id
        }
        r.registerGlobalFunction("runSync") { context, args ->
            val callback = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            if (Bukkit.isPrimaryThread()) {
                runTrackedCallback(plugin, context, callback)
            } else {
                val script = requireScript(context)
                plugin.scheduler.runImmediate(script, context, callback, async = false)
            }
            null
        }
        r.registerGlobalFunction("createTask") { context, args ->
            val callback = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            val script = requireScript(context)
            plugin.scheduler.runImmediate(script, context, callback, async = false).id
        }
        r.registerGlobalFunction("cancelTask") { _, args ->
            val id = (args.getOrNull(0) as? Number)?.toLong() ?: return@registerGlobalFunction null
            plugin.scheduler.cancel(id)
            null
        }
        r.registerGlobalFunction("getTaskStatus") { _, args ->
            val id = (args.getOrNull(0) as? Number)?.toLong() ?: return@registerGlobalFunction null
            plugin.scheduler.taskStatus(id)?.name?.lowercase()
        }
        r.registerGlobalFunction("listTasks") { context, _ ->
            val script = requireScript(context)
            val items: MutableList<Any?> = plugin.scheduler.listTasks(script.name).map { task ->
                val m = LTMap()
                m.entries["id"] = task.id
                m.entries["callback"] = task.callbackName
                m.entries["kind"] = task.kind.name.lowercase()
                m.entries["status"] = task.status.name.lowercase()
                m.entries["runCount"] = task.runCount
                m as Any?
            }.toMutableList()
            LTArray(items)
        }
    }

    private fun registerServerInfoFunctions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("getTPS") { _, _ ->
            runCatching { Bukkit.getTPS()[0] }.getOrDefault(20.0)
        }
        r.registerGlobalFunction("getOnlineCount") { _, _ -> Bukkit.getOnlinePlayers().size.toLong() }
        r.registerGlobalFunction("getMaxPlayers") { _, _ -> Bukkit.getMaxPlayers().toLong() }
        r.registerGlobalFunction("getServerVersion") { _, _ -> Bukkit.getVersion() }
        r.registerGlobalFunction("getPlugin") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            val found: Plugin = Bukkit.getPluginManager().getPlugin(name) ?: return@registerGlobalFunction null
            WrappedObject("plugin", found)
        }
        r.registerGlobalFunction("getPlugins") { _, _ ->
            LTArray(Bukkit.getPluginManager().plugins.map { WrappedObject("plugin", it) as Any? }.toMutableList())
        }
        r.registerGlobalFunction("isPluginEnabled") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: throw RuntimeError("isPluginEnabled() expects a plugin name")
            Bukkit.getPluginManager().isPluginEnabled(name)
        }
        r.registerGlobalFunction("getBukkitVersion") { _, _ -> Bukkit.getBukkitVersion() }
        r.registerGlobalFunction("getPluginUptime") { _, _ ->
            (System.currentTimeMillis() - startTime) / 1000L
        }
        r.registerGlobalFunction("getUsedMemoryMB") { _, _ ->
            val runtime = Runtime.getRuntime()
            (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        }
        r.registerGlobalFunction("getMaxMemoryMB") { _, _ -> Runtime.getRuntime().maxMemory() / (1024L * 1024L) }
        r.registerGlobalFunction("getWorldCount") { _, _ -> Bukkit.getWorlds().size.toLong() }
        r.registerGlobalFunction("isServerWhitelisted") { _, _ -> Bukkit.hasWhitelist() }
        r.registerGlobalFunction("broadcastTo") { _, args ->
            val permission = args.getOrNull(0)?.toString() ?: throw RuntimeError("broadcastTo() expects a permission")
            val message = args.getOrNull(1)?.toString() ?: throw RuntimeError("broadcastTo() expects a message")
            GlobalFunctions.runOnMain(plugin) { Bukkit.broadcast(message, permission) }
            null
        }
        r.registerGlobalFunction("getAllowedPlayerCount") { _, _ -> Bukkit.getMaxPlayers().toLong() }
        r.registerGlobalFunction("kickAll") { _, args ->
            val reason = args.getOrNull(0)?.toString() ?: "Kicked by server"
            GlobalFunctions.runOnMain(plugin) {
                for (p in Bukkit.getOnlinePlayers().toList()) p.kick(net.kyori.adventure.text.Component.text(reason))
            }
            null
        }
    }

    private val startTime = System.currentTimeMillis()

    fun resolvePlayer(value: Any?): Player? = when (value) {
        is Player -> value
        is WrappedObject -> value.handle as? Player
        is String -> Bukkit.getPlayerExact(value)
        else -> null
    }

    fun locationFromValue(value: Any?): Location? = when (value) {
        is Location -> value
        is WrappedObject -> value.handle as? Location
        is Player -> value.location
        else -> null
    }

    private fun sound(name: String?): Sound? {
        if (name == null) return null
        return runCatching { Sound.valueOf(name.uppercase()) }.getOrNull()
    }

    fun runOnMain(plugin: LTLangPlugin, action: () -> Unit) {
        if (Bukkit.isPrimaryThread()) action() else Bukkit.getScheduler().runTask(plugin, Runnable(action))
    }

    fun runTrackedCallback(plugin: LTLangPlugin, context: com.ltlang.runtime.ExecutionContext, callback: String) {
        val result = runCatching { context.callUserFunction(callback) }
        result.onFailure { plugin.ltLogger.error("Error in scheduled callback '$callback': ${it.message}", it) }
        if (plugin.isScriptManagerInitialized) {
            result.onSuccess {
                ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, "on_task_complete", mapOf("task" to callback))
            }.onFailure { error ->
                ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, "on_task_error", mapOf("task" to callback, "error" to (error.message ?: "unknown error")))
            }
        }
    }

    private fun joinArgs(args: List<Any?>): String = args.joinToString(" ") { stringify(it) }

    private fun typeName(value: Any?): String = when (value) {
        null -> "null"
        is Boolean -> "bool"
        is Long, is Int -> "int"
        is Double, is Float -> "float"
        is String -> "string"
        is LTArray -> "array"
        is LTMap -> "map"
        is WrappedObject -> value.typeName
        is com.ltlang.runtime.LTLambda -> "function"
        is com.ltlang.runtime.BoundMethod -> "function"
        is com.ltlang.runtime.LTClass -> "class"
        is com.ltlang.runtime.LTInstance -> value.ltClass.name
        is com.ltlang.runtime.LTFuture -> "future"
        else -> LTLangRegistry.resolveTypeName(value) ?: value.javaClass.simpleName
    }

    private fun toLongValue(value: Any?): Long = when (value) {
        is Long -> value
        is Number -> value.toLong()
        is String -> value.trim().toLongOrNull() ?: value.trim().toDoubleOrNull()?.toLong()
            ?: throw RuntimeError("Cannot convert '$value' to int")
        is Boolean -> if (value) 1L else 0L
        else -> throw RuntimeError("Cannot convert value to int")
    }

    private fun toDoubleValue(value: Any?): Double = when (value) {
        is Number -> value.toDouble()
        is String -> value.trim().toDoubleOrNull() ?: throw RuntimeError("Cannot convert '$value' to float")
        is Boolean -> if (value) 1.0 else 0.0
        else -> throw RuntimeError("Cannot convert value to float")
    }

    private fun length(value: Any?, context: com.ltlang.runtime.ExecutionContext): Long = when (value) {
        is String -> value.length.toLong()
        is LTArray -> value.items.size.toLong()
        is LTMap -> value.entries.size.toLong()
        is WrappedObject -> {
            val handler = LTLangRegistry.type(value.typeName)
            val getter = handler?.findProperty("arguments")
            val delegateArray = getter?.get(context, value.handle) as? LTArray
            delegateArray?.items?.size?.toLong()
                ?: throw RuntimeError("len() expects a string, array or map")
        }
        else -> throw RuntimeError("len() expects a string, array or map")
    }
}
