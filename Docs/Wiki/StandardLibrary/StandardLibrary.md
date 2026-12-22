# StandardLibrary

StandardLibrary is LTLang's core set of general-purpose global functions: math, collection/functional helpers (map/filter/reduce), type checks and casting, string manipulation, regex, JSON encode/decode (a separate, simpler implementation from SerializationAPI), a script-directory-scoped file API, and assorted utility functions.

«Platform: Paper (and other hosts — these are largely host-independent language utilities)
API Type: Global Functions
Source: `bridge/StandardLibrary.kt` (object `StandardLibrary`)»

---

## 1. Math

### Rounding and Powers

| Function | Description |
|---|---|
| `ceil(n)` / `floor(n)` / `trunc(n)` | Rounds up / down / toward zero. |
| `sqrt(n)` / `cbrt(n)` | Square root / cube root. |
| `pow(base, exponent)` | Exponentiation. |
| `exp(n)` | e^n. |
| `ln(n)` / `log2(n)` / `log10(n)` | Natural / base-2 / base-10 logarithm. |

```
print(ceil(4.2))    // 5
print(pow(2, 10))   // 1024
```

Whole-number results from `ceil`/`floor`/`trunc` are returned as integers, not decimals, when the mathematical result has no fractional part.

### Trigonometry

| Function | Description |
|---|---|
| `sin(n)` / `cos(n)` / `tan(n)` | Standard trig functions (radians). |
| `asin(n)` / `acos(n)` / `atan(n)` | Inverse trig functions. |
| `atan2(y, x)` | Two-argument arctangent. |
| `toRadians(degrees)` / `toDegrees(radians)` | Angle unit conversion. |

### Comparisons and Misc

| Function | Description |
|---|---|
| `minOf(...)` / `maxOf(...)` | Minimum/maximum of any number of numeric arguments. |
| `hypot(x, y)` | Hypotenuse length (`sqrt(x² + y²)`). |
| `sign(n)` | Returns `-1`, `0`, or `1`. |
| `lerp(a, b, t)` | Linear interpolation between `a` and `b` at `t` (0.0 to 1.0, though not clamped — values outside 0-1 extrapolate). |
| `isNaN(n)` / `isInfinite(n)` | Floating-point special-value checks. |
| `pi()` / `e()` | Returns the constants π and e. |

```
var midpoint = lerp(0, 100, 0.5)   // 50
```

### Random

