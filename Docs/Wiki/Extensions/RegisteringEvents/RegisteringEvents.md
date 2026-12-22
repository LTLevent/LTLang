# Registering Events (Extension Developers)

**This page is for Java/Kotlin plugin developers extending LTLang, not for LTLang script authors.** See ExtensionAPI for who this is for and the full `LTLangExtension` interface.

«Platform: Paper (developer-facing)
API Type: Java/Kotlin Registry Method
Source: `api/LTLangRegistry.kt` (`registerEvent`, `registerEventAlias`, `canonicalEventName`, `cancelHandler`)»

---

## 1. Registering a New Event

```kotlin
val definition = EventDefinition(
    name = "on_custom_thing",
    params = listOf(EventParam("someValue", "String")),
    cancellable = true
)

registry.registerEvent(definition) { rawEvent ->
    (rawEvent as MyBukkitEvent).isCancelled = true
}
```

`registerEvent(definition, cancelHandler)` adds a new event name scripts can declare `on_*` handlers for. The optional `cancelHandler` is what actually makes `cancelEvent()` work for this event (see ExecutionContext section 2) — without one, a script calling `cancelEvent()` for this event name would have nothing to actually cancel on the underlying event object, even if `cancellable` is marked `true`.

Dispatching the event (actually calling every loaded script's matching handler when the real Bukkit event fires) is a separate step your extension's own Bukkit `EventHandler`-annotated listener method performs, building the parameter map from the raw event and calling into `ProgrammaticEvents.dispatch` (or an equivalent dispatch call) with it — `registerEvent` itself only declares that the event *can* be handled, it doesn't wire up the actual Bukkit listener.

---

## 2. Registering an Alias

```kotlin
registry.registerEventAlias("on_legacy_name", "on_custom_thing")
```

This is the exact mechanism behind the `alias=` handler modifier documented on EventAPI — `registerEventAlias(alias, canonicalName)` records that `alias` should resolve to `canonicalName` whenever an event is looked up or dispatched. **Alias resolution follows a chain, capped at 8 hops**, to prevent infinite loops from a misconfigured circular alias chain:

```kotlin
fun canonicalEventName(name: String): String {
    var current = name
    var hops = 0
    while (eventAliases.containsKey(current) && hops < 8) {
        current = eventAliases.getValue(current)
        hops++
    }
    return current
}
```

If `alias == canonicalName` (aliasing a name to itself), the registration is silently skipped — this prevents a trivial, pointless self-reference.

---

## 3. Complete Example: A New Cancellable Event With an Alias

```kotlin
class MyExtension : LTLangExtension {
    override fun register(registry: LTLangRegistry) {
        val definition = EventDefinition(
            name = "on_myplugin_trigger",
            params = listOf(
                EventParam("player", "Player"),
                EventParam("triggerType", "String")
            ),
            cancellable = true
        )

        registry.registerEvent(definition) { rawEvent ->
            (rawEvent as MyPluginTriggerEvent).isCancelled = true
        }

        registry.registerEventAlias("on_trigger", "on_myplugin_trigger")
    }
}
```

```
// From an LTLang script — both of these fire for the same underlying event:
on_myplugin_trigger(player, triggerType):
    print("Triggered: " + triggerType)

on_trigger(player, triggerType) alias=on_myplugin_trigger:
    print("Also fires, via the alias.")
```

---

## 4. Important Notes and Limitations

- `registerEvent` itself does not dispatch anything — your extension still needs its own Bukkit event listener that builds the parameter values and calls the dispatch mechanism; this registry call only makes the event *name* known and describes its parameters/cancellability to the rest of the system.
- The 8-hop alias chain limit means a deeply chained set of aliases (A → B → C → ... beyond 8 links) will stop resolving correctly partway through the chain — keep alias chains short and intentional.
- A `cancellable: true` event definition with no `cancelHandler` provided will let `cancelEvent()` set the internal `eventCancelled` flag (so `isEventCancelled()` correctly reports `true` to later handlers), but won't actually cancel anything on the real underlying Bukkit event — the real-world effect of "cancelling" depends entirely on whether a working `cancelHandler` was registered.

---

## 5. Reference

| Method | Description |
|---|---|
| `registry.registerEvent(definition, cancelHandler)` | Registers a new event name, its parameters, cancellability, and (optionally) how to actually cancel it. |
| `registry.registerEventAlias(alias, canonicalName)` | Makes `alias` resolve to `canonicalName` (up to 8 hops of chaining). |
| `registry.canonicalEventName(name)` | Resolves a name through the alias chain to its canonical form. |
