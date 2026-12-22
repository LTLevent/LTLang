# PlayerDataAPI

PlayerDataAPI covers LTLang's built-in variable stores: per-player variables (with optional YAML persistence to disk), global variables (shared across all scripts, in memory only), server variables, and short-lived temp variables — plus atomic helpers (`increment`, `decrement`, `compareAndSet`) for safely updating global variables.

«Platform: Paper
API Type: Global Functions
Source: `bridge/GlobalFunctions.kt` (`registerVariableFunctions`), `bridge/PlayerDataStore.kt` (object `PlayerDataStore`)»

All variable stores are **in-memory only** unless explicitly saved. Only per-player variables have a built-in save/load mechanism (`savePlayerVars`/`loadPlayerVars`, writing one YAML file per player); global, server, and temp variables are never persisted automatically by LTLang itself.

---

## 1. How It Works

```
on_join(player, joinMessage):
    loadPlayerVars(player)

    if not hasPlayerVar(player, "joins"):
        setPlayerVar(player, "joins", 0)

    setPlayerVar(player, "joins", getPlayerVar(player, "joins") + 1)

on_quit(player, quitMessage, reason):
    savePlayerVars(player)
```

Each store is a simple key-value map. There is no schema, type enforcement, or size limit beyond normal memory constraints.

---

## 2. Per-Player Variables

Stored per-player, in memory, keyed internally by UUID.

### setPlayerVar(player, key, value) / getPlayerVar(player, key)

```
setPlayerVar(player, "level", 5)
print(getPlayerVar(player, "level"))
```

`getPlayerVar` returns `null` if the key was never set, or if `player` can't be resolved — it never raises an error.

### hasPlayerVar(player, key)

```
if hasPlayerVar(player, "level"):
    print("Level is tracked.")
```

### removePlayerVar(player, key)

Removes one key. Returns the removed value, or `null` if it wasn't set.

```
removePlayerVar(player, "temporaryBuff")
```

### clearPlayerVars(player)

Removes every variable for a player.

```
clearPlayerVars(player)
```

### savePlayerVars(player) / loadPlayerVars(player)

Writes/reads this player's variables to/from a YAML file at `playerdata/<uuid>.yml` inside the plugin's data folder.

```
savePlayerVars(player)   // call before quit, or periodically
loadPlayerVars(player)   // call on join, before reading any per-player vars
```

**Nothing is saved or loaded automatically — you must call these yourself**, typically `loadPlayerVars` in an `on_join` handler and `savePlayerVars` in `on_quit` (and/or periodically, in case of a server crash). If a script never calls `loadPlayerVars`, a player's in-memory variables for this session start empty even if a saved file from a previous session exists. If the save/load file is missing or corrupted, `loadPlayerVars` logs an error server-side and leaves the player's variables as an empty set rather than raising a script-level error.

Values are serialized to YAML; LTLang arrays and maps are converted to plain lists/mappings (and back) automatically, the same way ConfigAPI handles nested structures.

---

## 3. Global Variables

Shared across **every script** on the server, in memory only — never persisted. Useful for cross-script communication without needing a database.

### setGlobalVar(key, value) / getGlobalVar(key)

```
setGlobalVar("serverEvent", "halloween")
print(getGlobalVar("serverEvent"))
```

### hasGlobalVar(key) / removeGlobalVar(key) / clearGlobalVars()

```
if hasGlobalVar("serverEvent"):
    removeGlobalVar("serverEvent")
```

### getOrDefault(key, defaultValue)

Returns the value at `key`, or `defaultValue` if not set — operates on the **global variable store**.

```
var multiplier = getOrDefault("xpMultiplier", 1.0)
```

### hasKey(key) / deleteKey(key) / getKeys()

Additional global-store helpers: `hasKey` is equivalent to `hasGlobalVar`; `deleteKey` removes a key and returns whether it existed; `getKeys()` returns every key currently set in the global store.

```
for key in getKeys():
    print(key + " = " + getGlobalVar(key))
```

### increment(key, amount) / decrement(key, amount)

Atomically adds to (or subtracts from) a numeric global variable, creating it at `0` if not already set. Thread-safe (uses internal synchronization), so safe to call from async contexts without risking lost updates.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `key` | String | Yes | Global variable key. |
| `amount` | Number | No | Amount to add/subtract. Defaults to `1`. |

