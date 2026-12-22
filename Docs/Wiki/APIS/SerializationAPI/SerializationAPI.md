# SerializationAPI

SerializationAPI covers converting between LTLang values (maps, arrays, scalars) and JSON or YAML text, plus a set of convenience functions for inspecting and editing JSON text directly without fully parsing it into LTLang values first.

«Platform: Paper
API Type: Global Functions
Source: `bridge/SerializationApi.kt` (object `SerializationApi`)»

---

## 1. How It Works

```
var data = {"name": "Steve", "level": 42, "tags": ["admin", "vip"]}
var json = toJSON(data)
print(json)

var parsed = parseJSON(json)
print(parsed.get("name"))
```

LTLang maps convert to JSON objects, arrays to JSON arrays, and numbers/strings/booleans pass through directly. The reverse conversion works the same way.

---

## 2. JSON ↔ LTLang Values

### toJSON(value) / toCompactJSON(value)

Both serialize any LTLang value to a compact JSON string. They are identical.

```
var json = toJSON({"a": 1, "b": [1, 2, 3]})
```

### toPrettyJSON(value)

Same as `toJSON`, but indented (2 spaces) for readability.

```
print(toPrettyJSON({"a": 1, "b": 2}))
```

### parseJSON(text)

Parses JSON text into LTLang values (maps, arrays, numbers, strings, booleans, `null`).

```
var data = parseJSON('{"name": "Steve", "level": 42}')
print(data.get("name"))
```

**If `text` (after trimming whitespace) doesn't start with `{` or `[`, it is returned as-is, as a plain string — it is not actually parsed as a JSON number, boolean, or `null` literal.** For example, `parseJSON("42")` returns the string `"42"`, not the number `42`; `parseJSON("true")` returns the string `"true"`, not a boolean. Only full objects and arrays are genuinely parsed.

If the text looks like an object/array but fails to parse, this raises an error describing the parse failure.

### mapToJSON(map) / arrayToJSON(array)

Type-restricted versions of `toJSON` that require a map or array specifically, raising an error if given anything else (unlike `toJSON`, which accepts any value).

```
mapToJSON({"a": 1})       // ok
mapToJSON("just a string") // raises an error
```

### isValidJSON(text)

Returns whether a string parses as *any* JSON value (using a lenient tokenizer, so unlike `parseJSON`, this one does recognize bare numbers/booleans/strings as valid JSON, not just objects/arrays).

```
if isValidJSON(userInput):
    print("Looks like valid JSON.")
```

### isJSONObject(text) / isJSONArray(text)

Narrower checks for specifically a JSON object or array (not a bare scalar).

```
if isJSONObject(text):
    var data = parseJSON(text)
```

---

## 3. Working With JSON Text Directly

These operate on raw JSON **text** without you needing to call `parseJSON` first — useful for quick inspections or edits without converting the whole structure to LTLang values and back.

### jsonKeys(text)

Returns the top-level keys of a JSON object as an array. Raises an error if `text` isn't a JSON object.

```
for key in jsonKeys('{"a": 1, "b": 2}'):
    print(key)
```

### jsonGet(text, key)

Returns the value at a top-level key, or `null` if absent or explicitly `null`. Raises an error if `text` isn't a JSON object.

```
var name = jsonGet('{"name": "Steve"}', "name")
```

### jsonHas(text, key)

Returns whether a key is present and not `null`.

```
if jsonHas(text, "optionalField"):
    print("Present")
```

### jsonSet(text, key, value)

Returns new JSON text with a key set (or added) to a value. Does not mutate the original string (strings are immutable) — you must use the returned text.

```
var updated = jsonSet('{"a": 1}', "b", 2)
// updated is '{"a":1,"b":2}'
```

### jsonRemove(text, key)

Returns new JSON text with a key removed. Does nothing (returns the same object, minus nothing) if the key wasn't present.

```
var updated = jsonRemove('{"a": 1, "b": 2}', "b")
```

### jsonLength(text)

Returns the number of keys (for an object) or elements (for an array).

