# GeneralUtilAPI

The GeneralUtilAPI is a grab-bag of global convenience functions: time/date formatting, UUIDs, color code translation, number formatting, random strings, entity/player/world lookups, server diagnostics, and a simple inventory constructor.

«Platform: Paper
API Type: Global Functions
Source: `bridge/GeneralUtilApi.kt` (object `GeneralUtilApi`)»

All functions are global. No namespace or import is required.

---

## 1. Time and Dates

### now()

Returns the current Unix time in **seconds** (not milliseconds).

```
var timestamp = now()
```

### timestampToDate(seconds, pattern)

Formats a Unix timestamp (seconds) as a human-readable date string.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `seconds` | Number | Yes | Unix timestamp in seconds. |
| `pattern` | String | No | Java `SimpleDateFormat` pattern. Defaults to `"yyyy-MM-dd HH:mm:ss"`. |

```
print(timestampToDate(now()))
print(timestampToDate(now(), "dd/MM/yyyy"))
```

### formatTime(totalSeconds)

Formats a duration as `HH:MM:SS`, or `MM:SS` if under an hour.

```
print(formatTime(125))     // "02:05"
print(formatTime(3725))    // "01:02:05"
```

### formatDuration(totalSeconds)

Formats a duration as a human-readable string with day/hour/minute/second components, omitting leading zero units.

```
print(formatDuration(90))       // "1m 30s"
print(formatDuration(90061))    // "1d 1h 1m 1s"
```

Unlike `formatTime`, this always includes the seconds component, and only includes larger units when they (or a larger unit) are non-zero.

### getServerUptime()

Returns seconds since the plugin was loaded (not since the server itself started).

```
print(formatDuration(getServerUptime()))
```

---

## 2. UUIDs and Random Values

### uuid() / randomUUID()

Both generate a new random UUID string. They are identical — two names for the same function.

```
var id = uuid()
```

### isValidUUID(text)

Returns whether a string parses as a valid UUID.

```
if isValidUUID(input):
    print("Valid UUID")
```

### randomString(length)

Generates a random alphanumeric string (letters and digits, mixed case).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `length` | Number | No | String length. Defaults to `8`. |

```
var token = randomString(16)
```

---

## 3. Text Formatting

### color(text)

Translates `&`-style color codes (e.g. `&c`, `&l`) into usable chat colors, the same way Bukkit's `ChatColor.translateAlternateColorCodes('&', ...)` works.

```
player.sendMessage(color("&cThis is red text"))
```

### stripColor(text)

Removes color codes from a string (translating `&` codes first, then stripping). Useful for logging or comparing text that may contain color codes.

```
var plain = stripColor("&aHello &cWorld")   // "Hello World"
```

### formatNumber(number)

Formats a number with US-locale thousands separators.

```
print(formatNumber(1234567))   // "1,234,567"
```

This always uses US number formatting (commas as thousands separators, periods for decimals) regardless of the server's locale.

---

## 4. Entity, Player and World Lookups

### spawnEntity(world, typeName, location)

Spawns an entity of a given type.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `world` | World, world name String, or world value | Yes | World to spawn in. |
| `typeName` | String | Yes | Entity type name (e.g. `"ZOMBIE"`, `"COW"`). Case-insensitive. |
| `location` | Location | Yes | Spawn location. |

```
spawnEntity(player.getWorld(), "ZOMBIE", player.getLocation())
```

An unknown world name or entity type name raises a runtime error.

### getNearbyEntities(location, radius)

Returns every entity (of any type) within a cubic box around a location.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Center point. |
| `radius` | Number | No | Half-extent of the search box on each axis. Defaults to `5.0`. |

```
for entity in getNearbyEntities(player.getLocation(), 10):
    print(entity.getType())
```

### getNearbyPlayers(location, radius)

Same as `getNearbyEntities`, but filtered to players only.

