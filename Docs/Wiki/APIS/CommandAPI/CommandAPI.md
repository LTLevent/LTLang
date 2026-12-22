# SlashCommandAPI

The SlashCommandAPI lets LTLang scripts register, configure, manage and execute custom Minecraft server commands. It supports registration, permissions, player-only and console rules, cooldowns, arguments, options, subcommands, aliases, tab completion and command events.

«Platform: Paper
API Type: Global Functions
Source: `bridge/CommandApi.kt` (class `CommandApi`)»

All functions are global. No namespace or import is required.

> This page was written against the source code of LTLang 3.0.0. Behaviour that differs from what you might expect is marked **Note** and collected in section 17.

---

## 1. How It Works

When a script calls `registerSlashCommand`, LTLang creates a Bukkit command object (`ScriptCommand`) and registers it in the server's command map under the plugin name. When a player or the console runs the command, `ScriptCommand.execute` runs these steps in order:

1. **Player-only check** — if the command is player-only and the sender is not a player, the sender gets a message and the handler does not run.
2. **Console check** — if console use is disabled and the sender is not a player, the sender gets a message and the handler does not run.
3. **Permission check** — if a permission is set, `on_slash_command_permission_check` fires. If the sender lacks the permission, the sender gets a message and the handler does not run.
4. **Cooldown check** — for players only, if the cooldown is still active, the sender gets a message, `on_slash_command_cooldown` fires and the handler does not run.
5. **Handler lookup** — if no handler name is set, `on_slash_command_unknown` fires and the command stops.
6. **Preprocess** — `on_slash_command_preprocess` fires.
7. **Subcommand matching** — if the first argument equals a registered subcommand, `on_slash_command_subcommand` fires. The handler still runs.
8. **Argument events** — for each registered argument that has a value, `on_slash_command_argument` fires.
9. **Option checks** — for each registered option, LTLang looks for a word starting with `--name`. If found, `on_slash_command_option` fires. If it is required and missing, the sender gets a message and the handler does not run.
10. **Handler call** — the script function named in `registerSlashCommand` is called with two parameters: the sender and the command object.
11. **Result** — if the handler returns `false`, `on_slash_command_cancel` fires. Any other result fires `on_slash_command_execute` and, for commands registered with `registerSlashCommand`, `on_slash_command_complete`.

```
function helloCommand(sender, command):
    sender.sendMessage("Hello from LTLang!")

registerSlashCommand("hello", "A simple hello command", "helloCommand")
```

Players type `/hello` and the handler runs. The two parameters are:

| Parameter | Description |
|---|---|
| `sender` | The player who ran the command. For the console this is a **String** (`"CONSOLE"`), not an object, so `sender.sendMessage` will fail. See section 17. |
| `command` | A `command` object with the label, arguments and full text. See section 11. |

---

## 2. Command Registration and Management

### registerSlashCommand(name, description, handler)

Registers a new slash command and binds it to the server's command map.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Command name, used as `/name`. |
| `description` | String | No | Description shown in help. Defaults to an empty string. |
| `handler` | String | Yes | Name of the script function that runs the command. |

If `name` or `handler` is missing, a runtime error is raised. Registering a name that already exists replaces the stored specification. The `on_slash_command` event fires after registration.

```
function testCommand(sender, command):
    sender.sendMessage("Command executed!")

registerSlashCommand("test", "Test command", "testCommand")
```

### unregisterSlashCommand(name)

Removes the command from the stored list and unregisters it from the server's command map. Does nothing if the name is unknown.

```
unregisterSlashCommand("test")
```

### getSlashCommand(name)

Returns the `registeredcommand` object for a slash command, or `null` if no slash command has that name. Plain commands registered with `registerCommand` are not returned.

```
var cmd = getSlashCommand("test")

if cmd != null:
    print(cmd.name)
```

### getSlashCommands()

Returns an array of all registered slash commands (`registeredcommand` objects).

```
for cmd in getSlashCommands():
    print(cmd.name)
```

