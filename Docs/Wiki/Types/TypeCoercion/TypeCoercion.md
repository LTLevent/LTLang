# Type Coercion

How values convert between LTLang's own types, Java/Kotlin types crossing the bridge, and how explicit conversion functions behave. This page ties together conversion behavior that's otherwise scattered across GlobalFunctions, StandardLibrary, and PrimitiveTypes.

«Platform: All hosts
API Type: Core Value Model
Source: `runtime/Interpreter.kt` (`toLTValue`, `normalizeNumber`, `binaryAdd`, `toDouble`, `toLong`), `bridge/StandardLibrary.kt` (`cast`, `toNumber`, `toBoolean`, `toString`), `bridge/GlobalFunctions.kt` (`int`, `float`, `bool`, `str`)»

---

## 1. Automatic Coercion When Values Cross the Java/LTLang Boundary

Every value coming back from a Bukkit/Java call into LTLang passes through `toLTValue`, which applies these rules, in order:

| Incoming Value | Becomes |
|---|---|
| `null` | `null` |
| Already an LTLang-native value (array, map, set, tuple, enum, wrapped object) | Passed through unchanged |
| A Java `Int`, `Short`, `Byte` | Normalized to a 64-bit `Long` |
| A Java `Float` | Normalized to a `Double` |
| A Java `Boolean`, `String`, `Long`, `Double` | Passed through as-is |
| A Java `Map` | Converted to an LTLang map, recursively converting keys and values |
| A Java `Collection` or `Array` | Converted to an LTLang array, recursively converting elements |
| A Java `Enum` | Converted to its name as a plain string |
| Anything else with a registered type name | Wrapped as a `WrappedObject` (see WrappedObjects) |
| Anything else with no registered type name | Passed through unchanged (rare — usually indicates an unregistered internal type) |

This conversion is why, for example, calling a Bukkit method that returns a `List<ItemStack>` gives you back a normal LTLang array you can iterate with `for`, rather than a foreign Java list type you'd need special handling for.

---

## 2. Automatic Coercion in Arithmetic and Comparison

### + (string concatenation)

```
"5" + 3   // "53" — string concatenation, since one side is a string
5 + 3     // 8    — numeric addition, since neither side is a string
```

Fully documented on the Operators page.

### Other arithmetic operators

`-`, `*`, `/`, `%`, `//`, `**` all require both operands to be numbers — passing a non-numeric value (including a numeric-looking string) raises a runtime error ("Expected a number, got ..."). Unlike `+`, these do **not** auto-coerce a string:

```
"5" - 3     // RuntimeError: Expected a number, got String
5 - 3       // 2
toNumber("5") - 3   // 2 — explicit conversion first
```

### Comparison operators (<, >, <=, >=)

Also require numbers on both sides, following the same `toDouble`-based rule — comparing a string against a number raises an error rather than coercing.

### Equality (==, !=)

Does **not** raise an error for mismatched types — comparing a string to a number, or any two different types, simply returns `false` rather than attempting coercion (except that two numbers of different representations, like `5` and `5.0`, are compared by value — see PrimitiveTypes).

---

## 3. Explicit Conversion Functions

Two parallel sets of explicit conversion functions exist — one from StandardLibrary, one from GlobalFunctions — doing essentially the same jobs under different names:

| StandardLibrary | GlobalFunctions | Converts To |
|---|---|---|
| `toNumber(value)` | `float(value)` / `int(value)` | A number (decimal or whole, depending on which function) |
| `toBoolean(value)` | `bool(value)` | A boolean, using truthiness rules |
| `toString(value)` | `str(value)` | A string |
| `cast(value, "int"/"float"/"string"/"bool")` | — | Any of the above, picked by a type-name string argument |

```
var n = toNumber("42")       // 42
var n2 = float("42")         // 42.0 (GlobalFunctions' float specifically targets decimal)
var n3 = int("42.9")         // 42   (GlobalFunctions' int specifically targets whole)
var b = toBoolean(0)         // false
var s = toString(42)         // "42"
var casted = cast("42", "int")   // 42
```

**`toNumber` raises an error for a non-numeric string** (`toNumber("abc")` fails); check `isNumeric(value)` first (StandardLibrary) if the input might not be a valid number, to avoid an error interrupting your script.

```
if isNumeric(input):
    var n = toNumber(input)
else:
    print("Not a valid number: " + input)
```

---

## 4. is / is not — Checking Without Converting

The `is`/`is not` operators (Operators page) and StandardLibrary's `isNumber`/`isString`/etc. predicates let you check a value's type **without** attempting any conversion — useful before deciding whether a conversion is even needed or safe:

