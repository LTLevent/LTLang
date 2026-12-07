# LTLang Slash Command Wiki

LTLang gives you two related command systems:

- **CommandAPI** — plain commands (`registerCommand`), the simplest option.
- **SlashCommandAPI** — a richer system on top of the same engine (`registerSlashCommand`), with permissions, cooldowns, subcommands, arguments, options and tab completion.

Both are built on Bukkit's classic command map (not Paper's native Brigadier slash commands), so every registered command still works exactly like a normal `/command` typed in chat or console.

This page documents every CommandAPI / SlashCommandAPI function and every event they can fire, with a working example under each one.

---

## Table of Contents

- [Core Concepts](#core-concepts)
- [The `command` Object](#the-command-object)
- [CommandAPI (plain commands)](#commandapi-plain-commands)
- [SlashCommandAPI (advanced commands)](#slashcommandapi-advanced-commands)
- [The `registeredcommand` Object](#the-registeredcommand-object)
- [Events](#events)

---

## Core Concepts

A command you register is always backed by a **handler function** — a normal LTLang function you write, with this exact signature:

```
function myHandler(sender, command):
    # sender -> the Player who ran the command, or a string (sender name) if run from console
    # command -> a "command" object: label, arguments, full text, sender
    send(sender, "You ran: " + command.label)
    return true
```

- Returning `true` (or returning nothing) marks the command as **successfully completed** — fires `on_slash_command_execute` (and `on_slash_command_complete` for slash commands).
- Returning `false` **cancels** the command — fires `on_slash_command_cancel` instead. There is no live Bukkit event to call `event.cancel()` on here (command dispatch isn't a cancellable Bukkit event), so `return false` is how a handler cancels its own command.

---

## The `command` Object

Every handler and every slash command event receives a `command` object (or you can build one yourself via `on_command`). It is a read-only snapshot of one command invocation.

| Property / Method | Returns | Description |
|---|---|---|
| `command.label` / `command.getLabel()` | string | The command name as typed (without the leading `/`) |
| `command.arguments` / `command.getArguments()` | array | All arguments as an array of strings |
| `command.getArgument(index)` | string or null | A single argument by position, or `null` if missing |
| `command.fullText` / `command.getFullText()` | string | The full command line (label + arguments, space-joined) |
| `command.sender` / `command.getSender()` | player or string | The player who ran it, or the sender's name if run from console |

```
function infoHandler(sender, command):
    send(sender, "Label: " + command.label)
    send(sender, "Full text: " + command.fullText)
    send(sender, "Arg count: " + str(len(command.arguments)))
    if len(command.arguments) > 0:
        send(sender, "First arg: " + command.getArgument(0))
    return true

registerCommand("info", "infoHandler")
```

---

## CommandAPI (plain commands)

### `registerCommand(name, handlerFunctionName)`

Registers a plain `/name` command backed by a handler function. Overwrites any previous command with the same name.

```
function pingHandler(sender, command):
    send(sender, "Pong!")
    return true

registerCommand("ping", "pingHandler")
```

### `unregisterCommand(name)`

Removes a previously registered command (plain or slash) from the server entirely.

```
unregisterCommand("ping")
```

### `getCommand(name)`

Returns a [`registeredcommand`](#the-registeredcommand-object) object for an existing command, or `null` if it doesn't exist.

```
var cmd = getCommand("ping")
if cmd != null:
    log("ping command usage: " + cmd.name)
```

### `getCommands()`

Returns an array of every registered command (plain and slash) as `registeredcommand` objects.

```
for cmd in getCommands():
    log("Registered command: " + cmd.name)
```

### `executeCommand(sender, commandLine)`

Runs a command line as if `sender` typed it. `sender` can be a player object or `null`/anything unresolvable (falls back to console). Returns `true`/`false` for success.

```
event on_join(player):
    executeCommand(player, "ping")
```

---

## SlashCommandAPI (advanced commands)

### `registerSlashCommand(name, description, handlerFunctionName)`

Registers an advanced command. Immediately fires [`on_slash_command`](#on_slash_command).

```
function shopHandler(sender, command):
    send(sender, "Welcome to the shop!")
    return true

registerSlashCommand("shop", "Opens the server shop", "shopHandler")
```

### `unregisterSlashCommand(name)`

Same as `unregisterCommand`, kept as a separate name for clarity when working with slash commands.

```
unregisterSlashCommand("shop")
```

### `getSlashCommand(name)`

Like `getCommand`, but only returns the command if it was registered as a slash command (returns `null` otherwise).

```
var shop = getSlashCommand("shop")
log("Is shop registered as a slash command? " + str(shop != null))
```

### `getSlashCommands()`

Returns an array of every slash command (plain commands are excluded) as `registeredcommand` objects.

```
for cmd in getSlashCommands():
    log("Slash command: " + cmd.name)
```

### `reloadSlashCommands()`

Re-binds every registered command (plain and slash) to the server's command map. Useful after bulk changes.

```
reloadSlashCommands()
```

### `setSlashCommandPermission(name, permission)`

Requires `permission` to run the command. Fires `on_slash_command_permission_check` on every attempt.

```
registerSlashCommand("admin", "Admin tools", "adminHandler")
setSlashCommandPermission("admin", "myserver.admin")
```

### `addSlashCommandPermission(name, permission)`

Currently behaves exactly like `setSlashCommandPermission` — only one base permission is stored per command, so "adding" one replaces the previous one.

```
addSlashCommandPermission("admin", "myserver.admin.use")
```

### `setSlashCommandAliases(name, [alias1, alias2, ...])`

Sets alternate names that also trigger the command.

```
setSlashCommandAliases("shop", ["store", "market"])
```

### `setSlashCommandDescription(name, description)`

```
setSlashCommandDescription("shop", "Browse and buy items")
```

### `setSlashCommandUsage(name, usage)`

Sets the usage string shown by Bukkit's built-in help/usage messages.

```
setSlashCommandUsage("shop", "/shop [category]")
```

### `setSlashCommandCooldown(name, seconds)`

Players must wait `seconds` between uses. Fires `on_slash_command_cooldown` while on cooldown. Cooldowns are tracked per player name and only apply to player senders (not console).

```
setSlashCommandCooldown("shop", 5)
```

### `setSlashCommandPlayerOnly(name, true|false)`

If `true`, console senders are rejected with a message and the command handler never runs.

```
setSlashCommandPlayerOnly("shop", true)
```

### `setSlashCommandConsoleAllowed(name, true|false)`

If `false`, console cannot run the command at all (rejected before the handler runs). Default is `true`.

```
setSlashCommandConsoleAllowed("shop", false)
```

### `addSlashCommandArgument(name, argumentName, type)`

Declares a positional argument for documentation/event purposes. `type` is a free-form label (e.g. `"string"`, `"number"`, `"player"`) — it is **not enforced or parsed automatically**, it is only reported through `on_slash_command_argument`. You still read the real value with `command.getArgument(index)`.

```
addSlashCommandArgument("shop", "category", "string")
```

### `addSlashCommandOption(name, optionName, type, required)`

Declares a `--option` / `--option=value` style flag. If `required` is `true` and the sender omits it, the command is rejected automatically with a "Missing required option" message, and the handler never runs.

```
addSlashCommandOption("shop", "page", "number", false)
```

```
# player runs: /shop --page=2
# fires on_slash_command_option with option="page", value="2"
```

### `addSlashCommandSubcommand(name, subcommandName, description)`

Declares a subcommand name. This is informational — if the first argument matches, `on_slash_command_subcommand` fires, but your handler still has to branch on `command.getArgument(0)` itself.

```
addSlashCommandSubcommand("shop", "buy", "Buy an item")
addSlashCommandSubcommand("shop", "sell", "Sell an item")

function shopHandler(sender, command):
    var sub = command.getArgument(0)
    switch sub:
        case "buy":
            send(sender, "Opening buy menu...")
        case "sell":
            send(sender, "Opening sell menu...")
        default:
            send(sender, "Usage: /shop buy|sell")
    return true
```

### `getSlashCommandArguments(name)`

Returns an array of the **argument names** declared with `addSlashCommandArgument` (not their types or values).

```
log("shop arguments: " + str(getSlashCommandArguments("shop")))
```

### `getSlashCommandOptions(name)`

Returns an array of the **option names** declared with `addSlashCommandOption`.

```
log("shop options: " + str(getSlashCommandOptions("shop")))
```

### `suggestSlashCommand(name, [suggestion1, suggestion2, ...])`

Sets a fixed, static list of tab-complete suggestions for every argument position. For suggestions that change based on what the player already typed, use `setSlashCommandTabCompleter` instead.

```
suggestSlashCommand("shop", ["buy", "sell", "list"])
```

### `setSlashCommandTabCompleter(name, tabCompleterFunctionName)`

Registers a function that computes tab-completion dynamically. Signature:

```
function myTabCompleter(sender, args):
    # sender -> player (or null if unresolved)
    # args   -> array of strings already typed
    return ["optionA", "optionB"]
```

```
function shopTabComplete(sender, args):
    if len(args) == 1:
        return ["buy", "sell", "list"]
    return []

setSlashCommandTabCompleter("shop", "shopTabComplete")
```

### `executeSlashCommand(sender, commandLine)`

Same behavior as `executeCommand`, provided as a separate name for symmetry with the rest of the SlashCommandAPI.

```
executeSlashCommand(player, "shop buy")
```

---

## The `registeredcommand` Object

Returned by `getCommand`, `getCommands`, `getSlashCommand`, `getSlashCommands`.

| Property / Method | Description |
|---|---|
| `name` | The command's registered name |
| `.setPermission(permission)` | Same effect as `setSlashCommandPermission` |
| `.setDescription(description)` | Same effect as `setSlashCommandDescription` |
| `.setAliases([a, b, ...])` | Same effect as `setSlashCommandAliases` |
| `.setUsage(usage)` | Same effect as `setSlashCommandUsage` |
| `.setTabCompleter(functionName)` | Same effect as `setSlashCommandTabCompleter` |

```
var cmd = getCommand("shop")
if cmd != null:
    cmd.setDescription("The server shop")
    cmd.setAliases(["store"])
```

---

## Events

All slash-command events below are **programmatic** (not real Bukkit events): they cannot be cancelled with `event.cancel()`. The only exception in this whole page is `on_command`, which is backed by a real, cancellable Bukkit event.

Every event except `on_slash_command` and `on_command` receives two parameters: `sender` (player or sender name string) and `command` (a [command object](#the-command-object)).

Event parameters are matched **by name**, not by position — you only need to list the ones you actually use, in any order, and any name you don't list is simply not available to that handler. For example `event on_slash_command_cooldown(remainingSeconds):` alone is valid if you don't need `sender`/`command` in that handler.

### `on_command`

Fires for **every** command typed in chat (`/...`), for *any* command on the server — not just ones registered via CommandAPI. This is a real, cancellable Bukkit event (backed by `PlayerCommandPreprocessEvent`).

```
event on_command(player, command):
    log(player.name + " ran: /" + command.fullText)
    if command.label == "op":
        send(player, "Nice try.")
        event.cancel()
```

### `on_slash_command`

Fires once, immediately, when `registerSlashCommand` is called — not on every use. Parameter: `name` (the command's name).

```
event on_slash_command(name):
    log("A slash command was just registered: " + name)
```

### `on_slash_command_permission_check`

Fires every time a permission-gated command is attempted, whether or not the sender passed. Extra parameters: `permission`, `allowed` (boolean).

```
event on_slash_command_permission_check(sender, command, permission, allowed):
    log(command.sender + " checked permission '" + permission + "': " + str(allowed))
```

### `on_slash_command_cooldown`

Fires when a sender tries to use a command that's still on cooldown. Extra parameter: `remainingSeconds`.

```
event on_slash_command_cooldown(sender, command, remainingSeconds):
    log("Still on cooldown for " + str(remainingSeconds) + " more seconds")
```

### `on_slash_command_unknown`

Fires if a command was registered but somehow has no handler function attached (misconfiguration safety net).

```
event on_slash_command_unknown(sender, command):
    warn("Command '" + command.label + "' has no handler!")
```

### `on_slash_command_preprocess`

Fires right before argument/option/subcommand checks and the handler run, for every successful dispatch attempt that got past permission/cooldown checks.

```
event on_slash_command_preprocess(sender, command):
    log("About to process: /" + command.fullText)
```

### `on_slash_command_subcommand`

Fires when the first argument matches a declared subcommand. Extra parameter: `subcommand`.

```
event on_slash_command_subcommand(sender, command, subcommand):
    log("Subcommand used: " + subcommand)
```

### `on_slash_command_argument`

Fires once per declared argument that was actually supplied. Extra parameters: `argument` (its declared name), `value` (what was typed).

```
event on_slash_command_argument(sender, command, argument, value):
    log("Argument '" + argument + "' = '" + value + "'")
```

### `on_slash_command_option`

Fires once per declared `--option` that was found in the arguments. Extra parameters: `option`, `value` (empty string if the option had no `=value` part).

```
event on_slash_command_option(sender, command, option, value):
    log("Option --" + option + " = " + value)
```

### `on_slash_command_cancel`

Fires when the handler function returns `false`.

```
function riskyHandler(sender, command):
    if not sender.hasPermission("myserver.risky"):
        return false
    send(sender, "Doing something risky...")
    return true

event on_slash_command_cancel(sender, command):
    log(command.sender + "'s command was cancelled by its own handler")
```

### `on_slash_command_execute`

Fires when the handler completes without returning `false` (plain commands and slash commands both fire this).

```
event on_slash_command_execute(sender, command):
    log("/" + command.label + " executed successfully")
```

### `on_slash_command_complete`

Fires right after `on_slash_command_execute`, but **only** for commands registered through `registerSlashCommand` (not plain `registerCommand` ones).

```
event on_slash_command_complete(sender, command):
    log("Slash command fully completed: /" + command.label)
```

### `on_slash_command_error`

Fires if the handler function throws an error (script bug or an unexpected exception). Extra parameter: `error` (the error message as a string). The sender automatically gets a generic "An error occurred" chat message; this event is for your own logging/alerting.

```
event on_slash_command_error(sender, command):
    warn("Command /" + command.label + " failed")
```

### `on_slash_command_tab_complete`

Fires every time the server asks for tab-completion suggestions for the command, before any suggestion function/list runs.

```
event on_slash_command_tab_complete(sender, command):
    log("Tab-completing: /" + command.fullText)
```

### `on_slash_command_suggest`

Fires only when `suggestSlashCommand` (static suggestions) is what answers the tab-complete request. Extra parameter: `suggestions` (array). Not fired when a dynamic tab completer function is used instead.

```
event on_slash_command_suggest(sender, command, suggestions):
    log("Suggested: " + str(suggestions))
```

---

## Full Example

```
function shopHandler(sender, command):
    if type(sender) == "string":
        log("Console tried to open the shop")
        return false

    var sub = command.getArgument(0)
    switch sub:
        case "buy":
            send(sender, "Opening buy menu...")
        case "sell":
            send(sender, "Opening sell menu...")
        default:
            send(sender, "Usage: /shop buy|sell")
    return true

function shopTabComplete(sender, args):
    if len(args) == 1:
        return ["buy", "sell"]
    return []

registerSlashCommand("shop", "The server shop", "shopHandler")
setSlashCommandPermission("shop", "myserver.shop.use")
setSlashCommandPlayerOnly("shop", true)
setSlashCommandCooldown("shop", 3)
setSlashCommandAliases("shop", ["store"])
addSlashCommandSubcommand("shop", "buy", "Buy an item")
addSlashCommandSubcommand("shop", "sell", "Sell an item")
setSlashCommandTabCompleter("shop", "shopTabComplete")

event on_slash_command_cooldown(sender, command, remainingSeconds):
    log(command.sender + " hit the shop cooldown (" + str(remainingSeconds) + "s left)")

event on_slash_command_error(sender, command):
    warn("Shop command crashed for " + command.sender)
```