```
print(jsonLength('{"a": 1, "b": 2}'))   // 2
print(jsonLength('[1, 2, 3]'))          // 3
```

### jsonArrayGet(text, index)

Returns the element at an index in a JSON array, or `null` if out of range. Raises an error if `text` isn't a JSON array.

```
var second = jsonArrayGet('[10, 20, 30]', 1)   // 20
```

### jsonPath(text, path)

Navigates a dot-separated path through parsed JSON (maps and arrays; array indices are plain numeric strings in the path).

```
var value = jsonPath('{"user": {"roles": ["admin", "vip"]}}', "user.roles.0")
// "admin"
```

Returns `null` if any segment along the path doesn't exist.

### jsonMerge(base, override)

Merges two JSON objects, with keys from `override` replacing matching keys in `base` (shallow merge — nested objects are replaced wholesale, not deep-merged). Returns the merged result as JSON text.

```
var merged = jsonMerge('{"a": 1, "b": 2}', '{"b": 20, "c": 3}')
// '{"a":1,"b":20,"c":3}'
```

Raises an error if either argument isn't a JSON object.

---

## 4. YAML Conversion

### toYAML(value)

Serializes any LTLang value to YAML text.

```
print(toYAML({"name": "Steve", "level": 42}))
```

### parseYAML(text)

Parses YAML text into LTLang values.

```
var data = parseYAML("name: Steve\nlevel: 42")
print(data.get("name"))
```

### isValidYAML(text)

Returns whether a string parses as valid YAML.

```
if isValidYAML(text):
    var data = parseYAML(text)
```

### yamlToJSON(text) / jsonToYAML(text)

Converts directly between YAML and JSON text, without an intermediate manual parse/serialize step.

```
var json = yamlToJSON("name: Steve\nlevel: 42")
var yaml = jsonToYAML('{"name": "Steve", "level": 42}')
```

---

## 5. Complete Example: Saving Config as JSON in a Database

```
function saveSettingsJSON(player, settings):
    var json = toJSON(settings)
    setPlayerVar(player, "settingsJSON", json)
    savePlayerVars(player)

function loadSettingsJSON(player):
    var json = getPlayerVar(player, "settingsJSON")

    if json == null:
        return {}

    return parseJSON(json)
```

---

## 6. Jackpot Example: Webhook Payload Builder and Config Migration

This example combines JSON construction for an external API call, JSON-text editing without full parsing, and a YAML-to-JSON config migration helper.

```
// ---------- webhook payload builder ----------
function buildPlayerJoinPayload(player):
    var payload = {
        "event": "player_join",
        "player": {
            "name": player.getName(),
            "uuid": player.getUniqueId()
        },
        "timestamp": now(),
        "server": getServerName()
    }
    return toJSON(payload)

on_join(player, joinMessage):
    var payload = buildPlayerJoinPayload(player)
    httpPost("https://example.com/webhook", parseJSON(payload))

// ---------- quick JSON text edits without full parse/re-serialize ----------
function addTagToPlayerRecord(recordJson, newTag):
    var tagsJson = jsonGet(recordJson, "tags")

    if tagsJson == null:
        return jsonSet(recordJson, "tags", [newTag])

    tagsJson.add(newTag)
    return jsonSet(recordJson, "tags", tagsJson)

function inspectCommand(sender, command):
    var sampleRecord = '{"name": "Steve", "tags": ["admin"]}'

    sender.sendMessage("Keys: " + jsonKeys(sampleRecord))
    sender.sendMessage("Has 'tags': " + jsonHas(sampleRecord, "tags"))
    sender.sendMessage("First tag: " + jsonPath(sampleRecord, "tags.0"))

    var updated = addTagToPlayerRecord(sampleRecord, "vip")
    sender.sendMessage("Updated: " + updated)

    return true

registerSlashCommand("inspectjson", "Demonstrates JSON text operations", "inspectCommand")
setSlashCommandPermission("inspectjson", "ltlang.admin")

// ---------- config migration: old YAML file to new JSON-stored format ----------
function migrateConfigCommand(sender, command):
    if not fileExists("old-config.yml"):
        sender.sendMessage("No old-config.yml found to migrate.")
        return false

    var yamlText = fileRead("old-config.yml")

    if not isValidYAML(yamlText):
        sender.sendMessage("old-config.yml is not valid YAML.")
        return false

    var jsonText = yamlToJSON(yamlText)
    fileWrite("new-config.json", toPrettyJSON(parseJSON(jsonText)))

    sender.sendMessage("Migrated old-config.yml to new-config.json")
    return true

registerSlashCommand("migrateconfig", "Migrates old YAML config to JSON", "migrateConfigCommand")
setSlashCommandPermission("migrateconfig", "ltlang.admin")

// ---------- merging default settings with user overrides ----------
var defaultSettingsJSON = toJSON({"notifications": true, "theme": "dark", "volume": 50})

function getPlayerSettingsJSON(player):
    var stored = getPlayerVar(player, "settingsJSON")

    if stored == null:
        return defaultSettingsJSON

    return jsonMerge(defaultSettingsJSON, stored)

function settingsCommand(sender, command):
    var merged = getPlayerSettingsJSON(sender)
    sender.sendMessage("Your effective settings: " + merged)
    return true

registerSlashCommand("effectivesettings", "Shows merged default + custom settings", "settingsCommand")
setSlashCommandPlayerOnly("effectivesettings", true)
```

