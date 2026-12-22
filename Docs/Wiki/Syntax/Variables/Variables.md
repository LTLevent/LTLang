# Variables

LTLang has three variable declaration keywords — `var`, `const`, and `global` — plus destructuring declarations and compound assignment operators. This page covers the language syntax itself, not any API.

«Platform: All hosts
API Type: Language Syntax
Source: `parser/Parser.kt` (`varDeclStmt`), `ast/Ast.kt` (`VarDeclStmt`, `VarKind`, `DestructuringDeclStmt`, `AssignStmt`, `AssignOp`), `runtime/Scope.kt` (class `Scope`)»

---

## 1. var — Ordinary Local Variable

```
var name = "Steve"
var level = 1
var hasJoined = false
```

An initializer is optional:

```
var pendingResult
```

(An uninitialized `var` holds `null` until assigned.)

---

## 2. const — Immutable Variable

```
const maxLevel = 100
```

**A `const` declaration must have an initializer** — `const maxLevel` with no `= value` raises a parse error ("A 'const' declaration must have an initializer").

Reassigning a `const` later raises a runtime error:

```
const maxLevel = 100
maxLevel = 200   // RuntimeError: Cannot reassign const 'maxLevel'
```

`const` only prevents **reassignment of the name itself** — if the value is a mutable collection (an array or map), its contents can still be changed:

```
const items = [1, 2, 3]
items.add(4)      // fine — mutates the array's contents
items = [5, 6]    // error — reassigns the name itself
```

---

## 3. global — Declaring Into the Root Scope

```
global serverStartTime = now()
```

`global` defines the variable in the **root scope** of the current scope chain, rather than whatever local scope you're in — so the variable becomes visible from nested blocks, loops, and (depending on how your script's scoping is structured) functions that share that same root, without needing to redeclare or pass it explicitly.

**`global` is not the same thing as PlayerDataAPI's `setGlobalVar`/`getGlobalVar` functions.** `global` is a language-level variable declaration, resolved through the normal scope chain at the speed of ordinary variable access; `setGlobalVar`/`getGlobalVar` are a separate, deliberately cross-script, in-memory key-value store (meant specifically for sharing data between *different loaded scripts*, not just different scopes within one script). A `global` variable in one script file is not visible to a different script file at all — for that, you need `setGlobalVar`/`getGlobalVar` instead.

```
function trackJoins():
    global totalJoins = (totalJoins or 0) + 1   // visible across this script's own nested scopes

on_join(player, joinMessage):
    trackJoins()
```

---

## 4. Destructuring Declarations

`var` or `const` can destructure an array-like value into multiple names at once, using either parentheses or square brackets:

```
var (x, y, z) = getCoordinates()
var [name, score] = ["Steve", 100]
const (first, second) = splitPair(value)
```

Both bracket styles behave identically — pick whichever you prefer. The right-hand side must be an array (or array-like value) with compatible contents; the exact number of names doesn't have to equal the array's length (trailing extra values are simply not bound to a name; a shorter array than the number of names may fail depending on how the destructuring is evaluated — check behavior directly for edge cases).

`const (a, b) = ...` makes the destructured names immutable the same way a plain `const` does.

---

## 5. Assignment and Compound Assignment Operators

Simple assignment:

```
level = level + 1
```

Compound assignment operators — each is shorthand for "take the current value, combine it, store the result":

| Operator | Meaning |
|---|---|
| `=` | Plain assignment |
| `+=` | Add |
| `-=` | Subtract |
| `*=` | Multiply |
| `/=` | Divide |
| `%=` | Modulo |
| `**=` | Exponentiate |
| `&=` | Bitwise AND |
| `\|=` | Bitwise OR |
| `^=` | Bitwise XOR |

```
level += 1
balance -= price
flags |= newFlag
```

Compound assignment works on any assignable target — a plain variable, an array element, or a map entry — not just simple names.

```
scores.set("Steve", scores.get("Steve") + 10)   // explicit form
inventory[3] += 1                                // compound form, if indexing assignment is supported for that target
```

