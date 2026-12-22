# Loops

LTLang has `while` and `for...in` loops, plus `break`/`continue`. There is no C-style `for (init; condition; increment)` loop and no `do...while` loop — `for` is always "for each item in an iterable."

«Platform: All hosts
API Type: Language Syntax
Source: `parser/Parser.kt` (`whileStmt`, `forStmt`), `ast/Ast.kt` (`WhileStmt`, `ForStmt`, `BreakStmt`, `ContinueStmt`), `runtime/Interpreter.kt` (for-loop execution, `ExecutionGuard`)»

---

## 1. while

```
var count = 0

while count < 5:
    print(count)
    count += 1
```

---

## 2. for...in

```
for item in [1, 2, 3]:
    print(item)
```

### What's iterable

| Value | What `for x in value` gives you |
|---|---|
| Array | Each element, in order. |
| Tuple | Each element, in order. |
| Set | Each element (insertion order). |
| Map | **Each key** (not key-value pairs — see below). |
| A plain Kotlin `List` returned by some built-in functions | Each element. |

Iterating over anything else raises a runtime error ("Value is not iterable in for-loop").

### Iterating over a map gives you keys, not entries

```
var scores = {"Steve": 10, "Alex": 20}

for key in scores:
    print(key + " = " + scores.get(key))
```