| Function | Description |
|---|---|
| `randomInt(min, max)` | Random integer, **inclusive of both `min` and `max`** (unlike HashAPI's `randomInt`, which excludes `max`). |
| `randomFloat(min, max)` | Random decimal in `[min, max)`. `min` defaults to `0.0`, `max` to `1.0`. |

```
var roll = randomInt(1, 6)   // 1 to 6, inclusive
```

### Extended Math

| Function | Description |
|---|---|
| `factorial(n)` | Factorial. `n` must be between 0 and 20 (larger values overflow a 64-bit integer and raise an error). |
| `gcd(a, b)` / `lcm(a, b)` | Greatest common divisor / least common multiple. |
| `mapRange(value, inMin, inMax, outMin, outMax)` | Remaps a value from one range to another. Raises an error if `inMin == inMax`. |
| `normalize(value, length)` | Simple division (`value / length`). Raises an error if `length == 0`. |

```
var screenX = mapRange(playerHealth, 0, 20, 0, 300)
```

---

## 2. Collections (Functional Helpers)

All of these operate on arrays and take a function argument (a named script function, or an inline lambda, depending on what your script's syntax supports).

| Function | Description |
|---|---|
| `map(array, fn)` | Transforms each element. |
| `filter(array, fn)` | Keeps elements where `fn` returns truthy. |
| `reduce(array, fn, initial)` | Folds the array to a single value. If `initial` is omitted, the first element is used as the starting accumulator (and the array must then be non-empty). |
| `forEach(array, fn)` | Calls `fn` for each element; returns nothing. |
| `findIn(array, fn)` | Returns the first element where `fn` returns truthy, or `null`. |
| `findIndex(array, fn)` | Returns the index of the first match, or `-1`. |
| `any(array, fn)` / `all(array, fn)` | Returns whether any/all elements satisfy `fn`. |
| `sort(array, fn)` | Sorts the array. Without `fn`, sorts numerically (every element must be a number, or this raises an error). With `fn`, calls it as a comparator (two arguments, returns a number: negative/zero/positive). |

```
var doubled = map([1, 2, 3], multiplyByTwo)
var evens = filter([1, 2, 3, 4], isEven)
var total = reduce([1, 2, 3, 4], addNumbers, 0)
```

### Array Shape and Combination

| Function | Description |
|---|---|
| `reverseArray(array)` | Reversed copy. |
| `flatten(array)` | Flattens one level of nested arrays (not deeply recursive — a doubly-nested array still has one level of nesting left after one `flatten` call). |
| `distinct(array)` | Removes duplicate values (by equality), preserving first-seen order. |
| `slice(array, start, end)` | Sub-array from `start` (default `0`) to `end` (default array length), clamped to valid bounds rather than raising an error for out-of-range indices. |
| `concat(...)` | Concatenates any number of arrays into one. |
| `zip(array1, array2)` | Pairs elements from two arrays into tuples, truncated to the shorter array's length. |
| `enumerate(array)` | Returns `[index, value]` tuples for each element. |
| `take(array, count)` / `drop(array, count)` | First/last-removed `count` elements. |
| `chunk(array, size)` | Splits into sub-arrays of up to `size` elements each. Raises an error if `size <= 0`. |

```
var nested = flatten([[1, 2], [3, 4]])    // [1, 2, 3, 4]
var pairs = zip([1, 2, 3], ["a", "b", "c"])
var groups = chunk([1, 2, 3, 4, 5], 2)    // [[1,2], [3,4], [5]]
```

### Numeric Aggregates

| Function | Description |
|---|---|
| `sum(array)` | Sum of numeric elements. Raises an error if any element isn't a number. |
| `arrayMin(array)` / `arrayMax(array)` | Minimum/maximum numeric value. |
| `average(array)` | Mean of numeric elements. Returns `0.0` for an empty array (rather than raising an error or returning `NaN`). |

### Lookup and Conversion

| Function | Description |
|---|---|
| `first(array)` / `last(array)` | First/last element, or `null` if empty. |
| `countOf(array, value)` | Count of elements equal to `value`. |
| `shuffle(array)` | Randomly shuffled copy. |
| `toSet(array)` | Converts to a `set` value (deduplicated, unordered-conceptually though internally insertion-ordered). |
| `toTuple(array)` | Converts to a `tuple` value (an immutable fixed-size sequence). |
| `rangeStep(start, end, step)` | Generates an array of integers from `start` to `end` (exclusive), stepping by `step` (default `1`; can be negative to count down). Raises an error if `step == 0`, and is capped at 100,000 elements (raises an error if it would exceed that). |

```
var numbers = rangeStep(0, 10, 2)   // [0, 2, 4, 6, 8]
var countdown = rangeStep(10, 0, -1)
```

---

## 3. Type Checking and Casting

### Type Predicates

| Function | Description |
|---|---|
| `isNumber(value)` / `isString(value)` / `isBoolean(value)` / `isArray(value)` / `isMap(value)` / `isSet(value)` / `isTuple(value)` / `isNull(value)` | Returns whether a value is of that type. |
| `isFunction(value)` | Returns whether a value is callable — true for lambdas, bound methods, **and plain strings** (since LTLang allows referencing a function by its name as a string in some contexts). |
| `isIterable(value)` | Returns whether a value is an array, set, tuple, or string (all things that can be iterated with `for`). |

```
if isNumber(input):
    print("It's a number.")
```

### Casting and Conversion

| Function | Description |
|---|---|
| `cast(value, typeName)` | Converts to `"int"`, `"float"`, `"string"`, or `"bool"`. An unrecognised `typeName` raises an error. |
| `toNumber(value)` | Converts a number (passthrough), boolean (`1`/`0`), or numeric string to a number. Raises an error for anything else, including a non-numeric string. |
| `toBoolean(value)` | Converts using LTLang's general truthiness rules (not restricted to actual booleans). |
| `toString(value)` | Converts any value to its string representation. |

```
var n = cast("42", "int")
var asNumber = toNumber("3.14")
```

---

## 4. Strings

| Function | Description |
|---|---|
| `toLowerCase(text)` / `toUpperCase(text)` | Case conversion. |
| `trim(text)` | Removes leading/trailing whitespace. |
| `contains(text, substring)` / `startsWith(text, prefix)` / `endsWith(text, suffix)` | Substring checks. |
| `format(template, ...)` | Replaces each `{}` placeholder in order with the stringified arguments. |
| `repeatString(text, count)` | Repeats a string. |
| `padStart(text, length, char)` / `padEnd(text, length, char)` | Pads to a minimum length. `char` defaults to a space; only its first character is used if a longer string is given. |
| `reverseString(text)` | Reverses character order. |
| `capitalize(text)` | Uppercases just the first character. |
| `toCharArray(text)` | Returns an array of single-character strings. |
| `charAt(text, index)` | Returns the character at an index as a string, or `null` if out of range. |
| `indexOf(text, substring)` / `lastIndexOf(text, substring)` | Returns the position, or `-1` if not found. |
| `isBlank(text)` / `isEmpty(text)` | Whitespace-only / zero-length checks. |
| `isNumeric(text)` | Returns whether the string parses as a number. |
| `join(array, separator)` | Joins an array's elements (stringified) with a separator. `separator` defaults to empty. |
| `lines(text)` | Splits on line breaks into an array. |
| `substring(text, start, end)` | Sub-string, with both bounds clamped to valid range rather than raising an error. |
| `countOccurrences(text, substring)` | Counts (possibly overlapping, via sliding window) occurrences of a substring. |

```
var greeting = format("Hello, {}! You have {} messages.", playerName, count)
var padded = padStart("5", 3, "0")   // "005"
```

```
var template = "Welcome, {}!"
print(format(template, player.getName()))
```

---

## 5. Regex

All regex functions use standard Java regular expression syntax.

| Function | Description |
|---|---|
| `matches(text, pattern)` | Returns whether the **entire** string matches the pattern. |
| `test(text, pattern)` | Returns whether the pattern matches **anywhere** in the string (like `matches` in most other languages' regex APIs — note the different name from what you might expect). |
| `regexFind(text, pattern)` | Returns the first match's text, or `null`. |
| `findAll(text, pattern)` | Returns every match's text as an array. |
| `replace(text, pattern, replacement)` | Replaces **all** matches. |
| `replaceFirst(text, pattern, replacement)` | Replaces only the first match. |
| `split(text, pattern)` | Splits by a regex pattern. |
| `splitLimit(text, pattern, limit)` | Splits with a maximum number of resulting parts. |
| `groups(text, pattern)` | Returns the first match's capture groups as an array (index `0` is the whole match), or `null` if no match. |
| `validate(pattern)` | Returns whether a string is a syntactically valid regex pattern, without running it against any text. |

```
if test(email, "^[\\w.+-]+@[\\w-]+\\.[a-zA-Z]{2,}$"):
    print("Looks like a valid email.")

var groups = groups("2024-01-15", "(\\d+)-(\\d+)-(\\d+)")
print(groups.get(1))   // "2024"
```

**`matches` requires a full-string match; `test` only requires a partial match** — this naming is the reverse of what many other languages call these two behaviors, so double-check which one you mean.

---

## 6. Script-Directory File Functions

A separate, simpler file API, scoped to the **individual script's own directory**, not the whole plugin data folder (contrast with FileAPI, which scopes to the whole plugin data folder).

| Function | Description |
|---|---|
| `read(path)` | Reads a file as text. Raises an error if missing. |
| `write(path, content)` | Writes (creating directories as needed). |
| `append(path, content)` | Appends to a file. |
| `exists(path)` | Returns whether a path exists. |
| `delete(path)` | Deletes a file. Returns whether it succeeded. |
| `isDirectory(path)` | Returns whether a path is a directory. |
| `mkdirs(path)` | Creates a directory and parents. |
| `listFiles(path)` | Lists entry names in a directory. |
| `readLines(path)` | Reads a file's lines as an array (no size limit, unlike FileAPI's `fileReadLines`). |

```
write("notes.txt", "Hello from my script")
print(read("notes.txt"))
```

**These functions require `context.scriptDirectory` to be available and raise an error ("File access is not available in this context") if it isn't** — this depends on how/where your script is loaded; if these raise that error, use FileAPI's functions instead, which are scoped to the plugin's data folder and always available. Paths are still locked to the script's own directory the same way FileAPI locks to the plugin's data folder — attempting to escape it raises an error.

---

## 7. Utility Functions

| Function | Description |
|---|---|
| `timestamp()` | Current Unix time in **milliseconds** (contrast with GeneralUtilAPI's `now()`, which is in seconds). |
| `nanoTime()` | JVM's high-resolution nanosecond timer (not wall-clock time — only meaningful for measuring elapsed durations). |
| `sleep(milliseconds)` | **Blocks the current thread** for the given duration. Extremely dangerous to call on the main server thread — this will freeze the entire server for that duration. Only ever use inside something already running off the main thread (e.g. inside an async HTTP callback's own logic, used sparingly). |
| `deepCopy(value)` | Recursively copies arrays, maps, sets, and tuples so the copy shares no mutable structure with the original. Scalars pass through unchanged (they're already immutable). |
| `hashCode(value)` | Returns the JVM's hash code for a value, as a number. |
| `identityEquals(a, b)` | Reference equality (same underlying object), not value equality — almost always `==` is what you actually want instead. |
| `formatDurationMs(milliseconds)` | Formats a millisecond duration as `"Xh XXm XXs"`, `"Xm XXs"`, or `"Xs"` (shortest form that fits, omitting larger zero units) — a different format style from GeneralUtilAPI's `formatDuration` (which takes seconds and always shows leading units down to the smallest). |
| `base64Encode(text)` / `base64Decode(text)` | Standard Base64 (duplicates HashAPI's `Hash.base64Encode`/`Hash.base64Decode` — two separate implementations of the same operation). |
| `jsonEncode(value)` / `jsonDecode(text)` | A separate, simpler JSON implementation from SerializationAPI's `toJSON`/`parseJSON` — see section 8 below for the differences. |

```
var start = timestamp()
// ... do work ...
print(formatDurationMs(timestamp() - start))
```

---

## 8. jsonEncode/jsonDecode vs. SerializationAPI

`jsonEncode`/`jsonDecode` are StandardLibrary's own minimal JSON implementation, hand-written rather than using the `org.json` library SerializationAPI uses. Key differences:

- `jsonDecode` **correctly parses bare top-level scalars** (`jsonDecode("42")` returns the number `42`, `jsonDecode("true")` returns the boolean `true`) — unlike SerializationAPI's `parseJSON`, which only genuinely parses objects/arrays and returns anything else as a plain string.
- `jsonEncode` serializes `set` and `tuple` values (as JSON arrays) directly, in addition to maps and arrays — SerializationAPI's `toJSON` has no special handling documented for sets/tuples beyond what its general value conversion does.
- Error messages and exact edge-case behavior (e.g. malformed input) differ between the two implementations, since they are entirely separate parsers.

Both are fully functional; which one to use is mostly a matter of which behavior around bare scalars you want, or just consistency within your own script.

```
print(jsonDecode("42"))      // 42 (a number)
print(parseJSON("42"))       // "42" (a string) — from SerializationAPI
```

---

## 9. Complete Example: Leaderboard Sorting

```
function topPlayers(players, scoreFn, count):
    var sorted = sort(players, function(a, b):
        return scoreFn(b) - scoreFn(a)
    )
    return take(sorted, count)

function getKills(player):
    return getPlayerVar(player, "kills") or 0

function leaderboardCommand(sender, command):
    var top5 = topPlayers(getOnlinePlayers(), getKills, 5)
    var rank = 1

    for topPlayer in top5:
        sender.sendMessage(rank + ". " + topPlayer.getName() + " - " + getKills(topPlayer))
        rank = rank + 1

registerSlashCommand("leaderboard", "Shows the top 5 players by kills", "leaderboardCommand")
```

---

## 10. Jackpot Example: Data Processing Pipeline

This example combines functional collection helpers, string formatting, regex validation, math utilities, and the script-directory file functions into a small CSV-like data processing tool.

```
// ---------- parsing a simple pipe-delimited record file ----------
function parseRecords(text):
    var records = []

    for line in lines(text):
        if isBlank(line):
            continue

        var parts = split(line, "\\|")

        if parts.size() < 3:
            continue

        records.add({
            "name": trim(parts.get(0)),
            "score": toNumber(trim(parts.get(1))),
            "email": trim(parts.get(2))
        })

    return records

// ---------- processing pipeline ----------
function processRecords(records):
    var validRecords = filter(records, function(r):
        return test(r.get("email"), "^[\\w.+-]+@[\\w-]+\\.[a-zA-Z]{2,}$")
    )

    var sorted = sort(validRecords, function(a, b):
        return b.get("score") - a.get("score")
    )

    var scores = map(sorted, function(r): return r.get("score"))
    var total = sum(scores)
    var avg = average(scores)

    return {
        "records": sorted,
        "total": total,
        "average": avg,
        "rejected": records.size() - validRecords.size()
    }

// ---------- /processdata ----------
function processDataCommand(sender, command):
    if not exists("data/records.txt"):
        sender.sendMessage("No data/records.txt found.")
        return false

    var text = read("data/records.txt")
    var records = parseRecords(text)
    var result = processRecords(records)

    sender.sendMessage("§6--- Processing Results ---")
    sender.sendMessage("Valid records: " + result.get("records").size())
    sender.sendMessage("Rejected (bad email): " + result.get("rejected"))
    sender.sendMessage("Total score: " + result.get("total"))
    sender.sendMessage("Average score: " + result.get("average"))

    sender.sendMessage("")
    sender.sendMessage("§6Top 3:")

    var top3 = take(result.get("records"), 3)
    var rank = 1

    for record in top3:
        sender.sendMessage(rank + ". " + record.get("name") + " - " + record.get("score"))
        rank = rank + 1

    return true

registerSlashCommand("processdata", "Processes the records data file", "processDataCommand")
setSlashCommandPermission("processdata", "ltlang.admin")

// ---------- /quickmath ----------
function quickMathCommand(sender, command):
    sender.sendMessage("Random roll (1-100): " + randomInt(1, 100))
    sender.sendMessage("GCD(48, 18): " + gcd(48, 18))
    sender.sendMessage("Factorial(10): " + factorial(10))
    sender.sendMessage("Mapped 7.5 from [0,10] to [0,100]: " + mapRange(7.5, 0, 10, 0, 100))

registerSlashCommand("quickmath", "Demonstrates math utilities", "quickMathCommand")
```

Things to try:

```
/quickmath
/processdata   (with a data/records.txt file like:
                Alice|95|alice@example.com
                Bob|not-an-email|bob
                Carol|87|carol@example.com)
```

---

## 11. Important Notes and Limitations

- `matches(text, pattern)` requires a **full-string** match; `test(text, pattern)` only requires a **partial** match anywhere in the string. This naming is swapped relative to how some other languages name these two operations — double-check which one your script actually needs.
- `timestamp()` is in **milliseconds**; GeneralUtilAPI's `now()` is in **seconds**. Mixing them up by a factor of 1000 is an easy mistake.
- `sleep(milliseconds)` genuinely blocks the calling thread. Calling it on the main server thread (which most script event handlers run on) will freeze the entire server for that duration — only use it somewhere already confirmed to be off the main thread.
- `jsonEncode`/`jsonDecode` and SerializationAPI's `toJSON`/`parseJSON` are two entirely separate implementations with different behavior around bare top-level scalars (see section 8) — pick one and be consistent, or be deliberate about which one you need for a given case.
- The script-directory file functions (`read`, `write`, etc.) require `context.scriptDirectory` to be set, which depends on how your script is loaded — if these raise "File access is not available in this context," use FileAPI's plugin-data-folder-scoped equivalents instead.
- `reduce` without an `initial` value requires the array to be non-empty (it uses the first element as the starting accumulator) — passing an empty array without `initial` will fail when it tries to read a first element.
- `rangeStep` is capped at 100,000 generated elements and raises an error if the range/step combination would exceed that, to prevent runaway memory use from a mistaken call.
- `countOccurrences`'s sliding-window implementation does **not** count overlapping occurrences the way some substring-count algorithms do — verify its behavior against your specific use case if overlap matters (e.g. counting `"aa"` in `"aaa"`).

---

## 12. Function Reference Summary

See the sections above for full details. Grouped by area:
- **Math**: `ceil`, `floor`, `trunc`, `sqrt`, `cbrt`, `pow`, `exp`, `ln`, `log2`, `log10`, `sin`, `cos`, `tan`, `asin`, `acos`, `atan`, `atan2`, `hypot`, `minOf`, `maxOf`, `sign`, `lerp`, `toRadians`, `toDegrees`, `isNaN`, `isInfinite`, `pi`, `e`, `randomInt`, `randomFloat`, `factorial`, `gcd`, `lcm`, `mapRange`, `normalize`
- **Collections**: `map`, `filter`, `reduce`, `forEach`, `findIn`, `findIndex`, `any`, `all`, `sort`, `reverseArray`, `flatten`, `distinct`, `slice`, `concat`, `sum`, `arrayMin`, `arrayMax`, `average`, `toSet`, `toTuple`, `zip`, `enumerate`, `take`, `drop`, `chunk`, `first`, `last`, `countOf`, `shuffle`, `rangeStep`
- **Type checking/casting**: `isNumber`, `isString`, `isBoolean`, `isArray`, `isMap`, `isSet`, `isTuple`, `isNull`, `isFunction`, `isIterable`, `cast`, `toNumber`, `toBoolean`, `toString`
- **Strings**: `toLowerCase`, `toUpperCase`, `trim`, `contains`, `startsWith`, `endsWith`, `format`, `repeatString`, `padStart`, `padEnd`, `reverseString`, `capitalize`, `toCharArray`, `charAt`, `indexOf`, `lastIndexOf`, `isBlank`, `isEmpty`, `isNumeric`, `join`, `lines`, `substring`, `countOccurrences`
- **Regex**: `matches`, `test`, `regexFind`, `findAll`, `replace`, `replaceFirst`, `split`, `splitLimit`, `groups`, `validate`
- **Script-directory files**: `read`, `write`, `append`, `exists`, `delete`, `isDirectory`, `mkdirs`, `listFiles`, `readLines`
- **Utility**: `timestamp`, `nanoTime`, `sleep`, `deepCopy`, `hashCode`, `identityEquals`, `formatDurationMs`, `base64Encode`, `base64Decode`, `jsonEncode`, `jsonDecode`
