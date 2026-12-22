# The /ltlang Command

The plugin's own built-in admin command for managing scripts: listing, loading, unloading, enabling/disabling, reloading, stopping runaway handlers, and viewing scheduled tasks and registered events. This is entirely separate from writing LTLang scripts yourself — it's the server-admin control surface for the plugin.

«Platform: Paper
API Type: Built-in Plugin Command
Source: `command/LTLangCommand.kt` (class `LTLangCommand`)»

**Requires the `ltlang.admin` permission.** Without it, the command responds with a permission-denied message and does nothing else.

---

## 1. Subcommands

| Subcommand | Usage | Description |
|---|---|---|
| *(none)* / `info` | `/ltlang` | Shows basic plugin info (same as `info`). |
| `version` | `/ltlang version` | Shows the plugin's version. |
| `help` | `/ltlang help` | Shows a list of subcommands. |
| `list` / `scripts` | `/ltlang list` | Lists loaded scripts, disabled scripts, and all available script files on disk. |
| `reload` | `/ltlang reload [name]` | Reloads one named script, or every script if no name is given. Reports loaded/failed counts and shows the error report for any failures. |
| `reloadall` | `/ltlang reloadall` | Always reloads every script, regardless of any name argument. |
| `load` | `/ltlang load <file>` | Loads a script file that isn't currently loaded. |
| `unload` | `/ltlang unload <file>` | Unloads a currently-loaded script. |
| `disable` | `/ltlang disable <file>` | Marks a script file as disabled (won't be auto-loaded). |
| `enable` | `/ltlang enable <file>` | Re-enables a previously disabled script. |
| `stop` | `/ltlang stop <file>` | Requests a stop for any currently-running handlers of a script (useful if a script appears stuck). |
| `resume` | `/ltlang resume <file>` | Resumes a script that was stopped. |
| `tasks` | `/ltlang tasks [scriptName]` | Lists scheduled tasks (optionally filtered to one script), showing ID, script, callback, kind, status, run count, and last error if any. |
| `compile` / `check` / `validate` | `/ltlang compile <file>` | Compiles a script without running it, reporting any syntax errors. See DevTools. |
| `ast` / `dump` | `/ltlang ast <file>` | Dumps a script's parsed AST structure. See DevTools. |
| `docs` | `/ltlang docs <file>` | Generates documentation-style output for a script. See DevTools. |
| `inspect` | `/ltlang inspect <file>` | Inspects a script's structure (functions, classes, event handlers) without running it. See DevTools. |
| `events` | `/ltlang events` | Lists every registered event definition (name, parameters, cancellability) and every currently loaded handler across all scripts, with its priority. |

```
/ltlang list
/ltlang reload myscript
/ltlang tasks
/ltlang events
```

---

## 2. Complete Example: A Typical Admin Session

```
/ltlang list
// Loaded scripts (3): economy, welcome, antigrief
// Disabled scripts (1): old_feature
// Available script files (4): economy.lt, welcome.lt, antigrief.lt, old_feature.lt

/ltlang reload economy
// Reloaded 'economy'.

/ltlang tasks economy
// Scheduled tasks (2):
//  #14 [economy] dailyBonusCheck - delay - scheduled - runs: 0
//  #15 [economy] autoSave - repeat - running - runs: 12
```

---

## 3. Important Notes and Limitations

- Every subcommand requires `ltlang.admin` — there is no finer-grained permission split per subcommand.
- `reload` with no name argument, and `reloadall`, behave identically (both reload every loaded script) — `reload <name>` is the only form that targets a single script.
- `stop`/`resume` affect a script's currently-running handlers, not the script's loaded-or-not status — a stopped script is still "loaded" in the sense that `/ltlang list` would show it, but its handlers won't execute until resumed.
- `load`/`reload`/`enable` all surface the script manager's `lastErrorReport` (the same classified SYNTAX/RUNTIME/INTERNAL errors documented on ErrorHandling and ScriptLifecycle) directly in chat if the operation fails, so this command is often the fastest way to diagnose why a script won't load.

---

## 4. Reference

See section 1 above for the complete subcommand table. For the three dedicated developer-tooling subcommands (`compile`, `ast`, `docs`, `inspect`) in more depth, see DevTools.
