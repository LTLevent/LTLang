# Collections

LTLang has four built-in collection types — array, map, set, and tuple — plus literal syntax for each, indexing, slicing, spreading, and range expressions for generating sequences.

«Platform: All hosts
API Type: Language Syntax + Built-in Types
Source: `parser/Parser.kt` (array/map/set literal parsing in `primaryExpr`, `rangeExpr`), `ast/Ast.kt` (`ArrayExpr`, `MapExpr`, `SetLiteralExpr`, `TupleExpr`, `SliceExpr`, `SpreadExpr`, `RangeExpr`)»

---

## 1. Arrays

```
var numbers = [1, 2, 3, 4, 5]
var mixed = ["text", 42, true, null]
var empty = []
```

### Spread in array literals

An array literal can include a spread of another array's elements, using `*` or `...`:

```
var first = [1, 2, 3]
var combined = [*first, 4, 5]     // [1, 2, 3, 4, 5]
var combined2 = [...first, 4, 5]  // identical, using '...' instead of '*'
```

### Indexing

```
print(numbers[0])    // 1
numbers[0] = 100
```

### Slicing

```
var sub = numbers[1:3]     // elements at index 1 up to (not including) 3
var fromStart = numbers[:3]
var toEnd = numbers[2:]
```

Slice syntax follows the familiar `start:end` pattern, with either side optional.

---

## 2. Maps

```
var player1 = {"name": "Steve", "level": 5}
var empty = {}
```

**An empty `{}` is always parsed as an empty map, never an empty set** — there is no literal syntax for an empty set; build one with `toSet([])` from StandardLibrary if you genuinely need an empty set value.

### Map keys don't have to be quoted strings

Map literal keys are full expressions, evaluated the same as any other expression — a bare identifier as a key is **not** automatically treated as a string the way some config-like syntaxes work; if you use an identifier as a key without quotes, it's evaluated as a variable reference, which will likely fail unless that variable exists. Use a quoted string for a literal string key:

```
var data = {"level": 5}      // "level" is a literal string key
```

### Indexing and methods

```
print(player1.get("name"))
player1.set("level", 6)

if player1.has("name"):
    print("has a name key")
```

---

## 3. Sets

```
var tags = {"admin", "vip", "moderator"}
```

### The `{}` map/set ambiguity

**Set literals and map literals share the same `{...}` bracket syntax, disambiguated by the parser based on whether a `:` follows the first element:**

- `{1, 2, 3}` — no colon after the first element → parsed as a **set**.
- `{"a": 1, "b": 2}` — colon after the first element → parsed as a **map**.
- `{}` — empty → always a **map**, never an empty set.

```
var aSet = {1, 2, 3}             // set
var aMap = {"x": 1, "y": 2}      // map
var alsoAMap = {}                 // map, NOT an empty set, even though it looks like it could be either
```

This means you cannot write a one-element set using a bare value that happens to look like it could be a key — the parser only looks at whether a colon follows the **first** element to decide, so a genuinely single-element set like `{"admin"}` parses fine as a set (no colon follows `"admin"`), but writing `{}` for "I want an empty set" will silently give you an empty map instead.

---

## 4. Tuples

```
var point = (1, 2, 3)
```

Tuples are **immutable** fixed-size sequences — unlike arrays, their contents cannot be changed after creation (no `.add()`/`.set()` on a tuple the way arrays allow). Use `toTuple(array)` from StandardLibrary to convert an existing array to a tuple.

```
var coords = toTuple([10, 20, 30])
```

---

## 5. Range Expressions

```
var sequence = 1..10
```

A range expression produces an inclusive sequence from `start` to `end`. An optional step can be given after a colon:

```
var evens = 0..20:2    // 0, 2, 4, ..., 20
var countdown = 10..0:-1
```

This is distinct from, but overlaps in purpose with, GlobalFunctions' `range(start, end)` function (which is exclusive of `end`) and StandardLibrary's `rangeStep(start, end, step)` (also exclusive of `end`). **The `..` range expression is inclusive of both ends; the `range()`/`rangeStep()` functions are exclusive of `end`** — a genuine difference in behavior between the operator form and the function forms, not just a stylistic choice.

```
print(1..5)          // includes 5
print(range(1, 5))   // does not include 5
```

---

## 6. Safe Navigation

A method call or property access can use `?.` instead of `.` to safely short-circuit to `null` if the target is `null`, instead of raising an error:

```
var name = player?.getName()
```

If `player` is `null`, `player?.getName()` evaluates to `null` directly, rather than raising a "cannot call method on null" error the plain `.` form would.

```
var length = possiblyNullText?.length()  ?? 0
```

---

## 7. Complete Example: Building a Report From Collections

```
function buildTopPlayersReport(scores):
    var sortedNames = sort(scores.keys(), lambda(a, b): return scores.get(b) - scores.get(a))
    var top3 = take(sortedNames, 3)

    var lines = []
    for name in top3:
        lines.add(name + ": " + scores.get(name))

    return join(lines, "\n")
```

---

## 8. Jackpot Example: Tag System Using All Four Collection Types

