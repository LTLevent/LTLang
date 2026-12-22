# Plugin Settings

The LTLang plugin's own `config.yml`, under the `settings` section — controls execution limits, logging, and startup behavior for every script. These are read once per script at load time (see ScriptLifecycle), so a config change requires a plugin reload or script reload to take effect, never applying retroactively to an already-running script.

«Platform: Paper
API Type: Configuration Reference
Source: `ConfigManager` usage throughout `bridge/`, `runtime/` (`settings.*` keys)»

---

## 1. Settings Keys

| Key | Default | Description |
|---|---|---|
| `settings.debug` | `false` | Enables GlobalFunctions' `debug(...)` log output. When `false`, `debug()` calls are silently no-ops. |
| `settings.load-scripts-on-start` | `true` | Whether scripts are automatically loaded when the plugin enables. If `false`, scripts must be loaded manually via `/ltlang load`. |
| `settings.log-script-loads` | `true` | Whether a console log line is printed each time a script successfully loads. |
| `settings.log-runtime-errors` | (plugin-defined default) | Whether runtime errors from event handlers/tasks are logged to console (in addition to being isolated and not crashing anything — see ErrorHandling). |
| `settings.max-loop-steps` | `2,000,000` | Per-script execution step limit — see Loops for the full explanation of this guard. |
| `settings.max-call-depth` | `256` | Per-script recursion depth limit. |
| `settings.script-timeout-ms` | `5,000` | Per-script wall-clock execution timeout, in milliseconds. |

```yaml
settings:
  debug: false
  load-scripts-on-start: true
  log-script-loads: true
  log-runtime-errors: true
  max-loop-steps: 2000000
  max-call-depth: 256
  script-timeout-ms: 5000
```

---

## 2. Other Config Sections

The `villager.*` section (controlling VillagerDispatchAPI's auto-management, combat stats, dispatch radii, and tool materials) is documented in full on VillagerDispatchAPI section 2, since it's specific to that one feature rather than general plugin behavior.

---

## 3. Complete Example: A More Permissive Config for Heavy Scripts

```yaml
settings:
  debug: true
  load-scripts-on-start: true
  log-script-loads: true
  log-runtime-errors: true
  max-loop-steps: 10000000
  max-call-depth: 512
  script-timeout-ms: 15000
```

---

## 4. Important Notes and Limitations

- Every one of these limits is read **once, per script, at load time** — editing `config.yml` while scripts are already running has no effect on them until they're reloaded (`/ltlang reload`).
- Raising `max-loop-steps`/`script-timeout-ms` too high weakens the protection against a genuinely runaway or malicious script hanging the server — only raise these if you have a specific, understood need (very heavy legitimate processing) and trust the scripts you're running.
- `debug: false` doesn't remove `debug(...)` calls from a script — they simply produce no output; a script relying on `debug()` output for troubleshooting needs `settings.debug: true` set before reloading.

---

## 5. Reference

See section 1 above for the complete settings table.