```
if value is Number:
    print("Already a number, no conversion needed.")
elseif value is String and isNumeric(value):
    print("A numeric string — can convert with toNumber.")
else:
    print("Can't be treated as a number.")
```

---

## 5. Complete Example: Robust Command Argument Parsing

```
function parseAmountArgument(input):
    if isNumeric(input):
        return toNumber(input)

    return null

function depositCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /deposit <amount>")
        return false

    var amount = parseAmountArgument(command.getArgument(0))

    if amount == null or amount <= 0:
        sender.sendMessage("Please provide a valid positive amount.")
        return false

    depositBalance(sender, amount)
    sender.sendMessage("Deposited " + amount)
    return true

registerSlashCommand("deposit", "Deposits money into your balance", "depositCommand")
setSlashCommandPlayerOnly("deposit", true)
```

---

## 6. Jackpot Example: A Flexible Config-Value Loader

This example combines automatic Java-to-LTLang coercion (reading config values), explicit conversion functions, and type predicates to build a loader that tolerates several ways a config value might be written.

```
var settingsConfig = config()
settingsConfig.load("settings.yml")

function loadBooleanSetting(key, default):
    var raw = settingsConfig.get(key)

    if raw == null:
        return default

    if raw is Boolean:
        return raw

    if raw is String:
        var lowered = raw.toLowerCase()
        if lowered == "true" or lowered == "yes" or lowered == "on":
            return true
        if lowered == "false" or lowered == "no" or lowered == "off":
            return false

    if raw is Number:
        return toBoolean(raw)   // 0 is false, anything else is true

    return default

function loadNumberSetting(key, default):
    var raw = settingsConfig.get(key)

    if raw == null:
        return default

    if raw is Number:
        return raw

    if raw is String and isNumeric(raw):
        return toNumber(raw)

    return default

// ---------- using the flexible loaders ----------
var pvpEnabled = loadBooleanSetting("pvp-enabled", true)
var maxWarps = loadNumberSetting("max-warps", 5)

function settingsCommand(sender, command):
    sender.sendMessage("PvP enabled: " + pvpEnabled)
    sender.sendMessage("Max warps per player: " + maxWarps)
    return true

registerSlashCommand("ltsettings", "Shows loaded settings", "settingsCommand")
setSlashCommandPermission("ltsettings", "ltlang.admin")

// ---------- demonstrating raw coercion from a Bukkit source ----------
function showOnlineListCommand(sender, command):
    var onlinePlayers = getOnlinePlayers()   // a native Bukkit collection, auto-coerced to an LTLang array

    sender.sendMessage("Type check: " + type(onlinePlayers))   // "array"

    for onlinePlayer in onlinePlayers:
        sender.sendMessage("- " + onlinePlayer.getName() + " (type: " + type(onlinePlayer) + ")")

    return true

registerSlashCommand("onlinelist", "Shows online players with type info", "showOnlineListCommand")
setSlashCommandPermission("onlinelist", "ltlang.admin")
```

Things to try:

```
/ltsettings
/onlinelist
```

---

## 7. Important Notes and Limitations

- `+` auto-coerces to string concatenation when either side is a string; **every other arithmetic operator does not** — they raise an error for a non-numeric operand instead of attempting coercion.
- `toNumber("not a number")` raises an error — always check `isNumeric(value)` first if the input's validity isn't guaranteed.
- `==`/`!=` never raise errors for mismatched types — they simply return `false` for genuinely different types, and compare numbers by value regardless of whole/decimal representation.
- StandardLibrary's `toNumber`/`toBoolean`/`toString`/`cast` and GlobalFunctions' `int`/`float`/`bool`/`str` are two independently-registered sets of functions doing overlapping jobs — pick one family and stay consistent within a script, rather than mixing styles without reason.
- Data coming from Bukkit (lists, maps, enums) is coerced automatically into LTLang-native equivalents the moment it crosses into script code — you never need to manually convert a native Java collection yourself.

---

## 8. Reference

| Function | Family | Converts To |
|---|---|---|
| `toNumber(value)` | StandardLibrary | Number (errors on non-numeric string) |
| `toBoolean(value)` | StandardLibrary | Boolean (via truthiness) |
| `toString(value)` | StandardLibrary | String |
| `cast(value, typeName)` | StandardLibrary | Number/boolean/string by name |
| `int(value)` | GlobalFunctions | Whole number |
| `float(value)` | GlobalFunctions | Decimal number |
| `bool(value)` | GlobalFunctions | Boolean |
| `str(value)` | GlobalFunctions | String |
| `isNumeric(text)` | StandardLibrary | (Check, not conversion) whether a string parses as a number |
