# ExtensionAPI

**This is not something LTLang scripts can use.** `LTLangExtension` is a Java/Kotlin interface for plugin developers who want to register brand-new global functions, object types, or events into LTLang from their own separate Bukkit plugin (written in Java or Kotlin), so that LTLang scripts can then call them. There is no LTLang script syntax for defining an extension — only a server's Java/Kotlin plugin code can do this.

«Platform: Paper (developer-facing, Java/Kotlin only)
API Type: Java/Kotlin Interface
Source: `api/LTLangExtension.kt` (interface `LTLangExtension`, object `LTLangExtensions`), `api/LTLangHost.kt`, `api/LTLangRegistry.kt`»

---

## 1. Who This Is For

If you are writing LTLang **scripts** (the `.lt`-style script files this wiki otherwise documents), this page does not apply to you — skip it, and use the global functions, types, and events documented on the other API pages. This page is for someone writing a **separate Bukkit plugin in Java or Kotlin** that wants to add its own custom functions/types/events to LTLang for scripts to call.

---

## 2. The Interface

```kotlin
fun interface LTLangExtension {
    fun register(registry: LTLangRegistry)
}
```

A Java/Kotlin plugin implements this interface, and inside `register(registry)` calls methods like `registry.registerGlobalFunction(name) { context, args -> ... }` or `registry.registerType(typeHandler)` — the same registry methods every built-in API in this wiki uses internally to add its own functions and types.

### Installing an extension

```kotlin
LTLangExtensions.install(MyExtension())
```

`LTLangExtensions.install(extension)` registers an extension exactly once (calling it again with the same extension instance is a no-op — checked by reference equality). `LTLangExtensions.installedExtensions()` returns every currently installed extension.

---

## 3. What an Extension Can Register

Through the `LTLangRegistry` passed into `register()`, an extension has access to the same registration surface every API documented in this wiki uses:

- `registerGlobalFunction(name) { context, args -> ... }` — add a new global function.
- `registerType(typeHandler)` — add a new object type (or add more methods to an existing one, as several built-in files do for the `player` type).
- `registerEvent(eventDefinition) { ... }` — add a new `on_*` event mapped from a Bukkit event (or any other source an extension chooses to fire from).

Once registered, the new function/type/event behaves identically to a built-in one from any LTLang script's point of view — scripts cannot tell the difference between a function from this wiki's built-in APIs and one added by a third-party extension.

---

## 4. Host Interfaces

`LTLangHost`, `LTLangConfigSource`, and `LTLangLog` are further Java/Kotlin interfaces describing what a hosting environment (Paper, Bungee, Velocity) provides to the LTLang runtime itself (a data folder, a config source, a logger, a script manager, a scheduler). These are relevant only to someone embedding or porting the LTLang runtime into a new host environment — not to someone writing an extension for an existing host, and never to script authors.

---

## 5. Important Notes and Limitations

- Nothing on this page is reachable from LTLang script code. If you're writing a script and arrived here looking for a way to "extend" the language from within a script, there isn't one — scripts can define their own functions and classes using normal LTLang syntax, but that's a different, script-level concept, not this Java/Kotlin extension mechanism.
- An extension is installed once per extension instance; calling `install` again with an identical instance (by reference) does nothing, so an extension's own plugin code is responsible for only calling `install` once (typically in its `onEnable`).
- Because an extension uses the exact same `LTLangRegistry` surface as every built-in API, an extension **can** overwrite a built-in function or type by registering the same name — the same "last registration wins, no error" behavior documented on MinecraftModulesAPI and SystemAPI applies here too, so a poorly-written extension could silently break built-in functionality.

---

## 6. Reference

| Interface / Object | Purpose |
|---|---|
| `LTLangExtension` | Implemented by a Java/Kotlin plugin to register new functions/types/events. |
| `LTLangExtensions.install(extension)` | Installs an extension once. |
| `LTLangExtensions.installedExtensions()` | Lists installed extensions. |
| `LTLangHost` | Describes what a hosting environment provides to the runtime (for runtime embedders, not extension authors). |
