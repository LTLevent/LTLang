# ScriptManager

The class behind every `/ltlang load`/`unload`/`reload`/`disable`/`enable`/`stop`/`resume` subcommand (see LTLang, Commands section) and the automatic loading that happens at server start (see ScriptLifecycle). This page documents its precise behavior — especially the safety net that protects against a bad reload wiping out a working script.

«Platform: Paper
API Type: Runtime Internals
Source: `runtime/ScriptManager.kt` (class `ScriptManager`)»

---

## 1. reload(name) — Safe, With Automatic Rollback

```kotlin
fun reload(name: String): Boolean {
    val file = files.resolve(name) ?: run { fileNotFound(name); return false }
    val key = files.relativeName(file)
    val previous = loaded[key]
    val wasDisabled = disabled.remove(key)
    if (host.isSchedulerInitialized) host.cancelAllScheduledTasksFor(key)
    val result = loadFile(file)
    if (result == null) {
        if (previous != null) loaded[key] = previous
        if (wasDisabled) disabled.add(key)
        return false
    }
    return true
}
```

**If reloading a script fails (a syntax error you just introduced, for example), the previously-loaded version is automatically restored** rather than leaving the script unloaded. This is genuinely reassuring behavior for live-editing a script on a running server: a typo in an edit you're testing doesn't take the script offline — the old, working version keeps running, and `/ltlang reload` reports failure so you know to go fix the new version before trying again.

Before attempting the reload, all of the script's currently scheduled tasks (see Scheduler) are cancelled — if the reload fails and the old version is restored, those specific task instances are **not** automatically rescheduled; only the script's code is back to the old version, not necessarily its exact prior task state.

---

## 2. reloadAll() — The Same Safety Net, For Every Script

```kotlin
fun reloadAll(): LoadResult {
    val backup = loaded.toMap()
    val disabledBefore = disabled.toSet()
    // cancel all tasks for every currently-loaded script
    loaded.clear()
    disabled.clear()
    disabled.addAll(disabledBefore)
    val result = loadAll()
    for ((key, script) in backup) {
        if (key !in loaded && key !in disabled) loaded[key] = script
    }
    return result
}
```

Every currently-loaded script is backed up first. After attempting to reload everything from disk, any script that failed to reload (and isn't now marked disabled) has its **previous working version restored** from the backup. This means a single broken script among many being reloaded doesn't take down the others, and doesn't even take down its own previous working version — it keeps running on the old code until you fix and successfully reload it.

---

## 3. unload(name) — No Safety Net, Intentionally

```kotlin
fun unload(name: String): Boolean {
    val key = normalizeName(name) ?: return false
    if (host.isSchedulerInitialized) host.cancelAllScheduledTasksFor(key)
    return loaded.remove(key) != null
}
```

Unlike `reload`, `unload` has no restore-on-failure concept — it's a deliberate, one-way removal. All of the script's scheduled tasks are cancelled, and it's simply removed from the loaded set. There is no "undo" beyond loading it again from scratch.

---

## 4. disable(name) / enable(name)

`disable` cancels the script's tasks, removes it from the loaded set, and adds its name to a separate `disabled` set — this is what makes a disabled script **not** get auto-loaded on the next server start or `reloadAll()` (both `reload`/`reloadAll` preserve the disabled set across the operation, as shown in section 2's `disabledBefore`/`disabled.addAll(disabledBefore)` lines).

`enable` removes the name from `disabled` and attempts to load it; if loading fails, it's put back into `disabled` rather than left in limbo.

---

## 5. stopScript(name) / resumeScript(name)

These don't touch the loaded/disabled sets at all — they call `requestStop()`/`resume()` directly on the `LoadedScript` instance, which cooperates with the script's own `ExecutionGuard` (see Loops, ExecutionContext) to pause/resume a script's currently-running handlers, useful for a script that appears to be stuck in a long-running (but not yet guard-limit-exceeded) operation.

---

## 6. Inspection Methods

| Method | Returns |
|---|---|
| `snapshot()` | Every currently loaded `LoadedScript` (used by `/ltlang events` to list handlers per script). |
| `loadedNames()` | Names of every loaded script. |
| `disabledNames()` | Names of every disabled script. |

---

## 7. on_script_load Dispatch

`dispatchScriptLoad` is called right after a script successfully loads, and specifically looks for **that same script's own** `on_script_load` handler (confirming what ScriptLifecycle and ServerEvents already document: this event is strictly per-script, never a cross-script broadcast). Any error inside this handler is caught and logged — a broken `on_script_load` handler does not prevent the script from being considered loaded (the loading itself already succeeded by the time this dispatch happens), it only logs the handler's own failure separately.

---

## 8. shutdown()

Called when the whole plugin disables (alongside `on_server_stop` firing — see ServerEvents): cancels every loaded script's scheduled tasks and clears the loaded set entirely. This is the final cleanup step, after any `on_server_stop` handlers have already had their chance to run and persist state.

---

## 9. Important Notes and Limitations

- `reload`/`reloadAll` restoring a previous working version on failure is a safety net for **code**, not for in-memory **state** — the restored script instance is whatever was running right before the reload attempt, complete with its existing variable values, since it's the literal same `LoadedScript` object, not a fresh reload of the old file. This is actually a nice property: a failed reload attempt doesn't even reset your script's runtime state, only `unload` (or a successful `reload`) does that.
- Scheduled tasks are always cancelled before a reload attempt, win or lose — a failed reload that falls back to the previous script version does **not** automatically restore that version's previously-scheduled tasks; if your script relies on an ongoing `repeat`/`delay` loop, you may need it to reschedule itself from `on_script_load` or similar to recover fully after a failed-then-restored reload.
- `disable`/`enable` and `reload`/`reloadAll` are coordinated to respect each other — the disabled set survives a `reloadAll()` call, so disabling a script and then reloading everything else doesn't accidentally bring the disabled one back.
- `unload` has no automatic restore — it's the one operation here that's genuinely final until you explicitly load the script again.

---

## 10. Reference

| Method | Description |
|---|---|
| `reload(name)` | Reloads one script; restores the previous version automatically on failure. |
| `reloadAll()` | Reloads every script; restores each failed one's previous version automatically. |
| `unload(name)` | Removes a script and cancels its tasks; no restore. |
| `disable(name)` / `enable(name)` | Marks a script as disabled/re-enables it. |
| `stopScript(name)` / `resumeScript(name)` | Pauses/resumes a script's currently-running handlers. |
| `snapshot()` / `loadedNames()` / `disabledNames()` | Inspection methods. |
| `shutdown()` | Cancels all tasks and clears everything loaded (called at plugin disable). |
