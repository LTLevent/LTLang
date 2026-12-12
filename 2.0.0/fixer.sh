#!/bin/sh
set -e

PROJECT_DIR="."
if [ ! -d "$PROJECT_DIR/src/main/kotlin/com/ltlang/bridge" ]; then
    if [ -d "/data/data/com.termux/files/home/LTLang/2.0.0/src/main/kotlin/com/ltlang/bridge" ]; then
        PROJECT_DIR="/data/data/com.termux/files/home/LTLang/2.0.0"
    else
        echo "Hata: LTLang kaynak dizini bulunamadi." >&2
        exit 1
    fi
fi

BRIDGE_DIR="$PROJECT_DIR/src/main/kotlin/com/ltlang/bridge"
BACKUP_DIR="$PROJECT_DIR/.event_backup_$(date +%Y%m%d_%H%M%S)"
mkdir -p "$BACKUP_DIR"

cp "$BRIDGE_DIR/BukkitTypes.kt" "$BACKUP_DIR/"
cp "$BRIDGE_DIR/CommandApi.kt" "$BACKUP_DIR/"
cp "$BRIDGE_DIR/InventoryExtendedApi.kt" "$BACKUP_DIR/"
cp "$BRIDGE_DIR/GameEvents.kt" "$BACKUP_DIR/"

cat << 'EOF' > "$BRIDGE_DIR/BukkitTypes.kt"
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
        LTLangRegistry.registerType(playerType, Player::class.java)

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
    }

    private fun runOnMain(plugin: LTLangPlugin, action: () -> Unit) {
        if (Bukkit.isPrimaryThread()) action() else Bukkit.getScheduler().runTask(plugin, Runnable(action))
    }
}
EOF

cat << 'EOF' > "$BRIDGE_DIR/CommandApi.kt"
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
                    EventParamSpec("command", "command") { raw -> commandObjectFrom(raw as PlayerCommandPreprocessEvent) },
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

    private fun commandObjectFrom(event: PlayerCommandPreprocessEvent): WrappedObject {
        val full = event.message.removePrefix("/")
        val parts = full.split(" ")
        val label = parts.firstOrNull() ?: ""
        val args = if (parts.size > 1) parts.drop(1) else emptyList()
        return WrappedObject("command", CommandInvocation(label, args, full, event.player))
    }

    private fun commandObjectFrom(label: String, args: Array<out String>, sender: CommandSender): WrappedObject {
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

            val commandObject = commandObjectFrom(commandLabel, args, sender)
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
        values["command"] = commandObjectFrom(label, args, sender)
        ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, eventName, values)
    }

}
EOF

cat << 'EOF' > "$BRIDGE_DIR/InventoryExtendedApi.kt"
package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Keyed
import org.bukkit.event.inventory.*
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.InventoryHolder

object InventoryExtendedApi {

    fun register(plugin: LTLangPlugin) {
        registerInventoryExtensions(plugin)
        registerInventoryEvents(plugin)
    }

