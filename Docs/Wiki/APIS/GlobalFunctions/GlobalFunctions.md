# GlobalFunctions

GlobalFunctions is the core set of always-available global functions: logging/print, event cancellation, casting/type helpers, player/world lookup, moderation commands, sound/particle/title/boss-bar shortcuts, variable stores (documented fully on PlayerDataAPI), the task scheduler, and server info. This file is also where the plugin wires together and loads most of the other bridge modules at startup.

«Platform: Paper
API Type: Global Functions
Source: `bridge/GlobalFunctions.kt` (object `GlobalFunctions`)»

---

## 1. Logging and Debug Output

| Function | Description |
|---|---|
| `print(...)` / `log(...)` | Logs arguments (space-joined, stringified) at info level. Both identical. |
| `warn(...)` | Logs at warning level. |
| `error(...)` | Logs at error level. |
| `debug(...)` | Logs only if `settings.debug` is enabled in the plugin's config; otherwise does nothing. |

```
print("Player joined:", player.getName())
debug("Verbose diagnostic info")
```

---

## 2. Event Control

### cancelEvent() / isEventCancelled()

Fully documented on the EventAPI page — included here because they're registered in this file. Cancels/checks the current event handler's underlying Bukkit event.

### emit(name, data)

Also fully documented on EventAPI — fires a custom, non-Bukkit event to matching `on_*` handlers.

---

## 3. Type Conversion

| Function | Description |
|---|---|
| `type(value)` | Returns a value's type name as a string (`"bool"`, `"int"`, `"float"`, `"string"`, `"array"`, `"map"`, `"function"`, `"class"`, `"future"`, `"null"`, or a custom wrapped type's name, or an instance's class name). |
| `str(value)` | Converts to string. |
| `int(value)` | Converts to a whole number. |
| `float(value)` | Converts to a decimal number. |
| `bool(value)` | Converts using LTLang's truthiness rules. |
| `len(value)` | Returns the length of a string, array, map, or other sized value. |

```
print(type(42))        // "int"
print(type("hi"))      // "string"
print(type([1,2,3]))   // "array"
print(len("hello"))    // 5
```

---

## 4. Math Shortcuts

