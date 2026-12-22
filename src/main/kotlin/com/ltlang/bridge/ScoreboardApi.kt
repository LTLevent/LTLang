package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.boss.BarColor
import org.bukkit.boss.BarStyle
import org.bukkit.boss.BossBar
import org.bukkit.entity.Player
import org.bukkit.scoreboard.DisplaySlot
import org.bukkit.scoreboard.Scoreboard

object ScoreboardApi {

    private class ScoreboardHandle(val scoreboard: Scoreboard, val objectiveName: String) {
        val lines = LinkedHashMap<Int, String>()
    }
    private val namedBossBars = HashMap<String, BossBar>()
    private val bossBarIds = HashMap<BossBar, String>()

    fun register(plugin: LTLangPlugin) {
        registerScoreboard(plugin)
        registerBossBar(plugin)
        registerTabList(plugin)
        registerCleanupListener(plugin)
    }

    private fun registerCleanupListener(plugin: LTLangPlugin) {
        plugin.server.pluginManager.registerEvents(object : org.bukkit.event.Listener {
            @org.bukkit.event.EventHandler
            fun onQuit(event: org.bukkit.event.player.PlayerQuitEvent) {
                for (bar in namedBossBars.values) bar.removePlayer(event.player)
            }
        }, plugin)
    }