```
increment("totalKills")
increment("totalDamageDealt", 15.5)
decrement("livesRemaining")
```

Raises an error if the existing value at `key` is set but isn't a number. The result is a decimal (`Double`) if either the existing value or `amount` is non-integer; otherwise it stays a whole number.

### compareAndSet(key, expected, replacement)

Atomically sets a global variable to `replacement` only if its current value equals `expected` (numbers compared by value, everything else by equality). Returns whether the swap happened.

```
if compareAndSet("bossFightState", "idle", "starting"):
    print("Successfully claimed the boss fight start.")
else:
    print("Someone else already started it.")
```

Useful for simple mutual-exclusion between scripts or handlers without needing a full lock.

---

## 4. Server Variables

A separate, simpler global-scope store, intended for server-level configuration-like values. Behaves like the global variable store but has no `has`/`remove`/`clear`/atomic helpers of its own.

### setServerVar(key, value) / getServerVar(key)

```
setServerVar("maintenanceMode", false)
print(getServerVar("maintenanceMode"))
```

---

## 5. Temp Variables

A separate store intended for short-lived, scratch values. Functionally identical to global variables (in-memory, shared across scripts, no automatic expiry despite the name) but kept as its own namespace so scripts can clearly separate "durable-feeling" globals from temporary scratch state.

### setTempVar(key, value) / getTempVar(key) / deleteTempVar(key)

```
setTempVar("lastBroadcastTime", now())
print(getTempVar("lastBroadcastTime"))
deleteTempVar("lastBroadcastTime")
```

**"Temp" is a naming convention only — nothing automatically expires or clears temp variables.** They live exactly as long as global variables do (until the server restarts or a script removes them).

---

## 6. Complete Example: Simple Playtime Tracker

```
on_join(player, joinMessage):
    loadPlayerVars(player)
    setPlayerVar(player, "sessionStart", now())

on_quit(player, quitMessage, reason):
    var sessionStart = getPlayerVar(player, "sessionStart")
    var totalPlaytime = getPlayerVar(player, "totalPlaytime") or 0

    if sessionStart != null:
        totalPlaytime = totalPlaytime + (now() - sessionStart)
        setPlayerVar(player, "totalPlaytime", totalPlaytime)

    savePlayerVars(player)
```

---

## 7. Jackpot Example: Cross-Script Event Coordination

This example combines per-player persistence, global variables for cross-script state, atomic helpers for safe concurrent updates, and `compareAndSet` for a simple mutual-exclusion pattern.

```
// ---------- player stat tracking ----------
on_join(player, joinMessage):
    loadPlayerVars(player)

    if not hasPlayerVar(player, "totalKills"):
        setPlayerVar(player, "totalKills", 0)
    if not hasPlayerVar(player, "totalDeaths"):
        setPlayerVar(player, "totalDeaths", 0)

on_quit(player, quitMessage, reason):
    savePlayerVars(player)

on_death(player, reason, killer):
    var deaths = getPlayerVar(player, "totalDeaths") or 0
    setPlayerVar(player, "totalDeaths", deaths + 1)
    increment("serverTotalDeaths")

    if killer != null:
        var kills = getPlayerVar(killer, "totalKills") or 0
        setPlayerVar(killer, "totalKills", kills + 1)
        increment("serverTotalKills")

// ---------- /mystats ----------
function myStatsCommand(sender, command):
    var kills = getPlayerVar(sender, "totalKills") or 0
    var deaths = getPlayerVar(sender, "totalDeaths") or 0

    sender.sendMessage("Kills: " + kills + " | Deaths: " + deaths)
    return true

registerSlashCommand("mystats", "Shows your combat stats", "myStatsCommand")
setSlashCommandPlayerOnly("mystats", true)

// ---------- /serverstats ----------
function serverStatsCommand(sender, command):
    var totalKills = getOrDefault("serverTotalKills", 0)
    var totalDeaths = getOrDefault("serverTotalDeaths", 0)

    sender.sendMessage("Server totals - Kills: " + totalKills + " | Deaths: " + totalDeaths)
    return true

registerSlashCommand("serverstats", "Shows server-wide combat stats", "serverStatsCommand")

// ---------- mutual-exclusion for a scheduled event ----------
function tryStartEvent(eventName):
    return compareAndSet("activeEvent", null, eventName)

function endEvent(eventName):
    compareAndSet("activeEvent", eventName, null)

function eventStartCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /event start <name>")
        return false

    var eventName = command.getArgument(0)

    if tryStartEvent(eventName):
        broadcast("§6Event started: " + eventName)
        setTempVar("eventStartTime", now())
        return true

    sender.sendMessage("An event is already running: " + getGlobalVar("activeEvent"))
    return false

function eventEndCommand(sender, command):
    var activeEvent = getGlobalVar("activeEvent")

    if activeEvent == null:
        sender.sendMessage("No event is currently running.")
        return false

    var startTime = getTempVar("eventStartTime")
    var duration = now() - (startTime or now())

    endEvent(activeEvent)
    deleteTempVar("eventStartTime")

    broadcast("§6Event ended: " + activeEvent + " (ran for " + formatDuration(duration) + ")")
    return true

function eventCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /event <start|end> [name]")
        return false

    var action = command.getArgument(0).toLowerCase()

    if action == "start":
        return eventStartCommand(sender, command)
    if action == "end":
        return eventEndCommand(sender, command)

    sender.sendMessage("Unknown action: " + action)
    return false

registerSlashCommand("event", "Manages server events", "eventCommand")
setSlashCommandPermission("event", "ltlang.admin")
setSlashCommandUsage("event", "/event <start|end> [name]")
```