### reloadSlashCommands()

Re-binds every stored slash command to the server's command map. Use it after changing settings with the global functions, because some global setters do not re-bind on their own (see section 17).

```
reloadSlashCommands()
```

---

## 3. Permissions and Command Restrictions

### setSlashCommandPermission(name, permission)

Sets the permission node required to run the command. The sender's `hasPermission` check is done in the script, so the change takes effect immediately.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Command name. |
| `permission` | String | Yes | Permission node, for example `ltlang.admin`. |

```
setSlashCommandPermission("admin", "ltlang.admin")
```

If the sender lacks the permission, they see "You don't have permission to use this command." and the handler does not run. `on_slash_command_permission_check` fires in both cases with `allowed` set to true or false.

### addSlashCommandPermission(name, permission)

Same behaviour as `setSlashCommandPermission`. It exists for convenience.

### setSlashCommandPlayerOnly(name, value)

Restricts the command to players.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Command name. |
| `value` | Boolean | No | `true` enables player-only mode. If omitted, the value is `true`. Default when never called: `false`. |

```
setSlashCommandPlayerOnly("home", true)
```

A console sender who runs a player-only command receives "This command can only be used by players." The check runs before the console check.

### setSlashCommandConsoleAllowed(name, value)

Controls whether the console can run the command.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Command name. |
| `value` | Boolean | No | `true` allows the console. If omitted, the value is `true`. Default when never called: `true`. |

```
setSlashCommandConsoleAllowed("serverinfo", true)
```

If console use is disabled and the console runs the command, it receives "This command cannot be used from the console."

### setSlashCommandCooldown(name, seconds)

Sets a cooldown per player.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Command name. |
| `seconds` | Number | Yes | Cooldown in whole seconds. `0` disables it (default). |

```
setSlashCommandCooldown("reward", 60)
```

How it works: LTLang stores the time of the last successful start of the command for each player name. When the player runs it again, the remaining time is `seconds - (now - last)`. If it is above zero, the player sees "Please wait Ns before using this command again.", `on_slash_command_cooldown` fires with `remainingSeconds`, and the handler does not run.

Cooldowns are kept in memory per player name. They are lost on restart. Console senders are never cooldown-limited.

---

## 4. Command Configuration

### setSlashCommandDescription(name, description)

Changes the description stored for the command.

```
setSlashCommandDescription("help", "Displays server help")
```

### setSlashCommandUsage(name, usage)

Changes the usage text shown by Bukkit when the command is used incorrectly. Default is `/name`.

```
setSlashCommandUsage("home", "/home <player>")
```

### setSlashCommandAliases(name, aliases)

Sets alternative names. The command can then be run with any alias. This call re-binds the command.

| Parameter | Type | Description |
|---|---|---|
| `name` | String | Command name. |
| `aliases` | Array | Alternative names. |

```
setSlashCommandAliases("help", ["h", "support", "info"])
```

---

## 5. Arguments

Arguments are positional words after the command name. `/message Hello world` gives argument 0 = `Hello` and argument 1 = `world`.

### addSlashCommandArgument(name, argumentName, type)

Adds an argument specification. The argument is matched by position in the order the specifications were added.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Command name. |
| `argumentName` | String | Yes | Name that appears in the `on_slash_command_argument` event. |
| `type` | String | No | Declared type. Default `"string"`. |

```
addSlashCommandArgument("message", "text", "string")
```

For each argument specification that has a value at its position, `on_slash_command_argument` fires with `argument` set to the name and `value` set to the word. The `type` is stored but is **not validated or converted**. Every value arrives as a string.

### getSlashCommandArguments(name)

Returns an array of the registered argument names.

```
for argName in getSlashCommandArguments("message"):
    print(argName)
```

---

## 6. Options

Options use the form `--name=value`.

### addSlashCommandOption(name, optionName, type, required)

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Command name. |
| `optionName` | String | Yes | Option name without the dashes. |
| `type` | String | No | Declared type. Default `"string"`. Not validated. |
| `required` | Boolean | No | If `true` and the option is missing, the handler does not run. Default `false`. |

