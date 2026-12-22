# Registering Functions (Extension Developers)

**This page is for Java/Kotlin plugin developers extending LTLang, not for LTLang script authors.** See ExtensionAPI for who this is for and the full `LTLangExtension` interface.

«Platform: Paper (developer-facing)
API Type: Java/Kotlin Registry Method
Source: `api/LTLangRegistry.kt` (`registerGlobalFunction`)»

---

## 1. The Method

```kotlin
fun registerGlobalFunction(name: String, function: NativeFunction) {
    globalFunctions[name] = function
}
```

Every built-in global function documented throughout this wiki (`print`, `getPlayer`, `httpGet`, and hundreds more) was added this exact same way, by the plugin's own bridge files calling this method during startup. A `NativeFunction` is simply a Kotlin lambda taking an `ExecutionContext` and a list of arguments, returning whatever value the function should produce to the script.

```kotlin
registry.registerGlobalFunction("myCustomFunction") { context, args ->
    val name = args.getOrNull(0) as? String ?: "world"
    "Hello, $name!"
}
```

A script can then call `myCustomFunction("Steve")` exactly like any built-in function — there is no visible difference to the script between a function registered by core LTLang code and one registered by a third-party extension.

---

## 2. Registration Is Last-Write-Wins — No Error on Collision

`globalFunctions[name] = function` is a plain map assignment: **registering a second function under a name that's already taken silently replaces the first one, with no error or warning.** This is the exact mechanism behind the naming-collision risks documented on MinecraftModulesAPI and SystemAPI, where several bare, generic names (`apply`, `spawn`, `connect`, `query`, `set`, `save`) are registered without any namespace prefix. An extension using a common name can just as easily and silently override a built-in function this way.

**As an extension developer, choose distinctive, unlikely-to-collide names** — prefix your extension's functions with something specific to your plugin, rather than generic verbs, to avoid accidentally shadowing a built-in function or being shadowed by one loaded after yours.

---

## 3. Complete Example: A Simple Custom Function

```kotlin
class MyExtension : LTLangExtension {
    override fun register(registry: LTLangRegistry) {
        registry.registerGlobalFunction("myplugin_getServerMotd") { context, args ->
            Bukkit.getServer().motd
        }
    }
}
```

```
// From an LTLang script:
print(myplugin_getServerMotd())
```

---

## 4. Important Notes and Limitations

- There is no namespacing enforced by the registry itself — a distinctive name is a convention you must follow yourself, not something the registration API requires or checks for you.
- A function registered this way has full access to whatever your `NativeFunction` lambda chooses to do — including calling back into Bukkit APIs, throwing a `RuntimeError` for bad input, or returning any LTLang-compatible value (which will be run through the same `toLTValue` coercion documented on TypeCoercion if it's a raw Java value).
- See RegisteringTypes for the equivalent mechanism for object types, and RegisteringEvents for events.

---

## 5. Reference

| Method | Description |
|---|---|
| `registry.registerGlobalFunction(name, function)` | Registers (or silently overwrites) a global function under `name`. |
