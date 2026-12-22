# TypeAPI

**There is no single "TypeAPI" source file or module in the codebase.** The type-checking and casting functions genuinely live in StandardLibrary and GlobalFunctions, which are where they are fully documented. This page previously grouped them together with several unrelated functions (`broadcast`, `broadcastTo`, `commandExists`, `fileExists`, `regionExists`, `randomFloat`) that happened to share a keyword match but have nothing to do with type checking — those are documented on their own correct pages, linked below.

«Platform: Paper
API Type: Cross-reference page (not a real distinct module)»

---

## 1. Real Type Checking and Casting Functions

| Function | Documented On | Description |
|---|---|---|
| `isNumber`, `isString`, `isBoolean`, `isArray`, `isMap`, `isSet`, `isTuple`, `isNull`, `isFunction`, `isIterable` | StandardLibrary | Type predicates. |
| `cast(value, typeName)` | StandardLibrary | Converts to `"int"`, `"float"`, `"string"`, or `"bool"`. |
| `toNumber(value)` / `toBoolean(value)` / `toString(value)` | StandardLibrary | Type conversion. |
| `type(value)` | GlobalFunctions | Returns a value's type name as a string. |
| `str(value)` / `int(value)` / `float(value)` / `bool(value)` | GlobalFunctions | Shorter-named conversion functions — same purpose as StandardLibrary's `toString`/`toNumber`/etc., but these are separate, independently-registered functions, not aliases. |
| `len(value)` | GlobalFunctions | Length of a string/array/map. |

```
if isNumber(input):
    var n = toNumber(input)
```

---

## 2. Where the Other Functions Actually Belong

These were included in this page's previous version purely because they contain a keyword like "exists" or "bool" in their name — they have nothing to do with type checking:

| Function | Actually Documented On |
|---|---|
| `broadcast(text)` | BukkitTypesAPI |
| `broadcastTo(permission, message)` | GlobalFunctions |
| `fileExists(path)` | FileAPI |
| `regionExists(location, regionId)` | WorldGuardAPI |
| `randomFloat(min, max)` | StandardLibrary |

`commandExists` does not appear anywhere in the actual codebase under that exact name — if you need to check whether a slash command is registered, see CommandAPI's command-management functions for the closest equivalents.

---

## 3. What To Do

For genuine type-checking and casting needs, use StandardLibrary's `is*` predicates and `cast`/`toNumber`/`toBoolean`/`toString`, or GlobalFunctions' shorter `type`/`str`/`int`/`float`/`bool`/`len` — both sets work, pick whichever naming style you prefer and stay consistent within a script. For anything else that happened to be grouped on this page before, follow the links above to its real, correct documentation.