```
addSlashCommandOption("ban", "reason", "string", true)
```

Example input: `/ban Steve --reason=Griefing`

How the lookup works: LTLang looks for the first argument that starts with `--reason`. The value is the text after the first `=`. If there is no `=`, the value is an empty string. Because the match is a prefix match, `--reasonable` would also match an option named `reason`.

When the option is found, `on_slash_command_option` fires with `option` and `value`. When it is required and missing, the sender sees "Missing required option: --reason" and the handler does not run.

### getSlashCommandOptions(name)

Returns an array of the registered option names.

```
for optName in getSlashCommandOptions("ban"):
    print(optName)
```

---

## 7. Subcommands

Subcommands are named first words that a command can recognise.

### addSlashCommandSubcommand(name, subcommandName, description)

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Parent command name. |
| `subcommandName` | String | Yes | Subcommand word. |
| `description` | String | No | Description text. |

```
addSlashCommandSubcommand("server", "info", "Displays server information")
addSlashCommandSubcommand("server", "restart", "Restarts the server")
```

Possible usage: `/server info` or `/server restart`.

**Important:** subcommands do **not** route to separate handlers. Only one handler exists per command. When the first word matches a subcommand, `on_slash_command_subcommand` fires with `subcommand` set to that word, and the same handler then runs and receives the whole command. You must check `command.getArgument(0)` yourself inside the handler.

---

## 8. Tab Completion

Tab completion shows suggestions when a player presses TAB while typing the command.

### suggestSlashCommand(name, suggestions)

Sets a fixed list of suggestions.

| Parameter | Type | Description |
|---|---|---|
| `name` | String | Command name. |
| `suggestions` | Array | Strings to suggest. |

```
suggestSlashCommand("gamemode", ["survival", "creative", "adventure", "spectator"])
```

Static suggestions take priority. When they exist, the script tab completer is not called. `on_slash_command_suggest` fires with the list.

### setSlashCommandTabCompleter(name, handler)

Sets a script function that builds suggestions. It re-binds the command.

| Parameter | Type | Description |
|---|---|---|
| `name` | String | Command name. |
| `handler` | String | Name of the script function. |

The function receives:

| Parameter | Description |
|---|---|
| `player` | The sender's player object, or the sender's name as a string for the console. |
| `args` | An array of the arguments typed so far. |

It must return an array of strings. If it returns something else, or raises an error, the player gets no suggestions and the error is logged.

```
function gameModeSuggestions(player, args):
    return ["survival", "creative", "adventure", "spectator"]

setSlashCommandTabCompleter("gamemode", "gameModeSuggestions")
```

`on_slash_command_tab_complete` fires every time completion is requested, whether suggestions come from the static list or the script function.

---

## 9. Command Execution

### executeSlashCommand(sender, commandLine)

Runs a command as the given sender through Bukkit's command dispatcher. It runs on the main server thread.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `sender` | Player or null | No | Sender. If it cannot be resolved to an online player, the console is used. |
| `commandLine` | String | Yes | Command text **without** the leading slash. |

Returns `true` if Bukkit accepted the command, otherwise `false`.

```
executeSlashCommand(null, "say Hello from LTLang")
executeSlashCommand(player, "spawn")
```

---

## 10. Events

All slash command events are dispatched by LTLang. They are notifications. They cannot cancel the command, and returning a value from them has no effect on the command.

Every event receives `sender` (a player, or the console name as a string) and `command` (the command object) unless the table says otherwise.

