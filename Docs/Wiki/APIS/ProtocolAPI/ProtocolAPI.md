# ProtocolAPI

**This API does not send, receive, or modify network packets.** Despite its name and its connection to ProtocolLib, it is a small set of detection/diagnostic functions: whether ProtocolLib and a few other common plugins are installed, and basic server version info. There is currently no packet-level manipulation exposed to LTLang scripts through this API.

«Platform: Paper
API Type: Global Functions
Source: `bridge/ProtocolApiStub.kt` (object `ProtocolApiStub`) — note the name: this is explicitly a stub in the codebase, not a full protocol bridge»

---

## 1. How It Works

```
if isProtocolLibAvailable():
    print("ProtocolLib version: " + getProtocolLibVersion())
else:
    print("ProtocolLib is not installed.")
```

None of these functions touch the network layer. If your script's goal is to intercept, modify, or send custom packets, this API cannot do that — you would need a different tool entirely (writing a Java/Kotlin plugin directly against ProtocolLib's own API, outside of LTLang).

---

## 2. Plugin Detection

### isProtocolLibAvailable()

Returns whether the ProtocolLib plugin is installed, without raising an error either way.

```
if isProtocolLibAvailable():
    print("ProtocolLib found.")
```

### getProtocolLibVersion()

Returns ProtocolLib's version string. **Raises an error if ProtocolLib is not installed.**

```
if isProtocolLibAvailable():
    print(getProtocolLibVersion())
```

### isPlaceholderApiAvailable()

Returns whether the PlaceholderAPI plugin is installed. This duplicates `isPlaceholderAPIAvailable()` from PlaceholderAPI's own bridge (note the different capitalization — `isPlaceholderApiAvailable` here vs `isPlaceholderAPIAvailable` there) — both check for the same plugin, independently.

```
if isPlaceholderApiAvailable():
    print("PlaceholderAPI found.")
```

### isVaultAvailable()

Returns whether the Vault plugin is installed. Note this only checks for Vault itself — it does not guarantee a working economy provider is registered (see EconomyAPI's `isEconomyAvailable()` for that check specifically).

```
if isVaultAvailable():
    print("Vault found.")
```

---

## 3. Server Diagnostics

### getServerProtocolVersion()

Despite the name, this returns the **server software's version string** (e.g. `"git-Paper-123 (MC: 1.21.x)"`), not a Minecraft network protocol version number.

```
print(getServerProtocolVersion())
```

### getServerBukkitVersion()

Returns the Bukkit API version string the server implements (e.g. `"1.21.1-R0.1-SNAPSHOT"`).

```
print(getServerBukkitVersion())
```

### getInstalledPlugins()

Returns an array of every installed plugin's name (regardless of whether it's currently enabled).

```
for pluginName in getInstalledPlugins():
    print(pluginName)
```

---

## 4. Complete Example: Dependency Check on Startup

```
function checkDependencies():
    var missing = []

    if not isVaultAvailable():
        missing.add("Vault")

    if not isPlaceholderApiAvailable():
        missing.add("PlaceholderAPI (optional)")

    if missing.size() > 0:
        print("Missing recommended plugins: " + missing)
    else:
        print("All recommended plugins are installed.")

checkDependencies()
```

---

## 5. Jackpot Example: Server Diagnostics Command

This example combines every function in this API into a single diagnostics report, useful for troubleshooting what's installed on a server.

```
function diagnosticsCommand(sender, command):
    sender.sendMessage("§6--- Server Diagnostics ---")
    sender.sendMessage("Server version: " + getServerProtocolVersion())
    sender.sendMessage("Bukkit API version: " + getServerBukkitVersion())

    sender.sendMessage("")
    sender.sendMessage("§6--- Dependency Status ---")

    if isVaultAvailable():
        sender.sendMessage("§aVault: installed")
    else:
        sender.sendMessage("§cVault: not installed")

    if isPlaceholderApiAvailable():
        sender.sendMessage("§aPlaceholderAPI: installed")
    else:
        sender.sendMessage("§cPlaceholderAPI: not installed")

    if isProtocolLibAvailable():
        sender.sendMessage("§aProtocolLib: installed (v" + getProtocolLibVersion() + ")")
    else:
        sender.sendMessage("§cProtocolLib: not installed")

    return true

registerSlashCommand("diagnostics", "Shows server dependency diagnostics", "diagnosticsCommand")
setSlashCommandPermission("diagnostics", "ltlang.admin")

// ---------- plugin list ----------
function pluginsCommand(sender, command):
    var plugins = getInstalledPlugins()

    sender.sendMessage("§6Installed plugins (" + plugins.size() + "):")

    for pluginName in plugins:
        sender.sendMessage("§f- " + pluginName)

    return true

registerSlashCommand("plugins", "Lists all installed plugins", "pluginsCommand")
setSlashCommandPermission("plugins", "ltlang.admin")
```

Things to try:

```
/diagnostics
/plugins
```

---

## 6. Important Notes and Limitations

- **This is not a packet-manipulation API.** Nothing here reads, writes, intercepts, or sends network packets, regardless of whether ProtocolLib is installed. This API only checks whether ProtocolLib *exists* as an installed plugin and reports its version — it does not actually use any of ProtocolLib's packet features.
- `getProtocolLibVersion()` raises an error if ProtocolLib isn't installed — always check `isProtocolLibAvailable()` first.
- `getServerProtocolVersion()`'s name is misleading: it returns the server software's version string, not a Minecraft network protocol version number.
- `isPlaceholderApiAvailable()` here and `isPlaceholderAPIAvailable()` in PlaceholderAPI's own bridge perform the same plugin check independently — using either is fine, but they are two separate function registrations, not aliases of one implementation.
- `getInstalledPlugins()` lists every plugin known to the server's plugin manager, whether or not it's currently enabled — it does not distinguish enabled from disabled plugins.

---

## 7. Function Reference

| Function | Description |
|---|---|
| `isProtocolLibAvailable()` | Returns whether ProtocolLib is installed. |
| `getProtocolLibVersion()` | Returns ProtocolLib's version string (errors if absent). |
| `isPlaceholderApiAvailable()` | Returns whether PlaceholderAPI is installed. |
| `isVaultAvailable()` | Returns whether Vault is installed. |
| `getServerProtocolVersion()` | Returns the server software's version string (not a protocol number). |
| `getServerBukkitVersion()` | Returns the Bukkit API version string. |
| `getInstalledPlugins()` | Returns the names of every installed plugin. |
