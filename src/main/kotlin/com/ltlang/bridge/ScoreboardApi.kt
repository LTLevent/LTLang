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

/**
 * Implements ScoreboardAPI (sidebar scoreboards), BossBarAPI (persistent,
 * named boss bars reachable by id) and TabListAPI (player-list header and
 * footer).
 */
object ScoreboardApi {

    private class ScoreboardHandle(val scoreboard: Scoreboard, val objectiveName: String)
    private val namedBossBars = HashMap<String, BossBar>()

    fun register(plugin: LTLangPlugin) {
        registerScoreboard(plugin)
        registerBossBar(plugin)
        registerTabList(plugin)
    }

    // ---- ScoreboardAPI ----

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

        val type = TypeHandler("scoreboard")
            .method("setTitle") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val title = args.getOrNull(0)?.toString() ?: ""
                GlobalFunctions.runOnMain(plugin) { handle.scoreboard.getObjective(handle.objectiveName)?.displayName = title }
                null
            }
            .method("setScore") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val entry = args.getOrNull(0)?.toString() ?: throw RuntimeError("setScore() expects a line of text")
                val score = (args.getOrNull(1) as? Number)?.toInt() ?: 0
                GlobalFunctions.runOnMain(plugin) { handle.scoreboard.getObjective(handle.objectiveName)?.getScore(entry)?.score = score }
                null
            }
            .method("removeScore") { _, instance, args ->
                val handle = instance as ScoreboardHandle
                val entry = args.getOrNull(0)?.toString() ?: return@method null
                GlobalFunctions.runOnMain(plugin) { handle.scoreboard.resetScores(entry) }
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
        r.registerType(type)
    }

    // ---- BossBarAPI ----

    private fun registerBossBar(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("createBossBar") { _, args ->
            val id = args.getOrNull(0)?.toString() ?: throw RuntimeError("createBossBar() expects an id")
            val title = args.getOrNull(1)?.toString() ?: ""
            val colorName = args.getOrNull(2)?.toString()?.uppercase() ?: "WHITE"
            val color = runCatching { BarColor.valueOf(colorName) }.getOrDefault(BarColor.WHITE)
            val bar = Bukkit.createBossBar(title, color, BarStyle.SOLID)
            namedBossBars[id] = bar
            WrappedObject("bossbar", bar)
        }
        r.registerGlobalFunction("getBossBar") { _, args ->
            val id = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            namedBossBars[id]?.let { WrappedObject("bossbar", it) }
        }
        r.registerGlobalFunction("removeBossBar") { _, args ->
            val id = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            namedBossBars.remove(id)?.removeAll()
            null
        }

        val type = TypeHandler("bossbar")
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

    // ---- TabListAPI ----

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
            GlobalFunctions.runOnMain(plugin) { player.setPlayerListName(name) }
            null
        }
    }
}
