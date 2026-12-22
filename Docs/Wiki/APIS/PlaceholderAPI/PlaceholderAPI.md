# PlaceholderAPI

This page documents LTLang's bridge to the separate **PlaceholderAPI** plugin, letting scripts resolve `%placeholder%`-style text for a player (e.g. `%player_name%`, `%vault_eco_balance%`) using whatever placeholder expansions are installed on the server.

«Platform: Paper
API Type: Global Functions
Source: `bridge/PlaceholderApiBridge.kt` (object `PlaceholderApiBridge`)»

**Requires the separate PlaceholderAPI plugin to be installed.** Without it, every function except `isPlaceholderAPIAvailable()` raises a runtime error the first time it is called.

---

## 1. How It Works

```
if isPlaceholderAPIAvailable():
    var resolved = setPlaceholders(player, "Balance: %vault_eco_balance%")
    print(resolved)
else:
    print("PlaceholderAPI is not installed.")
```

This API does not define any placeholders of its own — it is purely a bridge that calls into PlaceholderAPI (and whatever expansions, such as Vault, LuckPerms, etc., are installed alongside it) to resolve text containing `%...%` placeholders.

### isPlaceholderAPIAvailable()

Returns whether the PlaceholderAPI plugin is currently installed and detected. Safe to call even if it isn't — does not raise an error. The result is cached after the first check for the lifetime of the server.

```
if not isPlaceholderAPIAvailable():
    print("Some features requiring PlaceholderAPI are disabled.")
```

---

## 2. Resolving Placeholders

### setPlaceholders(player, text)

Replaces every recognised `%placeholder%` in `text` with its resolved value for a specific player.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player or offline player value | No | Player context for the placeholders. Some placeholders work with `null` (server-wide placeholders); player-specific ones will resolve to empty or a default if `player` is `null`. |
| `text` | String | No | Text containing placeholders. Defaults to empty. |

```
var message = setPlaceholders(player, "Welcome %player_name%! Balance: %vault_eco_balance%")
player.sendMessage(message)
```