    private fun registerInventoryExtensions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("inventory")
            .method("getTitle") { _, instance, _ ->

                null
            }
            .method("setTitle") { _, _, _ ->
                throw RuntimeError("setTitle() is not supported on an existing inventory; recreate it with createInventory(size, title) instead")
            }
            .method("getSize") { _, instance, _ -> (instance as Inventory).size.toLong() }
            .method("setItemName") { _, instance, args ->
                val inventory = instance as Inventory
                val slot = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setItemName() expects a slot number")
                val name = args.getOrNull(1)?.toString() ?: ""
                val item = inventory.getItem(slot) ?: return@method null
                item.itemMeta = item.itemMeta?.also { it.displayName(net.kyori.adventure.text.Component.text(name)) }
                GlobalFunctions.runOnMain(plugin) { inventory.setItem(slot, item) }
                null
            }
            .method("fill") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "fill")
                GlobalFunctions.runOnMain(plugin) {
                    for (i in 0 until inventory.size) inventory.setItem(i, item.clone())
                }
                null
            }
            .method("clearSlot") { _, instance, args ->
                val inventory = instance as Inventory
                val slot = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("clearSlot() expects a slot number")
                GlobalFunctions.runOnMain(plugin) { inventory.setItem(slot, null) }
                null
            }
            .method("getHolder") { _, instance, _ ->
                val holder: InventoryHolder? = (instance as Inventory).holder
                when (holder) {
                    is org.bukkit.entity.Player -> holder
                    null -> null
                    else -> WrappedObject("inventoryholder", holder)
                }
            }
            .method("getViewers") { _, instance, _ ->
                LTArray((instance as Inventory).viewers.map { it as Any? }.toMutableList())
            }
            .method("firstEmpty") { _, instance, _ -> (instance as Inventory).firstEmpty().toLong() }
            .method("isEmpty") { _, instance, _ -> (instance as Inventory).contents.all { it == null || it.type.isAir } }
            .method("containsItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "containsItem")
                inventory.contents.any { it != null && it.isSimilar(item) }
            }
            .method("countItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "countItem")
                inventory.contents.filterNotNull().filter { it.isSimilar(item) }.sumOf { it.amount }.toLong()
            }
            .method("removeAllItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "removeAllItem")
                val removed = inventory.contents.filterNotNull().filter { it.isSimilar(item) }.sumOf { it.amount }.toLong()
                GlobalFunctions.runOnMain(plugin) {
                    for (slot in 0 until inventory.size) {
                        val current = inventory.getItem(slot)
                        if (current != null && current.isSimilar(item)) inventory.setItem(slot, null)
                    }
                }
                removed
            }
        r.registerType(type)
    }

    private fun itemArg(args: List<Any?>, index: Int, methodName: String): ItemStack = when (val value = args.getOrNull(index)) {
        is ItemStack -> value
        is WrappedObject -> value.handle as? ItemStack ?: throw RuntimeError("$methodName() expects an item")
        else -> throw RuntimeError("$methodName() expects an item")
    }

    private fun registerInventoryEvents(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        fun param(name: String, type: String, getter: (Any) -> Any?) = EventParamSpec(name, type, getter)
        fun inventoryClickParams() = listOf(
            param("player", "player") { (it as InventoryClickEvent).whoClicked },
            param("inventory", "inventory") { (it as InventoryClickEvent).view.topInventory },
            param("clickedInventory", "inventory") { (it as InventoryClickEvent).clickedInventory },
            param("bottomInventory", "inventory") { (it as InventoryClickEvent).view.bottomInventory },
            param("item", "item") { (it as InventoryClickEvent).currentItem },
            param("cursor", "item") { (it as InventoryClickEvent).cursor },
            param("slot", "int") { (it as InventoryClickEvent).slot.toLong() },
            param("rawSlot", "int") { (it as InventoryClickEvent).rawSlot.toLong() },
            param("click", "string") { (it as InventoryClickEvent).click.name },
            param("action", "string") { (it as InventoryClickEvent).action.name },
            param("hotbarButton", "int") { (it as InventoryClickEvent).hotbarButton.toLong() },
            param("shiftClick", "boolean") { (it as InventoryClickEvent).isShiftClick },
            param("slotType", "string") { (it as InventoryClickEvent).slotType.name },
            param("isLeftClick", "boolean") { (it as InventoryClickEvent).isLeftClick },
            param("isRightClick", "boolean") { (it as InventoryClickEvent).isRightClick },
            param("title", "string") { PlainTextComponentSerializer.plainText().serialize((it as InventoryClickEvent).view.title()) },
            param("viewers", "array") { LTArray((it as InventoryClickEvent).viewers.toMutableList<Any?>()) }
        )
        r.registerEvent(
            EventDefinition("on_inventory_click", inventoryClickParams(), true, InventoryClickEvent::class.java)
        ) { raw -> (raw as InventoryClickEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_drag",
                listOf(
                    param("player", "player") { (it as InventoryDragEvent).whoClicked },
                    param("inventory", "inventory") { (it as InventoryDragEvent).view.topInventory },
                    param("item", "item") { (it as InventoryDragEvent).oldCursor },
                    param("cursor", "item") { (it as InventoryDragEvent).cursor },
                    param("slots", "array") { LTArray((it as InventoryDragEvent).newItems.keys.map { slot -> slot.toLong() }.toMutableList()) },
                    param("rawSlots", "array") { LTArray((it as InventoryDragEvent).rawSlots.map { slot -> slot.toLong() }.toMutableList()) },
                    param("bottomInventory", "inventory") { (it as InventoryDragEvent).view.bottomInventory },
                    param("oldCursor", "item") { (it as InventoryDragEvent).oldCursor },
                    param("dragType", "string") { (it as InventoryDragEvent).type.name },
                    param("newItems", "map") { LTMap(LinkedHashMap((it as InventoryDragEvent).newItems.mapKeys { k -> k.key.toLong() as Any }.mapValues { v -> v.value as Any? })) },
                    param("title", "string") { PlainTextComponentSerializer.plainText().serialize((it as InventoryDragEvent).view.title()) },
                    param("viewers", "array") { LTArray((it as InventoryDragEvent).viewers.toMutableList<Any?>()) }
                ),
                true,
                InventoryDragEvent::class.java
            )
        ) { raw -> (raw as InventoryDragEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_open",
                listOf(
                    param("player", "player") { (it as InventoryOpenEvent).player },
                    param("inventory", "inventory") { (it as InventoryOpenEvent).inventory },
                    param("bottomInventory", "inventory") { (it as InventoryOpenEvent).view.bottomInventory },
                    param("title", "string") { PlainTextComponentSerializer.plainText().serialize((it as InventoryOpenEvent).view.title()) },
                    param("viewers", "array") { LTArray((it as InventoryOpenEvent).viewers.toMutableList<Any?>()) }
                ),
                true,
                InventoryOpenEvent::class.java
            )
        ) { raw -> (raw as InventoryOpenEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_close",
                listOf(
                    param("player", "player") { (it as InventoryCloseEvent).player },
                    param("inventory", "inventory") { (it as InventoryCloseEvent).inventory },
                    param("bottomInventory", "inventory") { (it as InventoryCloseEvent).view.bottomInventory },
                    param("reason", "string") { (it as InventoryCloseEvent).reason.name },
                    param("title", "string") { PlainTextComponentSerializer.plainText().serialize((it as InventoryCloseEvent).view.title()) },
                    param("viewers", "array") { LTArray((it as InventoryCloseEvent).viewers.toMutableList<Any?>()) }
                ),
                false,
                InventoryCloseEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_inventory_move_item",
                listOf(
                    param("item", "item") { (it as InventoryMoveItemEvent).item },
                    param("source", "inventory") { (it as InventoryMoveItemEvent).source },
                    param("destination", "inventory") { (it as InventoryMoveItemEvent).destination },
                    param("initiator", "inventory") { (it as InventoryMoveItemEvent).initiator }
                ),
                true,
                InventoryMoveItemEvent::class.java
            )
        ) { raw -> (raw as InventoryMoveItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_craft",
                inventoryClickParams() + listOf(
                    param("result", "item") { (it as CraftItemEvent).recipe.result },
                    param("recipe", "string") { ((it as CraftItemEvent).recipe as? Keyed)?.key?.toString() ?: "CUSTOM" },
                    param("craftingInventory", "inventory") { (it as CraftItemEvent).inventory },
                    param("matrix", "array") { LTArray((it as CraftItemEvent).inventory.matrix.toMutableList<Any?>()) }
                ),
                true,
                CraftItemEvent::class.java
            )
        ) { raw -> (raw as CraftItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_prepare_craft",
                listOf(
                    param("inventory", "inventory") { (it as PrepareItemCraftEvent).inventory },
                    param("item", "item") { (it as PrepareItemCraftEvent).inventory.result },
                    param("result", "item") { (it as PrepareItemCraftEvent).inventory.result },
                    param("repair", "boolean") { (it as PrepareItemCraftEvent).isRepair },
                    param("player", "player") { (it as PrepareItemCraftEvent).view.player },
                    param("recipe", "string") { ((it as PrepareItemCraftEvent).recipe as? Keyed)?.key?.toString() },
                    param("matrix", "array") { LTArray((it as PrepareItemCraftEvent).inventory.matrix.toMutableList<Any?>()) },
                    param("viewers", "array") { LTArray((it as PrepareItemCraftEvent).viewers.toMutableList<Any?>()) }
                ),
                false,
                PrepareItemCraftEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_inventory_furnace_smelt",
                listOf(
                    param("source", "item") { (it as FurnaceSmeltEvent).source },
                    param("item", "item") { (it as FurnaceSmeltEvent).result },
                    param("result", "item") { (it as FurnaceSmeltEvent).result },
                    param("block", "block") { (it as FurnaceSmeltEvent).block },
                    param("location", "location") { (it as FurnaceSmeltEvent).block.location },
                    param("world", "world") { (it as FurnaceSmeltEvent).block.world }
                ),
                true,
                FurnaceSmeltEvent::class.java
            )
        ) { raw -> (raw as FurnaceSmeltEvent).isCancelled = true }
    }
}
EOF