| Event | Extra parameters | When it fires |
|---|---|---|
| `on_slash_command` | `name` | A slash command is registered. Only `name` is passed; there is no `sender` or `command`. |
| `on_slash_command_permission_check` | `permission`, `allowed` | A command with a permission is run. Fires whether allowed or denied. |
| `on_slash_command_cooldown` | `remainingSeconds` | A player runs the command while on cooldown. |
| `on_slash_command_preprocess` | none | Just before the handler, after the checks above. |
| `on_slash_command_unknown` | none | The command has no handler name. |
| `on_slash_command_subcommand` | `subcommand` | The first argument matches a subcommand. |
| `on_slash_command_argument` | `argument`, `value` | Fires once for each argument that has a value. |
| `on_slash_command_option` | `option`, `value` | A registered option is found. `value` may be empty. |
| `on_slash_command_execute` | none | The handler returned something other than `false`. |
| `on_slash_command_complete` | none | Same as execute, for slash commands. |
| `on_slash_command_cancel` | none | The handler returned exactly `false`. |
| `on_slash_command_error` | `error` | An unexpected error escaped the handler (see section 17). |
| `on_slash_command_tab_complete` | none | Tab completion was requested. |
| `on_slash_command_suggest` | `suggestions` | Static suggestions were returned. |

### on_slash_command(name)

```
on_slash_command(name):
    print("Registered command: " + name)
```

### on_slash_command_permission_check(sender, command, permission, allowed)

```
on_slash_command_permission_check(sender, command, permission, allowed):
    if not allowed:
        print("Denied " + permission + " for " + command.getLabel())
```

### on_slash_command_cooldown(sender, command, remainingSeconds)

```
on_slash_command_cooldown(sender, command, remainingSeconds):
    print(command.getLabel() + " is on cooldown: " + remainingSeconds + "s")
```

### on_slash_command_preprocess(sender, command)

```
on_slash_command_preprocess(sender, command):
    print("Running " + command.getLabel())
```

### on_slash_command_subcommand(sender, command, subcommand)

```
on_slash_command_subcommand(sender, command, subcommand):
    print("Subcommand: " + subcommand)
```

### on_slash_command_argument(sender, command, argument, value)

```
on_slash_command_argument(sender, command, argument, value):
    print(argument + " = " + value)
```

### on_slash_command_option(sender, command, option, value)

```
on_slash_command_option(sender, command, option, value):
    print("Option " + option + " = " + value)
```

### on_slash_command_execute(sender, command)

```
on_slash_command_execute(sender, command):
    print("Handler accepted " + command.getLabel())
```

### on_slash_command_complete(sender, command)

Fires only for commands registered with `registerSlashCommand`.

```
on_slash_command_complete(sender, command):
    print("Completed " + command.getLabel())
```

### on_slash_command_cancel(sender, command)

Fires when the handler returns `false`. It does not undo anything the handler already did.

```
on_slash_command_cancel(sender, command):
    print("Rejected " + command.getLabel())
```

### on_slash_command_unknown(sender, command)

```
on_slash_command_unknown(sender, command):
    print("No handler for " + command.getLabel())
```

### on_slash_command_error(sender, command, error)

```
on_slash_command_error(sender, command, error):
    print("Error in " + command.getLabel() + ": " + error)
```

### on_slash_command_tab_complete(sender, command)

```
on_slash_command_tab_complete(sender, command):
    print("Tab completion for " + command.getLabel())
```

### on_slash_command_suggest(sender, command, suggestions)

```
on_slash_command_suggest(sender, command, suggestions):
    print("Offered " + suggestions.size() + " suggestions")
```

---

## 11. Command Object

The handler and the event handlers receive a `command` object of type `command`.

### Properties

| Property | Type | Description |
|---|---|---|
| `label` | String | The label the sender typed, for example `hello`. |
| `arguments` | Array | Arguments after the label. |
| `fullText` | String | Label and arguments joined by spaces, without the slash. |
| `sender` | Player or CommandSender | The original Bukkit sender. |

### Methods

| Method | Returns | Description |
|---|---|---|
| `getLabel()` | String | Same as `label`. |
| `getArguments()` | Array | Same as `arguments`. |
| `getArgument(index)` | String | Argument at a zero-based index. |
| `getFullText()` | String | Same as `fullText`. |
| `getSender()` | Player or CommandSender | Same as `sender`. |

