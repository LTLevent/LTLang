# Config Files (Script-Side)

How a **script** reads and writes its own YAML configuration files — as opposed to Plugin Settings, which covers the plugin's own `config.yml`.

«Platform: Paper
API Type: Overview (fully documented on ConfigAPI and SystemAPI)
Source: `bridge/ConfigApi.kt`, `bridge/SystemApi.kt`»

---

## 1. Two Ways Scripts Access Config Files

| | ConfigAPI's `config()` object | SystemAPI's `configGet`/`set`/`save`/`reloadConfig`/`keys` |
|---|---|---|
| Scope | Any named YAML file you choose, via `load(path)` | Specifically the plugin's own `config.yml` |
| Multiple files at once | Yes — create as many `config()` handles as you want | No — always the one plugin config file |
| Documented on | ConfigAPI (full page) | SystemAPI section 5 |

For a script's **own** settings file (something like `myscript-settings.yml`, fully independent of the plugin's config), use ConfigAPI's `config()`/`load()`/`save()` — this is almost always what you want for script-specific configuration.

For reading/writing the **plugin's shared `config.yml`** directly (less common for scripts — mostly relevant if you're building admin tooling that inspects or changes plugin-wide settings), use SystemAPI's `configGet`/`set`/`save`/`reloadConfig`/`keys` functions, documented there.

---

## 2. Quick Example

```
// A script's own independent settings file:
var myConfig = config()
myConfig.load("myscript.yml")

if not myConfig.exists():
    myConfig.set("greeting", "Hello!")
    myConfig.save("myscript.yml")

print(myConfig.getString("greeting"))
```

See ConfigAPI for the complete method reference (load/save/reload, typed getters, nested sections, lists) and PlayerDataAPI for per-player persisted variables (a related but different need — individual player data rather than a shared settings file).