cat << 'EOF' > "$BRIDGE_DIR/GameEvents.kt"
package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventCancelHandler
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.block.*
import org.bukkit.event.entity.*
import org.bukkit.event.hanging.HangingBreakByEntityEvent
import org.bukkit.event.hanging.HangingBreakEvent
import org.bukkit.event.hanging.HangingPlaceEvent
import org.bukkit.event.player.*
import org.bukkit.event.server.*
import org.bukkit.event.vehicle.*
import org.bukkit.event.weather.WeatherChangeEvent
import org.bukkit.event.world.*

object GameEvents {

    private fun player(raw: Any): Any = (raw as? PlayerEvent)?.player ?: raw

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        fun param(name: String, type: String, wrap: (Any) -> Any?) = EventParamSpec(name, type, wrap)

        fun playerParam(name: String = "player") =
            EventParamSpec(name, "player") { raw -> (raw as PlayerEvent).player }

        fun playerEvent(
            eventName: String,
            eventClass: Class<*>,
            cancellable: Boolean = false,
            extra: List<EventParamSpec> = emptyList()
        ) {
            r.registerEvent(
                EventDefinition(eventName, listOf(playerParam()) + extra, cancellable, eventClass),
                if (cancellable) EventCancelHandler { raw -> (raw as org.bukkit.event.Cancellable).isCancelled = true } else null
            )
        }