**There is no built-in `for (key, value) in map:` destructuring syntax for map iteration** — you always get just the key from a plain `for...in` over a map, and look up the value yourself with `.get(key)`. If you want key-value pairs directly, convert to an array of pairs first (for example, with StandardLibrary's `enumerate` on `map.keys()`, or build your own array of `[key, value]` tuples).

### Ranges

There's no dedicated range syntax (`1..10`), but `range(start, end)` (GlobalFunctions) and `rangeStep(start, end, step)` (StandardLibrary) both produce arrays you can iterate:

```
for i in range(0, 10):
    print(i)

for i in rangeStep(0, 100, 10):
    print(i)
```

---

## 3. break and continue

```
for i in range(0, 10):
    if i == 5:
        break
    print(i)

for i in range(0, 10):
    if i % 2 == 0:
        continue
    print(i)   // only odd numbers
```

Both work inside `while` and `for` loops. There is no labeled break/continue for escaping an outer loop from inside a nested one — breaking/continuing always affects the nearest enclosing loop only.

---

## 4. Execution Limits — Infinite Loop Protection

Every script runs under a built-in execution guard that will forcibly stop it if it appears to be stuck:

| Limit | Default | Configurable Via |
|---|---|---|
| Maximum loop/statement steps | 2,000,000 | `settings.max-loop-steps` in the plugin's config |
| Maximum wall-clock execution time | 5,000 ms (5 seconds) | Fixed per execution context (not separately exposed as a config key in this file) |
| Maximum function call depth | 256 | Fixed |

If a script's loop runs more than 2,000,000 total steps, or the whole execution takes longer than 5 seconds, LTLang stops the script with an error like `"execution step limit (2000000) exceeded; the script likely has an infinite loop"` or `"execution time limit (5000ms) exceeded"`. If a function recurses more than 256 levels deep, it raises `"Call depth limit (256) exceeded; check for unbounded recursion"`.

```
// This will eventually hit the step limit and be stopped automatically:
while true:
    print("spinning forever")
```

This protection exists specifically so a buggy or malicious script can't freeze or hang the whole server — but it means a script doing genuinely heavy, long-running iteration (processing a very large dataset in a tight loop, for example) can also hit this limit legitimately. If you need to process something large, consider breaking the work into smaller chunks across multiple scheduled ticks (using `delay`/`repeat`/`runAt` from GlobalFunctions or SystemAPI) rather than one giant loop.

---

## 5. Complete Example: Finding the First Match

```
function findFirstOnlineAdmin():
    for onlinePlayer in getOnlinePlayers():
        if hasPermission(onlinePlayer, "myplugin.admin"):
            return onlinePlayer

    return null
```

---

## 6. Jackpot Example: Batch Processing With Chunked Loops

This example combines `while`, `for...in`, `break`/`continue`, and a deliberately chunked approach (to respect the execution step limit) for processing a large list of players across multiple ticks.

```
var pendingPlayers = []
var processedCount = 0

function queueAllPlayersForProcessing():
    pendingPlayers = []

    for onlinePlayer in getOnlinePlayers():
        pendingPlayers.add(onlinePlayer)

    processedCount = 0

function processPlayerBatch(batchSize):
    var processed = 0

    while pendingPlayers.size() > 0 and processed < batchSize:
        var player = pendingPlayers.get(0)
        pendingPlayers = drop(pendingPlayers, 1)

        if not isOnline(player):
            continue   // skip players who left before we got to them

        loadPlayerVars(player)

        var kills = getPlayerVar(player, "kills") or 0

        if kills == 0:
            continue   // nothing to process for this player

        print("Processing stats for " + player.getName() + ": " + kills + " kills")
        processedCount += 1
        processed += 1

    if pendingPlayers.size() > 0:
        delay(5, "processPlayerBatchTick")   // continue next tick
    else:
        print("Finished processing " + processedCount + " players.")

function processPlayerBatchTick():
    processPlayerBatch(10)

function startBatchCommand(sender, command):
    queueAllPlayersForProcessing()
    processPlayerBatch(10)
    sender.sendMessage("Started batch processing " + pendingPlayers.size() + " players (10 per tick).")
    return true

registerSlashCommand("startbatch", "Starts chunked player stat processing", "startBatchCommand")
setSlashCommandPermission("startbatch", "ltlang.admin")

// ---------- searching with early exit ----------
function findPlayerWithHighestKills():
    var best = null
    var bestKills = -1

    for onlinePlayer in getOnlinePlayers():
        var kills = getPlayerVar(onlinePlayer, "kills") or 0

        if kills > bestKills:
            bestKills = kills
            best = onlinePlayer

        if bestKills >= 1000:
            break   // good enough, stop searching early

    return best

function topKillerCommand(sender, command):
    var top = findPlayerWithHighestKills()

    if top == null:
        sender.sendMessage("No players found.")
        return true

    sender.sendMessage("Top killer: " + top.getName())
    return true

registerSlashCommand("topkiller", "Finds the player with the most kills", "topKillerCommand")
```

Things to try:

```
/startbatch
/topkiller
```

---

## 7. Important Notes and Limitations

- **`for key in map:` gives you keys, not key-value pairs.** Always `.get(key)` the value yourself if you need it — there is no `for (k, v) in map:` destructuring syntax for this.
- There is no C-style `for (init; cond; step):` loop and no `do...while` loop — every repeating construct is either `while condition:` or `for item in iterable:`.
- There is no labeled break/continue — both always target only the nearest enclosing loop, even when loops are nested.
- Every script runs under a hard execution guard: roughly 2,000,000 total steps, a 5-second wall-clock limit, and a 256-level call-depth limit. A genuinely large processing job should be chunked across multiple ticks (with `delay`/`repeat`) rather than done in one unbroken loop, both to avoid hitting these limits and to avoid freezing the server for that duration even if the limits aren't hit.
- `range(start, end)` and `rangeStep(start, end, step)` both build a complete in-memory array before you iterate it — for very large ranges, this uses memory proportional to the range size (and `rangeStep` specifically caps out at 100,000 generated elements, raising an error beyond that).

---

## 8. Reference

| Syntax | Description |
|---|---|
| `while condition: ...` | Repeats while the condition is truthy. |
| `for item in iterable: ...` | Iterates an array, tuple, set, or map's keys. |
| `break` | Exits the nearest enclosing loop. |
| `continue` | Skips to the next iteration of the nearest enclosing loop. |