Things to try:

```
/inspectjson
/migrateconfig
/effectivesettings
```

---

## 7. Important Notes and Limitations

- `parseJSON` only genuinely parses text starting with `{` or `[`. A bare number, boolean, or `null` literal at the top level is returned as a plain string, not converted to the matching LTLang type. `isValidJSON`, by contrast, uses a more lenient tokenizer that does recognize bare scalars — the two functions disagree on what counts as "valid" top-level JSON.
- `jsonMerge` performs a **shallow** merge — if both JSON objects have a nested object under the same key, the override's nested object completely replaces the base's, rather than merging their inner keys together.
- `jsonSet`/`jsonRemove`/`jsonMerge` all return **new JSON text**; none of them mutate anything (there is nothing mutable here — JSON text is just a string). Always use the returned value.
- `mapToJSON`/`arrayToJSON` raise an error for the wrong input type, while plain `toJSON`/`toCompactJSON` accept anything — use the type-restricted versions when you want to catch a type mistake early.
- `jsonPath`'s array index segments are plain numeric strings (e.g. `"tags.0"` for the first element of a `tags` array) — there is no special bracket syntax (`tags[0]`) supported.
- YAML parsing follows standard YAML rules (dates, booleans, null representations, etc.) via SnakeYAML — be aware that certain bare words (`yes`, `no`, `on`, `off`) may parse as booleans under YAML's rules even if you intended them as plain strings.

---

## 8. Function Reference

| Function | Description |
|---|---|
| `toJSON(value)` / `toCompactJSON(value)` | Serializes any value to compact JSON text. |
| `toPrettyJSON(value)` | Serializes with indentation. |
| `parseJSON(text)` | Parses JSON text (objects/arrays only genuinely parsed). |
| `mapToJSON(map)` / `arrayToJSON(array)` | Type-restricted JSON serialization. |
| `isValidJSON(text)` / `isJSONObject(text)` / `isJSONArray(text)` | JSON validity checks. |
| `jsonKeys(text)` | Top-level keys of a JSON object. |
| `jsonGet(text, key)` / `jsonHas(text, key)` | Reads a top-level value/presence. |
| `jsonSet(text, key, value)` / `jsonRemove(text, key)` | Returns edited JSON text. |
| `jsonLength(text)` | Key/element count. |
| `jsonArrayGet(text, index)` | Element at an index in a JSON array. |
| `jsonPath(text, path)` | Dot-separated navigation through JSON. |
| `jsonMerge(base, override)` | Shallow merge of two JSON objects. |
| `toYAML(value)` / `parseYAML(text)` | YAML serialization/parsing. |
| `isValidYAML(text)` | YAML validity check. |
| `yamlToJSON(text)` / `jsonToYAML(text)` | Direct format conversion. |