        playerEvent(
            "on_join",
            PlayerJoinEvent::class.java,
            extra = listOf(
                param("joinMessage", "string") { raw -> (raw as PlayerJoinEvent).joinMessage()?.let { PlainTextComponentSerializer.plainText().serialize(it) } }
            )
        )
        playerEvent(
            "on_quit",
            PlayerQuitEvent::class.java,
            extra = listOf(
                param("quitMessage", "string") { raw -> (raw as PlayerQuitEvent).quitMessage()?.let { PlainTextComponentSerializer.plainText().serialize(it) } },
                param("reason", "string") { raw -> (raw as PlayerQuitEvent).reason.name }
            )
        )
        playerEvent(
            "on_kick",
            PlayerKickEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("reason", "string") { raw -> PlainTextComponentSerializer.plainText().serialize((raw as PlayerKickEvent).reason()) },
                param("leaveMessage", "string") { raw -> PlainTextComponentSerializer.plainText().serialize((raw as PlayerKickEvent).leaveMessage()) },
                param("cause", "string") { raw -> (raw as PlayerKickEvent).cause.name }
            )
        )
        playerEvent(
            "on_respawn",
            PlayerRespawnEvent::class.java,
            extra = listOf(
                param("respawnLocation", "location") { raw -> (raw as PlayerRespawnEvent).respawnLocation },
                param("isBedSpawn", "boolean") { raw -> (raw as PlayerRespawnEvent).isBedSpawn },
                param("isAnchorSpawn", "boolean") { raw -> (raw as PlayerRespawnEvent).isAnchorSpawn },
                param("respawnReason", "string") { raw -> (raw as PlayerRespawnEvent).respawnReason.name }
            )
        )
        playerEvent(
            "on_teleport",
            PlayerTeleportEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("from", "location") { raw -> (raw as PlayerTeleportEvent).from },
                param("to", "location") { raw -> (raw as PlayerTeleportEvent).to },
                param("cause", "string") { raw -> (raw as PlayerTeleportEvent).cause.name }
            )
        )
        playerEvent(
            "on_move",
            PlayerMoveEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("from", "location") { raw -> (raw as PlayerMoveEvent).from },
                param("to", "location") { raw -> (raw as PlayerMoveEvent).to },
                param("hasChangedPosition", "boolean") { raw -> (raw as PlayerMoveEvent).hasChangedPosition() },
                param("hasChangedBlock", "boolean") { raw -> (raw as PlayerMoveEvent).hasChangedBlock() },
                param("hasChangedOrientation", "boolean") { raw -> (raw as PlayerMoveEvent).hasChangedOrientation() },
                param("hasExplicitlyChangedPosition", "boolean") { raw -> (raw as PlayerMoveEvent).hasExplicitlyChangedPosition() }
            )
        )

        playerEvent(
            "on_interact",
            PlayerInteractEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("action", "string") { raw -> (raw as PlayerInteractEvent).action.name },
                param("item", "item") { raw -> (raw as PlayerInteractEvent).item },
                param("block", "block") { raw -> (raw as PlayerInteractEvent).clickedBlock },
                param("blockFace", "string") { raw -> (raw as PlayerInteractEvent).blockFace.name },
                param("hand", "string") { raw -> (raw as PlayerInteractEvent).hand?.name },
                param("hasBlock", "boolean") { raw -> (raw as PlayerInteractEvent).hasBlock() },
                param("hasItem", "boolean") { raw -> (raw as PlayerInteractEvent).hasItem() },
                param("isBlockInHand", "boolean") { raw -> (raw as PlayerInteractEvent).isBlockInHand },
                param("interactionPoint", "location") { raw -> (raw as PlayerInteractEvent).interactionPoint },
                param("material", "string") { raw -> (raw as PlayerInteractEvent).material.name }
            )
        )
        playerEvent(
            "on_sneak",
            PlayerToggleSneakEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("isSneaking", "boolean") { raw -> (raw as PlayerToggleSneakEvent).isSneaking }
            )
        )
        playerEvent(
            "on_sprint",
            PlayerToggleSprintEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("isSprinting", "boolean") { raw -> (raw as PlayerToggleSprintEvent).isSprinting }
            )
        )
        playerEvent(
            "on_fly",
            PlayerToggleFlightEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("isFlying", "boolean") { raw -> (raw as PlayerToggleFlightEvent).isFlying }
            )
        )
        playerEvent(
            "on_drop_item",
            PlayerDropItemEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("item", "item") { raw -> (raw as PlayerDropItemEvent).itemDrop.itemStack },
                param("itemDrop", "entity") { raw -> (raw as PlayerDropItemEvent).itemDrop }
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_pickup_item",
                listOf(
                    param("player", "player") { raw ->
                        (raw as EntityPickupItemEvent).entity as? Player ?: WrappedObject("entity", raw.entity)
                    },
                    param("entity", "entity") { raw -> (raw as EntityPickupItemEvent).entity },
                    param("item", "item") { raw -> (raw as EntityPickupItemEvent).item.itemStack },
                    param("itemEntity", "entity") { raw -> (raw as EntityPickupItemEvent).item },
                    param("remaining", "int") { raw -> (raw as EntityPickupItemEvent).remaining.toLong() }
                ),
                true,
                EntityPickupItemEvent::class.java
            )
        ) { raw -> (raw as EntityPickupItemEvent).isCancelled = true }
        playerEvent(
            "on_consume",
            PlayerItemConsumeEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("item", "item") { raw -> (raw as PlayerItemConsumeEvent).item },
                param("hand", "string") { raw -> (raw as PlayerItemConsumeEvent).hand.name },
                param("replacement", "item") { raw -> (raw as PlayerItemConsumeEvent).replacement }
            )
        )
        playerEvent(
            "on_level_change",
            PlayerLevelChangeEvent::class.java,
            extra = listOf(
                param("oldLevel", "int") { raw -> (raw as PlayerLevelChangeEvent).oldLevel.toLong() },
                param("newLevel", "int") { raw -> (raw as PlayerLevelChangeEvent).newLevel.toLong() }
            )
        )
        playerEvent(
            "on_exp_change",
            PlayerExpChangeEvent::class.java,
            extra = listOf(
                param("amount", "int") { raw -> (raw as PlayerExpChangeEvent).amount.toLong() }
            )
        )
        playerEvent(
            "on_game_mode_change",
            PlayerGameModeChangeEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("newGameMode", "string") { raw -> (raw as PlayerGameModeChangeEvent).newGameMode.name },
                param("cause", "string") { raw -> (raw as PlayerGameModeChangeEvent).cause.name }
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_food_level_change",
                listOf(
                    param("player", "player") { raw ->
                        (raw as FoodLevelChangeEvent).entity as? Player ?: WrappedObject("entity", raw.entity)
                    },
                    param("entity", "entity") { raw -> (raw as FoodLevelChangeEvent).entity },
                    param("foodLevel", "int") { raw -> (raw as FoodLevelChangeEvent).foodLevel.toLong() },
                    param("item", "item") { raw -> (raw as FoodLevelChangeEvent).item }
                ),
                true,
                FoodLevelChangeEvent::class.java
            )
        ) { raw -> (raw as FoodLevelChangeEvent).isCancelled = true }
        playerEvent(
            "on_player_bed_enter",
            PlayerBedEnterEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("bed", "block") { raw -> (raw as PlayerBedEnterEvent).bed },
                param("bedEnterResult", "string") { raw -> (raw as PlayerBedEnterEvent).bedEnterResult.name }
            )
        )
        playerEvent(
            "on_player_bed_leave",
            PlayerBedLeaveEvent::class.java,
            extra = listOf(
                param("bed", "block") { raw -> (raw as PlayerBedLeaveEvent).bed },
                param("shouldSetSpawnLocation", "boolean") { raw -> (raw as PlayerBedLeaveEvent).shouldSetSpawnLocation() }
            )
        )
        playerEvent(
            "on_player_swap_hand",
            PlayerSwapHandItemsEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("mainHandItem", "item") { raw -> (raw as PlayerSwapHandItemsEvent).mainHandItem },
                param("offHandItem", "item") { raw -> (raw as PlayerSwapHandItemsEvent).offHandItem }
            )
        )
        playerEvent(
            "on_player_item_break",
            PlayerItemBreakEvent::class.java,
            extra = listOf(
                param("brokenItem", "item") { raw -> (raw as PlayerItemBreakEvent).brokenItem }
            )
        )
        playerEvent(
            "on_player_item_damage",
            PlayerItemDamageEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("item", "item") { raw -> (raw as PlayerItemDamageEvent).item },
                param("damage", "int") { raw -> (raw as PlayerItemDamageEvent).damage.toLong() },
                param("originalDamage", "int") { raw -> (raw as PlayerItemDamageEvent).originalDamage.toLong() }
            )
        )
        playerEvent(
            "on_player_item_held",
            PlayerItemHeldEvent::class.java,
            extra = listOf(
                param("previousSlot", "int") { raw -> (raw as PlayerItemHeldEvent).previousSlot.toLong() },
                param("newSlot", "int") { raw -> (raw as PlayerItemHeldEvent).newSlot.toLong() },
                param("previousItem", "item") { raw -> (raw as PlayerItemHeldEvent).player.inventory.getItem((raw as PlayerItemHeldEvent).previousSlot) },
                param("newItem", "item") { raw -> (raw as PlayerItemHeldEvent).player.inventory.getItem((raw as PlayerItemHeldEvent).newSlot) }
            )
        )
        playerEvent(
            "on_player_advancement",
            PlayerAdvancementDoneEvent::class.java,
            extra = listOf(
                param("advancement", "string") { raw -> (raw as PlayerAdvancementDoneEvent).advancement.key.toString() },
                param("message", "string") { raw -> (raw as PlayerAdvancementDoneEvent).message()?.let { PlainTextComponentSerializer.plainText().serialize(it) } }
            )
        )
        playerEvent(
            "on_player_recipe_discover",
            PlayerRecipeDiscoverEvent::class.java,
            extra = listOf(
                param("recipe", "string") { raw -> (raw as PlayerRecipeDiscoverEvent).recipe.toString() }
            )
        )

        r.registerEvent(
            EventDefinition(
                "on_death",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerDeathEvent).entity },
                    param("reason", "string") { raw -> (raw as PlayerDeathEvent).entity.lastDamageCause?.cause?.name ?: "CUSTOM" },
                    param("killer", "player") { raw -> (raw as PlayerDeathEvent).entity.killer },
                    param("drops", "array") { raw -> LTArray((raw as PlayerDeathEvent).drops.toMutableList<Any?>()) },
                    param("droppedExp", "int") { raw -> (raw as PlayerDeathEvent).droppedExp.toLong() },
                    param("newExp", "int") { raw -> (raw as PlayerDeathEvent).newExp.toLong() },
                    param("newLevel", "int") { raw -> (raw as PlayerDeathEvent).newLevel.toLong() },
                    param("newTotalExp", "int") { raw -> (raw as PlayerDeathEvent).newTotalExp.toLong() },
                    param("keepInventory", "boolean") { raw -> (raw as PlayerDeathEvent).keepInventory },
                    param("keepLevel", "boolean") { raw -> (raw as PlayerDeathEvent).keepLevel },
                    param("deathMessage", "string") { raw -> (raw as PlayerDeathEvent).deathMessage()?.let { PlainTextComponentSerializer.plainText().serialize(it) } },
                    param("location", "location") { raw -> (raw as PlayerDeathEvent).entity.location }
                ),
                false,
                PlayerDeathEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_damage",
                listOf(
                    param("attacker", "entity") { raw ->
                        val event = raw as EntityDamageEvent
                        (event as? EntityDamageByEntityEvent)?.damager
                    },
                    param("victim", "entity") { raw -> (raw as EntityDamageEvent).entity },
                    param("damage", "number") { raw -> (raw as EntityDamageEvent).damage },
                    param("finalDamage", "number") { raw -> (raw as EntityDamageEvent).finalDamage },
                    param("cause", "string") { raw -> (raw as EntityDamageEvent).cause.name },
                    param("damager", "entity") { raw -> (raw as? EntityDamageByEntityEvent)?.damager },
                    param("blockDamager", "block") { raw -> (raw as? EntityDamageByBlockEvent)?.damager },
                    param("isCritical", "boolean") { raw -> (raw as? EntityDamageByEntityEvent)?.isCritical ?: false }
                ),
                true,
                EntityDamageEvent::class.java
            )
        ) { raw -> (raw as EntityDamageEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_heal",
                listOf(
                    param("player", "player") { raw -> (raw as EntityRegainHealthEvent).entity },
                    param("entity", "entity") { raw -> (raw as EntityRegainHealthEvent).entity },
                    param("amount", "number") { raw -> (raw as EntityRegainHealthEvent).amount },
                    param("regainReason", "string") { raw -> (raw as EntityRegainHealthEvent).regainReason.name },
                    param("isFastRegen", "boolean") { raw -> (raw as EntityRegainHealthEvent).isFastRegen }
                ),
                true,
                EntityRegainHealthEvent::class.java
            )
        ) { raw -> (raw as EntityRegainHealthEvent).isCancelled = true }

        fun blockParam() = EventParamSpec("block", "block") { raw -> (raw as BlockEvent).block }

        r.registerEvent(
            EventDefinition(
                "on_block_break",
                listOf(
                    blockParam(),
                    param("player", "player") { raw -> (raw as BlockBreakEvent).player },
                    param("expToDrop", "int") { raw -> (raw as BlockBreakEvent).expToDrop.toLong() },
                    param("isDropItems", "boolean") { raw -> (raw as BlockBreakEvent).isDropItems },
                    param("location", "location") { raw -> (raw as BlockBreakEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockBreakEvent).block.world }
                ),
                true,
                BlockBreakEvent::class.java
            )
        ) { raw -> (raw as BlockBreakEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_place",
                listOf(
                    blockParam(),
                    param("player", "player") { raw -> (raw as BlockPlaceEvent).player },
                    param("blockAgainst", "block") { raw -> (raw as BlockPlaceEvent).blockAgainst },
                    param("blockPlaced", "block") { raw -> (raw as BlockPlaceEvent).blockPlaced },
                    param("itemInHand", "item") { raw -> (raw as BlockPlaceEvent).itemInHand },
                    param("hand", "string") { raw -> (raw as BlockPlaceEvent).hand.name },
                    param("canBuild", "boolean") { raw -> (raw as BlockPlaceEvent).canBuild() },
                    param("location", "location") { raw -> (raw as BlockPlaceEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockPlaceEvent).block.world }
                ),
                true,
                BlockPlaceEvent::class.java
            )
        ) { raw -> (raw as BlockPlaceEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_interact",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerInteractEvent).player },
                    param("block", "block") { raw -> (raw as PlayerInteractEvent).clickedBlock },
                    param("action", "string") { raw -> (raw as PlayerInteractEvent).action.name },
                    param("item", "item") { raw -> (raw as PlayerInteractEvent).item },
                    param("blockFace", "string") { raw -> (raw as PlayerInteractEvent).blockFace.name },
                    param("hand", "string") { raw -> (raw as PlayerInteractEvent).hand?.name },
                    param("hasBlock", "boolean") { raw -> (raw as PlayerInteractEvent).hasBlock() },
                    param("hasItem", "boolean") { raw -> (raw as PlayerInteractEvent).hasItem() },
                    param("isBlockInHand", "boolean") { raw -> (raw as PlayerInteractEvent).isBlockInHand },
                    param("interactionPoint", "location") { raw -> (raw as PlayerInteractEvent).interactionPoint },
                    param("material", "string") { raw -> (raw as PlayerInteractEvent).material.name }
                ),
                true,
                PlayerInteractEvent::class.java
            )
        ) { raw -> (raw as PlayerInteractEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_burn",
                listOf(
                    blockParam(),
                    param("ignitingBlock", "block") { raw -> (raw as BlockBurnEvent).ignitingBlock },
                    param("location", "location") { raw -> (raw as BlockBurnEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockBurnEvent).block.world }
                ),
                true,
                BlockBurnEvent::class.java
            )
        ) { raw -> (raw as BlockBurnEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_fade",
                listOf(
                    blockParam(),
                    param("newState", "string") { raw -> (raw as BlockFadeEvent).newState.type.name },
                    param("location", "location") { raw -> (raw as BlockFadeEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockFadeEvent).block.world }
                ),
                true,
                BlockFadeEvent::class.java
            )
        ) { raw -> (raw as BlockFadeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_form",
                listOf(
                    blockParam(),
                    param("newState", "string") { raw -> (raw as BlockFormEvent).newState.type.name },
                    param("location", "location") { raw -> (raw as BlockFormEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockFormEvent).block.world }
                ),
                true,
                BlockFormEvent::class.java
            )
        ) { raw -> (raw as BlockFormEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_grow",
                listOf(
                    blockParam(),
                    param("newState", "string") { raw -> (raw as BlockGrowEvent).newState.type.name },
                    param("location", "location") { raw -> (raw as BlockGrowEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockGrowEvent).block.world }
                ),
                true,
                BlockGrowEvent::class.java
            )
        ) { raw -> (raw as BlockGrowEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_physics",
                listOf(
                    blockParam(),
                    param("changedType", "string") { raw -> (raw as BlockPhysicsEvent).changedType.name },
                    param("sourceBlock", "block") { raw -> (raw as BlockPhysicsEvent).sourceBlock },
                    param("location", "location") { raw -> (raw as BlockPhysicsEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockPhysicsEvent).block.world }
                ),
                true,
                BlockPhysicsEvent::class.java
            )
        ) { raw -> (raw as BlockPhysicsEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_piston",
                listOf(
                    blockParam(),
                    param("direction", "string") { raw -> (raw as BlockPistonExtendEvent).direction.name },
                    param("blocks", "array") { raw -> LTArray((raw as BlockPistonExtendEvent).blocks.toMutableList<Any?>()) },
                    param("isSticky", "boolean") { raw -> (raw as BlockPistonExtendEvent).isSticky },
                    param("location", "location") { raw -> (raw as BlockPistonExtendEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockPistonExtendEvent).block.world }
                ),
                true,
                BlockPistonExtendEvent::class.java
            )
        ) { raw -> (raw as BlockPistonExtendEvent).isCancelled = true }

        r.registerEvent(
            EventDefinition(
                "on_explosion",
                listOf(
                    param("location", "location") { raw -> (raw as EntityExplodeEvent).location },
                    param("entity", "entity") { raw -> (raw as EntityExplodeEvent).entity },
                    param("blocks", "array") { raw -> LTArray((raw as EntityExplodeEvent).blockList().toMutableList<Any?>()) },
                    param("yield", "number") { raw -> (raw as EntityExplodeEvent).yield.toDouble() },
                    param("world", "world") { raw -> (raw as EntityExplodeEvent).location.world }
                ),
                true,
                EntityExplodeEvent::class.java
            )
        ) { raw -> (raw as EntityExplodeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_weather_change",
                listOf(
                    param("world", "world") { raw -> (raw as WeatherChangeEvent).world },
                    param("toWeatherState", "boolean") { raw -> (raw as WeatherChangeEvent).toWeatherState() },
                    param("cause", "string") { raw -> (raw as WeatherChangeEvent).cause.name }
                ),
                true,
                WeatherChangeEvent::class.java
            )
        ) { raw -> (raw as WeatherChangeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_time_change",
                listOf(
                    param("world", "world") { raw -> (raw as TimeSkipEvent).world },
                    param("skipAmount", "int") { raw -> (raw as TimeSkipEvent).skipAmount },
                    param("skipReason", "string") { raw -> (raw as TimeSkipEvent).skipReason.name }
                ),
                true,
                TimeSkipEvent::class.java
            )
        ) { raw -> (raw as TimeSkipEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_chunk_load",
                listOf(
                    param("world", "world") { raw -> (raw as ChunkLoadEvent).world },
                    param("x", "int") { raw -> (raw as ChunkLoadEvent).chunk.x.toLong() },
                    param("z", "int") { raw -> (raw as ChunkLoadEvent).chunk.z.toLong() },
                    param("isNewChunk", "boolean") { raw -> (raw as ChunkLoadEvent).isNewChunk }
                ),
                false,
                ChunkLoadEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_chunk_unload",
                listOf(
                    param("world", "world") { raw -> (raw as ChunkUnloadEvent).world },
                    param("x", "int") { raw -> (raw as ChunkUnloadEvent).chunk.x.toLong() },
                    param("z", "int") { raw -> (raw as ChunkUnloadEvent).chunk.z.toLong() },
                    param("isSaveChunk", "boolean") { raw -> (raw as ChunkUnloadEvent).isSaveChunk }
                ),
                false,
                ChunkUnloadEvent::class.java
            )
        )
        r.registerEvent(EventDefinition("on_world_load", listOf(param("world", "world") { raw -> (raw as WorldLoadEvent).world }), false, WorldLoadEvent::class.java))
        r.registerEvent(EventDefinition("on_world_unload", listOf(param("world", "world") { raw -> (raw as WorldUnloadEvent).world }), false, WorldUnloadEvent::class.java))
        r.registerEvent(EventDefinition("on_world_save", listOf(param("world", "world") { raw -> (raw as WorldSaveEvent).world }), false, WorldSaveEvent::class.java))

        r.registerEvent(
            EventDefinition(
                "on_entity_spawn",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntitySpawnEvent).entity },
                    param("location", "location") { raw -> (raw as EntitySpawnEvent).location },
                    param("entityType", "string") { raw -> (raw as EntitySpawnEvent).entityType.name },
                    param("world", "world") { raw -> (raw as EntitySpawnEvent).location.world }
                ),
                true,
                EntitySpawnEvent::class.java
            )
        ) { raw -> (raw as EntitySpawnEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_death",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityDeathEvent).entity },
                    param("killer", "player") { raw -> (raw as EntityDeathEvent).entity.killer },
                    param("drops", "array") { raw -> LTArray((raw as EntityDeathEvent).drops.toMutableList<Any?>()) },
                    param("droppedExp", "int") { raw -> (raw as EntityDeathEvent).droppedExp.toLong() },
                    param("location", "location") { raw -> (raw as EntityDeathEvent).entity.location },
                    param("cause", "string") { raw -> (raw as EntityDeathEvent).entity.lastDamageCause?.cause?.name ?: "CUSTOM" }
                ),
                false,
                EntityDeathEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_entity_target",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityTargetEvent).entity },
                    param("target", "entity") { raw -> (raw as EntityTargetEvent).target },
                    param("reason", "string") { raw -> (raw as EntityTargetEvent).reason.name }
                ),
                true,
                EntityTargetEvent::class.java
            )
        ) { raw -> (raw as EntityTargetEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_explode",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityExplodeEvent).entity },
                    param("location", "location") { raw -> (raw as EntityExplodeEvent).location },
                    param("blocks", "array") { raw -> LTArray((raw as EntityExplodeEvent).blockList().toMutableList<Any?>()) },
                    param("yield", "number") { raw -> (raw as EntityExplodeEvent).yield.toDouble() },
                    param("world", "world") { raw -> (raw as EntityExplodeEvent).location.world }
                ),
                true,
                EntityExplodeEvent::class.java
            )
        ) { raw -> (raw as EntityExplodeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_interact",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerInteractEntityEvent).player },
                    param("entity", "entity") { raw -> (raw as PlayerInteractEntityEvent).rightClicked },
                    param("rightClicked", "entity") { raw -> (raw as PlayerInteractEntityEvent).rightClicked },
                    param("hand", "string") { raw -> (raw as PlayerInteractEntityEvent).hand.name }
                ),
                true,
                PlayerInteractEntityEvent::class.java
            )
        ) { raw -> (raw as PlayerInteractEntityEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_mount",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityMountEvent).entity },
                    param("mount", "entity") { raw -> (raw as EntityMountEvent).mount }
                ),
                true,
                EntityMountEvent::class.java
            )
        ) { raw -> (raw as EntityMountEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_dismount",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityDismountEvent).entity },
                    param("dismounted", "entity") { raw -> (raw as EntityDismountEvent).dismounted }
                ),
                true,
                EntityDismountEvent::class.java
            )
        ) { raw -> (raw as EntityDismountEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_vehicle_enter",
                listOf(
                    param("entity", "entity") { raw -> (raw as VehicleEnterEvent).entered },
                    param("vehicle", "entity") { raw -> (raw as VehicleEnterEvent).vehicle },
                    param("entered", "entity") { raw -> (raw as VehicleEnterEvent).entered }
                ),
                false,
                VehicleEnterEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_vehicle_exit",
                listOf(
                    param("entity", "entity") { raw -> (raw as VehicleExitEvent).exited },
                    param("vehicle", "entity") { raw -> (raw as VehicleExitEvent).vehicle },
                    param("exited", "entity") { raw -> (raw as VehicleExitEvent).exited }
                ),
                false,
                VehicleExitEvent::class.java
            )
        )

        r.registerEvent(
            EventDefinition(
                "on_plugin_enable",
                listOf(
                    param("plugin", "plugin") { raw -> WrappedObject("plugin", (raw as PluginEnableEvent).plugin) },
                    param("pluginName", "string") { raw -> (raw as PluginEnableEvent).plugin.name }
                ),
                false,
                PluginEnableEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_plugin_disable",
                listOf(
                    param("plugin", "plugin") { raw -> WrappedObject("plugin", (raw as PluginDisableEvent).plugin) },
                    param("pluginName", "string") { raw -> (raw as PluginDisableEvent).plugin.name }
                ),
                false,
                PluginDisableEvent::class.java
            )
        )

        r.registerEvent(
            EventDefinition(
                "on_chat",
                listOf(
                    param("player", "player") { raw -> (raw as AsyncPlayerChatEvent).player },
                    param("message", "string") { raw -> (raw as AsyncPlayerChatEvent).message },
                    param("format", "string") { raw -> (raw as AsyncPlayerChatEvent).format },
                    param("recipients", "array") { raw -> LTArray((raw as AsyncPlayerChatEvent).recipients.toMutableList<Any?>()) },
                    param("isAsynchronous", "boolean") { raw -> (raw as AsyncPlayerChatEvent).isAsynchronous }
                ),
                true,
                AsyncPlayerChatEvent::class.java
            )
        ) { raw -> (raw as AsyncPlayerChatEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_command_preprocess",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerCommandPreprocessEvent).player },
                    param("message", "string") { raw -> (raw as PlayerCommandPreprocessEvent).message },
                    param("label", "string") { raw -> (raw as PlayerCommandPreprocessEvent).message.removePrefix("/").substringBefore(" ") },
                    param("arguments", "array") { raw -> LTArray((raw as PlayerCommandPreprocessEvent).message.removePrefix("/").split(" ").drop(1).toMutableList<Any?>()) },
                    param("recipients", "array") { raw -> LTArray((raw as PlayerCommandPreprocessEvent).recipients.toMutableList<Any?>()) }
                ),
                true,
                PlayerCommandPreprocessEvent::class.java
            )
        ) { raw -> (raw as PlayerCommandPreprocessEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_player_held_item_change",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerItemHeldEvent).player },
                    param("previous_slot", "number") { raw -> (raw as PlayerItemHeldEvent).previousSlot },
                    param("new_slot", "number") { raw -> (raw as PlayerItemHeldEvent).newSlot },
                    param("previousItem", "item") { raw -> (raw as PlayerItemHeldEvent).player.inventory.getItem((raw as PlayerItemHeldEvent).previousSlot) },
                    param("newItem", "item") { raw -> (raw as PlayerItemHeldEvent).player.inventory.getItem((raw as PlayerItemHeldEvent).newSlot) }
                ),
                false,
                PlayerItemHeldEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_projectile_hit",
                listOf(
                    param("entity", "entity") { raw -> (raw as ProjectileHitEvent).entity },
                    param("hit_entity", "entity") { raw -> (raw as ProjectileHitEvent).hitEntity },
                    param("hit_block", "block") { raw -> (raw as ProjectileHitEvent).hitBlock },
                    param("hitBlockFace", "string") { raw -> (raw as ProjectileHitEvent).hitBlockFace?.name },
                    param("shooter", "entity") { raw -> (raw as ProjectileHitEvent).entity.shooter as? Entity },
                    param("location", "location") { raw -> (raw as ProjectileHitEvent).entity.location }
                ),
                false,
                ProjectileHitEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_entity_combust",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityCombustEvent).entity },
                    param("duration", "number") { raw -> (raw as EntityCombustEvent).duration },
                    param("combusterEntity", "entity") { raw -> (raw as? EntityCombustByEntityEvent)?.combuster },
                    param("combusterBlock", "block") { raw -> (raw as? EntityCombustByBlockEvent)?.combuster }
                ),
                true,
                EntityCombustEvent::class.java
            )
        ) { raw -> (raw as EntityCombustEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_regain_health",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityRegainHealthEvent).entity },
                    param("amount", "number") { raw -> (raw as EntityRegainHealthEvent).amount },
                    param("regainReason", "string") { raw -> (raw as EntityRegainHealthEvent).regainReason.name },
                    param("isFastRegen", "boolean") { raw -> (raw as EntityRegainHealthEvent).isFastRegen }
                ),
                true,
                EntityRegainHealthEvent::class.java
            )
        ) { raw -> (raw as EntityRegainHealthEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_pickup_item",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityPickupItemEvent).entity },
                    param("item", "item") { raw -> (raw as EntityPickupItemEvent).item.itemStack },
                    param("itemEntity", "entity") { raw -> (raw as EntityPickupItemEvent).item },
                    param("remaining", "int") { raw -> (raw as EntityPickupItemEvent).remaining.toLong() }
                ),
                true,
                EntityPickupItemEvent::class.java
            )
        ) { raw -> (raw as EntityPickupItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_drop_item",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityDropItemEvent).entity },
                    param("item", "item") { raw -> (raw as EntityDropItemEvent).itemDrop.itemStack },
                    param("itemDrop", "entity") { raw -> (raw as EntityDropItemEvent).itemDrop }
                ),
                true,
                EntityDropItemEvent::class.java
            )
        ) { raw -> (raw as EntityDropItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_regain_air",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityAirChangeEvent).entity },
                    param("amount", "number") { raw -> (raw as EntityAirChangeEvent).amount }
                ),
                true,
                EntityAirChangeEvent::class.java
            )
        ) { raw -> (raw as EntityAirChangeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_fertilize",
                listOf(
                    param("block", "block") { raw -> (raw as BlockFertilizeEvent).block },
                    param("player", "player") { raw -> (raw as BlockFertilizeEvent).player },
                    param("blocks", "array") { raw -> LTArray((raw as BlockFertilizeEvent).blocks.map { it.block as Any? }.toMutableList()) },
                    param("location", "location") { raw -> (raw as BlockFertilizeEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockFertilizeEvent).block.world }
                ),
                true,
                BlockFertilizeEvent::class.java
            )
        ) { raw -> (raw as BlockFertilizeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_spread",
                listOf(
                    param("block", "block") { raw -> (raw as BlockSpreadEvent).block },
                    param("source", "block") { raw -> (raw as BlockSpreadEvent).source },
                    param("newState", "string") { raw -> (raw as BlockSpreadEvent).newState.type.name },
                    param("location", "location") { raw -> (raw as BlockSpreadEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockSpreadEvent).block.world }
                ),
                true,
                BlockSpreadEvent::class.java
            )
        ) { raw -> (raw as BlockSpreadEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_from_to",
                listOf(
                    param("block", "block") { raw -> (raw as BlockFromToEvent).block },
                    param("destination", "block") { raw -> (raw as BlockFromToEvent).toBlock },
                    param("face", "string") { raw -> (raw as BlockFromToEvent).face.name },
                    param("location", "location") { raw -> (raw as BlockFromToEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockFromToEvent).block.world }
                ),
                true,
                BlockFromToEvent::class.java
            )
        ) { raw -> (raw as BlockFromToEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_hanging_break",
                listOf(
                    param("entity", "entity") { raw -> (raw as HangingBreakEvent).entity },
                    param("cause", "string") { raw -> (raw as HangingBreakEvent).cause.name },
                    param("remover", "entity") { raw -> (raw as? HangingBreakByEntityEvent)?.remover },
                    param("location", "location") { raw -> (raw as HangingBreakEvent).entity.location }
                ),
                true,
                HangingBreakEvent::class.java
            )
        ) { raw -> (raw as HangingBreakEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_hanging_place",
                listOf(
                    param("entity", "entity") { raw -> (raw as HangingPlaceEvent).entity },
                    param("player", "player") { raw -> (raw as HangingPlaceEvent).player },
                    param("block", "block") { raw -> (raw as HangingPlaceEvent).block },
                    param("blockFace", "string") { raw -> (raw as HangingPlaceEvent).blockFace.name },
                    param("itemStack", "item") { raw -> (raw as HangingPlaceEvent).itemStack },
                    param("hand", "string") { raw -> (raw as HangingPlaceEvent).hand?.name }
                ),
                true,
                HangingPlaceEvent::class.java
            )
        ) { raw -> (raw as HangingPlaceEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_server_command",
                listOf(
                    param("sender", "sender") { raw -> (raw as ServerCommandEvent).sender },
                    param("command", "string") { raw -> (raw as ServerCommandEvent).command },
                    param("label", "string") { raw -> (raw as ServerCommandEvent).command.removePrefix("/").substringBefore(" ") },
                    param("arguments", "array") { raw -> LTArray((raw as ServerCommandEvent).command.removePrefix("/").split(" ").drop(1).toMutableList<Any?>()) }
                ),
                true,
                ServerCommandEvent::class.java
            )
        ) { raw -> (raw as ServerCommandEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_server_list_ping",
                listOf(
                    param("address", "string") { raw -> (raw as ServerListPingEvent).address.hostAddress },
                    param("motd", "string") { raw -> PlainTextComponentSerializer.plainText().serialize((raw as ServerListPingEvent).motd()) },
                    param("numPlayers", "int") { raw -> (raw as ServerListPingEvent).numPlayers.toLong() },
                    param("maxPlayers", "int") { raw -> (raw as ServerListPingEvent).maxPlayers.toLong() },
                    param("hostname", "string") { raw -> (raw as ServerListPingEvent).hostname }
                ),
                false,
                ServerListPingEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_vehicle_damage",
                listOf(
                    param("vehicle", "entity") { raw -> (raw as VehicleDamageEvent).vehicle },
                    param("attacker", "entity") { raw -> (raw as VehicleDamageEvent).attacker },
                    param("damage", "number") { raw -> (raw as VehicleDamageEvent).damage },
                    param("location", "location") { raw -> (raw as VehicleDamageEvent).vehicle.location }
                ),
                true,
                VehicleDamageEvent::class.java
            )
        ) { raw -> (raw as VehicleDamageEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_vehicle_destroy",
                listOf(
                    param("vehicle", "entity") { raw -> (raw as VehicleDestroyEvent).vehicle },
                    param("attacker", "entity") { raw -> (raw as VehicleDestroyEvent).attacker },
                    param("location", "location") { raw -> (raw as VehicleDestroyEvent).vehicle.location }
                ),
                true,
                VehicleDestroyEvent::class.java
            )
        ) { raw -> (raw as VehicleDestroyEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_enter_portal",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityPortalEnterEvent).entity },
                    param("location", "location") { raw -> (raw as EntityPortalEnterEvent).location },
                    param("portalType", "string") { raw -> (raw as EntityPortalEnterEvent).portalType.name },
                    param("world", "world") { raw -> (raw as EntityPortalEnterEvent).location.world }
                ),
                false,
                EntityPortalEnterEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_player_changed_world",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerChangedWorldEvent).player },
                    param("from_world", "world") { raw -> (raw as PlayerChangedWorldEvent).from },
                    param("to_world", "world") { raw -> (raw as PlayerChangedWorldEvent).player.world }
                ),
                false,
                PlayerChangedWorldEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_player_locale_change",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerLocaleChangeEvent).player },
                    param("locale", "string") { raw -> (raw as PlayerLocaleChangeEvent).locale().toLanguageTag() }
                ),
                false,
                PlayerLocaleChangeEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_player_resource_pack_status",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerResourcePackStatusEvent).player },
                    param("status", "string") { raw -> (raw as PlayerResourcePackStatusEvent).status.name },
                    param("id", "string") { raw -> (raw as PlayerResourcePackStatusEvent).id.toString() }
                ),
                false,
                PlayerResourcePackStatusEvent::class.java
            )
        )
    }
}
EOF

echo "Tamamlandi. Yedek dizini: $BACKUP_DIR"