This example combines arrays, maps, sets, tuples, spread syntax, slicing, ranges, and safe navigation into a small player-tagging system.

```
// ---------- tag storage: map of player UUID -> set of tags ----------
var playerTags = {}

function getTags(player):
    var uuid = player.getUniqueId()

    if not playerTags.has(uuid):
        playerTags.set(uuid, {"new-player"})   // starts as a set literal with one tag

    return playerTags.get(uuid)

function addTag(player, tag):
    var tags = getTags(player)
    tags.add(tag)

function hasTag(player, tag):
    var tags = getTags(player)
    return tag in tags

// ---------- /tag add ----------
function tagAddCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /tag add <player> <tag>")
        return false

    var targetName = command.getArgument(0)
    var tag = command.getArgument(1)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    addTag(target, tag)
    sender.sendMessage("Added tag '" + tag + "' to " + targetName)
    return true

registerSlashCommand("tagadd", "Adds a tag to a player", "tagAddCommand")
setSlashCommandPermission("tagadd", "ltlang.admin")

// ---------- combining tuples for fixed coordinate data ----------
var spawnPoints = [
    ("spawn", 0, 64, 0),
    ("arena", 100, 70, 100),
    ("market", -50, 65, 20)
]

function findSpawnPoint(name):
    for point in spawnPoints:
        var (pointName, x, y, z) = [point.get(0), point.get(1), point.get(2), point.get(3)]

        if pointName == name:
            return location(getWorld("world"), x, y, z)

    return null

function warpCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /warp <name>")
        return false

    var name = command.getArgument(0)
    var destination = findSpawnPoint(name)

    if destination == null:
        sender.sendMessage("Unknown warp: " + name)
        return false

    sender.teleport(destination)
    return true

registerSlashCommand("warp", "Teleports to a named warp point", "warpCommand")
setSlashCommandPlayerOnly("warp", true)

// ---------- leaderboard slicing, ranges, and spread ----------
var allScores = {"Steve": 300, "Alex": 450, "Notch": 999, "Herobrine": 150}

function topRange(count):
    var names = sort(allScores.keys(), lambda(a, b): return allScores.get(b) - allScores.get(a))
    return names[0:count]    // slicing to the top N

function leaderboardCommand(sender, command):
    var top3 = topRange(3)
    var extra = ["Guest1", "Guest2"]
    var combinedList = [*top3, *extra]   // spread two arrays together

    sender.sendMessage("§6Leaderboard + Guests:")

    var rank = 1
    for name in combinedList:
        sender.sendMessage(rank + ". " + name)
        rank += 1

registerSlashCommand("leaderboard", "Shows a combined leaderboard", "leaderboardCommand")

// ---------- safe navigation for possibly-missing lookups ----------
function nearestEnemyName(player):
    var nearby = getNearbyEntities(player.getLocation(), 10)
    var enemy = findIn(nearby, lambda(e): return e.getType() == "ZOMBIE")

    return enemy?.getType() ?? "none nearby"

function scanCommand(sender, command):
    sender.sendMessage("Nearest threat: " + nearestEnemyName(sender))
    return true

registerSlashCommand("scan", "Scans for the nearest threat", "scanCommand")
setSlashCommandPlayerOnly("scan", true)
```

Things to try:

```
/tagadd Steve veteran
/warp spawn
/leaderboard
/scan
```

---

## 9. Important Notes and Limitations

- **`{}` is always an empty map, never an empty set** — there's no literal syntax for an empty set; use `toSet([])` if you need one.
- Set vs. map disambiguation for non-empty `{...}` literals is based entirely on whether the parser sees a `:` right after the first element — be careful constructing either dynamically from pieces of code, since this decision happens once, at parse time, based purely on syntax shape.
- `..` (range expression) is **inclusive** of both endpoints; `range()`/`rangeStep()` (functions) are **exclusive** of `end` — don't assume these three ways of generating a sequence are interchangeable without adjusting your bounds.
- Tuples are immutable — there is no `.add()`/`.set()` on them; build a new tuple (or use an array instead) if you need to change its contents.
- Map literal keys are evaluated as expressions — an unquoted bare word as a key is a variable reference, not an implicit string, unlike some config-file-like syntaxes.
- `?.` (safe navigation) only guards against `null` on the immediate target of that one `.`/method call — it does not automatically guard an entire chain of calls; each `?.` in a chain only protects its own step.

---

## 10. Reference

| Syntax | Description |
|---|---|
| `[a, b, c]` | Array literal. |
| `[*other, a, b]` / `[...other, a, b]` | Array literal with spread. |
| `array[i]` / `array[start:end]` | Indexing / slicing. |
| `{"key": value, ...}` | Map literal (colon after first element). |
| `{}` | Always an empty map. |
| `{a, b, c}` | Set literal (no colon after first element). |
| `(a, b, c)` | Tuple literal (immutable). |
| `start..end` / `start..end:step` | Inclusive range expression. |
| `target?.method()` / `target?.property` | Safe navigation (short-circuits to `null`). |