Assigning to an undeclared name raises a runtime error ("Undefined variable '...'") — unlike some scripting languages, assignment does not implicitly declare a new variable; you must use `var`/`const`/`global` first.

---

## 6. How Scope Resolution Works

Reading a variable (`name`, `get(name)` in the interpreter) walks outward from the current scope to its parent, then that parent's parent, and so on, returning the first match found — the same chain `assign` uses to find where to write a value back, and the same chain that makes `const` reassignment protection and "undefined variable" errors work correctly no matter how deeply nested the read/write is.

```
var outer = 1

function demo():
    print(outer)   // finds 'outer' by walking up to the enclosing scope
```

---

## 7. Complete Example: Simple Counter

```
global totalBreaks = 0

on_block_break(player, block):
    totalBreaks += 1
    print("Total blocks broken this session: " + totalBreaks)
```

---

## 8. Jackpot Example: Player Session Stats With Destructuring and Constants

This example combines `const`, `global`, destructuring, and compound assignment into a small per-session stat tracker.

```
const MAX_COMBO = 10
const BASE_SCORE = 100

global activeSessions = {}

function startSession(player):
    activeSessions.set(player.getUniqueId(), {"combo": 0, "score": 0, "hits": 0})

function getSessionStats(player):
    var stats = activeSessions.get(player.getUniqueId())

    if stats == null:
        startSession(player)
        stats = activeSessions.get(player.getUniqueId())

    return stats

function registerHit(player):
    var stats = getSessionStats(player)

    var (combo, score, hits) = [stats.get("combo"), stats.get("score"), stats.get("hits")]

    combo += 1
    if combo > MAX_COMBO:
        combo = MAX_COMBO

    score += BASE_SCORE * combo
    hits += 1

    stats.set("combo", combo)
    stats.set("score", score)
    stats.set("hits", hits)

    return stats

function registerMiss(player):
    var stats = getSessionStats(player)
    stats.set("combo", 0)

on_damage(attacker, victim, damage, finalDamage, cause, damager, blockDamager, isCritical):
    if attacker != null and isPlayer(attacker):
        var stats = registerHit(attacker)
        attacker.sendActionBar("Combo: " + stats.get("combo") + " | Score: " + stats.get("score"))

function statsCommand(sender, command):
    var stats = getSessionStats(sender)
    sender.sendMessage("Score: " + stats.get("score") + " | Hits: " + stats.get("hits") + " | Best combo this session so far: " + stats.get("combo"))
    return true

registerSlashCommand("mystats", "Shows your combo session stats", "statsCommand")
setSlashCommandPlayerOnly("mystats", true)
```

Things to try:

```
/mystats
(deal damage to build a combo, then check /mystats again)
```

---

## 9. Important Notes and Limitations

- `const` protects the **name binding**, not the value's own mutability — a `const` array or map can still have its contents changed through its own methods (`.add()`, `.set()`, etc.); only reassigning the `const` name itself raises an error.
- `global` is scope-chain visibility within one script, not a cross-script sharing mechanism — don't confuse it with PlayerDataAPI's `setGlobalVar`/`getGlobalVar`, which is the actual way to share data between different loaded scripts.
- Assigning to a name that was never declared with `var`/`const`/`global` raises a runtime error rather than implicitly creating the variable — always declare before assigning.
- `const` requires an initializer at declaration time; `var` does not.
- Destructuring accepts either parenthesis or bracket grouping around the names, with identical behavior either way.

---

## 10. Reference

| Keyword / Syntax | Description |
|---|---|
| `var name = value` | Ordinary, reassignable local variable. Initializer optional. |
| `const name = value` | Immutable variable. Initializer required. Reassignment raises an error. |
| `global name = value` | Declares into the root scope, visible from nested scopes sharing that root. |
| `var (a, b) = array` / `var [a, b] = array` | Destructuring declaration (works with `const` too). |
| `=`, `+=`, `-=`, `*=`, `/=`, `%=`, `**=`, `&=`, `\|=`, `^=` | Assignment and compound assignment operators. |
