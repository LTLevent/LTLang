# Extension Lifecycle (Extension Developers)

**This page is for Java/Kotlin plugin developers extending LTLang, not for LTLang script authors.** See ExtensionAPI for the overview and who this is for.

«Platform: Paper (developer-facing)
API Type: Java/Kotlin Interfaces
Source: `api/LTLangHost.kt` (`LTLangHost`, `LTLangConfigSource`, `LTLangLog`)»

---

## 1. When to Install

`LTLangExtensions.install(...)` (CreatingExtensions) should be called once your extension's dependencies are ready — typically your own plugin's `onEnable()`, and typically **after** confirming LTLang itself is enabled (a soft-depend or hard-depend relationship declared in your plugin's own `plugin.yml`, as with any inter-plugin Bukkit dependency). Installing before LTLang's own registry exists would fail or do nothing useful.

There is no corresponding `uninstall` — once registered, a global function, type, or event stays registered for the server's lifetime (or until the server itself restarts). If your extension needs to stop providing something, that's a design consideration for your own extension's logic (for example, having the registered function check a flag and behave as a no-op), not something the registry API directly supports undoing.

---

## 2. LTLangHost — What the Runtime Provides to a Host

`LTLangHost` describes what a **hosting environment** (Paper, BungeeCord, Velocity) gives to the LTLang runtime itself — relevant if you're embedding or porting the LTLang runtime to a new host, not if you're just writing an ordinary extension for an existing host (most extension authors never need to touch this interface directly).

| Member | Purpose |
|---|---|
| `dataFolder` | The plugin's data folder (what FileAPI, ConfigAPI, etc. are all scoped to). |
| `configManager` | An `LTLangConfigSource` for reading the plugin's own config values. |
| `ltLogger` | An `LTLangLog` for writing to the server's log. |
| `scriptManager` | The `ScriptManager` responsible for loading/unloading scripts (see ScriptLifecycle). |
| `isScriptManagerInitialized` / `isSchedulerInitialized` | Flags indicating whether these subsystems are ready yet — relevant during early startup ordering. |
| `cancelAllScheduledTasksFor(scriptName)` | Cancels every task belonging to a specific script (what SystemAPI's `cancelAll()` ultimately calls). |
| `installGlobalNamespaces(scope)` | Installs the `Config`/`Economy`/`HTTP`/etc. namespaces into a script's scope (what GlobalNamespaces documents from the script-author's side). |

---

## 3. LTLangConfigSource — Reading Config Values

```kotlin
interface LTLangConfigSource {
    fun getBoolean(path: String, default: Boolean = false): Boolean
    fun getString(path: String, default: String = ""): String
    fun getInt(path: String, default: Int = 0): Int
    fun getLong(path: String, default: Long = 0L): Long
    fun getDouble(path: String, default: Double = 0.0): Double
}
```

This is the exact interface behind every `settings.*` config read documented on PluginSettings and every `villager.*` config read documented on VillagerDispatchAPI — each call site supplies its own sensible default, which is why those pages can confidently state defaults even without you having a `config.yml` at all.

---

## 4. LTLangLog — Writing to the Server Log

```kotlin
interface LTLangLog {
    fun info(message: String)
    fun warn(message: String)
    fun debug(message: String)
    fun error(message: String, throwable: Throwable? = null)
}
```

The underlying interface behind GlobalFunctions' `print`/`log`/`warn`/`error`/`debug` and SystemAPI's `info` — all of those script-facing functions ultimately call through something implementing this interface.

---

## 5. Complete Example: An Extension That Checks Host Readiness

```kotlin
class MyExtension : LTLangExtension {
    override fun register(registry: LTLangRegistry) {
        registry.registerGlobalFunction("myplugin_status") { context, args ->
            "My extension is active"
        }
    }
}

class MyBukkitPlugin : JavaPlugin() {
    override fun onEnable() {
        val ltlang = server.pluginManager.getPlugin("LTLang") as? LTLangHost

        if (ltlang == null || !ltlang.isScriptManagerInitialized) {
            logger.warning("LTLang is not ready; my extension's functions won't be available yet.")
            return
        }

        LTLangExtensions.install(MyExtension())
        logger.info("My extension registered with LTLang.")
    }
}
```

---

## 6. Important Notes and Limitations

- There is no extension "unregister" — plan your extension's design around that permanence, or make registered functionality internally toggleable rather than relying on being able to remove it later.
- `LTLangHost` and its nested interfaces (`LTLangConfigSource`, `LTLangLog`) matter mainly to someone embedding the LTLang runtime in a new host — an ordinary extension author typically only interacts with `LTLangRegistry` (RegisteringFunctions, RegisteringTypes, RegisteringEvents), not these host-level interfaces directly.
- Install your extension only after confirming LTLang's own plugin is enabled and ready (a proper Bukkit plugin dependency relationship) — installing too early, before LTLang's registry exists, will fail.

---

## 7. Reference

| Interface | Purpose |
|---|---|
| `LTLangHost` | What a hosting environment provides to the LTLang runtime (data folder, config, logger, script manager, scheduler). |
| `LTLangConfigSource` | Typed config value reads with defaults. |
| `LTLangLog` | The logging interface behind `print`/`log`/`warn`/`error`/`debug`/`info`. |