Things to try:

```
/mystats
/serverstats
/event start halloween
/event start christmas   (fails, since halloween is still active)
/event end
```

---

## 8. Important Notes and Limitations

- Only per-player variables have a built-in persistence mechanism (`savePlayerVars`/`loadPlayerVars`), and even that is **never automatic** — your script must call these explicitly, typically on join/quit.
- Global, server, and temp variables are **never persisted** by this API at all. All three are wiped on every server restart. If you need any of them to survive a restart, write them yourself with ConfigAPI, DatabaseAPI, or FileAPI.
- "Temp" variables are not actually temporary in any automatic sense — the name is a convention for your own script organization, not an expiry mechanism.
- `increment`/`decrement`/`compareAndSet`/`getOrDefault`/`hasKey`/`deleteKey`/`getKeys` all operate on the **global variable store** — they do not have per-player, per-server, or per-temp equivalents.
- `increment`/`decrement` raise an error if the existing value at that key is already set to something other than a number — they do not silently overwrite a non-numeric value.
- `compareAndSet`'s equality check treats numbers specially (compares by numeric value, so `5` and `5.0` are considered equal) but uses plain equality for everything else (strings, booleans, `null`).
- Per-player variable files are stored at `playerdata/<uuid>.yml` inside the plugin's data folder — one file per player who has ever had `savePlayerVars` called for them.

---

## 9. Function Reference

| Function | Description |
|---|---|
| `setPlayerVar(player, key, value)` / `getPlayerVar(player, key)` | Per-player variable get/set. |
| `hasPlayerVar(player, key)` / `removePlayerVar(player, key)` / `clearPlayerVars(player)` | Per-player variable management. |
| `savePlayerVars(player)` / `loadPlayerVars(player)` | Explicit YAML persistence for per-player variables. |
| `setGlobalVar(key, value)` / `getGlobalVar(key)` | Global (cross-script) variable get/set. |
| `hasGlobalVar(key)` / `removeGlobalVar(key)` / `clearGlobalVars()` | Global variable management. |
| `getOrDefault(key, defaultValue)` | Global variable read with a fallback. |
| `hasKey(key)` / `deleteKey(key)` / `getKeys()` | More global-store helpers. |
| `increment(key, amount)` / `decrement(key, amount)` | Atomic numeric update on a global variable. |
| `compareAndSet(key, expected, replacement)` | Atomic conditional set on a global variable. |
| `setServerVar(key, value)` / `getServerVar(key)` | Server variable get/set. |
| `setTempVar(key, value)` / `getTempVar(key)` / `deleteTempVar(key)` | Temp variable management (not actually auto-expiring). |
