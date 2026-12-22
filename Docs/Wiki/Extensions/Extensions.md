# Extensions

**This entire section is for Java/Kotlin plugin developers extending LTLang itself — not for people writing LTLang scripts.** If you're writing `.lt` scripts, nothing in this section applies to you; see Syntax, the APIS pages, and Events instead.

«Platform: Paper (developer-facing)
API Type: Overview
Source: `api/LTLangExtension.kt`, `api/LTLangHost.kt`, `api/LTLangRegistry.kt`, `api/TypeHandler.kt`»

---

## 1. Pages in This Section

| Page | Covers |
|---|---|
| ExtensionAPI | The overview — who this is for, the `LTLangExtension` interface, installing extensions |
| CreatingExtensions | Minimal and fuller worked examples, and the reference-equality gotcha in `install`'s duplicate check |
| RegisteringFunctions | Adding new global functions, and why collision-prone names are risky |
| RegisteringTypes | Adding new object types (properties, methods, inheritance via `parent`), and how registrations merge rather than overwrite |
| RegisteringEvents | Adding new events and aliases, and the 8-hop alias resolution limit |
| ExtensionLifecycle | When to install, and the `LTLangHost`/`LTLangConfigSource`/`LTLangLog` interfaces a hosting environment provides |

---

## 2. The Short Version

A separate Bukkit plugin implements `LTLangExtension`, calls `LTLangExtensions.install(...)` once (typically in its own `onEnable()`), and inside `register(registry)` calls `registry.registerGlobalFunction(...)`, `registry.registerType(...)`, and/or `registry.registerEvent(...)` — the exact same registry methods every built-in API documented throughout the rest of this wiki uses internally. From a script's point of view, there is no difference between a built-in function/type/event and one added by a third-party extension.