```
var first = command.getArgument(0)
print("First argument: " + first)
```

Note: `getArgument` with an index past the end of the array raises an error in the script. Check `command.arguments.size()` first.

---

## 12. RegisteredCommand Object

`getSlashCommand` and `getSlashCommands` return `registeredcommand` objects.

### Properties

| Property | Type | Description |
|---|---|---|
| `name` | String | Command name. |

### Methods

| Method | Description |
|---|---|
| `setPermission(permission)` | Sets the permission and re-binds the command. |
| `setDescription(description)` | Sets the description and re-binds the command. |
| `setAliases(aliases)` | Sets aliases from an array and re-binds the command. |
| `setUsage(usage)` | Sets the usage text and re-binds the command. |
| `setTabCompleter(handler)` | Sets the script tab completer function name and re-binds the command. |
| `getDescription()` | Returns the description. |
| `getUsage()` | Returns the usage text. |
| `getAliases()` | Returns the aliases as an array. |

```
var cmd = getSlashCommand("help")

if cmd != null:
    cmd.setDescription("Displays updated help information")
    print(cmd.getUsage())
```

Only `name` is a property. Cooldown, player-only and console settings are not available on this object. Use the global functions for those.

---

## 13. Complete Example 1: Server Information

```
function serverInfoCommand(sender, command):
    sender.sendMessage("§6===== Server Information =====")
    sender.sendMessage("§eLabel: §f" + command.getLabel())
    sender.sendMessage("§eFull text: §f" + command.getFullText())
    sender.sendMessage("§aThe server is running!")

registerSlashCommand("serverinfo", "Displays server information", "serverInfoCommand")
setSlashCommandPermission("serverinfo", "ltlang.serverinfo")
setSlashCommandAliases("serverinfo", ["si", "server"])
setSlashCommandUsage("serverinfo", "/serverinfo")
```

Console access is allowed by default, and this example does not change it, so the console can run this command. Players can type `/serverinfo`, `/si` or `/server` if they have `ltlang.serverinfo`.

---

## 14. Complete Example 2: Gamemode Command

```
function gamemodeCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("§cUsage: /gamemode <survival|creative|adventure|spectator>")
        return false

    var mode = command.getArgument(0).toLowerCase()

    if mode == "survival":
        sender.setGameMode("SURVIVAL")
    elif mode == "creative":
        sender.setGameMode("CREATIVE")
    elif mode == "adventure":
        sender.setGameMode("ADVENTURE")
    elif mode == "spectator":
        sender.setGameMode("SPECTATOR")
    else:
        sender.sendMessage("§cInvalid gamemode.")
        return false

    sender.sendMessage("§aGamemode changed to " + mode + ".")

function gamemodeSuggestions(player, args):
    return ["survival", "creative", "adventure", "spectator"]

registerSlashCommand("gamemode", "Changes your gamemode", "gamemodeCommand")
setSlashCommandPermission("gamemode", "ltlang.gamemode")
setSlashCommandPlayerOnly("gamemode", true)
setSlashCommandCooldown("gamemode", 2)
addSlashCommandArgument("gamemode", "mode", "string")
setSlashCommandTabCompleter("gamemode", "gamemodeSuggestions")
```

Usage: `/gamemode survival`, `/gamemode creative`, and so on.

This example has no static suggestions, so re-binding caused by `setSlashCommandTabCompleter` does not lose anything. See section 17 for the case where it does.

---

## 15. Jackpot Example: Complete Server Command System

This example combines the whole API into one script: several commands, permissions, a player-only command, a console-enabled command, aliases, arguments, a required option, a subcommand, a cooldown, tab completion, event logging and command execution.

Console senders are a **String** (`"CONSOLE"`), so every helper checks for that before calling `sendMessage`.

