# Server Events

Events tied to the plugin's own and a script's own lifecycle — server start/stop, a script finishing its own load, and the scheduled-task completion/error events also documented on GlobalFunctions.

«Platform: Paper
API Type: Built-in Events
Source: `LTLangPlugin.kt` (`onEnable`/`onDisable`), `bridge/ScriptManager.kt` (`dispatchScriptLoad`), `bridge/GlobalFunctions.kt` (`on_task_complete`/`on_task_error`)»

None of the events on this page are cancellable.

---

## 1. Plugin Lifecycle

### on_server_start

Fires once, right after the LTLang plugin finishes enabling and loading all scripts (if `settings.load-scripts-on-start` is enabled in config — the default). No parameters.

```
on_server_start():
    print("LTLang is ready.")
```

### on_enable

Fires at the same moment as `on_server_start` (both are dispatched back-to-back during plugin enable) — effectively a synonym, not a separate lifecycle moment. No parameters.

```
on_enable():
    print("Plugin enabled.")
```

### on_server_stop

Fires when the LTLang plugin is disabling (server shutting down, or the plugin being disabled/reloaded), **before** script shutdown cleanup runs. No parameters.

```
on_server_stop():
    print("Server is shutting down — save anything important now.")
```

Use this as your last chance to persist important in-memory state (via `savePlayerVars`, a `config` handle's `save()`, or a database write) before the plugin fully shuts down.

---

## 2. Script Lifecycle

### on_script_load

Fires once a specific script has finished loading, **for that script only** — it is not a broadcast to every other loaded script. No parameters.

```
on_script_load():
    print("This script has finished loading.")
    loadPersistedState()
```

Useful for one-time setup logic (loading saved data, initializing default config values) that should run exactly once when the script itself is (re)loaded, as opposed to `on_server_start`, which only fires once for the whole plugin regardless of how many scripts load.

---

## 3. Task Events

Fully documented on GlobalFunctions (section 8, Scheduler) — included here for completeness since they are genuinely events, just tied to the scheduler rather than the server/script lifecycle.

| Event | Parameters | Fires When |
|---|---|---|
| `on_task_complete` | `task` | A scheduled callback (from `delay`, `repeat`, `runAsync`, `runSync`, `createTask`) finishes successfully. |
| `on_task_error` | `task`, `error` | A scheduled callback throws an error. |

---

## 4. Complete Example: Startup and Shutdown Persistence

```
var serverStats = {}

on_script_load():
    serverStats = parseJSON(fileRead("stats.json")) ?? {}
    print("Loaded saved stats.")

on_server_stop():
    fileWrite("stats.json", toJSON(serverStats))
    print("Saved stats before shutdown.")
```

---

## 5. Jackpot Example: Full Startup/Shutdown Lifecycle

This example combines plugin and script lifecycle events with scheduled task monitoring into a complete save/load cycle.

```
var sessionData = {}
var startupTime = 0

on_server_start():
    startupTime = now()
    print("[LTLang] Server started — LTLang scripts are live.")
    broadcastTo("ltlang.admin", "§aLTLang has finished loading all scripts.")

on_script_load():
    if fileExists("session-backup.json"):
        sessionData = parseJSON(fileRead("session-backup.json")) ?? {}
        print("[Script] Restored session data from previous run.")
    else:
        sessionData = {"totalSessions": 0}
        print("[Script] No previous session data found — starting fresh.")

    sessionData.set("totalSessions", sessionData.get("totalSessions") + 1)

on_server_stop():
    fileWrite("session-backup.json", toJSON(sessionData))

    for onlinePlayer in getOnlinePlayers():
        savePlayerVars(onlinePlayer)

    var uptime = now() - startupTime
    print("[LTLang] Shutting down after " + formatDuration(uptime) + " of uptime. Session data saved.")

// ---------- periodic auto-save using the scheduler ----------
function autoSave():
    fileWrite("session-backup.json", toJSON(sessionData))
    print("[AutoSave] Session data saved.")
    delay(20 * 60 * 5, "autoSave")   // every 5 minutes

on_server_start():
    delay(20 * 60 * 5, "autoSave")

on_task_error(task, error):
    if task == "autoSave":
        print("[AutoSave] Failed to save: " + error)

function uptimeCommand(sender, command):
    var uptime = now() - startupTime
    sender.sendMessage("Server (LTLang) uptime: " + formatDuration(uptime))
    sender.sendMessage("Total sessions since first load: " + sessionData.get("totalSessions"))
    return true

registerSlashCommand("ltuptime", "Shows LTLang uptime and session info", "uptimeCommand")
```

Things to try:

```
/ltuptime
(reload or restart the server to see the save/load cycle)
```

---

## 6. Important Notes and Limitations

- `on_server_start` and `on_enable` fire at the same moment, back-to-back, during plugin enable — treat them as effectively interchangeable rather than two distinct lifecycle stages.
- `on_script_load` is **per-script** — it only fires for the specific script it's declared in, not as a broadcast every other script can react to. If you need cross-script "something just loaded" notifications, use `emit()` from within `on_script_load` to broadcast it yourself.
- `on_server_stop` fires **before** the script manager's own shutdown cleanup — this is your reliable last chance to persist state, but be aware it's not guaranteed to run in every possible server-crash scenario (a hard crash or kill -9 skips plugin disable entirely) — for critical data, consider saving periodically during normal operation too, not only on shutdown.
- None of these events are cancellable — there is no way to delay or prevent server shutdown from a script.

---

## 7. Event Reference

| Event | Parameters | Trigger |
|---|---|---|
| `on_server_start` / `on_enable` | (none) | Plugin finishes enabling and loading scripts. |
| `on_server_stop` | (none) | Plugin is disabling, before script shutdown cleanup. |
| `on_script_load` | (none) | This specific script finishes loading. |
| `on_task_complete` | `task` | A scheduled callback finishes successfully. |
| `on_task_error` | `task`, `error` | A scheduled callback throws an error. |
