# ConfigAPI

The ConfigAPI lets LTLang scripts read and write YAML configuration files stored inside the plugin's data folder. A script creates a `config` handle, loads a YAML file into it, and then reads or writes values by dotted path, the same way Bukkit's own `YamlConfiguration` works.

«Platform: Paper
API Type: Global Function + Object Type
Source: `bridge/ConfigApi.kt` (object `ConfigApi`)»

Only one function, `config()`, is global. Everything else is a method on the `config` object it returns.

---

## 1. How It Works

`config()` creates an empty, unloaded `config` handle backed by an in-memory `YamlConfiguration`. Nothing is read from disk until you call `load`.

```
var cfg = config()
cfg.load("settings.yml")

var enabled = cfg.getBoolean("features.enabled", false)
print("Feature enabled: " + enabled)
```

`load(path)` resolves `path` relative to the plugin's data folder (usually `plugins/LTLang/`). If the file exists, it is parsed; if not, the handle keeps an empty configuration and `exists()` returns `false`. Writes made with `set` only change the in-memory copy — call `save()` to write them back to disk.

**Path safety:** every path is resolved and checked against the plugin's data folder. A path that would resolve outside of it (for example `"../../other.yml"`) raises a runtime error instead of being loaded. You cannot use ConfigAPI to read or write arbitrary files on the server.

---

## 2. Creating and Loading a Config

### config()

Creates a new, empty `config` object. Takes no arguments.

```
var cfg = config()
```

### load(path)

Loads a YAML file from disk into the handle, replacing whatever was loaded before.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `path` | String | No | File path relative to the plugin's data folder. Defaults to `"config.yml"`. |

```
var cfg = config()
cfg.load("economy.yml")
```

If the file does not exist yet, `load` does not create it — the handle just starts empty. Use `save()` to create the file.

### save(path)

Writes the in-memory configuration to disk as YAML.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `path` | String | No | File path to save to. If omitted, saves to the file most recently used with `load` or `save`. |

```
cfg.set("players.count", 42)
cfg.save()
```

Parent directories are created automatically. If `path` is omitted and the handle has never been loaded or saved before, `save()` raises a runtime error — pass a path at least once.

### reload(path)

Re-reads the file from disk, discarding any in-memory changes that were not saved.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `path` | String | No | File path to reload. If omitted, reloads the file most recently used with `load` or `save`. |

```
cfg.reload()
```

Like `save()`, this raises a runtime error if no path is known and none was given.

### exists()

Returns `true` if the file the handle currently points to exists on disk.

```
if not cfg.exists():
    cfg.save()
```

### getFileName()

Returns the file name (not the full path) the handle currently points to, or `null` if the handle has never been loaded or saved.

```
print("Editing: " + cfg.getFileName())
```

---

## 3. Reading Values

Keys use dotted paths (`"section.subsection.key"`), matching Bukkit's configuration-section conventions.

### get(key)

Returns the raw value at a key, converted to an LTLang value. Strings, numbers and booleans come back as-is; YAML mappings come back as an LTLang map; YAML lists come back as an LTLang array. Returns `null` if the key is not set.

```
var raw = cfg.get("announcement")
print(raw)
```

### getString(key, default)

| Parameter | Type | Required | Description |
|---|---|---|---|
| `key` | String | Yes | Dotted path to read. |
| `default` | String | No | Value returned if the key is missing. Defaults to `null`. |

```
var name = cfg.getString("server.name", "My Server")
```

### getInt(key, default) / getLong(key, default) / getDouble(key, default)

Same pattern as `getString`, but numeric. `default` defaults to `0` when omitted. All integer results come back as whole numbers; `getLong` is useful when a value may exceed normal int range.

```
var maxPlayers = cfg.getInt("server.max-players", 20)
var balance = cfg.getDouble("economy.starting-balance", 100.0)
```

### getBoolean(key, default)

`default` defaults to `false` when omitted.

```
var pvp = cfg.getBoolean("world.pvp", true)
```

### getStringList(key)

Returns a list value as an array of strings. Returns an empty array if the key is missing or is not a list.

```
for motd in cfg.getStringList("motd-lines"):
    print(motd)
```

### getSection(key)

Returns a nested configuration section as an LTLang map (recursively converted), or `null` if the key is not a section.