```
for nearbyPlayer in getNearbyPlayers(location, 15):
    nearbyPlayer.sendMessage("Something happened nearby!")
```

### getTargetBlock(player, distance)

Returns the block the player is looking at, using an exact (not just visually-nearest) raytrace.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player | Yes | Player to check. |
| `distance` | Number | No | Max raytrace distance in blocks. Defaults to `100`. |

```
var target = getTargetBlock(player, 20)

if target != null:
    print("Looking at: " + target.getType())
```

Returns `null` if nothing is within range.

### getOnlinePlayers()

Returns an array of every currently online player.

```
for onlinePlayer in getOnlinePlayers():
    onlinePlayer.sendMessage("Server broadcast!")
```

---

## 5. Server Diagnostics

### getServerName()

Returns the server software's name (as Bukkit reports it, e.g. `"Paper"`).

```
print(getServerName())
```

### getServerMemory()

Returns a map with memory statistics in **megabytes**: `used`, `free`, `total`, `max`.

```
var memory = getServerMemory()
print("Used: " + memory.get("used") + "MB / " + memory.get("max") + "MB")
```

---

## 6. Inventory Construction

### createInventory(size, title)

Creates a new, empty custom inventory (a chest-style GUI), not tied to any player by default.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `size` | Number | No | Requested number of slots. Defaults to `27`. Automatically rounded up to the next multiple of 9, then clamped between 9 and 54. |
| `title` | String | No | Inventory title shown to viewers. Defaults to `"Inventory"`. |

```
var menu = createInventory(27, "Shop Menu")
```

For example, `createInventory(20, "...")` creates a 27-slot inventory (20 rounds up to 27), and `createInventory(60, "...")` creates a 54-slot inventory (clamped at the maximum chest size).

---

## 7. Complete Example: Server Status Command

```
function statusCommand(sender, command):
    var memory = getServerMemory()

    sender.sendMessage("Server: " + getServerName())
    sender.sendMessage("Uptime: " + formatDuration(getServerUptime()))
    sender.sendMessage("Players online: " + formatNumber(getOnlinePlayers().size()))
    sender.sendMessage("Memory: " + memory.get("used") + "MB / " + memory.get("max") + "MB")

registerSlashCommand("status", "Shows server status", "statusCommand")
```

---

## 8. Jackpot Example: Area Scanner and Session Tokens

This example combines nearby-entity/player scanning, target-block lookup, time formatting, UUID-based session tokens, and server diagnostics in one toolkit.

