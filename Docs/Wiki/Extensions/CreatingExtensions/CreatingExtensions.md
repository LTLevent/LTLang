# Creating Extensions (Extension Developers)

**This page is for Java/Kotlin plugin developers extending LTLang, not for LTLang script authors.** See ExtensionAPI for the overview and who this is for.

«Platform: Paper (developer-facing)
API Type: Java/Kotlin Interface
Source: `api/LTLangExtension.kt` (`fun interface LTLangExtension`, `object LTLangExtensions`)»

---

## 1. Minimal Extension

`LTLangExtension` is a Kotlin `fun interface` (a SAM — single abstract method interface), so it can be implemented with a plain lambda, not just a full class:

```kotlin
val myExtension = LTLangExtension { registry ->
    registry.registerGlobalFunction("myplugin_ping") { context, args -> "pong" }
}

LTLangExtensions.install(myExtension)
```

Or as a full class, which is more common for anything beyond a single function:

```kotlin
class MyExtension : LTLangExtension {
    override fun register(registry: LTLangRegistry) {
        registry.registerGlobalFunction("myplugin_ping") { context, args -> "pong" }
        // Add types, events, more functions here as needed.
    }
}

LTLangExtensions.install(MyExtension())
```

Typically, a separate Bukkit plugin (your own plugin, depending on LTLang as a soft/hard dependency) calls `LTLangExtensions.install(...)` once in its own `onEnable()`.

---

## 2. A Fuller Worked Example

Combining a custom function (RegisteringFunctions), a custom type (RegisteringTypes), and a custom event (RegisteringEvents) into one extension:

```kotlin
class WeatherStationExtension : LTLangExtension {
    override fun register(registry: LTLangRegistry) {
        // A custom type wrapping a plugin-specific class
        val stationType = TypeHandler("weatherstation")
            .property("temperature") { instance -> (instance as WeatherStation).currentTemp }
            .method("recordReading") { context, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0
                (instance as WeatherStation).record(value)
                null
            }
        registry.registerType(stationType, WeatherStation::class.java)

        // A global function returning a wrapped instance of that type
        registry.registerGlobalFunction("getWeatherStation") { context, args ->
            val id = args.getOrNull(0) as? String ?: return@registerGlobalFunction null
            WeatherStationRegistry.find(id)
        }

        // A custom event, fired by this extension's own Bukkit listener elsewhere in its code
        val tempAlertEvent = EventDefinition(
            name = "on_weatherstation_alert",
            params = listOf(
                EventParam("station", "weatherstation"),
                EventParam("temperature", "Number")
            ),
            cancellable = false
        )
        registry.registerEvent(tempAlertEvent)
    }
}
```

```
// From an LTLang script:
var station = getWeatherStation("roof")
print(station.temperature)
station.recordReading(23.1)

on_weatherstation_alert(station, temperature):
    broadcast("Temperature alert at " + station.temperature + "°!")
```

---

## 3. Installing Exactly Once

```kotlin
class MyBukkitPlugin : JavaPlugin() {
    override fun onEnable() {
        LTLangExtensions.install(MyExtension())
    }
}
```

`install` checks `installed.contains(extension)` before registering — if the **exact same object reference** is passed to `install` twice, the second call is a no-op. **This check is by object identity/equality, not by class or code content** — creating a brand-new `MyExtension()` instance each time (as in the example above) does **not** get deduplicated against a previous call, since each `MyExtension()` call produces a distinct object. If your plugin's `onEnable()` could run more than once (a plugin reload, for example), guard against double-registration yourself — for example, by keeping a single extension instance as a field and only calling `install` once, or checking `LTLangExtensions.installedExtensions()` yourself before installing again.

```kotlin
class MyBukkitPlugin : JavaPlugin() {
    private val extension = MyExtension()   // created once, reused

    override fun onEnable() {
        LTLangExtensions.install(extension)   // safe to call again later — same instance, so it's a no-op the second time
    }
}
```

---

## 4. Important Notes and Limitations

- `LTLangExtension` being a `fun interface` means a plain lambda is enough for a small extension — you don't need a full class declaration for something registering just one or two functions.
- `install`'s duplicate-prevention is reference-based, not content-based — recreating your extension object on every call defeats the protection; keep one instance around if you need to call `install` more than once safely.
- See RegisteringFunctions, RegisteringTypes, and RegisteringEvents for the full detail on each of the three things an extension typically registers.

---

## 5. Reference

| Member | Description |
|---|---|
| `LTLangExtension` | `fun interface` with one method, `register(registry)`. |
| `LTLangExtensions.install(extension)` | Registers an extension once (by reference identity). |
| `LTLangExtensions.installedExtensions()` | Returns every currently-installed extension. |