```
// ---------- shared state ----------
var prefix = "§8[§bServer§8] §7"
var maintenance = false
var announcements = 0

// ---------- helpers ----------
function reply(sender, message):
    if sender == "CONSOLE":
        print(message)
    else:
        sender.sendMessage(prefix + message)

function isConsole(sender):
    return sender == "CONSOLE"

// ---------- /server ----------
function serverCommand(sender, command):
    if command.arguments.size() < 1:
        reply(sender, "§bUsage: /server <info|status|help>")
        return false

    var action = command.getArgument(0).toLowerCase()

    if action == "info":
        reply(sender, "Platform: Paper, Scripting: LTLang")
        return true

    if action == "status":
        if maintenance:
            reply(sender, "§cMaintenance mode is ON.")
        else:
            reply(sender, "§aServer is operating normally.")
        return true

    if action == "help":
        reply(sender, "§f/server info  §7- server information")
        reply(sender, "§f/server status §7- server status")
        reply(sender, "§f/announce <message> --reason=<text>")
        reply(sender, "§f/maintenance <on|off>")
        return true

    reply(sender, "§cUnknown subcommand: " + action)
    return false

function serverSuggestions(player, args):
    return ["info", "status", "help"]

registerSlashCommand("server", "Server management commands", "serverCommand")
setSlashCommandPermission("server", "server.command")
setSlashCommandConsoleAllowed("server", true)
setSlashCommandAliases("server", ["srv"])
setSlashCommandUsage("server", "/server <info|status|help>")
addSlashCommandArgument("server", "action", "string")
addSlashCommandSubcommand("server", "info", "Displays server information")
addSlashCommandSubcommand("server", "status", "Displays server status")
addSlashCommandSubcommand("server", "help", "Displays command help")
setSlashCommandTabCompleter("server", "serverSuggestions")

// ---------- /announce ----------
function announceCommand(sender, command):
    if command.arguments.size() < 1:
        reply(sender, "§cUsage: /announce <message> --reason=<text>")
        return false

    var text = ""
    var reasonPart = ""

    for word in command.getArguments():
        if word.startsWith("--reason="):
            reasonPart = word.split("=")[1]
        else:
            text = text + word + " "

    announcements = announcements + 1
    broadcast("§8[§6Announcement #" + announcements + "§8] §f" + text)

    if reasonPart != "":
        print("Announcement reason: " + reasonPart)

    reply(sender, "Announcement sent.")
    return true

registerSlashCommand("announce", "Broadcasts an announcement", "announceCommand")
setSlashCommandPermission("announce", "server.announce")
setSlashCommandConsoleAllowed("announce", true)
setSlashCommandAliases("announce", ["bc", "broadcast"])
setSlashCommandCooldown("announce", 10)
addSlashCommandArgument("announce", "message", "string")
addSlashCommandOption("announce", "reason", "string", false)

// ---------- /maintenance (console allowed, player-only off) ----------
function maintenanceCommand(sender, command):
    if command.arguments.size() < 1:
        reply(sender, "§cUsage: /maintenance <on|off>")
        return false

    var action = command.getArgument(0).toLowerCase()

    if action == "on":
        maintenance = true
        broadcast("§cThe server is now in maintenance mode.")
        reply(sender, "Maintenance enabled.")
        return true

    if action == "off":
        maintenance = false
        broadcast("§aThe server is open again.")
        reply(sender, "Maintenance disabled.")
        return true

    reply(sender, "§cInvalid option, use on or off.")
    return false

function maintenanceSuggestions(player, args):
    return ["on", "off"]

registerSlashCommand("maintenance", "Controls maintenance mode", "maintenanceCommand")
setSlashCommandPermission("maintenance", "server.maintenance")
setSlashCommandConsoleAllowed("maintenance", true)
setSlashCommandCooldown("maintenance", 3)
setSlashCommandAliases("maintenance", ["maint"])
addSlashCommandArgument("maintenance", "action", "string")
addSlashCommandSubcommand("maintenance", "on", "Enables maintenance")
addSlashCommandSubcommand("maintenance", "off", "Disables maintenance")
setSlashCommandTabCompleter("maintenance", "maintenanceSuggestions")

// ---------- /gift (player-only with cooldown and a required option) ----------
function giftCommand(sender, command):
    if command.arguments.size() < 1:
        reply(sender, "§cUsage: /gift <amount> --to=<player>")
        return false

    var amount = command.getArgument(0)
    var target = ""
    for word in command.getArguments():
        if word.startsWith("--to="):
            target = word.split("=")[1]

    reply(sender, "§aYou would send " + amount + " to " + target + ".")
    return true

registerSlashCommand("gift", "Sends a gift to another player", "giftCommand")
setSlashCommandPlayerOnly("gift", true)
setSlashCommandPermission("gift", "server.gift")
setSlashCommandCooldown("gift", 30)
addSlashCommandArgument("gift", "amount", "string")
addSlashCommandOption("gift", "to", "string", true)

// ---------- event logging ----------
on_slash_command(name):
    print("[SlashAPI] Registered: " + name)

on_slash_command_permission_check(sender, command, permission, allowed):
    if not allowed:
        print("[SlashAPI] Denied " + permission + " for " + command.getLabel())

on_slash_command_cooldown(sender, command, remainingSeconds):
    print("[SlashAPI] Cooldown " + remainingSeconds + "s on " + command.getLabel())

on_slash_command_option(sender, command, option, value):
    print("[SlashAPI] Option " + option + " = " + value)

on_slash_command_cancel(sender, command):
    print("[SlashAPI] Handler rejected " + command.getLabel())

on_slash_command_error(sender, command, error):
    print("[SlashAPI] Error in " + command.getLabel() + ": " + error)

// ---------- programmatic usage ----------
function runScheduledAnnouncement():
    executeSlashCommand(null, "announce Server restart in 5 minutes")

function showCommandInfo(sender):
    var cmd = getSlashCommand("server")

    if cmd == null:
        reply(sender, "§cThe server command is not registered.")
        return

    reply(sender, "Name: " + cmd.name)
    reply(sender, "Description: " + cmd.getDescription())
    reply(sender, "Usage: " + cmd.getUsage())

    for alias in cmd.getAliases():
        reply(sender, "Alias: " + alias)
```

