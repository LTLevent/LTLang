# Error Handling

How LTLang represents, formats, and lets scripts catch runtime errors, plus what happens to an error a script doesn't catch.

«Platform: All hosts
API Type: Runtime Internals + Language Syntax
Source: `runtime` (`RuntimeError`, `ScriptStoppedException`), `parser/Parser.kt` (try/catch/finally parsing), `bridge/ScriptManager.kt` (`ScriptErrorFormatter`)»

---

## 1. try / catch / finally

Fully introduced on the Syntax page; this page covers what you actually catch and how it's formatted.

```
try:
    riskyOperation()
catch(error):
    print("Caught: " + error)
finally:
    cleanup()
```

The value bound in `catch(error)` is the error's **message as a string** — not a structured error object with its own fields. If you need more detail (what kind of error, where it happened), you generally only have the message text to parse, unless the specific function you called documents a more structured failure signal (several APIs in this wiki return `null`/`false` for "expected" failure cases specifically so you don't need `try`/`catch` for them — see each API's own Notes section for which failures are errors versus safe return values).

---

## 2. What a RuntimeError Looks Like Internally

Every runtime error carries:

| Field | Description |
|---|---|
| `message` | The error text itself. |
| `line` / `column` | Where in the script the error occurred. |
| `scriptName` | Which script file raised it. |
| `callStack` | A list of stack frames (function name + line/column), accumulated as the error propagates up through nested function calls. |

### describe() — the full formatted error text

```
scriptName:line:column: message
    at functionName (line:col)
    at anotherFunctionName (line:col)
```

This is the format you'll see in server console logs when a script errors outside of a `try`/`catch` — a clear location prefix, followed by a call-stack trace showing which function called which, much like a traditional programming language's stack trace.

---

## 3. Load-Time Error Classification

When a script fails to **load** at all (as opposed to erroring later while running), the failure is classified into one of three kinds (see ScriptLifecycle for the full loading sequence):

| Kind | Meaning |
|---|---|
| `SYNTAX` | The lexer or parser rejected the script's text — invalid syntax, with exact line/column. |
| `RUNTIME` | A runtime error was thrown while running the script's own top-level code. |
| `INTERNAL` | Any other unexpected failure, including the script file simply not being found. |

This classification only applies to the **loading** pass — errors that happen later, while an already-loaded script's event handler or scheduled task is running, are reported separately (logged per-occurrence, generally without stopping the whole script — see section 5).

---

## 4. ScriptStoppedException — A Different Kind of Stop

Separately from `RuntimeError`, there's `ScriptStoppedException` — raised specifically by the execution guard (see Loops for the step/time/recursion limits) when a script is forcibly halted for running too long, too deep, or too many steps. This is not something a script can `catch` and recover from in the normal sense — it represents the runtime deciding the script must stop, not an error condition the script's own logic produced.

---

## 5. What Happens to an Uncaught Error

An error that escapes a script's own `try`/`catch` (or that was never inside one) doesn't crash the whole plugin or the whole server — it's caught at a higher level (an event handler invocation, a scheduled task, a command execution), logged with its full `describe()` formatting, and that one specific invocation simply stops there. Other scripts, other event handlers for the same event, and the rest of the server continue running normally. This resilience is mentioned throughout this wiki (EventAPI, GlobalFunctions' `on_task_error`, CommandAPI's `on_slash_command_error`) — this page is where that behavior actually comes from.

```
on_task_error(task, error):
    print("A scheduled task failed, but the server kept running: " + error)
```

---

## 6. Complete Example: Defensive API Call

```
function safeHttpGet(url):
    try:
        var response = httpGet(url)
        return httpGetBody(response)
    catch(error):
        print("HTTP request failed: " + error)
        return null

var result = safeHttpGet("https://example.com/api/data")

if result != null:
    print(result)
```

---

## 7. Jackpot Example: A Resilient Command With Full Error Context