    private fun registerScoreboard(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("createScoreboard") { _, args ->
            val title = args.getOrNull(0)?.toString() ?: "Scoreboard"
            val manager = Bukkit.getScoreboardManager() ?: throw RuntimeError("Scoreboard manager is not available")
            val board = manager.newScoreboard
            val objective = board.registerNewObjective("ltlang", "dummy", title)
            objective.displaySlot = DisplaySlot.SIDEBAR
            WrappedObject("scoreboard", ScoreboardHandle(board, "ltlang"))
        }
        r.registerGlobalFunction("removeScoreboard") { _, args ->
            val wrapped = args.getOrNull(0) as? WrappedObject ?: return@registerGlobalFunction null
            val handle = wrapped.handle as? ScoreboardHandle ?: return@registerGlobalFunction null
            GlobalFunctions.runOnMain(plugin) {
                for (player in Bukkit.getOnlinePlayers()) {
                    if (player.scoreboard == handle.scoreboard) {
                        Bukkit.getScoreboardManager()?.let { player.scoreboard = it.mainScoreboard }
                    }
                }
                handle.scoreboard.getObjective(handle.objectiveName)?.unregister()
                handle.lines.clear()
            }
            null
        }

        fun applyLine(handle: ScoreboardHandle, index: Int, text: String) {
            val objective = handle.scoreboard.getObjective(handle.objectiveName) ?: return
            handle.lines[index]?.let { previous -> if (previous != text) handle.scoreboard.resetScores(previous) }
            handle.lines[index] = text
            val maxIndex = handle.lines.keys.maxOrNull() ?: index
            objective.getScore(text).score = maxIndex - index + 1
        }

        val type = TypeHandler("scoreboard")
            .method("setTitle") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val title = args.getOrNull(0)?.toString() ?: ""
                GlobalFunctions.runOnMain(plugin) { handle.scoreboard.getObjective(handle.objectiveName)?.displayName = title }
                null
            }
            .method("setLine") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val index = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setLine() expects a line index")
                val text = args.getOrNull(1)?.toString() ?: ""
                GlobalFunctions.runOnMain(plugin) { applyLine(handle, index, text) }
                null
            }
            .method("setScore") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val entry = args.getOrNull(0)?.toString() ?: throw RuntimeError("setScore() expects a line of text")
                val score = (args.getOrNull(1) as? Number)?.toInt() ?: 0
                GlobalFunctions.runOnMain(plugin) {
                    handle.scoreboard.getObjective(handle.objectiveName)?.getScore(entry)?.score = score
                    val existingIndex = handle.lines.entries.firstOrNull { it.value == entry }?.key
                    if (existingIndex != null) handle.lines[existingIndex] = entry
                }
                null
            }
            .method("removeScore") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val entry = args.getOrNull(0)?.toString() ?: return@method null
                GlobalFunctions.runOnMain(plugin) {
                    handle.scoreboard.resetScores(entry)
                    handle.lines.entries.firstOrNull { it.value == entry }?.key?.let { handle.lines.remove(it) }
                }
                null
            }
            .method("removeLine") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val index = (args.getOrNull(0) as? Number)?.toInt() ?: return@method null
                GlobalFunctions.runOnMain(plugin) {
                    handle.lines.remove(index)?.let { handle.scoreboard.resetScores(it) }
                }
                null
            }
            .method("show") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("show() expects a player")
                GlobalFunctions.runOnMain(plugin) { player.scoreboard = handle.scoreboard }
                null
            }
            .method("hide") { _, instance, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("hide() expects a player")
                val manager = Bukkit.getScoreboardManager()
                GlobalFunctions.runOnMain(plugin) { manager?.let { player.scoreboard = it.mainScoreboard } }
                null
            }
            .method("getScore") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val entry = args.getOrNull(0)?.toString() ?: return@method null
                handle.scoreboard.getObjective(handle.objectiveName)?.getScore(entry)?.score?.toLong()
            }
            .method("clear") { _, instance, _ ->
                val handle = instance as ScoreboardHandle
                GlobalFunctions.runOnMain(plugin) {
                    for (entry in handle.lines.values.toList()) handle.scoreboard.resetScores(entry)
                    handle.lines.clear()
                }
                null
            }
            .method("getLines") { _, instance, _ ->
                val handle = instance as ScoreboardHandle
                com.ltlang.runtime.LTArray(handle.lines.entries.sortedBy { it.key }.map { it.value as Any? }.toMutableList())
            }
            .method("getTitle") { _, instance, _ ->
                val handle = instance as ScoreboardHandle
                handle.scoreboard.getObjective(handle.objectiveName)?.displayName
            }
            .method("resetScore") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val entry = args.getOrNull(0)?.toString() ?: return@method null
                GlobalFunctions.runOnMain(plugin) { handle.scoreboard.resetScores(entry) }
                null
            }
            .method("getEntries") { _, instance, _ ->
                val handle = instance as ScoreboardHandle
                com.ltlang.runtime.LTArray(handle.scoreboard.entries.map { it as Any? }.toMutableList())
            }
        r.registerType(type)
    }

    private fun registerBossBar(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("createBossBar") { _, args ->
            val id = args.getOrNull(0)?.toString() ?: throw RuntimeError("createBossBar() expects an id")
            val title = args.getOrNull(1)?.toString() ?: ""
            val colorName = args.getOrNull(2)?.toString()?.uppercase() ?: "WHITE"
            val color = runCatching { BarColor.valueOf(colorName) }.getOrDefault(BarColor.WHITE)
            namedBossBars.remove(id)?.let { old -> old.removeAll(); bossBarIds.remove(old) }
            val bar = Bukkit.createBossBar(title, color, BarStyle.SOLID)
            namedBossBars[id] = bar
            bossBarIds[bar] = id
            WrappedObject("bossbar", bar)
        }
        r.registerGlobalFunction("getBossBar") { _, args ->
            val id = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            namedBossBars[id]?.let { WrappedObject("bossbar", it) }
        }
        r.registerGlobalFunction("removeBossBar") { _, args ->
            val id = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            namedBossBars.remove(id)?.let { it.removeAll(); bossBarIds.remove(it) }
            null
        }

        val type = TypeHandler("bossbar")
            .property("id") { _, instance -> bossBarIds[instance as BossBar] }
            .method("setTitle") { _, instance, args -> (instance as BossBar).setTitle(args.getOrNull(0)?.toString() ?: ""); null }
            .method("setProgress") { _, instance, args ->
                val progress = (args.getOrNull(0) as? Number)?.toDouble() ?: 1.0
                (instance as BossBar).progress = progress.coerceIn(0.0, 1.0)
                null
            }
            .method("setColor") { _, instance, args ->
                val color = runCatching { BarColor.valueOf(args.getOrNull(0)?.toString()?.uppercase() ?: "") }.getOrNull()
                    ?: return@method null
                (instance as BossBar).color = color
                null
            }
            .method("addPlayer") { _, instance, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: return@method null
                (instance as BossBar).addPlayer(player)
                null
            }
            .method("removePlayer") { _, instance, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: return@method null
                (instance as BossBar).removePlayer(player)
                null
            }
            .method("show") { _, instance, _ -> (instance as BossBar).isVisible = true; null }
            .method("hide") { _, instance, _ -> (instance as BossBar).isVisible = false; null }
        r.registerType(type)
    }

    private fun registerTabList(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("setTabHeader") { _, args ->
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("setTabHeader() expects a player")
            val header = args.getOrNull(1)?.toString() ?: ""
            val footer = args.getOrNull(2)?.toString() ?: ""
            GlobalFunctions.runOnMain(plugin) {
                player.sendPlayerListHeaderAndFooter(
                    net.kyori.adventure.text.Component.text(header),
                    net.kyori.adventure.text.Component.text(footer)
                )
            }
            null
        }
        r.registerGlobalFunction("setTabListName") { _, args ->
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("setTabListName() expects a player")
            val name = args.getOrNull(1)?.toString() ?: ""
            GlobalFunctions.runOnMain(plugin) { player.setPlayerListName(name )}
            null
        }
    }
}