Things to try:

```
/server info
/server status
/server help
/srv status

/announce Event starts at 20:00
/bc Welcome! --reason=greeting

/maintenance on
/maintenance off
/maint on

/gift 5 --to=Steve
```

Wait 10 seconds after `/announce` before running it again. `/gift` cannot be run from the console (player-only). `/server`, `/announce` and `/maintenance` allow the console; their replies go to the console log through `print`.

---

## 16. Important Notes

- Commands are registered through Bukkit's command map. This is not Discord slash commands and not Brigadier.
- Argument and option types are metadata only. Values are always strings. Nothing is validated.
- Subcommands fire events only. They do not route to separate handlers.
- Returning `false` from the handler fires `on_slash_command_cancel`. It does not undo actions the handler already performed.
- Cooldowns are per player name, in memory, and do not apply to the console.
- Static suggestions take priority over the script tab completer.
- Slash command events are notifications. They cannot cancel the command.

---

## 17. Known Behaviour and Limitations (from the source)

These points come from reading `CommandApi.kt`. They are behaviour you should plan for.

1. **Runtime errors inside the handler are logged, not reported as errors.** The handler is called through `callHandler`, which catches script runtime errors, logs them and returns `null`. Because `null` is not `false`, the command then fires `on_slash_command_execute` and `on_slash_command_complete`, and `on_slash_command_error` does **not** fire for these errors. Only unexpected Kotlin exceptions reach `on_slash_command_error`. Check the server log for script errors.

2. **Console sender is a string.** For the console, `sender` is `"CONSOLE"`, not an object. Calling `sender.sendMessage` on it fails. Use a check like `sender == "CONSOLE"` (see the jackpot example).

3. **Some global setters do not re-bind.** `setSlashCommandDescription` and `setSlashCommandUsage` update the stored specification only. The text Bukkit shows in help is updated when the command is re-bound. Call `reloadSlashCommands()` after changing them, or use the `registeredcommand` setters, which do re-bind.

