# Execution Context

The object every running piece of LTLang code (a top-level statement, an event handler, a scheduled callback) carries with it, holding the current event (if any), the script it belongs to, the execution guard, and the machinery that lets `cancelEvent()`, calling named functions, and script-directory file access all work.

«Platform: All hosts
API Type: Runtime Internals
Source: `runtime/ExecutionContext.kt` (class `ExecutionContext`), `runtime/ControlSignal.kt` (`ControlSignal`)»

---

## 1. What an ExecutionContext Carries

| Field | Purpose |
|---|---|
| `globalScope` | The script's own root `Scope` (see Scopes). |
| `registry` | The shared `LTLangRegistry` — where every global function, type, and event definition is registered (see ExtensionAPI). |
| `currentEvent` | The `EventDefinition` for the event currently being handled, or `null` outside of any handler. |
| `rawEvent` | The underlying raw Bukkit event object currently being handled, or `null`. |
| `userFunctionInvoker` | A callback letting built-in code call a script-defined function by name (used by things like `delay`, `runAt`, `httpGetAsync`'s callback parameter). |
| `guard` | The `ExecutionGuard` enforcing step/time/recursion limits for this script (see Loops). |
| `script` | The `LoadedScript` this context belongs to. |
| `valueInvoker` | A callback for calling a non-string callable value (a lambda). |
| `scriptDirectory` | The script file's own parent folder — only set when running in a context that provides one; this is exactly what StandardLibrary's `read`/`write`/`exists`/etc. file functions require, and why they raise "File access is not available in this context" when it's missing. |

---

## 2. cancelEvent() — The Real Mechanism

```kotlin
fun cancelEvent() {
    if (currentEvent == null || rawEvent == null) {
        throw RuntimeError("'event.cancel' can only be used inside an event handler")
    }
    if (!currentEvent.cancellable) {
        throw RuntimeError("Event '${currentEvent.name}' is not cancellable")
    }
    eventCancelled = true
    registry.cancelHandler(currentEvent.name)?.cancel(rawEvent)
}
```

This is the exact source of the two specific error messages EventAPI documents for misusing `cancelEvent()`:

- Calling it with no `currentEvent`/`rawEvent` (i.e., not inside any event handler, or inside a context like a scheduled task that isn't tied to a live event) raises `"'event.cancel' can only be used inside an event handler"`.
- Calling it inside a handler for an event whose `EventDefinition` says `cancellable = false` raises `"Event '...' is not cancellable"`.

`eventCancelled` is a simple flag read by `isEventCancelled()` — it's set the moment `cancelEvent()` succeeds and stays `true` for the rest of that event's dispatch to other handlers.

---

## 3. Calling Functions and Values From Built-In Code

### callUserFunction(name, args)

How any built-in function that takes a callback **by name** (as a string) actually invokes your script's function — `delay("myFunction", 100)`, `runAt`, `httpGetAsync`'s third argument, and so on all eventually call this.

### callValue(callee, args)

A more general version: if `callee` is a string, it's treated as a function name (same as `callUserFunction`); otherwise, it's handed to `valueInvoker`, which knows how to call an actual lambda value. This is the mechanism behind functional helpers like `map`/`filter`/`reduce` (StandardLibrary) accepting either a lambda or (less commonly) a function name string.

```
map([1, 2, 3], lambda(n) => n * 2)   // callee is a lambda value -> valueInvoker
delay(20, "myNamedFunction")          // callee is "myNamedFunction" -> callUserFunction
```

If neither path can call the value (for example, `callee` is a number), this raises `"Cannot call this value in the current context"`.

---

## 4. ControlSignal — How break/continue/return Actually Work

```kotlin
sealed class ControlSignal : RuntimeException() {
    object Break : ControlSignal()
    object Continue : ControlSignal()
    class Return(val value: Any?) : ControlSignal()
}
```

`break`, `continue`, and `return` are implemented internally as special exceptions that unwind the call stack to the nearest matching loop or function boundary, rather than as a flag checked after every statement. This is purely an implementation detail — from a script's point of view, these behave exactly as documented on the Loops and Functions pages — but it explains why a `try`/`finally` block's `finally` clause still runs even when the code inside it hits a `break`/`continue`/`return`: those are exceptions passing through, and `finally` blocks run regardless of what kind of exception (or none) is propagating.

```
function demo():
    try:
        return "early"
    finally:
        print("This still prints, even though we returned inside the try block.")
```

---

## 5. Complete Example: A Script-Directory-Dependent Utility

```
function saveNote(text):
    try:
        write("notes.txt", text)
        return true
    catch(error):
        // Likely "File access is not available in this context" if scriptDirectory isn't set here
        print("Could not save note: " + error)
        return false
```

---

## 6. Jackpot Example: Building a Flexible Callback Dispatcher

This example combines `callValue`-style flexibility (accepting either a lambda or a function name) into your own script's utility function, mirroring how built-in functions like `map`/`delay` work internally.

```
// ---------- a utility accepting either a lambda or a named function, like the built-ins do ----------
function runEither(callback, *args):
    if isFunction(callback):
        if callback is String:
            // Treat it as a named function — this still works because LTLang resolves
            // a string callback the same way built-in functions like delay() do internally.
            return callValueByName(callback, args)
        else:
            return callback(*args)

    return null

function namedHandler(value):
    print("Called via name: " + value)

function demoCommand(sender, command):
    runEither(lambda(v) => print("Called via lambda: " + v), "hello from lambda")
    runEither("namedHandler", "hello from name")
    return true

registerSlashCommand("callbackdemo", "Demonstrates flexible callback handling", "demoCommand")

// ---------- using scriptDirectory-dependent functions defensively ----------
function trySaveToScriptDir(filename, content):
    try:
        write(filename, content)
        return true
    catch(error):
        // Fall back to FileAPI's plugin-data-folder-scoped equivalent instead
        fileWrite(filename, content)
        return true

function saveCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /savenote <text>")
        return false

    var text = command.getFullText().replace("savenote ", "")
    trySaveToScriptDir("notes.txt", text)
    sender.sendMessage("Note saved.")
    return true

registerSlashCommand("savenote", "Saves a note, falling back to plugin data if needed", "saveCommand")
```

Things to try:

```
/callbackdemo
/savenote This is a test note
```

---

## 7. Important Notes and Limitations

- `cancelEvent()`'s two specific error messages come directly from checking, in order: (1) whether there's a live event at all, then (2) whether that event's definition marks it cancellable. Both checks must pass for cancellation to actually take effect.
- `scriptDirectory` being `null` (rather than always being set) is why StandardLibrary's `read`/`write`/`exists`/etc. functions sometimes work and sometimes raise "File access is not available in this context" — it depends entirely on whether the specific execution path that created this `ExecutionContext` provided one. FileAPI's functions never have this problem, since they're scoped to the plugin's data folder unconditionally.
- `break`/`continue`/`return` being implemented as exceptions internally means a `finally` block always runs on the way out, regardless of which of the three (or neither) is in flight — useful to know when relying on `finally` for cleanup around early returns inside loops.
- `callValue`/`callUserFunction` are what make LTLang's "pass a function name as a string" convention (seen throughout `delay`, `runAt`, `httpGetAsync`, `registerSlashCommand`, etc.) actually work — a string argument in a "callback" position is resolved by looking up a script-defined function with that exact name.

---

## 8. Reference

| Field / Method | Description |
|---|---|
| `currentEvent` / `rawEvent` | The event definition/raw object currently being handled, or both `null`. |
| `guard` | The per-script `ExecutionGuard` (step/time/recursion limits). |
| `scriptDirectory` | The script's own folder, if this context provides one (needed by StandardLibrary's file functions). |
| `cancelEvent()` | Cancels the current event, with the two specific error conditions described above. |
| `callUserFunction(name, args)` | Calls a script-defined function by name. |
| `callValue(callee, args)` | Calls either a named function (string) or a lambda value. |
| `ControlSignal.Break` / `.Continue` / `.Return` | Internal exception-based implementation of `break`/`continue`/`return`. |
