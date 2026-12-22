# Conditions

LTLang has `if`/`elseif`/`else`, a `switch` statement, and a ternary conditional expression. This page also covers truthiness rules, since they determine what counts as "true" in every one of these constructs.

«Platform: All hosts
API Type: Language Syntax
Source: `parser/Parser.kt` (`ifStmt`, `switchStmt`, `ternaryExpr`), `ast/Ast.kt` (`IfStmt`, `IfBranch`, `SwitchStmt`, `CaseBranch`, `TernaryExpr`), `interpreter` truthiness (`truthy(value)`)»

---

## 1. Truthiness

Every condition below (`if`, `switch` case matching uses equality rather than truthiness, ternary, `while`, logical `and`/`or`) ultimately uses the same truthiness rule for non-boolean values:

| Value | Truthy? |
|---|---|
| `null` | `false` |
| `true` / `false` | itself |
| Any number | `false` only if exactly `0` (or `0.0`); every other number (including negative numbers) is truthy |
| String | `false` only if empty (`""`) |
| Array / Map / Set / Tuple | `false` only if empty |
| Anything else (objects, functions, etc.) | `true` |

```
if "":
    print("never printed — empty string is falsy")

if 0:
    print("never printed — zero is falsy")

if []:
    print("never printed — empty array is falsy")

if "hello":
    print("printed — non-empty string is truthy")
```

---

## 2. if / elseif / else

```
if condition1:
    doA()
elseif condition2:
    doB()
else:
    doC()
```

**The keyword is `elseif`, one word** — not `else if` (two words) as some other languages use. Any number of `elseif` branches are allowed, and `else` is optional.

```
function describeLevel(level):
    if level < 10:
        return "Novice"
    elseif level < 30:
        return "Apprentice"
    elseif level < 60:
        return "Expert"
    else:
        return "Master"
```

---

## 3. Ternary Expression

```
condition ? thenValue : elseValue
```

```
var status = isOnline(player) ? "Online" : "Offline"
var message = (score > 100) ? "Great job!" : "Keep trying!"
```

Ternaries can be nested (the parser is right-associative for the `then`/`else` branches), though deeply nested ternaries hurt readability — prefer `if`/`elseif`/`else` once nesting gets more than one level deep.

---

## 4. switch Statement

```
switch value:
    case 1:
        print("one")
    case 2:
        print("two")
    default:
        print("something else")
```

Case bodies can also use the `=>` arrow form for a single expression statement, instead of an indented block:

```
switch command.getArgument(0):
    case "start" => startGame()
    case "stop" => stopGame()
    default => print("Unknown action")
```

- `case` values are matched by **value equality** (the same rule numbers follow elsewhere in LTLang — `5` matches `5.0`), not by truthiness.
- `default` is optional, and if present, does not need to be the last case (though putting it last is conventional and most readable).
- There is no automatic fallthrough between cases — each `case`'s body runs independently; there's no `break` needed and no way to intentionally fall through to the next case's body.

```
function handleAction(action):
    switch action:
        case "attack" => print("Attacking!")
        case "defend" => print("Defending!")
        case "flee":
            print("Fleeing...")
            player.sendMessage("You ran away!")
        default:
            print("Unknown action: " + action)
```

---

## 5. Complete Example: Difficulty-Based Damage Scaling

```
function getDifficultyMultiplier(difficulty):
    switch difficulty:
        case "easy" => 0.5
        case "normal" => 1.0
        case "hard" => 1.5
        case "nightmare" => 2.0
        default => 1.0

function applyScaledDamage(entity, baseDamage, difficulty):
    var multiplier = getDifficultyMultiplier(difficulty)
    var finalDamage = baseDamage * multiplier
    print("Dealing " + finalDamage + " damage (base " + baseDamage + " x" + multiplier + ")")
```

---

## 6. Jackpot Example: Command Router With Mixed Conditionals

This example combines `switch` for routing, `elseif` chains for validation, truthiness checks, and ternary expressions for compact formatting.

```
function shopCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /shop <buy|sell|list> [item]")
        return false

    var action = command.getArgument(0).toLowerCase()

    switch action:
        case "list":
            return listItems(sender)
        case "buy":
            if command.arguments.size() < 2:
                sender.sendMessage("Usage: /shop buy <item>")
                return false
            return buyItem(sender, command.getArgument(1))
        case "sell":
            if command.arguments.size() < 2:
                sender.sendMessage("Usage: /shop sell <item>")
                return false
            return sellItem(sender, command.getArgument(1))
        default:
            sender.sendMessage("Unknown action: " + action)
            return false

function listItems(sender):
    var items = ["diamond", "emerald", "iron"]

    if items.size() == 0:
        sender.sendMessage("The shop is empty.")
        return true

    sender.sendMessage("Available items: " + join(items, ", "))
    return true

function buyItem(sender, itemName):
    var prices = {"diamond": 250, "emerald": 100, "iron": 20}

    if not prices.has(itemName):
        sender.sendMessage("Unknown item: " + itemName)
        return false

    var price = prices.get(itemName)
    var affordable = hasBalance(sender, price)

    sender.sendMessage(affordable ? ("Buying " + itemName + " for " + price) : ("You can't afford " + itemName))

    if not affordable:
        return false

    withdrawBalance(sender, price)
    sender.getInventory().addItem(itemName.toUpperCase())
    return true

function sellItem(sender, itemName):
    var sellPrices = {"diamond": 200, "emerald": 80, "iron": 10}

    if not sellPrices.has(itemName):
        sender.sendMessage("The shop doesn't buy " + itemName)
        return false

    var held = sender.getInventory().getItemInMainHand()
    var hasItem = held != null and not held.isEmpty() and held.getType() == itemName.toUpperCase()

    if not hasItem:
        sender.sendMessage("You need to hold a " + itemName + " to sell it.")
        return false

    depositBalance(sender, sellPrices.get(itemName))
    sender.sendMessage("Sold " + itemName + " for " + sellPrices.get(itemName))
    return true

registerSlashCommand("shop", "Buy, sell, or list shop items", "shopCommand")
setSlashCommandPlayerOnly("shop", true)
```

Things to try:

```
/shop list
/shop buy diamond
/shop sell iron
```

---

## 7. Important Notes and Limitations

- `elseif` is one word — writing `else if` (two words) will not parse the way you expect (the parser specifically looks for the single `elseif` token).
- `switch` case matching is value equality, not truthiness — `case 0:` only matches the literal value `0`, it does not mean "falsy".
- There is no fallthrough between `switch` cases — each case's body is independent; don't expect C-style fallthrough behavior.
- Truthiness treats `0`, `""`, and empty collections as falsy, and everything else (including negative numbers, whitespace-only strings, and non-empty collections of any size) as truthy — a common mistake is assuming a whitespace-only string is falsy; it is not (only a **completely** empty string is).
- The ternary operator's `?`/`:` syntax can visually collide with map literal syntax or type annotations in complex expressions — wrap the condition in parentheses if precedence ever looks ambiguous in your own code.

---

## 8. Reference

| Syntax | Description |
|---|---|
| `if cond: ... elseif cond: ... else: ...` | Conditional branching. `elseif` is one word. |
| `cond ? thenValue : elseValue` | Ternary conditional expression. |
| `switch value: case v: ... default: ...` | Multi-branch dispatch by value equality. Case bodies can use `:`+block or `=> expr`. |