```
var rewards = cfg.getSection("daily-rewards")

if rewards != null:
    for day in rewards.keys():
        print(day + " -> " + rewards.get(day))
```

### getKeys(deep)

| Parameter | Type | Required | Description |
|---|---|---|---|
| `deep` | Boolean | No | `true` returns every nested key path; `false` (default) returns only top-level keys. |

```
for key in cfg.getKeys(true):
    print(key)
```

### has(key) / isSet(key)

Both return `true` if a value exists at `key`. They behave the same way; `has` is the shorter alias.

```
if cfg.has("economy.tax-rate"):
    print("Tax rate configured.")
```

### isConfigurationSection(key)

Returns `true` if the value at `key` is a YAML mapping rather than a scalar or list.

```
if cfg.isConfigurationSection("rewards"):
    print("rewards is a section")
```

---

## 4. Writing Values

### set(key, value)

Sets a value at a dotted path, creating intermediate sections as needed. Accepts strings, numbers, booleans, LTLang arrays and LTLang maps (maps and arrays are converted to plain YAML lists/mappings before being stored).

```
cfg.set("server.name", "Survival World")
cfg.set("server.max-players", 50)
cfg.set("motd-lines", ["Welcome!", "Have fun."])
```

Changes made with `set` are **not** written to disk until `save()` is called.

### remove(key)

Removes the value at a key (equivalent to setting it to `null`).

```
cfg.remove("old-setting")
```

---

## 5. Complete Example: Loading Settings on Startup

```
function loadSettings():
    var cfg = config()
    cfg.load("settings.yml")

    if not cfg.exists():
        cfg.set("welcome-message", "Welcome to the server!")
        cfg.set("spawn-protection-radius", 16)
        cfg.save("settings.yml")
        print("Created default settings.yml")

    return cfg

var settings = loadSettings()

on_join(player, joinMessage):
    player.sendMessage(settings.getString("welcome-message", "Welcome!"))
```

---

## 6. Jackpot Example: Per-Player Settings and a Live Server Config

This example combines a shared server-wide configuration file with a separate per-player settings file, created on demand, read on join, and edited through commands.

```
// ---------- shared server config ----------
var serverConfig = config()
serverConfig.load("server-settings.yml")

function ensureServerDefaults():
    if not serverConfig.has("welcome.enabled"):
        serverConfig.set("welcome.enabled", true)
    if not serverConfig.has("welcome.message"):
        serverConfig.set("welcome.message", "Welcome back, {player}!")
    if not serverConfig.has("economy.starting-balance"):
        serverConfig.set("economy.starting-balance", 100)
    if not serverConfig.has("economy.daily-bonus"):
        serverConfig.set("economy.daily-bonus", 25)
    if not serverConfig.has("banned-words"):
        serverConfig.set("banned-words", ["spam", "scam"])
    serverConfig.save("server-settings.yml")

ensureServerDefaults()

// ---------- per-player settings ----------
var playerConfigs = {}

function playerConfigPath(player):
    return "players/" + player.getUniqueId() + ".yml"

function getPlayerConfig(player):
    var uuid = player.getUniqueId()

    if playerConfigs.has(uuid):
        return playerConfigs.get(uuid)

    var pcfg = config()
    pcfg.load(playerConfigPath(player))

    if not pcfg.exists():
        pcfg.set("display-name", player.getName())
        pcfg.set("balance", serverConfig.getDouble("economy.starting-balance", 100))
        pcfg.set("joins", 0)
        pcfg.set("notifications-enabled", true)
        pcfg.save(playerConfigPath(player))

    playerConfigs.set(uuid, pcfg)
    return pcfg

// ---------- join handling ----------
on_join(player, joinMessage):
    var pcfg = getPlayerConfig(player)

    pcfg.set("joins", pcfg.getInt("joins", 0) + 1)
    pcfg.save()

    if serverConfig.getBoolean("welcome.enabled", true):
        var message = serverConfig.getString("welcome.message", "Welcome, {player}!")
        message = message.replace("{player}", player.getName())
        player.sendMessage(message)

    if pcfg.getBoolean("notifications-enabled", true):
        player.sendMessage("You have joined " + pcfg.getInt("joins", 0) + " times.")

// ---------- /balance ----------
function balanceCommand(sender, command):
    var pcfg = getPlayerConfig(sender)
    sender.sendMessage("Your balance: " + pcfg.getDouble("balance", 0.0))

registerSlashCommand("balance", "Shows your stored balance", "balanceCommand")

// ---------- /daily ----------
function dailyCommand(sender, command):
    var pcfg = getPlayerConfig(sender)
    var bonus = serverConfig.getDouble("economy.daily-bonus", 25)
    var newBalance = pcfg.getDouble("balance", 0.0) + bonus

    pcfg.set("balance", newBalance)
    pcfg.save()

    sender.sendMessage("You received " + bonus + ". New balance: " + newBalance)

registerSlashCommand("daily", "Claims a daily balance bonus", "dailyCommand")

// ---------- /settings ----------
function settingsCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /settings <notifications> <on|off>")
        return false

    var pcfg = getPlayerConfig(sender)
    var setting = command.getArgument(0).toLowerCase()

    if setting == "notifications":
        var value = command.getArgument(1).toLowerCase()
        pcfg.set("notifications-enabled", value == "on")
        pcfg.save()
        sender.sendMessage("Notifications " + value + ".")
        return true

    sender.sendMessage("Unknown setting: " + setting)
    return false

registerSlashCommand("settings", "Edits your personal settings", "settingsCommand")
setSlashCommandUsage("settings", "/settings notifications <on|off>")

// ---------- /serverconfig reload ----------
function serverConfigCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /serverconfig <reload|show>")
        return false

    var action = command.getArgument(0).toLowerCase()

    if action == "reload":
        serverConfig.reload("server-settings.yml")
        sender.sendMessage("server-settings.yml reloaded.")
        return true

    if action == "show":
        for key in serverConfig.getKeys(true):
            sender.sendMessage(key + " = " + serverConfig.get(key))
        return true

    sender.sendMessage("Unknown action: " + action)
    return false

registerSlashCommand("serverconfig", "Manages the shared server config", "serverConfigCommand")
setSlashCommandPermission("serverconfig", "ltlang.admin")
```

