# Script Settings

Per-script controls that aren't about a script's own data, but about how the **plugin manages that script file**: whether it's enabled, and what execution limits apply to it.

«Platform: Paper
API Type: Overview (fully documented on LTLang, ScriptLifecycle, Loops)
Source: `command/LTLangCommand.kt`, `runtime/ScriptManager.kt`»

---

## 1. Enable / Disable

A script file on disk can be marked **disabled**, meaning it won't be auto-loaded on server/plugin start, without deleting the file:

```
/ltlang disable myscript.lt
/ltlang enable myscript.lt
```

Fully documented on the "The /ltlang Command" (LTLang) page, alongside `load`/`unload`/`reload`/`stop`/`resume`.

---

## 2. Execution Limits

Every script runs under a per-script execution guard (step count, call depth, wall-clock timeout), configured through Plugin Settings' `settings.max-loop-steps`/`settings.max-call-depth`/`settings.script-timeout-ms` keys — these apply uniformly to every script loaded by the plugin; there is currently no documented mechanism for setting a different limit for one specific script file versus another. See Loops for the full explanation of what these limits protect against, and ScriptLifecycle for exactly when they're read (once, at load time).

---

## 3. See Also

- **LTLang** (Commands section) — the full `/ltlang` command, including `list`, `reload`, `load`, `unload`, `disable`, `enable`, `stop`, `resume`.
- **PluginSettings** (Configuration section) — the `settings.*` config keys controlling execution limits and logging.
- **ScriptLifecycle** (Runtime section) — exactly when and how these settings are applied during loading.
