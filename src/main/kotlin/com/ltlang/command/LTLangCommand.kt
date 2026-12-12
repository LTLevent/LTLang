package com.ltlang.command

import com.ltlang.LTLangPlugin
import org.bukkit.ChatColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter

class LTLangCommand(private val plugin: LTLangPlugin) : CommandExecutor, TabCompleter {
    private val prefix = "${ChatColor.DARK_AQUA}[LTLang] ${ChatColor.GRAY}"

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!sender.hasPermission("ltlang.admin")) {
            sender.sendMessage(prefix + ChatColor.RED + "You don't have permission.")
            return true
        }
        try {
            if (args.isEmpty()) return info(sender)
            when (args[0].lowercase()) {
                "info" -> info(sender)
                "version" -> sender.sendMessage(prefix + "Version: ${plugin.description.version}")
                "help" -> help(sender)
                "list" -> {
                    val names = plugin.scriptManager.loadedNames()
                    sender.sendMessage(prefix + "Loaded scripts (${names.size}): ${names.joinToString(", ").ifEmpty { "none" }}")
                    val disabled = plugin.scriptManager.disabledNames()
                    if (disabled.isNotEmpty()) sender.sendMessage(prefix + "Disabled: ${disabled.joinToString(", ")}")
                }
                "reload" -> {
                    if (args.size >= 2) {
                        val ok = plugin.scriptManager.reload(args[1])
                        sender.sendMessage(prefix + if (ok) "Reloaded '${args[1]}'." else ChatColor.RED.toString() + "Could not reload '${args[1]}': ${plugin.scriptManager.lastError ?: "check the console"}.")
                    } else {
                        val result = plugin.scriptManager.reloadAll()
                        sender.sendMessage(prefix + "Reload complete: ${result.loaded} loaded, ${result.failed} failed.")
                    }
                }
                "load" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang load <file>")
                    else sender.sendMessage(prefix + if (plugin.scriptManager.load(args[1])) "Loaded '${args[1]}'." else ChatColor.RED.toString() + "Could not load '${args[1]}': ${plugin.scriptManager.lastError ?: "check the file and console"}.")
                }
                "unload" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang unload <file>")
                    else sender.sendMessage(prefix + if (plugin.scriptManager.unload(args[1])) "Unloaded '${args[1]}'." else ChatColor.RED.toString() + "Script is not loaded or file was not found.")
                }
                "disable" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang disable <file>")
                    else sender.sendMessage(prefix + if (plugin.scriptManager.disable(args[1])) "Disabled '${args[1]}'." else ChatColor.RED.toString() + "Script file was not found.")
                }
                "enable" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang enable <file>")
                    else sender.sendMessage(prefix + if (plugin.scriptManager.enable(args[1])) "Enabled '${args[1]}'." else ChatColor.RED.toString() + "Could not enable '${args[1]}': ${plugin.scriptManager.lastError ?: "check the console"}.")
                }
                else -> help(sender)
            }
        } catch (e: Exception) {
            plugin.ltLogger.error("Unexpected error handling '/ltlang ${args.joinToString(" ")}': ${e.message}", e)
            sender.sendMessage(prefix + ChatColor.RED + "An unexpected error occurred. Check the console for details.")
        }
        return true
    }

    private fun info(sender: CommandSender): Boolean {
        sender.sendMessage("${ChatColor.AQUA}LTLang ${plugin.description.version}")
        sender.sendMessage("${ChatColor.GRAY}Paper scripting engine | Kotlin runtime")
        sender.sendMessage("${ChatColor.GRAY}Loaded: ${plugin.scriptManager.loadedNames().size} | Disabled: ${plugin.scriptManager.disabledNames().size}")
        sender.sendMessage("${ChatColor.GRAY}Scripts: plugins/LTLang/scripts/")
        return true
    }

    private fun help(sender: CommandSender) {
        sender.sendMessage("${ChatColor.AQUA}LTLang commands")
        sender.sendMessage("${ChatColor.GRAY}/ltlang info | version | list")
        sender.sendMessage("${ChatColor.GRAY}/ltlang reload [file]")
        sender.sendMessage("${ChatColor.GRAY}/ltlang load <file> | unload <file>")
        sender.sendMessage("${ChatColor.GRAY}/ltlang disable <file> | enable <file>")
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String> {
        if (!sender.hasPermission("ltlang.admin")) return emptyList()
        if (args.size == 1) return listOf("info", "reload", "load", "unload", "disable", "enable", "list", "version", "help").filter { it.startsWith(args[0], true) }
        if (args.size == 2 && args[0].lowercase() in setOf("reload", "load", "unload", "disable", "enable")) {
            return try {
                val names = plugin.fileManager.listScripts().map { plugin.fileManager.relativeName(it).removeSuffix(".ltl") }
                names.filter { it.startsWith(args[1], true) }
            } catch (e: Exception) {
                plugin.ltLogger.error("Unexpected error completing '/ltlang ${args[0]}': ${e.message}", e)
                emptyList()
            }
        }
        return emptyList()
    }
}