Things to try:

```
/balance
/daily
/settings notifications off
/serverconfig show
/serverconfig reload
```

---

## 7. Important Notes and Limitations

- `config()` returns an **unloaded** handle. Nothing is read until `load()` is called; `get`/`getString`/etc. on an unloaded handle simply return defaults or `null`.
- `set()` only changes the in-memory copy. Forgetting to call `save()` means the change is lost when the server stops.
- `save()` and `reload()` without a path argument require the handle to already know a file name from a previous `load()` or `save()` call; otherwise they raise a runtime error.
- All paths are resolved relative to, and locked inside, the plugin's own data folder. Attempting to read or write outside it raises a runtime error — there is no way to access arbitrary server files through this API.
- Numbers read back through `get()` or `getSection()` come back as whole numbers (longs) if the underlying YAML value is an integer; use `getDouble` explicitly if you need fractional values.
- YAML lists and mappings are converted to LTLang arrays and maps automatically by `get()` and `getSection()`. When writing, LTLang arrays and maps passed to `set()` are converted back to plain lists/mappings.

---

## 8. Function Reference

| Function | Description |
|---|---|
| `config()` | Creates a new, empty config handle. |

## 9. Object Reference: config

| Method | Description |
|---|---|
| `load(path)` | Loads a YAML file from disk, replacing the in-memory data. |
| `save(path)` | Writes the in-memory data to disk as YAML. |
| `reload(path)` | Re-reads the file from disk, discarding unsaved changes. |
| `get(key)` | Returns the raw value at a key, or `null`. |
| `set(key, value)` | Sets a value at a key. |
| `remove(key)` | Removes the value at a key. |
| `has(key)` / `isSet(key)` | Returns whether a key has a value. |
| `getString(key, default)` | Returns a string value. |
| `getInt(key, default)` | Returns an integer value. |
| `getLong(key, default)` | Returns a long integer value. |
| `getDouble(key, default)` | Returns a decimal value. |
| `getBoolean(key, default)` | Returns a boolean value. |
| `getStringList(key)` | Returns a list value as an array of strings. |
| `getKeys(deep)` | Returns top-level or all nested keys. |
| `getSection(key)` | Returns a nested section as a map, or `null`. |
| `isConfigurationSection(key)` | Returns whether a key holds a section. |
| `exists()` | Returns whether the backing file exists on disk. |
| `getFileName()` | Returns the file name the handle points to, or `null`. |