This example combines `try`/`catch`/`finally`, `on_slash_command_error` for broader logging, and a manual error log, to build a command that degrades gracefully instead of just failing silently.

```
var errorLog = []

function logError(context, error):
    errorLog.add({"context": context, "error": error, "time": now()})

    if errorLog.size() > 100:
        errorLog = drop(errorLog, errorLog.size() - 100)

// ---------- a command doing several risky things, each isolated ----------
function syncPlayerDataCommand(sender, command):
    var results = {"database": false, "http": false, "file": false}

    try:
        var db = database()
        db.connect("sync.db")
        db.createTable("sync_log", "id INTEGER PRIMARY KEY AUTOINCREMENT, player TEXT, timestamp INTEGER")
        db.insert("sync_log", {"player": sender.getName(), "timestamp": now()})
        results.set("database", true)
    catch(error):
        logError("database sync", error)
        sender.sendMessage("§eDatabase sync failed, continuing anyway.")

    try:
        var response = httpGet("https://example.com/api/sync?player=" + httpUrlEncode(sender.getName()))
        if httpIsSuccessful(response):
            results.set("http", true)
    catch(error):
        logError("http sync", error)
        sender.sendMessage("§eExternal sync failed, continuing anyway.")

    try:
        fileAppend("sync-log.txt", sender.getName() + " synced at " + timestampToDate(now()) + "\n")
        results.set("file", true)
    catch(error):
        logError("file sync", error)
        sender.sendMessage("§eLocal file log failed, continuing anyway.")
    finally:
        sender.sendMessage("§6Sync complete. Database: " + results.get("database") + ", HTTP: " + results.get("http") + ", File: " + results.get("file"))

    return true

registerSlashCommand("syncdata", "Syncs your data through several systems", "syncPlayerDataCommand")
setSlashCommandPlayerOnly("syncdata", true)

// ---------- broad error monitoring ----------
on_slash_command_error(sender, command, error):
    logError("command: " + command.label, error)
    print("[ErrorLog] /" + command.label + " errored: " + error)

function errorLogCommand(sender, command):
    var recent = take(errorLog, 10)

    sender.sendMessage("§6--- Recent Errors ---")

    for entry in recent:
        sender.sendMessage("[" + entry.get("context") + "] " + entry.get("error"))

    return true

registerSlashCommand("errorlog", "Shows recent logged errors", "errorLogCommand")
setSlashCommandPermission("errorlog", "ltlang.admin")
```

Things to try:

```
/syncdata
/errorlog
```

---

## 8. Important Notes and Limitations

- `catch(error)` gives you the error's message as a plain string, not a structured object — if you need to distinguish different error types programmatically, you'll generally need to inspect the message text itself, which is fragile across LTLang versions; prefer designing your own functions to return `null`/`false` for expected failure cases instead of relying on parsing caught error messages where you can.
- An uncaught error in one event handler, scheduled task, or command execution does not crash the server or stop other scripts — it's isolated, logged, and that one invocation simply ends there.
- `ScriptStoppedException` (from hitting an execution limit) is a different mechanism from an ordinary `RuntimeError` — it represents the runtime forcibly stopping a script, not a recoverable error condition your own logic raised.
- Load-time errors (`SYNTAX`/`RUNTIME`/`INTERNAL`) only apply to a script failing to load at all — once a script is successfully loaded, later runtime errors during its actual operation are a separate, ongoing concern handled per-invocation.

---

## 9. Reference

| Concept | Description |
|---|---|
| `try: ... catch(error): ... finally: ...` | Language syntax for catching and handling errors. |
| `RuntimeError.describe()` | Full formatted error text: location prefix + call-stack trace. |
| `ScriptStoppedException` | Raised by the execution guard (step/time/recursion limits), not a normal catchable script error in the usual sense. |
| Load-time error kinds | `SYNTAX`, `RUNTIME`, `INTERNAL` — classify why a script failed to load at all. |
