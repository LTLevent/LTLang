package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.ExecutionContext
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import com.ltlang.runtime.ScriptStoppedException
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.command.PluginCommand
import org.bukkit.entity.Player
import org.bukkit.event.player.PlayerCommandPreprocessEvent

object CommandApi {

    private class RegisteredCommand(
        val name: String,
        var description: String = "",
        var usage: String = "/$name",
        var aliases: MutableList<String> = mutableListOf(),
        var permission: String? = null,
        var playerOnly: Boolean = false,
        var consoleAllowed: Boolean = true,
        var cooldownSeconds: Int = 0,
        var handlerFunctionName: String? = null,
        var tabCompleterFunctionName: String? = null,
        val arguments: MutableList<ArgumentSpec> = mutableListOf(),
        val options: MutableList<OptionSpec> = mutableListOf(),
        val subcommands: MutableList<SubcommandSpec> = mutableListOf(),
        val isSlash: Boolean = false,
        val lastUsed: MutableMap<String, Long> = HashMap(),
        var bukkitCommand: Command? = null
    )

    private class ArgumentSpec(val name: String, val type: String)
    private class OptionSpec(val name: String, val type: String, val required: Boolean)
    private class SubcommandSpec(val name: String, val description: String)

    private val commands = LinkedHashMap<String, RegisteredCommand>()

    fun register(plugin: LTLangPlugin) {
        registerCommandEvent(plugin)
        registerCommandApi(plugin)
        registerSlashCommandApi(plugin)
    }

    private fun registerCommandEvent(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        r.registerEvent(
            EventDefinition(
                "on_command",
                listOf(
                    EventParamSpec("player", "player") { raw -> (raw as PlayerCommandPreprocessEvent).player },
                    EventParamSpec("command", "command") { raw -> commandObject(raw as PlayerCommandPreprocessEvent) },
                    EventParamSpec("message", "string") { raw -> (raw as PlayerCommandPreprocessEvent).message },
                    EventParamSpec("label", "string") { raw -> (raw as PlayerCommandPreprocessEvent).message.removePrefix("/").substringBefore(" ") },
                    EventParamSpec("arguments", "array") { raw -> LTArray((raw as PlayerCommandPreprocessEvent).message.removePrefix("/").split(" ").drop(1).toMutableList<Any?>()) },
                    EventParamSpec("recipients", "array") { raw -> LTArray((raw as PlayerCommandPreprocessEvent).recipients.toMutableList<Any?>()) }
                ),
                true,
                PlayerCommandPreprocessEvent::class.java
            )
        ) { raw -> (raw as PlayerCommandPreprocessEvent).isCancelled = true }

        val type = TypeHandler("command")
            .property("label") { _, instance -> (instance as CommandInvocation).label }
            .property("arguments") { _, instance -> LTArray((instance as CommandInvocation).args.toMutableList<Any?>()) }
            .property("fullText") { _, instance -> (instance as CommandInvocation).fullText }
            .property("sender") { _, instance -> (instance as CommandInvocation).sender }
            .method("getLabel") { _, instance, _ -> (instance as CommandInvocation).label }
            .method("getArguments") { _, instance, _ -> LTArray((instance as CommandInvocation).args.toMutableList<Any?>()) }
            .method("getArgument") { _, instance, args ->
                val index = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("getArgument() expects an index")
                (instance as CommandInvocation).args.getOrNull(index)
            }
            .method("getFullText") { _, instance, _ -> (instance as CommandInvocation).fullText }
            .method("getSender") { _, instance, _ -> (instance as CommandInvocation).sender }
        r.registerType(type)
    }

    private class CommandInvocation(val label: String, val args: List<String>, val fullText: String, val sender: Any?)

    private fun commandObject(event: PlayerCommandPreprocessEvent): WrappedObject {
        val full = event.message.removePrefix("/")
        val parts = full.split(" ")
        val label = parts.firstOrNull() ?: ""
        val args = if (parts.size > 1) parts.drop(1) else emptyList()
        return WrappedObject("command", CommandInvocation(label, args, full, event.player))
    }

