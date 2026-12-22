# PlatformAPI

**There is no single "PlatformAPI" source file or module in the codebase.** The functions this page previously grouped together are server-info and variable-store functions that actually live in, and are fully documented on, other pages: GeneralUtilAPI, SystemAPI, GlobalFunctions, and PlayerDataAPI. This page exists only to point you to the right place for each one, rather than duplicating (and risking drifting out of sync with) their real documentation.

«Platform: Paper
API Type: Cross-reference page (not a real distinct module)»

---

## 1. Where Each Function Actually Lives

| Function | Documented On | Notes |
|---|---|---|
| `getServerName()` | GeneralUtilAPI | Server software name (e.g. `"Paper"`). |
| `getServerMemory()` | GeneralUtilAPI | Returns a map of memory stats in **megabytes**. |
| `getServerUptime()` | GeneralUtilAPI | Seconds since the **plugin** loaded. |
| `getServerVersion()` (GlobalFunctions) / `serverVersion()` (SystemAPI) | GlobalFunctions, SystemAPI | Two separate functions, same underlying value — full server version string. |
| `getServerBukkitVersion()` (ProtocolAPI) / `getBukkitVersion()` (GlobalFunctions, SystemAPI) | ProtocolAPI, GlobalFunctions, SystemAPI | Several separate registrations of the same Bukkit API version string. |
| `getServerProtocolVersion()` | ProtocolAPI | Despite the name, returns the server version string, not a protocol number. |
| `isServerWhitelisted()` | GlobalFunctions | Whether the whitelist is enabled. |
| `getServerVar(key)` / `setServerVar(key, value)` | PlayerDataAPI | A simple server-scoped variable store, never persisted automatically. |
| `getPlugin(name)` / `getPlugins()` | GlobalFunctions | Installed plugin lookup. |

There is no `getServer()` or `listServers()` function anywhere in the actual codebase — if you came here looking for those, they do not exist in this version of LTLang.

---

## 2. Why the Duplication Exists

Several of these — server version, Bukkit version, TPS, online count, uptime — are genuinely registered **more than once**, under the same or very similar names, by different source files (GlobalFunctions, SystemAPI, GeneralUtilAPI, ProtocolAPI all touch overlapping territory here). These are independent implementations querying the same underlying Bukkit/JVM data, not aliases of one shared function — so results should agree in practice, but they are not guaranteed to be literally the same registered function. See each individual page's own Notes section for specifics on its versions of these.

---

## 3. Related Events

`on_server_command` and `on_server_list_ping` are documented on GameEventsAPI, in the "Vehicle, World and Server Events" section.

---

## 4. What To Do

- For server diagnostics (memory, version, uptime, TPS), start with GeneralUtilAPI or SystemAPI — pick whichever you're already using elsewhere in your script for consistency, since both offer largely overlapping coverage.
- For plugin detection/version/compatibility checks, see ProtocolAPI (despite its name, this is where plugin-detection functions like `isVaultAvailable`/`isProtocolLibAvailable`/`getInstalledPlugins` live) and GlobalFunctions' `getPlugin`/`getPlugins`/`isPluginEnabled`.
- For a simple server-wide (non-per-player) variable store, see PlayerDataAPI's `setServerVar`/`getServerVar`.