| Function | Description |
|---|---|
| `range(start, end)` | Returns an array of integers from `start` to `end` (exclusive). Counts down automatically if `start > end`. |
| `random(min, max)` | Random number. If both arguments are given as whole numbers (not decimals), returns a whole number in `[min, max]` **inclusive**; otherwise returns a decimal in `[min, max)`. `min` defaults to `0`, `max` to `1`. |
| `round(value)` | Rounds to the nearest whole number. |
| `min(a, b)` / `max(a, b)` | Minimum/maximum of exactly two values (contrast with StandardLibrary's `minOf`/`maxOf`, which take any number of arguments). |
| `abs(value)` | Absolute value. |
| `clamp(value, lo, hi)` | Clamps a value into a range. |

```
var items = range(0, 5)       // [0, 1, 2, 3, 4]
var roll = random(1, 6)       // whole number, 1 to 6 inclusive
var jitter = random(-0.5, 0.5) // decimal
```

**`random`'s whole-vs-decimal behavior depends on the actual argument types you pass**, not on whether you intend a dice-roll-style range — `random(1, 6)` (whole numbers) is inclusive of `6`, but `random(1.0, 6.0)` (decimals) is not. Be deliberate about which form you use.

---

## 5. Player and World Lookup

| Function | Description |
|---|---|
| `isOnline(player)` | Returns whether a player (or player name) is online. |
| `getPlayer(name)` | Finds an online player by **exact** name match, or `null`. |
| `getPlayerByUUID(uuidString)` | Finds an online player by UUID string, or `null`. |
| `getPlayers()` | Returns every online player. |
| `getWorld(name)` | Finds a world by name, or `null`. |
| `getWorlds()` | Returns every loaded world. |

```
var target = getPlayer("Steve")

if target != null:
    print("Found: " + target.getName())
```

---

## 6. Moderation Commands

### send(player, message)

Equivalent to `player.sendMessage(message)`, but safely does nothing (rather than erroring) if `player` can't be resolved.

```
send(player, "Hello!")
```

### kick(player, reason)

Kicks a player. `reason` defaults to `"Kicked"`.

```
kick(player, "Breaking the rules.")
```

### ban(target, reason)

**This function has a known bug: it does not correctly substitute the player's name into the ban console command.** Internally it runs a console command built as the literal text `"ban name " + reason` — the word `"name"` is never replaced with the actual player's name, so the console-level ban command this issues is malformed and will not ban the intended (or any real) player by that path. The function **does** still kick the player directly (if they're currently online) with the given reason, so an online player is disconnected, but the underlying persistent ban-list entry this was intended to create is not reliably created the way the function's name implies. **Do not rely on `ban()` for an actual persistent ban** — use your server's own `/ban` command (via `execute("ban " + playerName + " " + reason)`, correctly built yourself) or a dedicated moderation plugin's API instead.

```
ban(player, "Cheating")   // kicks the player now, but the intended persistent ban is unreliable — see note above
```

### unban(name)

Runs `pardon <name>` via the console. This one is implemented correctly.

```
unban("Steve")
```

### execute(command)

Runs a command as the console.

```
execute("weather clear")
```

### dispatchCommand(player, command)

Runs a command **as the given player** (respecting their own permissions), rather than as console.

```
dispatchCommand(player, "spawn")
```

---

## 7. Sound, Particle, Title, and Boss Bar Shortcuts

These are simpler, single-call convenience versions; fuller control is available via EffectsAPI (sounds/particles) and ScoreboardAPI/MinecraftModulesAPI (boss bars).

| Function | Description |
|---|---|
| `playSound(player, soundName)` | Plays a sound at the player's location, volume/pitch fixed at `1.0`. Falls back to a raw lowercase sound key if the name isn't a recognised enum value (does not raise an error for an unrecognised name). Does nothing if the player can't be resolved. |
| `stopSound(player, soundName)` | Stops a named sound, or all sounds if omitted/unrecognised. |
| `playEffect(player, effectName)` | Plays a Bukkit `Effect` (a different, older enum than `Particle` — covers some legacy effect types) at the player's location. Does nothing for an unrecognised name. |
| `playParticle(location, particleName)` | Spawns 10 particles at a location. Does nothing for an unrecognised name (rather than raising an error, unlike EffectsAPI's `Particle.spawn`). |
| `sendTitle(player, title, subtitle)` | Shows a title/subtitle to a player, using default fade/stay timing. |
| `actionBar(player, message)` | Equivalent to `player.sendActionBar(message)`. |
| `sendBossBar(player, title, progress)` | Shows (or updates, if already shown) a boss bar for one specific player, tracked per-player internally (distinct tracking from ScoreboardAPI's and MinecraftModulesAPI's own boss bar systems — a third, separate boss bar implementation). `progress` defaults to `1.0`, clamped to `0.0`-`1.0`. |
| `removePlayerBossBar(player)` | Removes the boss bar shown via `sendBossBar` for a player. |

```
playSound(player, "ENTITY_EXPERIENCE_ORB_PICKUP")
sendTitle(player, "§6Level Up!", "§7You reached level 10")
sendBossBar(player, "§6Loading...", 0.5)
```

**This is now the third, independent boss-bar tracking system** in LTLang (alongside MinecraftModulesAPI's ID-keyed version and ScoreboardAPI's `bossbar` object version) — none of the three share state with each other.

A boss bar shown via `sendBossBar` is automatically removed when the player disconnects (a built-in quit listener handles this).

---

## 8. Scheduler

A more complete task scheduler than SystemAPI's simpler `runAt`/`cancelAll`.

### wait(ticks)

Blocks the calling thread for a duration. **Raises an error immediately if called on the main server thread** — unlike StandardLibrary's `sleep()`, which blocks unconditionally regardless of thread, `wait()` has a built-in guard against the most dangerous misuse (freezing the whole server). Use it only inside something already running asynchronously (for example, a function started with `runAsync`).

```
function backgroundTask():
    wait(100)   // fine here, if this function is running via runAsync
    print("Done waiting.")
```

### delay(ticks, callbackName)

Schedules a named function to run once after a delay, without blocking. Returns a task ID. Must be called from within a running script's context.

```
var taskId = delay(40, "myDelayedFunction")
```

### repeat(times, callbackName)

Schedules a named function to run repeatedly. Returns a task ID.

```
repeat(20, "myRepeatingFunction")
```

### runAsync(callbackName) / runSync(callbackName)

Runs a named function immediately, off the main thread (`runAsync`) or on it (`runSync`), returning a task ID. `runSync` called while already on the main thread runs the callback immediately inline rather than scheduling it.

```
runAsync("doHeavyNetworkCall")
```

### createTask(callbackName)

Equivalent to `runSync` in effect (schedules the callback to run, synchronously), but always returns a task ID (even when `runSync` would have run inline and still returns one too) — functionally very similar; `createTask` exists as a more explicit "give me a trackable task" entry point.

### cancelTask(taskId)

Cancels a scheduled task by its ID (from `delay`, `repeat`, `runAsync`, `runSync`, or `createTask`).

```
cancelTask(taskId)
```

### getTaskStatus(taskId)

Returns the task's status as a lowercase string, or `null` if the ID is unknown.

```
print(getTaskStatus(taskId))
```

### listTasks()

Returns every task belonging to the **currently running script**, each as a map with `id`, `callback`, `kind`, `status`, `runCount`.

```
for task in listTasks():
    print(task.get("callback") + ": " + task.get("status"))
```

### on_task_complete / on_task_error (Events)

Fire after a scheduled callback (from `delay`, `repeat`, `runAsync`, `runSync`, `createTask`) finishes running.

| Event | Parameters |
|---|---|
| `on_task_complete` | `task` (the callback's name) |
| `on_task_error` | `task`, `error` (the error message) |

```
on_task_error(task, error):
    print("Scheduled task '" + task + "' failed: " + error)
```

---

## 9. Server Info

| Function | Description |
|---|---|
| `getTPS()` | Current ticks-per-second (duplicates SystemAPI's `tps()`). |
| `getOnlineCount()` / `getMaxPlayers()` | Player counts (duplicates SystemAPI's `onlineCount()`/`maxPlayers()`). |
| `getServerVersion()` / `getBukkitVersion()` | Version strings (duplicates SystemAPI's equivalents). |
| `getPlugin(name)` | Returns a wrapped plugin object, or `null`. |
| `getPlugins()` | Returns every installed plugin as wrapped objects. |
| `isPluginEnabled(name)` | Returns whether a plugin is currently enabled. |
| `getPluginUptime()` | Seconds since **this** plugin was loaded (duplicates GeneralUtilAPI's `getServerUptime()`). |
| `getUsedMemoryMB()` / `getMaxMemoryMB()` | JVM memory in megabytes. |
| `getWorldCount()` | Number of loaded worlds. |
| `isServerWhitelisted()` | Whether the server's whitelist is enabled. |
| `broadcastTo(permission, message)` | Broadcasts a message only to players/console holding a specific permission node. |
| `getAllowedPlayerCount()` | Identical to `getMaxPlayers()` — a duplicate under a different name. |
| `kickAll(reason)` | Kicks every currently online player. |

```
print("TPS: " + getTPS())
broadcastTo("myplugin.vip", "This is a VIP-only announcement.")
```

**Be aware this file duplicates several server-info functions already present (sometimes with slightly different names) in SystemAPI and GeneralUtilAPI** (`getTPS`/`tps`, `getOnlineCount`/`onlineCount`, `getServerVersion`/`serverVersion`, `getBukkitVersion`/`bukkitVersion`, `getPluginUptime`/`getServerUptime`) — these are independent implementations of essentially the same underlying data, not aliases, though they should return consistent results since they query the same Bukkit APIs underneath.

---

## 10. Complete Example: Welcome Sequence

```
on_join(player, joinMessage):
    send(player, "Welcome to the server!")
    playSound(player, "ENTITY_PLAYER_LEVELUP")
    sendTitle(player, "§6Welcome!", "§7Enjoy your stay")
```

---

## 11. Jackpot Example: Admin Toolkit with Scheduled Tasks

This example combines moderation functions, the scheduler, boss bars, and server info into a small admin toolkit.

```
// ---------- /serverinfo ----------
function serverInfoCommand(sender, command):
    sender.sendMessage("§6--- Server Info ---")
    sender.sendMessage("TPS: " + round(getTPS() * 10) / 10)
    sender.sendMessage("Players: " + getOnlineCount() + "/" + getMaxPlayers())
    sender.sendMessage("Memory: " + getUsedMemoryMB() + "MB / " + getMaxMemoryMB() + "MB")
    sender.sendMessage("Worlds: " + getWorldCount())

registerSlashCommand("serverinfo", "Shows server info", "serverInfoCommand")

// ---------- /kickall ----------
function kickAllCommand(sender, command):
    var reason = "Server restarting for maintenance"

    if command.arguments.size() > 0:
        reason = command.getFullText().replace("kickall ", "")

    kickAll(reason)
    sender.sendMessage("Kicked all players.")
    return true

registerSlashCommand("kickall", "Kicks every online player", "kickAllCommand")
setSlashCommandPermission("kickall", "ltlang.admin")

// ---------- scheduled restart warning with countdown boss bar ----------
var restartScheduled = false

function restartCountdown(secondsLeft):
    if secondsLeft <= 0:
        broadcastTo("", "§cServer is restarting now!")
        execute("stop")
        return

    for onlinePlayer in getOnlinePlayers():
        sendBossBar(onlinePlayer, "§cRestarting in " + secondsLeft + "s", secondsLeft / 60.0)

    if secondsLeft == 60 or secondsLeft == 30 or secondsLeft == 10:
        broadcastTo("", "§cServer restarting in " + secondsLeft + " seconds!")

    delay(20, "restartCountdownTick")

var restartSecondsRemaining = 0

function restartCountdownTick():
    restartSecondsRemaining = restartSecondsRemaining - 1
    restartCountdown(restartSecondsRemaining)

function scheduleRestartCommand(sender, command):
    if restartScheduled:
        sender.sendMessage("A restart is already scheduled.")
        return false

    restartScheduled = true
    restartSecondsRemaining = 60
    restartCountdown(60)
    sender.sendMessage("Restart scheduled in 60 seconds.")
    return true

registerSlashCommand("schedulerestart", "Schedules a server restart with countdown", "scheduleRestartCommand")
setSlashCommandPermission("schedulerestart", "ltlang.admin")

// ---------- task monitoring ----------
on_task_error(task, error):
    print("[Scheduler] Task '" + task + "' failed: " + error)
    broadcastTo("ltlang.admin", "§cA scheduled task failed: " + task)

function tasksCommand(sender, command):
    var tasks = listTasks()

    if tasks.size() == 0:
        sender.sendMessage("No active tasks for this script.")
        return true

    for task in tasks:
        sender.sendMessage(task.get("callback") + " (" + task.get("kind") + "): " + task.get("status") + " - runs: " + task.get("runCount"))

    return true

registerSlashCommand("tasks", "Lists active scheduled tasks", "tasksCommand")
setSlashCommandPermission("tasks", "ltlang.admin")
```

Things to try:

```
/serverinfo
/schedulerestart
/tasks
```

---

## 12. Important Notes and Limitations

- **`ban(player, reason)` does not build a correct ban console command** (see section 6) — it kicks the player if online, but the intended persistent ban entry is not reliably created due to a literal-string bug in the underlying command. Do not rely on it for real moderation; use your server's actual ban system directly.
- `wait(ticks)` raises an error if called on the main thread (a deliberate safety guard); StandardLibrary's separate `sleep(milliseconds)` has no such guard and will genuinely freeze the server if misused on the main thread — prefer `wait()` plus `runAsync` over `sleep()` where possible.
- `random(min, max)`'s inclusive-vs-exclusive behavior depends on whether you pass whole numbers or decimals as arguments, which can be a surprising gotcha for a function whose name suggests one consistent behavior.
- `min(a, b)`/`max(a, b)` take exactly two arguments; StandardLibrary's `minOf`/`maxOf` take any number — reach for the latter if you need to compare more than two values at once.
- There are now **three independent boss-bar tracking systems** across LTLang (this file's `sendBossBar`, MinecraftModulesAPI's `createBossbar`, and ScoreboardAPI's `createBossBar`) — none share state, so a bar created via one cannot be managed through another's functions.
- Many server-info functions here duplicate ones in SystemAPI and GeneralUtilAPI under slightly different names — they query the same underlying Bukkit data, so results should agree, but they are separate function registrations, not aliases pointing to one implementation.
- `getAllowedPlayerCount()` and `getMaxPlayers()` are exact duplicates (same return value, same underlying call) under two different names.

---

## 13. Function Reference

| Function | Description |
|---|---|
| `print(...)` / `log(...)` / `warn(...)` / `error(...)` / `debug(...)` | Logging. |
| `type(value)` / `str(value)` / `int(value)` / `float(value)` / `bool(value)` / `len(value)` | Type conversion/inspection. |
| `range(start, end)` / `random(min, max)` / `round(value)` / `min(a, b)` / `max(a, b)` / `abs(value)` / `clamp(value, lo, hi)` | Math shortcuts. |
| `isOnline(player)` / `getPlayer(name)` / `getPlayerByUUID(uuid)` / `getPlayers()` / `getWorld(name)` / `getWorlds()` | Lookup. |
| `send(player, message)` / `kick(player, reason)` / `ban(player, reason)` (buggy, see notes) / `unban(name)` / `execute(command)` / `dispatchCommand(player, command)` | Moderation/commands. |
| `playSound(player, soundName)` / `stopSound(player, soundName)` / `playEffect(player, effectName)` / `playParticle(location, particleName)` / `sendTitle(player, title, subtitle)` / `actionBar(player, message)` / `sendBossBar(player, title, progress)` / `removePlayerBossBar(player)` | Media shortcuts. |
| `wait(ticks)` / `delay(ticks, callback)` / `repeat(times, callback)` / `runAsync(callback)` / `runSync(callback)` / `createTask(callback)` / `cancelTask(id)` / `getTaskStatus(id)` / `listTasks()` | Scheduler. |
| `getTPS()` / `getOnlineCount()` / `getMaxPlayers()` / `getServerVersion()` / `getPlugin(name)` / `getPlugins()` / `isPluginEnabled(name)` / `getBukkitVersion()` / `getPluginUptime()` / `getUsedMemoryMB()` / `getMaxMemoryMB()` / `getWorldCount()` / `isServerWhitelisted()` / `broadcastTo(permission, message)` / `getAllowedPlayerCount()` / `kickAll(reason)` | Server info. |

See PlayerDataAPI for `setPlayerVar`/`setGlobalVar`/etc. (also registered in this file, but documented fully there).

## 14. Event Reference

| Event | Parameters | Trigger |
|---|---|---|
| `on_task_complete` | `task` | A scheduled callback finishes successfully. |
| `on_task_error` | `task`, `error` | A scheduled callback throws an error. |