    private fun commandObject(label: String, args: Array<out String>, sender: CommandSender): WrappedObject {
        val fullText = (listOf(label) + args.toList()).joinToString(" ")
        return WrappedObject("command", CommandInvocation(label, args.toList(), fullText, sender as? Player ?: sender))
    }

    private fun registerCommandApi(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("registerCommand") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: throw RuntimeError("registerCommand() expects a command name")
            val handler = args.getOrNull(1)?.toString() ?: throw RuntimeError("registerCommand() expects a handler function name")
            val cmd = RegisteredCommand(name, handlerFunctionName = handler)
            commands[name] = cmd
            GlobalFunctions.runOnMain(plugin) { bindToCommandMap(plugin, cmd) }
            null
        }
        r.registerGlobalFunction("unregisterCommand") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            unregister(plugin, name)
            null
        }
        r.registerGlobalFunction("getCommand") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            commands[name]?.let { WrappedObject("registeredcommand", it) }
        }
        r.registerGlobalFunction("getCommands") { _, _ ->
            LTArray(commands.values.map { WrappedObject("registeredcommand", it) as Any? }.toMutableList())
        }
        r.registerGlobalFunction("executeCommand") { _, args ->
            val sender = args.getOrNull(0)
            val commandLine = args.getOrNull(1)?.toString() ?: throw RuntimeError("executeCommand() expects a command string")
            val bukkitSender: CommandSender = GlobalFunctions.resolvePlayer(sender) ?: Bukkit.getConsoleSender()
            var result = false
            GlobalFunctions.runOnMain(plugin) { result = Bukkit.dispatchCommand(bukkitSender, commandLine) }
            result
        }
        r.registerGlobalFunction("commandExists") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction false
            commands.containsKey(name)
        }
        r.registerGlobalFunction("getCommandCount") { _, _ -> commands.size.toLong() }
        r.registerGlobalFunction("getCommandNames") { _, _ ->
            LTArray(commands.keys.map { it as Any? }.toMutableList())
        }

        val type = TypeHandler("registeredcommand")
            .property("name") { _, instance -> (instance as RegisteredCommand).name }
            .method("setPermission") { _, instance, args ->
                (instance as RegisteredCommand).permission = args.getOrNull(0)?.toString()
                rebind(plugin, instance)
                null
            }
            .method("setDescription") { _, instance, args ->
                (instance as RegisteredCommand).description = args.getOrNull(0)?.toString() ?: ""
                rebind(plugin, instance)
                null
            }
            .method("setAliases") { _, instance, args ->
                val aliases = (args.getOrNull(0) as? LTArray)?.items?.map { it.toString() } ?: emptyList()
                (instance as RegisteredCommand).aliases = aliases.toMutableList()
                rebind(plugin, instance)
                null
            }
            .method("setUsage") { _, instance, args ->
                (instance as RegisteredCommand).usage = args.getOrNull(0)?.toString() ?: "/${instance.name}"
                rebind(plugin, instance)
                null
            }
            .method("setTabCompleter") { _, instance, args ->
                (instance as RegisteredCommand).tabCompleterFunctionName = args.getOrNull(0)?.toString()
                rebind(plugin, instance)
                null
            }
            .method("getDescription") { _, instance, _ -> (instance as RegisteredCommand).description }
            .method("getUsage") { _, instance, _ -> (instance as RegisteredCommand).usage }
            .method("getAliases") { _, instance, _ -> LTArray((instance as RegisteredCommand).aliases.toMutableList<Any?>()) }
        r.registerType(type)
    }

    private fun registerSlashCommandApi(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("registerSlashCommand") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: throw RuntimeError("registerSlashCommand() expects a command name")
            val description = args.getOrNull(1)?.toString() ?: ""
            val handler = args.getOrNull(2)?.toString() ?: throw RuntimeError("registerSlashCommand() expects a handler function name")
            val cmd = RegisteredCommand(name, description = description, handlerFunctionName = handler, isSlash = true)
            commands[name] = cmd
            GlobalFunctions.runOnMain(plugin) { bindToCommandMap(plugin, cmd) }
            ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, "on_slash_command", mapOf("name" to name))
            null
        }
        r.registerGlobalFunction("unregisterSlashCommand") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            unregister(plugin, name)
            null
        }
        r.registerGlobalFunction("getSlashCommand") { _, args ->
            val name = args.getOrNull(0)?.toString() ?: return@registerGlobalFunction null
            commands[name]?.takeIf { it.isSlash }?.let { WrappedObject("registeredcommand", it) }
        }
        r.registerGlobalFunction("getSlashCommands") { _, _ ->
            LTArray(commands.values.filter { it.isSlash }.map { WrappedObject("registeredcommand", it) as Any? }.toMutableList())
        }
        r.registerGlobalFunction("reloadSlashCommands") { _, _ ->
            GlobalFunctions.runOnMain(plugin) { for (cmd in commands.values) bindToCommandMap(plugin, cmd) }
            null
        }

        r.registerGlobalFunction("setSlashCommandPermission") { _, args ->
            withCommand(args, 0) { it.permission = args.getOrNull(1)?.toString() }
            null
        }
        r.registerGlobalFunction("addSlashCommandPermission") { _, args ->

            withCommand(args, 0) { it.permission = args.getOrNull(1)?.toString() }
            null
        }
        r.registerGlobalFunction("setSlashCommandAliases") { _, args ->
            val aliases = (args.getOrNull(1) as? LTArray)?.items?.map { it.toString() } ?: emptyList()
            withCommand(args, 0) { it.aliases = aliases.toMutableList(); rebind(plugin, it) }
            null
        }
        r.registerGlobalFunction("setSlashCommandDescription") { _, args ->
            withCommand(args, 0) { it.description = args.getOrNull(1)?.toString() ?: "" }
            null
        }
        r.registerGlobalFunction("setSlashCommandUsage") { _, args ->
            withCommand(args, 0) { it.usage = args.getOrNull(1)?.toString() ?: "/${it.name}" }
            null
        }
        r.registerGlobalFunction("setSlashCommandCooldown") { _, args ->
            val seconds = (args.getOrNull(1) as? Number)?.toInt() ?: 0
            withCommand(args, 0) { it.cooldownSeconds = seconds }
            null
        }
        r.registerGlobalFunction("setSlashCommandPlayerOnly") { _, args ->
            val value = (args.getOrNull(1) as? Boolean) ?: true
            withCommand(args, 0) { it.playerOnly = value }
            null
        }
        r.registerGlobalFunction("setSlashCommandConsoleAllowed") { _, args ->
            val value = (args.getOrNull(1) as? Boolean) ?: true
            withCommand(args, 0) { it.consoleAllowed = value }
            null
        }

        r.registerGlobalFunction("addSlashCommandArgument") { _, args ->
            val argName = args.getOrNull(1)?.toString() ?: throw RuntimeError("addSlashCommandArgument() expects an argument name")
            val type = args.getOrNull(2)?.toString() ?: "string"
            withCommand(args, 0) { it.arguments.add(ArgumentSpec(argName, type)) }
            null
        }
        r.registerGlobalFunction("addSlashCommandOption") { _, args ->
            val optionName = args.getOrNull(1)?.toString() ?: throw RuntimeError("addSlashCommandOption() expects an option name")
            val type = args.getOrNull(2)?.toString() ?: "string"
            val required = (args.getOrNull(3) as? Boolean) ?: false
            withCommand(args, 0) { it.options.add(OptionSpec(optionName, type, required)) }
            null
        }
        r.registerGlobalFunction("addSlashCommandSubcommand") { _, args ->
            val subName = args.getOrNull(1)?.toString() ?: throw RuntimeError("addSlashCommandSubcommand() expects a subcommand name")
            val description = args.getOrNull(2)?.toString() ?: ""
            withCommand(args, 0) { it.subcommands.add(SubcommandSpec(subName, description)) }
            null
        }
        r.registerGlobalFunction("getSlashCommandArguments") { _, args ->
            val cmd = commandNamed(args, 0) ?: return@registerGlobalFunction LTArray()
            LTArray(cmd.arguments.map { it.name as Any? }.toMutableList())
        }
        r.registerGlobalFunction("getSlashCommandOptions") { _, args ->
            val cmd = commandNamed(args, 0) ?: return@registerGlobalFunction LTArray()
            LTArray(cmd.options.map { it.name as Any? }.toMutableList())
        }

        r.registerGlobalFunction("suggestSlashCommand") { _, args ->
            val suggestions = (args.getOrNull(1) as? LTArray)?.items?.map { it.toString() } ?: emptyList()
            withCommand(args, 0) {

                it.bukkitCommand?.let { bc -> (bc as? ScriptCommand)?.staticSuggestions = suggestions }
            }
            null
        }
        r.registerGlobalFunction("setSlashCommandTabCompleter") { _, args ->
            val handler = args.getOrNull(1)?.toString()
            withCommand(args, 0) { it.tabCompleterFunctionName = handler; rebind(plugin, it) }
            null
        }
        r.registerGlobalFunction("executeSlashCommand") { _, args ->
            val sender = args.getOrNull(0)
            val commandLine = args.getOrNull(1)?.toString() ?: throw RuntimeError("executeSlashCommand() expects a command string")
            val bukkitSender: CommandSender = GlobalFunctions.resolvePlayer(sender) ?: Bukkit.getConsoleSender()
            var result = false
            GlobalFunctions.runOnMain(plugin) { result = Bukkit.dispatchCommand(bukkitSender, commandLine) }
            result
        }
    }

    private fun withCommand(args: List<Any?>, index: Int, block: (RegisteredCommand) -> Unit) {
        val cmd = commandNamed(args, index) ?: throw RuntimeError("Unknown command '${args.getOrNull(index)}'")
        block(cmd)
    }

    private fun commandNamed(args: List<Any?>, index: Int): RegisteredCommand? {
        val name = args.getOrNull(index)?.toString() ?: return null
        return commands[name]
    }

    private fun rebind(plugin: LTLangPlugin, cmd: RegisteredCommand) {
        GlobalFunctions.runOnMain(plugin) { bindToCommandMap(plugin, cmd) }
    }

    private fun unregister(plugin: LTLangPlugin, name: String) {
        val cmd = commands.remove(name) ?: return
        GlobalFunctions.runOnMain(plugin) {
            cmd.bukkitCommand?.unregister(commandMap(plugin))
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun commandMap(plugin: LTLangPlugin): org.bukkit.command.CommandMap {
        val field = Bukkit.getServer().javaClass.getDeclaredField("commandMap")
        field.isAccessible = true
        return field.get(Bukkit.getServer()) as org.bukkit.command.CommandMap
    }

    private fun bindToCommandMap(plugin: LTLangPlugin, cmd: RegisteredCommand) {
        cmd.bukkitCommand?.unregister(commandMap(plugin))
        val bukkitCommand = ScriptCommand(plugin, cmd)
        bukkitCommand.description = cmd.description
        bukkitCommand.usage = cmd.usage
        bukkitCommand.aliases = cmd.aliases
        cmd.permission?.let { bukkitCommand.permission = it }
        cmd.bukkitCommand = bukkitCommand
        commandMap(plugin).register(plugin.name.lowercase(), bukkitCommand)
    }

    private class ScriptCommand(val plugin: LTLangPlugin, val spec: RegisteredCommand) :
        Command(spec.name), TabCompleter {

        var staticSuggestions: List<String>? = null

        override fun execute(sender: CommandSender, commandLabel: String, args: Array<out String>): Boolean {
            if (spec.playerOnly && sender !is Player) {
                sender.sendMessage("This command can only be used by players.")
                return true
            }
            if (!spec.consoleAllowed && sender !is Player) {
                sender.sendMessage("This command cannot be used from the console.")
                return true
            }
            if (spec.permission != null) {
                val allowed = sender.hasPermission(spec.permission!!)
                dispatchSlashEvent(plugin, "on_slash_command_permission_check", sender, commandLabel, args, mapOf("permission" to spec.permission, "allowed" to allowed))
                if (!allowed) {
                    sender.sendMessage("You don't have permission to use this command.")
                    return true
                }
            }
            if (spec.cooldownSeconds > 0 && sender is Player) {
                val now = System.currentTimeMillis() / 1000
                val last = spec.lastUsed[sender.name] ?: 0L
                val remaining = spec.cooldownSeconds - (now - last)
                if (remaining > 0) {
                    sender.sendMessage("Please wait ${remaining}s before using this command again.")
                    dispatchSlashEvent(plugin, "on_slash_command_cooldown", sender, commandLabel, args, mapOf("remainingSeconds" to remaining))
                    return true
                }
                spec.lastUsed[sender.name] = now
            }

            val handlerName = spec.handlerFunctionName
            if (handlerName == null) {
                dispatchSlashEvent(plugin, "on_slash_command_unknown", sender, commandLabel, args, emptyMap())
                return true
            }

            dispatchSlashEvent(plugin, "on_slash_command_preprocess", sender, commandLabel, args, emptyMap())

            if (spec.subcommands.isNotEmpty() && args.isNotEmpty()) {
                val subName = args[0]
                if (spec.subcommands.any { it.name == subName }) {
                    dispatchSlashEvent(plugin, "on_slash_command_subcommand", sender, commandLabel, args, mapOf("subcommand" to subName))
                }
            }
            for ((i, argSpec) in spec.arguments.withIndex()) {
                if (i < args.size) {
                    dispatchSlashEvent(plugin, "on_slash_command_argument", sender, commandLabel, args, mapOf("argument" to argSpec.name, "value" to args[i]))
                }
            }
            for (optionSpec in spec.options) {
                val match = args.firstOrNull { it.startsWith("--${optionSpec.name}") }
                if (match != null) {
                    val value = match.substringAfter("=", "")
                    dispatchSlashEvent(plugin, "on_slash_command_option", sender, commandLabel, args, mapOf("option" to optionSpec.name, "value" to value))
                } else if (optionSpec.required) {
                    sender.sendMessage("Missing required option: --${optionSpec.name}")
                    return true
                }
            }

            val commandObject = commandObject(commandLabel, args, sender)
            try {

                val result = callHandler(plugin, handlerName, sender, commandObject)
                if (result == false) {
                    dispatchSlashEvent(plugin, "on_slash_command_cancel", sender, commandLabel, args, emptyMap())
                } else {
                    dispatchSlashEvent(plugin, "on_slash_command_execute", sender, commandLabel, args, emptyMap())
                    if (spec.isSlash) dispatchSlashEvent(plugin, "on_slash_command_complete", sender, commandLabel, args, emptyMap())
                }
            } catch (e: RuntimeError) {
                plugin.ltLogger.error("Error in command handler '$handlerName': ${e.describe()}")
                sender.sendMessage("${org.bukkit.ChatColor.RED}An error occurred while running this command.")
                dispatchSlashEvent(plugin, "on_slash_command_error", sender, commandLabel, args, mapOf("error" to (e.message ?: "unknown error")))
            } catch (e: Exception) {
                plugin.ltLogger.error("Unexpected error in command handler '$handlerName': ${e.message}", e)
                sender.sendMessage("${org.bukkit.ChatColor.RED}An error occurred while running this command.")
                dispatchSlashEvent(plugin, "on_slash_command_error", sender, commandLabel, args, mapOf("error" to (e.message ?: "unexpected error")))
            }
            return true
        }

        override fun tabComplete(sender: CommandSender, alias: String, args: Array<out String>): List<String> {
            dispatchSlashEvent(plugin, "on_slash_command_tab_complete", sender, alias, args, emptyMap())
            staticSuggestions?.let {
                dispatchSlashEvent(plugin, "on_slash_command_suggest", sender, alias, args, mapOf("suggestions" to LTArray(it.toMutableList())))
                return it
            }
            val completerName = spec.tabCompleterFunctionName ?: return emptyList()
            val scriptManager = plugin.scriptManager
            for (script in scriptManager.snapshot()) {
                if (script.interpreter.hasUserFunction(completerName)) {
                    val guard = script.newGuard()
                    return try {
                        lateinit var context: ExecutionContext
                        context = ExecutionContext(
                            globalScope = script.globalScope,
                            userFunctionInvoker = { fnName, fnArgs -> script.interpreter.callUserFunction(fnName, fnArgs, context) },
                            valueInvoker = { callee, callArgs -> script.interpreter.callValue(callee, callArgs, context) },
                            guard = guard,
                            script = script,
                            scriptDirectory = script.interpreter.scriptDirectory
                        )
                        val result = script.interpreter.callUserFunction(
                            completerName,
                            listOf(GlobalFunctions.resolvePlayer(sender), LTArray(args.toMutableList())),
                            context
                        )
                        (result as? LTArray)?.items?.map { it.toString() } ?: emptyList()
                    } catch (e: RuntimeError) {
                        plugin.ltLogger.error("Error in tab completer '$completerName': ${e.withScriptName(script.name).describe()}")
                        emptyList()
                    } catch (e: Exception) {
                        plugin.ltLogger.error("Unexpected error in tab completer '$completerName': ${e.message}", e)
                        emptyList()
                    } finally {
                        script.releaseGuard(guard)
                    }
                }
            }
            return emptyList()
        }

        override fun onTabComplete(
            sender: CommandSender,
            command: Command,
            alias: String,
            args: Array<out String>
        ): MutableList<String> {
            return staticSuggestions?.toMutableList() ?: mutableListOf()
        }
}

    private fun callHandler(plugin: LTLangPlugin, handlerName: String, sender: CommandSender, commandObject: WrappedObject): Any? {
        val scriptManager = plugin.scriptManager
        for (script in scriptManager.snapshot()) {
            if (script.interpreter.hasUserFunction(handlerName)) {
                val guard = script.newGuard()
                try {
                    lateinit var context: ExecutionContext
                    context = ExecutionContext(
                        globalScope = script.globalScope,
                        userFunctionInvoker = { fnName, fnArgs -> script.interpreter.callUserFunction(fnName, fnArgs, context) },
                        valueInvoker = { callee, callArgs -> script.interpreter.callValue(callee, callArgs, context) },
                        guard = guard,
                        script = script,
                        scriptDirectory = script.interpreter.scriptDirectory
                    )
                    return script.interpreter.callUserFunction(
                        handlerName,
                        listOf(GlobalFunctions.resolvePlayer(sender) ?: sender.name, commandObject),
                        context
                    )
                } catch (e: RuntimeError) {
                    plugin.ltLogger.error("Error in command handler '$handlerName': ${e.withScriptName(script.name).describe()}")
                    return null
                } catch (e: ScriptStoppedException) {
                    plugin.ltLogger.error("Script '${script.name}' stopped while handling command '$handlerName': ${e.reason}")
                    return null
                } finally {
                    script.releaseGuard(guard)
                }
            }
        }
        plugin.ltLogger.warn("Command handler function '$handlerName' was not found in any loaded script.")
        return null
    }

    private fun dispatchSlashEvent(
        plugin: LTLangPlugin,
        eventName: String,
        sender: CommandSender,
        label: String,
        args: Array<out String>,
        extra: Map<String, Any?>
    ) {
        val values = HashMap<String, Any?>(extra)
        values["sender"] = GlobalFunctions.resolvePlayer(sender) ?: sender.name
        values["command"] = commandObject(label, args, sender)
        ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, eventName, values)
    }

}
