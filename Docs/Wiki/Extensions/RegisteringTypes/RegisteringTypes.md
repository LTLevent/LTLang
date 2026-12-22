# Registering Types (Extension Developers)

**This page is for Java/Kotlin plugin developers extending LTLang, not for LTLang script authors.** See ExtensionAPI for who this is for and the full `LTLangExtension` interface.

«Platform: Paper (developer-facing)
API Type: Java/Kotlin Registry Method
Source: `api/LTLangRegistry.kt` (`registerType`, `registerTypeResolver`, `resolveTypeName`), `api/TypeHandler.kt` (class `TypeHandler`)»

---

## 1. Building a TypeHandler

```kotlin
val myType = TypeHandler("mything")
    .property("name") { instance -> (instance as MyThing).name }
    .mutableProperty("count",
        getter = { instance -> (instance as MyThing).count },
        setter = { instance, value -> (instance as MyThing).count = (value as Number).toInt() }
    )
    .method("doSomething") { context, instance, args ->
        (instance as MyThing).doSomething()
        null
    }
```

A `TypeHandler` holds read-only properties, read-write ("mutable") properties, and methods, each keyed by name. `.property(...)`, `.mutableProperty(...)`, `.method(...)`, and `.methodOverload(...)`/`.methodArity(...)` (for constraining accepted argument counts) all return the handler itself, so calls chain fluently.

---

## 2. Registering It

```kotlin
registry.registerType(myType, MyThing::class.java)
```

The second argument **binds** the handler to a specific Java class, so that any `MyThing` instance returned from any function (yours or built-in) is automatically wrapped and exposed to scripts as a `"mything"`-typed WrappedObject — this is exactly the mechanism WrappedObjects describes for `player`, `block`, `item`, and every other Bukkit-backed type.

---

## 3. Multiple Registrations for the Same Type Name Merge, Not Overwrite

**Unlike global function registration (which silently overwrites), registering a type under a name that already exists merges the new properties/setters/methods into the existing handler**, rather than replacing it:

```kotlin
fun registerType(handler: TypeHandler) {
    val existing = types[handler.typeName]
    if (existing == null) {
        types[handler.typeName] = handler
    } else {
        existing.properties.putAll(handler.properties)
        existing.setters.putAll(handler.setters)
        for ((name, group) in handler.methodGroups) {
            val existingGroup = existing.methodGroups.getOrPut(name) { MethodGroup(name) }
            existingGroup.overloads.addAll(group.overloads)
        }
        // ...
    }
}
```

This is exactly why `player` (and several other core types) can have methods contributed by **multiple different bridge files** (BukkitTypesAPI defines the core `player`, GameTypeHandlers adds many more methods to the same `"player"` type name, and so on — see BukkitTypesAPI section 4) — each file's `registerType` call merges into the same accumulated handler rather than stomping on the previous one. An extension adding methods to `"player"` this way adds to it alongside everything else, without disturbing existing methods.

**A method registered under a name that already exists on that type adds an overload (by argument count), it does not replace the existing method** — multiple `.method(...)`/`.methodArity(...)` calls for the same method name across different registrations accumulate into one `MethodGroup`, resolved by matching the actual call's argument count against each overload's accepted range.

---

## 4. Type Inheritance via parent

```kotlin
val baseType = TypeHandler("base").method("commonMethod") { ... }
val derivedType = TypeHandler("derived").also { it.parent = baseType }
```

`findProperty`/`findSetter`/`findMethodGroup` all fall back to checking `parent` if the current handler doesn't define something itself — a simple single-inheritance chain for type handlers, separate from (though conceptually similar to) LTLang's own script-level `class ... extends ...` (see Classes).

---

## 5. Custom Type Resolution

```kotlin
registry.registerTypeResolver { instance ->
    if (instance is SomeSpecialCase) "specialtype" else null
}
```

For cases where a simple class-to-type-name binding isn't precise enough (for example, distinguishing between subtypes at runtime), a resolver function can inspect an instance and return a type name, or `null` to defer to the next resolver / the simple class binding.

---

## 6. Complete Example: Registering a Simple Custom Type

```kotlin
class MyExtension : LTLangExtension {
    override fun register(registry: LTLangRegistry) {
        val handler = TypeHandler("weatherstation")
            .property("temperature") { instance -> (instance as WeatherStation).currentTemp }
            .method("recordReading") { context, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0
                (instance as WeatherStation).record(value)
                null
            }

        registry.registerType(handler, WeatherStation::class.java)
    }
}
```

```
// From an LTLang script, after a function somewhere returns a WeatherStation instance:
var station = getWeatherStation("roof")
print(station.temperature)
station.recordReading(22.5)
```

---

## 7. Important Notes and Limitations

- Type registration **merges** by type name; global function registration **overwrites** by function name. These are genuinely different collision behaviors for two superficially similar registry operations — don't assume one implies the other.
- Methods with the same name but different accepted argument counts coexist as overloads within the same `MethodGroup` — calling with an argument count outside every registered overload's range raises a clear error naming the expected arities.
- `boundClass` determines automatic wrapping for values returned from Kotlin/Java code; a type registered with no `boundClass` can still be used (for example, purely for its methods, if instances are constructed and wrapped manually elsewhere), but won't be picked up automatically by `toLTValue`'s conversion.
- See RegisteringFunctions and RegisteringEvents for the other two registry mechanisms, and WrappedObjects/CustomTypes for how this looks from a script's point of view.

---

## 8. Reference

| Method | Description |
|---|---|
| `TypeHandler(typeName)` | Creates a new type handler. |
| `.property(name, getter)` | Adds a read-only property. |
| `.mutableProperty(name, getter, setter)` | Adds a read-write property. |
| `.method(name, handler)` | Adds a method accepting any argument count. |
| `.methodArity(name, argCount, handler)` | Adds a method overload for an exact argument count. |
| `.methodOverload(name, minArgs, maxArgs, handler)` | Adds a method overload for a range of argument counts. |
| `.bound(javaClass)` | Binds this handler to a Java class for automatic wrapping. |
| `registry.registerType(handler, boundClass)` | Registers (merging into any existing handler of the same name). |
| `registry.registerTypeResolver(resolver)` | Adds a custom instance-to-type-name resolver function. |
