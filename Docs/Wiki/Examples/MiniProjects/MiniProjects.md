# Mini Projects

Three complete, practical small systems, each combining several APIs the way a real script would. Shorter, focused versions of the larger Jackpot Examples found throughout this wiki — see the linked API pages for the fuller versions with more features.

«Platform: Paper
API Type: Example Scripts»

---

## 1. A Simple Daily Reward System

Combines PlayerDataAPI (persistent per-player data), GeneralUtilAPI (time), and EconomyAPI.

```
on_join(player, joinMessage):
    loadPlayerVars(player)

function dailyCommand(sender, command):
    var lastClaim = getPlayerVar(sender, "lastDailyClaim")
    var oneDaySeconds = 24 * 60 * 60

    if lastClaim != null and (now() - lastClaim) < oneDaySeconds:
        var remaining = oneDaySeconds - (now() - lastClaim)
        sender.sendMessage("Already claimed. Try again in " + formatDuration(remaining) + ".")
        return false

    var reward = 100

    if isEconomyAvailable():
        depositBalance(sender, reward)

    setPlayerVar(sender, "lastDailyClaim", now())
    savePlayerVars(sender)

    sender.sendMessage("§6Daily reward claimed: " + reward + " coins!")
    return true

registerSlashCommand("daily", "Claims your daily reward", "dailyCommand")
setSlashCommandPlayerOnly("daily", true)

on_quit(player, quitMessage, reason):
    savePlayerVars(player)
```

For a fuller version with a server-config-driven bonus amount, see ConfigAPI's Jackpot Example.

---

## 2. A Simple Warp System

Combines LocationVectorAPI (location serialization) and DatabaseAPI (persistence across restarts).

```
var warpsDb = database()
warpsDb.connect("warps.db")
warpsDb.createTable("warps", "name TEXT PRIMARY KEY, location TEXT")

function warpSetCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /setwarp <name>")
        return false

    var name = command.getArgument(0)
    warpsDb.upsert("warps", {"name": name, "location": sender.getLocation().toString()}, "name")
    sender.sendMessage("Warp '" + name + "' set.")
    return true

registerSlashCommand("setwarp", "Sets a warp at your location", "warpSetCommand")
setSlashCommandPermission("setwarp", "ltlang.admin")
setSlashCommandPlayerOnly("setwarp", true)

function warpCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /warp <name>")
        return false

    var row = warpsDb.get("warps", "name = '" + command.getArgument(0) + "'")

    if row == null:
        sender.sendMessage("No such warp.")
        return false

    sender.teleport(locationFromString(row.get("location")))
    return true

registerSlashCommand("warp", "Teleports to a warp", "warpCommand")
setSlashCommandPlayerOnly("warp", true)

function warpListCommand(sender, command):
    var rows = warpsDb.query("SELECT name FROM warps")

    sender.sendMessage("§6Warps: " + join(map(rows, lambda(r): return r.get("name")), ", "))
    return true

registerSlashCommand("warps", "Lists all warps", "warpListCommand")
```

For a fuller version with per-player personal waypoints, distance, and compass direction, see LocationVectorAPI's Jackpot Example.

---

## 3. A Simple Report/Moderation Log

Combines CommandAPI, FileAPI (or DatabaseAPI), and GlobalFunctions' moderation functions.

```
function reportCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /report <player> <reason>")
        return false

    var targetName = command.getArgument(0)
    var reason = command.getFullText().replace("report " + targetName + " ", "")

    var logLine = timestampToDate(now()) + " | " + sender.getName() + " reported " + targetName + ": " + reason + "\n"
    fileAppend("reports.log", logLine)

    sender.sendMessage("Report submitted. Staff will review it.")
    broadcastTo("ltlang.staff", "§c[Report] " + sender.getName() + " reported " + targetName)

    return true

registerSlashCommand("report", "Reports a player", "reportCommand")
setSlashCommandPlayerOnly("report", true)
addSlashCommandArgument("report", "player", "string")
addSlashCommandArgument("report", "reason", "string")

function reportsCommand(sender, command):
    if not fileExists("reports.log"):
        sender.sendMessage("No reports logged yet.")
        return true

    var lines = fileReadLines("reports.log")
    var recent = take(lines, 10)

    for line in recent:
        sender.sendMessage(line)

    return true

registerSlashCommand("reports", "Shows recent reports", "reportsCommand")
setSlashCommandPermission("reports", "ltlang.staff")
```

For a fuller version combining this with chat moderation (mute/unmute), see BukkitTypesAPI's Jackpot Example.

---

## Where These Come From

Every one of these mini projects is a trimmed-down version of a larger, more feature-complete Jackpot Example found on the relevant API page — follow the links above for the fuller versions with more edge-case handling, more commands, and more realistic depth.
