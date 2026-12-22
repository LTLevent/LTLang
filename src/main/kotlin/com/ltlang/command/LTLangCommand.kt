package com.ltlang.command

import com.ltlang.LTLangPlugin
import org.bukkit.ChatColor
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter

class LTLangCommand(private val plugin: LTLangPlugin) : CommandExecutor, TabCompleter {
    private val prefix = "${ChatColor.DARK_AQUA}[LTLang] ${ChatColor.GRAY}"
    private val uptimeStart = System.currentTimeMillis()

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
                "list", "scripts" -> {
                    val names = plugin.scriptManager.loadedNames()
                    val disabled = plugin.scriptManager.disabledNames()
                    sender.sendMessage(prefix + "Loaded scripts (${names.size}): ${names.joinToString(", ").ifEmpty { "none" }}")
                    sender.sendMessage(prefix + "Disabled scripts (${disabled.size}): ${disabled.joinToString(", ").ifEmpty { "none" }}")
                    val files = plugin.fileManager.listScripts().map { plugin.fileManager.relativeName(it) }
                    sender.sendMessage(prefix + "Available script files (${files.size}): ${files.joinToString(", ").ifEmpty { "none" }}")
                }
                "reload", "reloadall" -> {
                    if (args[0].equals("reloadall", true)) {
                        val result = plugin.scriptManager.reloadAll()
                        sender.sendMessage(prefix + "Reload complete: ${result.loaded} loaded, ${result.failed} failed.")
                        if (result.failed > 0) plugin.scriptManager.lastErrorReport?.let { sendErrorReport(sender, it) }
                    } else if (args.size >= 2) {
                        val ok = plugin.scriptManager.reload(args[1])
                        if (ok) {
                            sender.sendMessage(prefix + "Reloaded '${args[1]}'.")
                        } else {
                            sender.sendMessage(prefix + ChatColor.RED + "Could not reload '${args[1]}'.")
                            val report = plugin.scriptManager.lastErrorReport
                            if (report != null) sendErrorReport(sender, report)
                            else sender.sendMessage(prefix + ChatColor.RED + (plugin.scriptManager.lastError ?: "check the console"))
                        }
                    } else {
                        val result = plugin.scriptManager.reloadAll()
                        sender.sendMessage(prefix + "Reload complete: ${result.loaded} loaded, ${result.failed} failed.")
                        if (result.failed > 0) plugin.scriptManager.lastErrorReport?.let { sendErrorReport(sender, it) }
                    }
                }
                "load" -> {
                    if (args.size < 2) {
                        sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang load <file>")
                    } else {
                        val ok = plugin.scriptManager.load(args[1])
                        if (ok) {
                            sender.sendMessage(prefix + "Loaded '${args[1]}'.")
                        } else {
                            sender.sendMessage(prefix + ChatColor.RED + "Could not load '${args[1]}'.")
                            val report = plugin.scriptManager.lastErrorReport
                            if (report != null) sendErrorReport(sender, report)
                            else sender.sendMessage(prefix + ChatColor.RED + (plugin.scriptManager.lastError ?: "check the file and console"))
                        }
                    }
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
                    if (args.size < 2) {
                        sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang enable <file>")
                    } else {
                        val ok = plugin.scriptManager.enable(args[1])
                        if (ok) {
                            sender.sendMessage(prefix + "Enabled '${args[1]}'.")
                        } else {
                            sender.sendMessage(prefix + ChatColor.RED + "Could not enable '${args[1]}'.")
                            val report = plugin.scriptManager.lastErrorReport
                            if (report != null) sendErrorReport(sender, report)
                            else sender.sendMessage(prefix + ChatColor.RED + (plugin.scriptManager.lastError ?: "check the console"))
                        }
                    }
                }
                "stop" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang stop <file>")
                    else sender.sendMessage(prefix + if (plugin.scriptManager.stopScript(args[1])) "Requested stop for any running handlers of '${args[1]}'." else ChatColor.RED.toString() + "Script is not loaded.")
                }
                "resume" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang resume <file>")
                    else sender.sendMessage(prefix + if (plugin.scriptManager.resumeScript(args[1])) "Resumed '${args[1]}'." else ChatColor.RED.toString() + "Script is not loaded.")
                }
                "tasks" -> {
                    val filterName = args.getOrNull(1)
                    val tasks = plugin.scheduler.listTasks(filterName)
                    if (tasks.isEmpty()) {
                        sender.sendMessage(prefix + "No scheduled tasks" + (if (filterName != null) " for '$filterName'." else "."))
                    } else {
                        sender.sendMessage(prefix + "Scheduled tasks (${tasks.size}):")
                        for (task in tasks) {
                            sender.sendMessage(
                                "${ChatColor.GRAY} #${task.id} [${task.scriptName}] ${task.callbackName} - " +
                                "${task.kind.name.lowercase()} - ${task.status.name.lowercase()} - runs: ${task.runCount}" +
                                (task.lastError?.let { " - error: $it" } ?: "")
                            )
                        }
                    }
                }
                "compile", "check", "validate" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang ${args[0]} <file>")
                    else com.ltlang.command.DevToolsCommands.compile(plugin, sender, args[1])
                }
                "ast", "dump" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang ast <file>")
                    else com.ltlang.command.DevToolsCommands.ast(plugin, sender, args[1])
                }
                "docs" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang docs <file>")
                    else com.ltlang.command.DevToolsCommands.docs(plugin, sender, args[1])
                }
                "inspect" -> {
                    if (args.size < 2) sender.sendMessage(prefix + ChatColor.RED + "Usage: /ltlang inspect <file>")
                    else com.ltlang.command.DevToolsCommands.inspect(plugin, sender, args[1])
                }
                "events" -> {
                    val definitions = com.ltlang.api.LTLangRegistry.allEvents().sortedBy { it.name }
                    sender.sendMessage(prefix + "Registered events (${definitions.size}):")
                    for (event in definitions) {
                        val params = event.params.joinToString(", ") { "${it.name}: ${it.typeName}" }
                        sender.sendMessage("${ChatColor.GRAY} ${event.name}($params)${if (event.cancellable) " [cancellable]" else ""}")
                    }
                    val handlers = plugin.scriptManager.snapshot().flatMap { item -> item.handlers.map { item.name to it } }
                    sender.sendMessage(prefix + "Loaded script handlers (${handlers.size}):")
                    for ((scriptName, handler) in handlers) sender.sendMessage("${ChatColor.GRAY} $scriptName -> ${handler.eventName} [${handler.priority}]")
                }
                "profiler" -> {
                    val runtime = Runtime.getRuntime()
                    val used = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
                    val total = runtime.totalMemory() / (1024 * 1024)
                    val tasks = plugin.scheduler.listTasks()
                    val scripts = plugin.scriptManager.snapshot()
                    sender.sendMessage(prefix + "Runtime snapshot (not a CPU sampling profiler):")
                    sender.sendMessage("${ChatColor.GRAY} JVM memory: ${used} MiB used / ${total} MiB committed / ${runtime.maxMemory() / (1024 * 1024)} MiB max")
                    sender.sendMessage("${ChatColor.GRAY} Scripts: ${scripts.size} | Tasks: ${tasks.size} | Events: ${com.ltlang.api.LTLangRegistry.registeredEventCount()} | Types: ${com.ltlang.api.LTLangRegistry.registeredTypeCount()} | Functions: ${com.ltlang.api.LTLangRegistry.allGlobalFunctionNames().size}")
                }
                "modules" -> {
                    val imports = plugin.scriptManager.snapshot().flatMap { item ->
                        item.script.statements.filterIsInstance<com.ltlang.ast.ImportStmt>().map { item.name to it }
                    }
                    sender.sendMessage(prefix + "Declared imports (${imports.size}):")
                    if (imports.isEmpty()) sender.sendMessage("${ChatColor.GRAY} none")
                    for ((scriptName, imported) in imports) {
                        sender.sendMessage("${ChatColor.GRAY} $scriptName -> ${imported.moduleName}" +
                            (imported.alias?.let { " as $it" } ?: "") +
                            (imported.names?.let { " (${it.joinToString(", ")})" } ?: ""))
                    }
                }
                "uptime" -> {
                    val millis = System.currentTimeMillis() - uptimeStart
                    val seconds = millis / 1000
                    sender.sendMessage(prefix + "Server uptime: ${seconds / 3600}h ${(seconds % 3600) / 60}m ${seconds % 60}s")
                }
                "memory" -> {
                    val runtime = Runtime.getRuntime()
                    val used = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
                    val max = runtime.maxMemory() / (1024 * 1024)
                    sender.sendMessage(prefix + "Memory: ${used} MiB used / ${max} MiB max")
                }
                "players" -> {
                    val online = org.bukkit.Bukkit.getOnlinePlayers()
                    sender.sendMessage(prefix + "Online players (${online.size}/${org.bukkit.Bukkit.getMaxPlayers()}): " + online.joinToString(", ") { it.name }.ifEmpty { "none" })
                }
                "tps" -> {
                    val tps = runCatching { org.bukkit.Bukkit.getTPS()[0] }.getOrDefault(20.0)
                    sender.sendMessage(prefix + "TPS: ${"%.2f".format(tps)}")
                }
                "worlds" -> {
                    val worlds = org.bukkit.Bukkit.getWorlds()
                    sender.sendMessage(prefix + "Worlds (${worlds.size}):")
                    for (world in worlds) {
                        sender.sendMessage("${ChatColor.GRAY} ${world.name} - players: ${world.players.size} - entities: ${world.entities.size}")
                    }
                }
                else -> help(sender)
            }
        } catch (e: Exception) {
            plugin.ltLogger.error("Unexpected error handling '/ltlang ${args.joinToString(" ")}': ${e.message}", e)
            sender.sendMessage(prefix + ChatColor.RED + "An unexpected error occurred. Check the console for details.")
        }
        return true
    }

    private fun sendErrorReport(sender: CommandSender, report: com.ltlang.logging.ScriptErrorFormatter.Report) {
        val isConsole = sender !is org.bukkit.entity.Player
        val lines = if (isConsole) report.plainLines() else report.coloredLines()
        for (line in lines) sender.sendMessage(line)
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
        sender.sendMessage("${ChatColor.GRAY}/ltlang info | version | list | scripts")
        sender.sendMessage("${ChatColor.GRAY}/ltlang events | modules | inspect <file> | profiler")
        sender.sendMessage("${ChatColor.GRAY}/ltlang reload [file]")
        sender.sendMessage("${ChatColor.GRAY}/ltlang load <file> | unload <file>")
        sender.sendMessage("${ChatColor.GRAY}/ltlang disable <file> | enable <file>")
        sender.sendMessage("${ChatColor.GRAY}/ltlang stop <file> | resume <file>")
        sender.sendMessage("${ChatColor.GRAY}/ltlang tasks [file]")
        sender.sendMessage("${ChatColor.GRAY}/ltlang compile/check/validate <file>")
        sender.sendMessage("${ChatColor.GRAY}/ltlang ast/dump <file> | inspect <file> | docs <file>")
        sender.sendMessage("${ChatColor.GRAY}/ltlang uptime | memory | players | tps | worlds")
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String> {
        if (!sender.hasPermission("ltlang.admin")) return emptyList()
        if (args.size == 1) return listOf("info", "reload", "reloadall", "load", "unload", "disable", "enable", "stop", "resume", "tasks", "list", "scripts", "version", "help", "compile", "check", "validate", "ast", "dump", "inspect", "docs", "events", "modules", "profiler", "uptime", "memory", "players", "tps", "worlds").filter { it.startsWith(args[0], true) }
        if (args.size == 2 && args[0].lowercase() in setOf("reload", "load", "unload", "disable", "enable", "stop", "resume", "tasks", "compile", "check", "validate", "ast", "dump", "inspect", "docs")) {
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