An unrecognised placeholder is typically left as-is in the output (PlaceholderAPI's own behavior) rather than raising an error.

### setBracketPlaceholders(player, text)

Same as `setPlaceholders`, but resolves PlaceholderAPI's alternate `{placeholder}`-bracket syntax instead of `%placeholder%`.

```
var message = setBracketPlaceholders(player, "Welcome {player_name}!")
```

### setRelationalPlaceholders(playerOne, playerTwo, text)

Resolves relational placeholders, which compare two players (e.g. same-team checks, relative rank) rather than describing just one.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `playerOne` | Player | Yes | First player in the relation. |
| `playerTwo` | Player | Yes | Second player in the relation. |
| `text` | String | No | Text containing relational placeholders. Defaults to empty. |

```
var message = setRelationalPlaceholders(sender, target, "%rel_relation%")
```

Raises an error if either player is unresolvable.

### setPlaceholdersForOnline(text)

Resolves the same placeholder text for every currently online player at once, returning a map of player name to resolved text.

```
var results = setPlaceholdersForOnline("%player_health%")

for playerName in results.keys():
    print(playerName + ": " + results.get(playerName))
```

---

## 3. Checking Placeholders

### containsPlaceholders(text)

Returns whether a string contains any `%...%`-style placeholder syntax (does not verify the placeholder is actually registered/resolvable — just checks the syntax pattern).

```
if containsPlaceholders(userInput):
    print("Input contains placeholder syntax.")
```

### isPlaceholderRegistered(identifier)

Returns whether a specific placeholder expansion identifier (the part between `%` and the first `_`, e.g. `"vault"` for `%vault_eco_balance%`) is currently registered.

```
if isPlaceholderRegistered("vault"):
    print("Vault placeholders are available.")
```

---

## 4. Complete Example: Placeholder-Aware Join Message

```
function sendJoinMessage(player):
    if isPlaceholderAPIAvailable():
        var message = setPlaceholders(player, "&aWelcome %player_name%! Rank: %luckperms_primary_group_name%")
        broadcast(color(message))
    else:
        broadcast(color("&aWelcome " + player.getName() + "!"))

on_join(player, joinMessage):
    sendJoinMessage(player)
```

---

## 5. Jackpot Example: Placeholder-Driven Scoreboard and Chat Format

This example combines placeholder resolution with the scoreboard and chat systems to build a placeholder-powered status display.

```
// ---------- scoreboard with placeholders ----------
function updatePlayerScoreboard(player):
    if not isPlaceholderAPIAvailable():
        return

    var board = createScoreboard("§6Server Stats")
    var objective = board.registerObjective("stats", "Stats")

    var lines = [
        "%player_name%",
        "Balance: %vault_eco_balance_formatted%",
        "Rank: %luckperms_primary_group_name%",
        "Ping: %player_ping%ms"
    ]

    var score = lines.size()

    for line in lines:
        var resolved = setPlaceholders(player, line)
        objective.setScore(resolved, score)
        score = score - 1

    player.setScoreboard(board)

on_join(player, joinMessage):
    updatePlayerScoreboard(player)

// ---------- /myinfo ----------
function myInfoCommand(sender, command):
    if not isPlaceholderAPIAvailable():
        sender.sendMessage("PlaceholderAPI is not installed on this server.")
        return false

    var template = "Name: %player_name% | World: %player_world% | Balance: %vault_eco_balance_formatted%"
    var resolved = setPlaceholders(sender, template)
    sender.sendMessage(resolved)
    return true

registerSlashCommand("myinfo", "Shows your placeholder-driven info", "myInfoCommand")
setSlashCommandPlayerOnly("myinfo", true)

// ---------- server-wide status check ----------
function serverHealthCommand(sender, command):
    if not isPlaceholderAPIAvailable():
        sender.sendMessage("PlaceholderAPI is not installed.")
        return false

    var healthByPlayer = setPlaceholdersForOnline("%player_health%/%player_max_health%")

    sender.sendMessage("§6--- Player Health ---")

    for playerName in healthByPlayer.keys():
        sender.sendMessage(playerName + ": " + healthByPlayer.get(playerName))

    return true

registerSlashCommand("serverhealth", "Shows all players' health via placeholders", "serverHealthCommand")
setSlashCommandPermission("serverhealth", "ltlang.admin")

// ---------- relational check ----------
function compareRankCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /comparerank <player>")
        return false

    if not isPlaceholderAPIAvailable():
        sender.sendMessage("PlaceholderAPI is not installed.")
        return false

    var targetName = command.getArgument(0)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    var relation = setRelationalPlaceholders(sender, target, "%rel_relation%")
    sender.sendMessage("Relation to " + targetName + ": " + relation)
    return true

registerSlashCommand("comparerank", "Compares your relation to another player", "compareRankCommand")
setSlashCommandPlayerOnly("comparerank", true)
addSlashCommandArgument("comparerank", "player", "string")
```

Things to try:

```
/myinfo
/serverhealth
/comparerank Steve
```

---

## 6. Important Notes and Limitations

- This API is entirely dependent on the separate PlaceholderAPI plugin being installed. Check `isPlaceholderAPIAvailable()` before calling any other function, or be ready to catch the error every other function raises without it.
- `isPlaceholderAPIAvailable()`'s result is **cached for the server's lifetime** after the first check — if PlaceholderAPI is installed/enabled *after* this cache is set (for example, via a runtime plugin reload), LTLang will continue to report it as unavailable until the server restarts.
- The actual set of placeholders available (`%player_name%`, `%vault_eco_balance%`, `%luckperms_primary_group_name%`, etc.) depends entirely on which PlaceholderAPI **expansions** are installed separately — this bridge doesn't know or document which placeholders exist, only how to resolve whatever text you give it.
- `containsPlaceholders` only checks for `%...%` syntax patterns — it does not verify the placeholder inside is actually registered or resolvable.
- `setPlaceholdersForOnline` can be expensive on servers with many online players, since it resolves the text once per online player.
- Relational placeholders (`setRelationalPlaceholders`) require specific relational expansions to be installed to do anything meaningful — most servers only have basic player-info expansions, not relational ones, unless specifically set up (e.g. for faction/team plugins).

---

## 7. Function Reference

| Function | Description |
|---|---|
| `isPlaceholderAPIAvailable()` | Returns whether PlaceholderAPI is installed (cached). |
| `setPlaceholders(player, text)` | Resolves `%placeholder%` syntax for a player. |
| `setBracketPlaceholders(player, text)` | Resolves `{placeholder}` bracket syntax for a player. |
| `setRelationalPlaceholders(playerOne, playerTwo, text)` | Resolves relational placeholders between two players. |
| `setPlaceholdersForOnline(text)` | Resolves text for every online player, returns a map. |
| `containsPlaceholders(text)` | Checks for `%...%` placeholder syntax. |
| `isPlaceholderRegistered(identifier)` | Checks whether an expansion identifier is registered. |
