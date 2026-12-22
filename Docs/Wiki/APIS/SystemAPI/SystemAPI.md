# SystemAPI

SystemAPI bundles eight modules: raw async networking (using the `await` keyword), a separate raw SQL database connection system (keyed by your own string IDs, distinct from DatabaseAPI's `database` object), script module management (load/unload/reload other scripts), server/JVM diagnostics, a separate low-level config file accessor, a minimal logging function, runtime permission grants, and a simple delayed-task scheduler.

«Platform: Paper
API Type: Global Functions
Source: `bridge/SystemApi.kt` (object `SystemApi`)»

**Critical naming note — read this before using this API.** Like MinecraftModulesAPI, every function here is registered under a **bare, generic name** — `connect`, `query`, `close`, `load`, `unload`, `set`, `save`, `keys`, `info` — with no module prefix, even though this page's headings describe them with a prefix for clarity. Because LTLang's global function registry is a simple name-to-function map, the **last registration of any given name silently wins** with no error. Names like `connect`, `query`, `close`, `load`, `set`, and `save` are common enough that collisions with other scripts, plugins, or future LTLang updates are a real risk. Always verify with `print()` or testing that the function you're calling is the one you expect.

---

## 1. Async Networking (uses `await`)

### httpGetFuture(url)

Starts an async GET request and returns an `LTFuture` value immediately (does not block).

```
var future = httpGetFuture("https://api.example.com/data")
var result = await future
print(result.get("status"))
print(result.get("body"))
```

Use the **`await` keyword** (language syntax, not a function call) to block until the future resolves and get its result — a map with `status` and `body`. If the request fails, `await` re-raises the underlying error at the point of the `await` expression.

### post(url, body, headers)

Makes a **synchronous** (blocking) POST request — despite being in the "network" module alongside the async functions, this one does **not** return a future and blocks the calling thread directly.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `url` | String | Yes | Target URL. |
| `body` | String | No | Raw request body text. Defaults to empty. |
| `headers` | Map | No | Header name/value pairs. |

```
var result = post("https://api.example.com/submit", "raw text body", {"Content-Type": "text/plain"})
print(result.get("status"))
```

### isReachable(host)

Checks basic network reachability (ICMP/TCP probe via Java's `InetAddress.isReachable`, a 2-second timeout), not an HTTP-level check. Returns `false` for any failure rather than raising an error.

```
if isReachable("example.com"):
    print("Host is reachable.")
```

This duplicates HTTPAPI's `httpIsReachable`, but checks at the network level rather than making an actual HTTP HEAD request — the two can disagree (a host might respond to ping but reject HTTP, or vice versa with firewalls that block ICMP but allow HTTP).

---

## 2. Raw SQL Database Connections

A separate connection system from DatabaseAPI, keyed by **your own chosen string ID** rather than a `database` object you hold a reference to. Still SQLite under the hood.

### connect(id, fileName)

Opens a SQLite connection, tracked by `id`.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `id` | String | Yes | Your own identifier for this connection, used by every other function here. |
| `fileName` | String | No | Database file name. Defaults to `"<id>.db"`. Resolved relative to the script's own directory if available, otherwise the plugin's data folder. |

```
connect("mydb", "players.db")
```

Opening a connection with an ID that's already in use does not close the old connection first — the old `Connection` object is simply replaced in the tracking map, potentially leaking the old connection if it's never explicitly closed.

### dbExecute(id, sql, params)

Runs a parameterized SQL statement that doesn't return rows (INSERT/UPDATE/DELETE/CREATE). Returns the number of affected rows.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `id` | String | Yes | Connection ID. |
| `sql` | String | Yes | SQL with `?` placeholders. |
| `params` | Array | No | Values to bind to each `?`, in order. |

```
dbExecute("mydb", "INSERT INTO players (name, score) VALUES (?, ?)", ["Steve", 100])
```

Unlike DatabaseAPI's raw `execute`/`query`, **this uses proper parameter binding** (`?` placeholders with a params array), which is safer against SQL injection than string-interpolated conditions.

### query(id, sql, params)

Runs a parameterized SQL `SELECT`, returning every row as a map (keyed by column name).

```
var rows = query("mydb", "SELECT * FROM players WHERE score > ?", [50])

for row in rows:
    print(row.get("name"))
```

### close(id)

Closes and forgets a connection.

```
close("mydb")
```

Raises an error if `id` is not currently tracked (calling functions on a closed/missing ID raises `"No open database connection '...'; call db_connect() first"`).

---

## 3. Script Module Management

Manages loading/unloading of other LTLang script files at runtime.

### load(name) / unload(name) / reloadModule(name)

```
load("my_other_script")
unload("my_other_script")
reloadModule("my_other_script")
```

All three raise an error if the script manager isn't ready yet (should only be relevant extremely early in server startup).

### listModules()

Returns an array of currently loaded script names.

```
for scriptName in listModules():
    print(scriptName)
```

### isLoaded(name)

Returns whether a specific script is currently loaded.

```
if isLoaded("my_other_script"):
    print("Already loaded.")
```

---

## 4. Server and JVM Diagnostics

| Function | Description |
|---|---|
| `tps()` | Current server ticks-per-second (recent average). Returns `20.0` as a fallback if Bukkit's TPS reporting isn't available. |
| `onlineCount()` | Number of online players. |
| `maxPlayers()` | Configured max player count. |
| `serverVersion()` | Full server version string. |
| `bukkitVersion()` | Bukkit API version string. |
| `freeMemory()` / `totalMemory()` / `maxMemory()` / `usedMemory()` | JVM heap memory in **raw bytes** (not megabytes — contrast with GeneralUtilAPI's `getServerMemory()`, which reports in MB). |
| `availableProcessors()` | Number of CPU cores the JVM sees. |
| `pluginVersion()` | This plugin's own version string. |
| `isPrimaryThread()` | Returns whether the calling code is running on the main server thread. |
| `worldNames()` | Names of every loaded world. |
| `isFolia()` | Returns whether the server is running Folia (a regionized-threading Paper fork), detected by checking for a Folia-specific class. |
| `uptimeMillis()` | JVM process uptime in milliseconds (since the JVM started, not since the plugin loaded — contrast with GeneralUtilAPI's `getServerUptime()`, which is since the plugin loaded, in seconds). |
| `osName()` | Operating system name. |
| `javaVersion()` | JVM version string. |

```
print("TPS: " + tps())
print("Memory used: " + (usedMemory() / 1024 / 1024) + " MB")
```

---

## 5. Low-Level Config Access

A separate, simpler config accessor working directly against the plugin's own `config.yml` — distinct from ConfigAPI's `config()` object, which can load/save arbitrary named YAML files.

### configGet(path) / configHas(path)

```
var value = configGet("some.setting")
if configHas("some.setting"):
    print("Setting exists.")
```

### set(path, value)

Sets a value in the plugin's config (in memory — see `save()` below).

```
set("some.setting", true)
```

### save()

Writes the in-memory config changes to `config.yml` on disk.

```
save()
```

### reloadConfig()

Reloads `config.yml` from disk, discarding unsaved in-memory changes.

```
reloadConfig()
```

### keys(path)

Returns the keys under a config section.

```
for key in keys("some.section"):
    print(key)
```

---

## 6. Logging

### info(message)

Logs a message through the plugin's own logger (visible in the server console/log file, tagged with the plugin's name) — distinct from `print()`, which goes to wherever LTLang's script output is routed.

```
info("Script X finished loading successfully.")
```

---

## 7. Permissions

### hasPermission(player, node)

```
if hasPermission(player, "myplugin.vip"):
    print("Is VIP.")
```

### grant(player, node) / revoke(player, node)

Grants/revokes a permission node for a player **for the duration of this play session only**, using a Bukkit `PermissionAttachment` — this is **not persistent** and does not touch your permissions plugin's (e.g. LuckPerms) actual stored data. The grant disappears when the player disconnects or the plugin reloads.

```
grant(player, "myplugin.temporary-feature")
revoke(player, "myplugin.temporary-feature")
```

### isOp() / setOp(player, value)

```
if isOp(player):
    print("Is a server operator.")

setOp(player, true)
```

**`setOp` genuinely changes operator status**, which is a significant permission level (bypasses nearly all permission checks) — be careful granting it automatically.

### clearAttachments(player)

Removes all permission grants made via `grant()` for a player, reverting to just their normal (persistent, permissions-plugin-managed) permissions.

```
clearAttachments(player)
```

---

## 8. Scheduler

### runAt(callbackName, delayTicks)

Schedules a named script function to run once, after a delay (in ticks; 20 ticks = 1 second). Returns a task ID.

```
var taskId = runAt("myDelayedFunction", 100)   // runs in 5 seconds
```

Requires a running script context — raises an error if called somewhere that context isn't available.

### cancelAll()

Cancels every scheduled task (from `runAt`, and any other scheduler mechanism tied to the running script) belonging to the **current script**.

```
cancelAll()
```

---

## 9. Complete Example: Delayed Announcement

```
function sendReminder():
    broadcast("§6Don't forget: the event starts in 5 minutes!")

function scheduleReminderCommand(sender, command):
    runAt("sendReminder", 20 * 60 * 25)   // 25 minutes from now
    sender.sendMessage("Reminder scheduled.")

registerSlashCommand("remindevent", "Schedules an event reminder", "scheduleReminderCommand")
```

---

## 10. Jackpot Example: External Leaderboard Sync with Local Caching

This example combines async HTTP with `await`, the raw SQL connection system, server diagnostics, and the scheduler to build a system that periodically syncs scores to an external service.

```
// ---------- local database for caching ----------
connect("leaderboard_cache", "leaderboard.db")
dbExecute("leaderboard_cache", "CREATE TABLE IF NOT EXISTS scores (uuid TEXT PRIMARY KEY, name TEXT, score INTEGER, synced INTEGER DEFAULT 0)")

function recordScore(player, score):
    dbExecute(
        "leaderboard_cache",
        "INSERT INTO scores (uuid, name, score, synced) VALUES (?, ?, ?, 0) ON CONFLICT(uuid) DO UPDATE SET score = ?, synced = 0",
        [player.getUniqueId(), player.getName(), score, score]
    )

// ---------- async sync to external service ----------
function syncScores():
    var unsynced = query("leaderboard_cache", "SELECT * FROM scores WHERE synced = 0")

    if unsynced.size() == 0:
        info("No scores to sync.")
        return

    for row in unsynced:
        var payload = {"uuid": row.get("uuid"), "name": row.get("name"), "score": row.get("score")}
        var future = httpGetFuture("https://leaderboard.example.com/api/sync?data=" + toJSON(payload))

        var result = await future

        if result.get("status") >= 200 and result.get("status") < 300:
            dbExecute("leaderboard_cache", "UPDATE scores SET synced = 1 WHERE uuid = ?", [row.get("uuid")])
            info("Synced score for " + row.get("name"))
        else:
            info("Failed to sync score for " + row.get("name") + ": " + result.get("status"))

// ---------- schedule periodic sync ----------
function startSyncLoop():
    syncScores()
    runAt("startSyncLoop", 20 * 60 * 10)   // every 10 minutes

startSyncLoop()

// ---------- /serverdiag ----------
function serverDiagCommand(sender, command):
    sender.sendMessage("§6--- Server Diagnostics ---")
    sender.sendMessage("TPS: " + tps())
    sender.sendMessage("Online: " + onlineCount() + "/" + maxPlayers())
    sender.sendMessage("Memory: " + (usedMemory() / 1024 / 1024) + "MB / " + (maxMemory() / 1024 / 1024) + "MB")
    sender.sendMessage("Uptime: " + formatDurationMs(uptimeMillis()))
    sender.sendMessage("Running on Folia: " + isFolia())

    return true

registerSlashCommand("serverdiag", "Shows detailed server diagnostics", "serverDiagCommand")
setSlashCommandPermission("serverdiag", "ltlang.admin")

// ---------- temporary permission grant example ----------
function tempAccessCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /tempaccess <player>")
        return false

    var targetName = command.getArgument(0)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    grant(target, "myplugin.special-area")
    target.sendMessage("You have been granted temporary access.")
    sender.sendMessage("Granted temporary access to " + targetName + " (lasts until they disconnect).")
    return true

registerSlashCommand("tempaccess", "Grants temporary session-only access", "tempAccessCommand")
setSlashCommandPermission("tempaccess", "ltlang.admin")
```

Things to try:

```
/serverdiag
/tempaccess Steve
(wait for the sync loop, or trigger syncScores manually if exposed as a command)
```

---

## 11. Important Notes and Limitations

- **Re-read the naming note at the top of this page.** `connect`, `query`, `close`, `load`, `unload`, `set`, `save`, `keys`, and `info` are all extremely generic bare names registered with no module prefix, and silent overwrites from name collisions are a real risk.
- The raw SQL connection system here (`connect`/`dbExecute`/`query`/`close`) is **entirely separate** from DatabaseAPI's `database` object system — connections and data are not shared between the two, even if pointed at the same underlying `.db` file (they'd be separate JDBC connections to the same file, which SQLite can generally handle, but the LTLang-side tracking is completely independent).
- `post()` in the "network" module is **synchronous** (blocks the calling thread) despite living alongside the async `httpGetFuture`/`await` pattern — don't assume every function in this module is non-blocking.
- `grant`/`revoke`/permission attachments are **session-only** and vanish on disconnect — they do not persist and do not modify your permissions plugin's actual configuration. For persistent permission changes, use your permissions plugin's own commands/API, not this.
- `setOp` changes real operator status, a very high privilege level — use with caution, especially from automated/scripted logic.
- Memory functions here (`freeMemory`, `totalMemory`, `maxMemory`, `usedMemory`) return **raw bytes**; GeneralUtilAPI's `getServerMemory()` returns **megabytes** — a map, not matching units, so don't mix the two without converting.
- `uptimeMillis()` measures JVM process uptime (since the whole Java process started), not since this plugin was loaded — GeneralUtilAPI's `getServerUptime()` measures the latter, in seconds.
- `await` is language syntax (an expression keyword), not a function — it works on `LTFuture` values specifically and blocks the calling script's execution (not necessarily the whole server, depending on what thread the script itself is running on) until the future resolves.

---

## 12. Function Reference

| Module | Functions |
|---|---|
| Network | `httpGetFuture(url)` (returns a future, use with `await`), `post(url, body, headers)` (synchronous), `isReachable(host)` |
| Raw SQL | `connect(id, fileName)`, `dbExecute(id, sql, params)`, `query(id, sql, params)`, `close(id)` |
| Modules | `load(name)`, `unload(name)`, `reloadModule(name)`, `listModules()`, `isLoaded(name)` |
| Diagnostics | `tps()`, `onlineCount()`, `maxPlayers()`, `serverVersion()`, `bukkitVersion()`, `freeMemory()`, `totalMemory()`, `maxMemory()`, `usedMemory()`, `availableProcessors()`, `pluginVersion()`, `isPrimaryThread()`, `worldNames()`, `isFolia()`, `uptimeMillis()`, `osName()`, `javaVersion()` |
| Config | `configGet(path)`, `set(path, value)`, `configHas(path)`, `save()`, `reloadConfig()`, `keys(path)` |
| Logging | `info(message)` |
| Permissions | `hasPermission(player, node)`, `grant(player, node)`, `revoke(player, node)`, `isOp(player)`, `setOp(player, value)`, `clearAttachments(player)` |
| Scheduler | `runAt(callbackName, delayTicks)`, `cancelAll()` |
