# Script Lifecycle

How an LTLang script file goes from disk to a running, event-reactive script — and what happens when loading fails.

«Platform: Paper (BungeeCord/Velocity follow an analogous process through their own hosts)
API Type: Runtime Internals
Source: `runtime/ScriptManager.kt` (class `ScriptManager`, `loadFile`), `runtime/LoadedScript.kt`»

---

## 1. The Loading Sequence

When the plugin starts (or a script is manually (re)loaded), each script file goes through these steps, in order:

1. **Read** the file's text from disk (UTF-8, with any byte-order-mark prefix stripped).
2. **Lex** the source into tokens.
3. **Parse** the tokens into an AST (`Script`).
4. Create a **brand-new, independent `Interpreter`** for this script, with its own `scriptDirectory` set to the file's parent folder.
5. Create a **brand-new, independent `Scope`** (the script's own global/root scope) and install the global namespaces (`Config`, `Economy`, `HTTP`, `Database`, `Hash`, etc. — see GlobalNamespaces) into it.
6. Apply this script's own execution limits from config: `settings.max-loop-steps` (default 2,000,000), `settings.max-call-depth` (default 256), `settings.script-timeout-ms` (default 5,000).
7. **Run the script's top-level code** (`initializeScript`) — every statement not inside a function or event handler runs now, in order, top to bottom.
8. If that succeeds, the script is registered as loaded, and (if `settings.log-script-loads` is enabled, the default) a line is logged.
9. The script's own `on_script_load` handler fires, if it declared one.

**Every script gets its own completely separate `Interpreter` and `Scope`.** Scripts do not share variables with each other through ordinary `var`/`const`/`global` declarations — two different script files each declaring `global counter = 0` have two entirely independent `counter` variables. The *only* way scripts share state is through the explicitly cross-script mechanisms: PlayerDataAPI's `setGlobalVar`/`getGlobalVar`/`setServerVar`/`getServerVar`, a shared file/database/config on disk, or `emit()`-based custom events.

---

## 2. What Counts as "Loading"

Loading a script means running its **top-level statements** — variable declarations, function/class declarations, and any immediate code (like calling `registerSlashCommand(...)` directly at the top level, outside any function). Event handlers (`on_*` blocks) are registered as handlers during this pass but their *bodies* don't run yet — those only execute later, when the matching event actually fires.

```
// This runs immediately when the script loads:
print("Script is loading...")
var startupTime = now()

// This is registered now, but its body only runs when a player actually joins:
on_join(player, joinMessage):
    print("A player joined.")

print("Script finished its top-level setup.")
```

---

## 3. Load Failure and Error Reporting

If any step fails, the script is **not** added to the loaded set, and a detailed error report is built and logged, classified by kind:

| Error Kind | When It Happens |
|---|---|
| `SYNTAX` | A lexer or parser error — the script's text doesn't form valid LTLang syntax. Includes the exact line/column. |
| `RUNTIME` | A `RuntimeError` thrown while running the script's top-level code (for example, calling a function with the wrong argument type at the top level). |
| `INTERNAL` | Any other unexpected exception, or a script file that couldn't be found at all. |

A script that fails to load this way is simply **not running** — none of its event handlers are registered, and none of its top-level effects (like a `registerSlashCommand` call) take place. It does not half-load or leave partial state behind, since each script's `Interpreter`/`Scope` only becomes "loaded" after the whole top-level pass succeeds.

---

## 4. Reloading and Unloading

`load(name)`, `unload(name)`, and `reloadModule(name)` (SystemAPI) let one script manage another script's lifecycle at runtime. A script that's currently loaded can be reloaded, which effectively repeats the whole sequence above for it (fresh `Interpreter`, fresh `Scope`, fresh execution limits, top-level code re-run) — any in-memory state the old instance held (plain variables, not something saved to disk/database/PlayerDataAPI) is lost and starts fresh.

---

## 5. Complete Example: Defensive Top-Level Setup

```
print("Loading MyScript...")

var config_ok = true

if not fileExists("myscript-config.yml"):
    print("Warning: myscript-config.yml not found, using defaults.")
    config_ok = false

function getSetting(key, default):
    if not config_ok:
        return default

    var cfg = config()
    cfg.load("myscript-config.yml")
    return cfg.get(key) ?? default

on_script_load():
    print("MyScript is fully loaded and ready.")
```

---

## 6. Jackpot Example: A Self-Healing Startup Routine

This example combines defensive top-level setup, `on_script_load`, and SystemAPI's module functions into a script that verifies its own dependencies and can reload itself if something looks wrong.

```
var requiredTables = ["players", "transactions"]
var startupHealthy = true

function verifyDatabase():
    var db = database()
    db.connect("economy.db")

    for tableName in requiredTables:
        if not db.tableExists(tableName):
            print("[Startup] Missing table: " + tableName + " — creating it now.")

            if tableName == "players":
                db.createTable("players", "uuid TEXT PRIMARY KEY, balance REAL DEFAULT 0")
            elif tableName == "transactions":
                db.createTable("transactions", "id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT, amount REAL, timestamp INTEGER")

    return true

// ---------- top-level startup sequence ----------
print("[MyEconomyScript] Starting up...")

try:
    verifyDatabase()
    print("[MyEconomyScript] Database verified.")
catch(error):
    print("[MyEconomyScript] Startup error: " + error)
    startupHealthy = false

on_script_load():
    if startupHealthy:
        print("[MyEconomyScript] Fully initialized and ready.")
    else:
        print("[MyEconomyScript] Loaded with warnings — check startup logs.")

// ---------- admin command to check and self-heal ----------
function scriptHealthCommand(sender, command):
    sender.sendMessage("Script healthy: " + startupHealthy)

    if not startupHealthy:
        sender.sendMessage("Attempting to reload this script...")
        reloadModule("myeconomyscript")

    return true

registerSlashCommand("scripthealth", "Checks this script's startup health", "scriptHealthCommand")
setSlashCommandPermission("scripthealth", "ltlang.admin")
```

Things to try:

```
/scripthealth
```

---

## 7. Important Notes and Limitations

- Scripts are fully isolated from each other at the language level — no shared `Scope`, no shared `Interpreter`, no shared `var`/`const`/`global` state. If you need cross-script communication, use `setGlobalVar`/`getGlobalVar` (PlayerDataAPI), a shared file/database, or `emit()`.
- A script that fails to load leaves **nothing** registered — no partial event handlers, no partial top-level side effects remaining active. It's all-or-nothing for the loading pass itself (though any side effects a top-level statement already performed before the failure, like a file write, are not automatically rolled back).
- Reloading a script discards all of its in-memory state (ordinary variables) and starts over from a blank `Scope` — only data explicitly persisted somewhere outside the script (PlayerDataAPI's save functions, a database, a config file) survives a reload.
- Execution limits (step count, call depth, timeout) are read from config **once, at load time**, per script — changing the config value doesn't retroactively affect an already-loaded script until it's reloaded.

---

## 8. Reference

| Config Key | Default | Purpose |
|---|---|---|
| `settings.max-loop-steps` | 2,000,000 | Per-script execution step limit (see Loops). |
| `settings.max-call-depth` | 256 | Per-script recursion depth limit. |
| `settings.script-timeout-ms` | 5,000 | Per-script wall-clock execution timeout. |
| `settings.log-script-loads` | `true` | Whether a log line is printed for each successful load. |
| `settings.load-scripts-on-start` | `true` | Whether scripts are automatically loaded when the plugin enables. |