4. **Static suggestions are lost on re-bind.** `suggestSlashCommand` stores the list on the current Bukkit command object. Any call that re-binds the command (`setSlashCommandAliases`, `setSlashCommandTabCompleter`, `reloadSlashCommands`, and the `registeredcommand` setters) creates a new Bukkit object, and the list is not carried over. Call `suggestSlashCommand` **after** these setters, or use a script tab completer instead.

5. **Option matching is a prefix match.** `--reason` also matches `--reasonable`. Choose option names that do not start with each other.

6. **Option value is empty without `=`.** `/cmd --reason` passes an empty string as the value.

7. **Required-option failure is silent to events.** When a required option is missing, only the sender message is sent. No cancel, execute or error event fires.

8. **Cooldown is set before the handler runs.** The start time is recorded when the command is accepted, so a handler that returns `false` still uses up the cooldown.

9. **`registerCommand` is not a slash command.** Commands registered with `registerCommand` are not returned by `getSlashCommand`, and `on_slash_command_complete` does not fire for them.

10. **Re-registering a name replaces the specification.** The previous Bukkit binding is only removed on the next bind, so avoid registering the same name twice in one script.

---

## 18. Function Reference

| Function | Description |
|---|---|
| `registerSlashCommand(name, description, handler)` | Registers a command. |
| `unregisterSlashCommand(name)` | Removes a command. |
| `getSlashCommand(name)` | Returns one slash command or `null`. |
| `getSlashCommands()` | Returns all slash commands. |
| `reloadSlashCommands()` | Re-binds all slash commands. |
| `setSlashCommandPermission(name, permission)` | Sets the required permission. |
| `addSlashCommandPermission(name, permission)` | Same as `setSlashCommandPermission`. |
| `setSlashCommandPlayerOnly(name, value)` | Restricts to players. |
| `setSlashCommandConsoleAllowed(name, value)` | Allows or blocks the console. |
| `setSlashCommandCooldown(name, seconds)` | Sets the per-player cooldown. |
| `setSlashCommandDescription(name, description)` | Sets the description. |
| `setSlashCommandUsage(name, usage)` | Sets the usage text. |
| `setSlashCommandAliases(name, aliases)` | Sets alias names. |
| `addSlashCommandArgument(name, argumentName, type)` | Adds an argument specification. |
| `getSlashCommandArguments(name)` | Lists argument names. |
| `addSlashCommandOption(name, optionName, type, required)` | Adds an option specification. |
| `getSlashCommandOptions(name)` | Lists option names. |
| `addSlashCommandSubcommand(name, subcommandName, description)` | Adds a subcommand specification. |
| `suggestSlashCommand(name, suggestions)` | Sets static tab suggestions. |
| `setSlashCommandTabCompleter(name, handler)` | Sets a script tab completer function. |
| `executeSlashCommand(sender, commandLine)` | Runs a command as a sender. |

---

## 19. Event Reference

| Event | Trigger |
|---|---|
| `on_slash_command` | A slash command is registered. |
| `on_slash_command_permission_check` | A command with a permission is run. |
| `on_slash_command_cooldown` | A player is blocked by the cooldown. |
| `on_slash_command_preprocess` | Just before the handler runs. |
| `on_slash_command_unknown` | The command has no handler name. |
| `on_slash_command_subcommand` | The first argument matches a subcommand. |
| `on_slash_command_argument` | An argument has a value. |
| `on_slash_command_option` | An option is found. |
| `on_slash_command_execute` | The handler returns something other than `false`. |
| `on_slash_command_complete` | The handler finishes for a slash command. |
| `on_slash_command_cancel` | The handler returns `false`. |
| `on_slash_command_error` | An unexpected Kotlin exception escapes the handler. |
| `on_slash_command_tab_complete` | Tab completion is requested. |
| `on_slash_command_suggest` | Static suggestions are returned. |