```
// ---------- session tokens ----------
var sessions = {}

function startSession(player):
    var token = randomString(24)
    sessions.set(player.getUniqueId(), {"token": token, "started": now()})
    return token

function getSessionInfo(player):
    return sessions.get(player.getUniqueId())

// ---------- /session ----------
function sessionCommand(sender, command):
    var info = getSessionInfo(sender)

    if info == null:
        var token = startSession(sender)
        sender.sendMessage("Session started. Token: " + token)
        return true

    var elapsed = now() - info.get("started")
    sender.sendMessage("Session token: " + info.get("token"))
    sender.sendMessage("Active for: " + formatDuration(elapsed))
    return true

registerSlashCommand("session", "Shows or starts your session info", "sessionCommand")
setSlashCommandPlayerOnly("session", true)

// ---------- /scan ----------
function scanCommand(sender, command):
    var radius = 15
    var nearbyEntities = getNearbyEntities(sender.getLocation(), radius)
    var nearbyPlayers = getNearbyPlayers(sender.getLocation(), radius)

    sender.sendMessage(color("&6--- Area Scan ---"))
    sender.sendMessage("Entities within " + radius + " blocks: " + formatNumber(nearbyEntities.size()))
    sender.sendMessage("Players within " + radius + " blocks: " + formatNumber(nearbyPlayers.size()))

    var target = getTargetBlock(sender, 20)

    if target != null:
        sender.sendMessage("Looking at: " + target.getType() + " (" + stripColor(target.getBiome()) + ")")
    else:
        sender.sendMessage("Not looking at any block in range.")

    return true

registerSlashCommand("scan", "Scans the area around you", "scanCommand")
setSlashCommandPlayerOnly("scan", true)

// ---------- /summon ----------
function summonCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /summon <entityType>")
        return false

    var typeName = command.getArgument(0).toUpperCase()
    var entity = spawnEntity(sender.getWorld(), typeName, sender.getLocation())

    sender.sendMessage("Summoned " + typeName + " with id " + uuid())
    return true

registerSlashCommand("summon", "Spawns an entity at your location", "summonCommand")
setSlashCommandPermission("summon", "ltlang.admin")
addSlashCommandArgument("summon", "entityType", "string")

// ---------- /serverinfo ----------
function serverInfoCommand(sender, command):
    var memory = getServerMemory()

    sender.sendMessage(color("&b--- Server Info ---"))
    sender.sendMessage("Software: " + getServerName())
    sender.sendMessage("Uptime: " + formatDuration(getServerUptime()))
    sender.sendMessage("Started: " + timestampToDate(now() - getServerUptime()))
    sender.sendMessage("Memory: " + memory.get("used") + "MB / " + memory.get("max") + "MB used")
    sender.sendMessage("Online: " + formatNumber(getOnlinePlayers().size()) + " player(s)")

registerSlashCommand("serverinfo", "Shows detailed server info", "serverInfoCommand")
```

Things to try:

```
/session
/scan
/summon ZOMBIE
/serverinfo
```

---

## 9. Important Notes and Limitations

- `now()` and `getServerUptime()` both return **seconds**, while most other duration-like values elsewhere in LTLang (e.g. tick counts, `fileLastModified`) use different units — always check which unit a given function uses.
- `uuid()` and `randomUUID()` are truly identical functions, not aliases with different defaults — use whichever name reads better.
- `createInventory`'s `size` is rounded up to the next multiple of 9 and clamped to 9-54; it is not an error to pass an out-of-range or non-multiple-of-9 size, it is silently adjusted.
- `formatNumber` always uses US-locale formatting; it does not adapt to a player's own locale.
- `getTargetBlock` uses an *exact* raytrace, which can behave differently from the "looking near" checks some other plugins use — it requires the player to be looking directly at a solid block within range.
- `getServerMemory` reports JVM heap memory in megabytes, which reflects the whole server process's memory, not something scoped to LTLang alone.

---

## 10. Function Reference

| Function | Description |
|---|---|
| `now()` | Current Unix time in seconds. |
| `timestampToDate(seconds, pattern)` | Formats a timestamp as a date string. |
| `formatTime(totalSeconds)` | Formats a duration as `HH:MM:SS` or `MM:SS`. |
| `formatDuration(totalSeconds)` | Formats a duration as `Xd Xh Xm Xs`. |
| `getServerUptime()` | Seconds since the plugin loaded. |
| `uuid()` / `randomUUID()` | Generates a random UUID string. |
| `isValidUUID(text)` | Returns whether a string is a valid UUID. |
| `randomString(length)` | Generates a random alphanumeric string. |
| `color(text)` | Translates `&` color codes. |
| `stripColor(text)` | Removes color codes. |
| `formatNumber(number)` | Formats a number with thousands separators. |
| `spawnEntity(world, typeName, location)` | Spawns an entity. |
| `getNearbyEntities(location, radius)` | Returns nearby entities. |
| `getNearbyPlayers(location, radius)` | Returns nearby players. |
| `getTargetBlock(player, distance)` | Returns the block a player is looking at. |
| `getOnlinePlayers()` | Returns all online players. |
| `getServerName()` | Returns the server software name. |
| `getServerMemory()` | Returns a map of memory stats in MB. |
| `createInventory(size, title)` | Creates a custom inventory. |
