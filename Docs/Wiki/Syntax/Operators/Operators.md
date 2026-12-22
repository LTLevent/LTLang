# Operators

LTLang's arithmetic, comparison, logical, membership, type-check, null-coalescing, and bitwise operators, plus how `+` handles strings and how numeric types behave.

«Platform: All hosts
API Type: Language Syntax
Source: `ast/Ast.kt` (`BinaryOp`, `UnaryOp`), `lexer/Lexer.kt` (operator tokens, keyword table), `parser/Parser.kt` (operator precedence parsing), `interpreter` (`binaryAdd`, `numOp`, `truthy`)»

---

## 1. Arithmetic

| Operator | Meaning |
|---|---|
| `+` | Addition — **or string concatenation** (see below) |
| `-` | Subtraction |
| `*` | Multiplication |
| `/` | Division |
| `%` | Modulo |
| `//` | Floor division (divide, then round down) |
| `**` | Exponentiation |

```
print(2 + 3)      // 5
print(7 // 2)      // 3
print(2 ** 10)     // 1024
```

### `+` and strings

**If either operand of `+` is a string, the result is string concatenation** — the other operand is automatically converted to its string form, no explicit cast needed:

```
print("Score: " + 100)        // "Score: 100"
print(100 + " points")        // "100 points"
print("A" + "B")              // "AB"
```

This means `+` behaves differently depending on operand types — be careful with expressions mixing numbers and strings where you actually meant numeric addition (for example, `"5" + 3` concatenates to `"53"`, it does not add to `8`; convert with `toNumber("5")` first if you want arithmetic).

### Whole numbers stay whole numbers

Arithmetic between two whole numbers (integers) that produces a whole-number result stays a whole number; any fractional result becomes a decimal:

```
print(10 / 2)    // 5    (whole number)
print(10 / 3)    // 3.3333333333333335   (decimal)
print(10 // 3)   // 3    (floor division, whole number)
```

---

## 2. Comparison

| Operator | Meaning |
|---|---|
| `==` | Equal |
| `!=` | Not equal |
| `<` / `>` | Less than / greater than |
| `<=` / `>=` | Less than or equal / greater than or equal |

Numbers are compared **by value**, regardless of whether they're stored as whole numbers or decimals:

```
print(5 == 5.0)   // true
```

---

## 3. Logical

LTLang uses **word-form** logical operators, not symbolic ones (there is no `&&`, `||`, or `!`):

| Operator | Meaning |
|---|---|
| `and` | Logical AND |
| `or` | Logical OR |
| `not` | Logical NOT |

```
if isOnline(player) and hasPermission(player, "vip"):
    print("Online VIP")

if not hasPermission(player, "admin"):
    print("Not an admin")
```

`and`/`or` operate on truthiness (see the Conditions page for the full truthiness table) and short-circuit the same way most languages' logical operators do — the right operand isn't evaluated if the left already determines the result.

---

## 4. Null Coalescing

### ?? — Null Coalesce

Returns the left operand if it is not `null`, otherwise the right operand.

```
var name = possiblyNullName ?? "Unknown"
```

**`??` checks specifically for `null`, not general truthiness** — this is an important distinction from using `or` for the same purpose:

```
var a = 0 ?? 99     // 0  (0 is not null, so the left side is kept)
var b = 0 or 99      // 99 (0 is falsy, so `or` falls through to the right side)
```

If you want "use this value unless it's `null`," use `??`. If you want "use this value unless it's falsy" (`null`, `0`, `false`, `""`, or an empty collection), `or` is the one that does that — these are genuinely different operators with different results for falsy-but-not-null values like `0`, `false`, or `""`.

---

## 5. Membership and Type Checking

### in / not in

Checks whether a value appears in an array, string (substring), set, or map (key membership).

```
if "admin" in playerRoles:
    print("Has admin role.")

if "a" in "banana":
    print("Contains the letter a.")

if not "banned" in playerTags:
    print("Not banned.")
```

### is / is not

Checks a value's runtime type against a type name.

```
if value is Number:
    print("It's a number.")

if value is not String:
    print("Not a string.")
```

(For the equivalent as ordinary boolean-returning functions rather than operators, see StandardLibrary's `isNumber`/`isString`/etc. — both approaches exist in the language.)

---

## 6. Bitwise

| Operator | Meaning |
|---|---|
| `&` | Bitwise AND |
| `\|` | Bitwise OR |
| `^` | Bitwise XOR |
| `<<` | Shift left |
| `>>` | Shift right |
| `~` | Bitwise NOT (unary) |

```
var flags = 0b0101
flags = flags | 0b0010
print(flags & 0b0010 != 0)   // true — flag is set
```

Bitwise operators work on the integer representation of a number; using them on a decimal value truncates it to an integer first.

---

## 7. Unary Operators

| Operator | Meaning |
|---|---|
| `-value` | Numeric negation |
| `+value` | Unary plus (numeric identity — rarely needed, included for symmetry) |
| `not value` | Logical NOT |
| `~value` | Bitwise NOT |

```
var negative = -5
var isNotAdmin = not hasPermission(player, "admin")
```

---

## 8. Complete Example: Permission and Balance Check

```
function canAfford(player, item, price):
    var hasFunds = hasBalance(player, price)
    var hasAccess = hasPermission(player, "shop." + item) or hasPermission(player, "shop.*")

    return hasFunds and hasAccess
```

---

## 9. Jackpot Example: Flags, Coalescing, and Type-Safe Parsing

This example combines bitwise flags, null coalescing vs. `or`, `in`/`is` checks, and string concatenation rules into a small permission-flags and input-parsing system.

```
// ---------- bitwise permission flags ----------
const FLAG_BUILD = 1       // 0b0001
const FLAG_BREAK = 2       // 0b0010
const FLAG_INTERACT = 4    // 0b0100
const FLAG_ADMIN = 8       // 0b1000

var playerFlags = {}

function grantFlag(player, flag):
    var current = playerFlags.get(player.getUniqueId()) ?? 0
    playerFlags.set(player.getUniqueId(), current | flag)

function hasFlag(player, flag):
    var current = playerFlags.get(player.getUniqueId()) ?? 0
    return (current & flag) != 0

function revokeFlag(player, flag):
    var current = playerFlags.get(player.getUniqueId()) ?? 0
    playerFlags.set(player.getUniqueId(), current & (~flag))

// ---------- /grant ----------
function grantCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /grant <player> <build|break|interact|admin>")
        return false

    var targetName = command.getArgument(0)
    var flagName = command.getArgument(1).toLowerCase()
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    var flag = switch flagName:
        case "build" => FLAG_BUILD
        case "break" => FLAG_BREAK
        case "interact" => FLAG_INTERACT
        case "admin" => FLAG_ADMIN
        default => 0

    if flag == 0:
        sender.sendMessage("Unknown flag: " + flagName)
        return false

    grantFlag(target, flag)
    sender.sendMessage("Granted " + flagName + " to " + targetName)
    return true

registerSlashCommand("grant", "Grants a permission flag", "grantCommand")
setSlashCommandPermission("grant", "ltlang.admin")

// ---------- demonstrating ?? vs or with real falsy-but-meaningful values ----------
function getDiscountPercent(player):
    var stored = getPlayerVar(player, "discountPercent")

    // Using ?? here matters: a player with an explicit 0% discount should see 0, not a fallback default
    var discount = stored ?? 10   // defaults to 10% only if never set (null), preserves an intentional 0

    return discount

// ---------- membership and type checks on parsed input ----------
function parseAmount(input):
    if not isNumeric(input):
        return null

    var amount = toNumber(input)

    if amount is not Number:
        return null

    return amount

function allowedWords():
    return ["diamond", "emerald", "iron", "gold"]

function buyCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /buy <item> <amount>")
        return false

    var itemName = command.getArgument(0).toLowerCase()
    var amountInput = command.getArgument(1)

    if not (itemName in allowedWords()):
        sender.sendMessage(itemName + " is not sold here.")
        return false

    var amount = parseAmount(amountInput)

    if amount == null:
        sender.sendMessage("'" + amountInput + "' is not a valid amount.")
        return false

    sender.sendMessage("Buying " + amount + " " + itemName + "(s)")
    return true

registerSlashCommand("buy", "Buys items with validated input", "buyCommand")
setSlashCommandPlayerOnly("buy", true)
```

Things to try:

```
/grant Steve build
/buy diamond 5
/buy diamond abc    (rejected: not a valid amount)
/buy netherite 5    (rejected: not sold here)
```

---

## 10. Important Notes and Limitations

- **`+` concatenates to a string whenever either side is a string** — `"5" + 3` is `"53"`, not `8`. Convert with `toNumber(...)` first if you want numeric addition on a string-typed value.
- **`??` and `or` are not interchangeable** — `??` only falls through on `null`; `or` falls through on anything falsy (`null`, `0`, `false`, `""`, empty collections). Using `or` for a default when `0` or `false` is a legitimate stored value will incorrectly replace it with your fallback — use `??` in that case.
- LTLang uses word-form logical operators (`and`, `or`, `not`) exclusively — there is no `&&`, `||`, or `!` symbolic form.
- Numbers compare equal by value across whole-number/decimal representation (`5 == 5.0` is `true`), consistent with how equality works throughout the rest of the language (map/set membership, `switch` case matching, etc.).
- Bitwise operators truncate decimal operands to integers first — don't expect fractional precision to survive a bitwise operation.

---

## 11. Reference

| Category | Operators |
|---|---|
| Arithmetic | `+` (also string concat), `-`, `*`, `/`, `%`, `//`, `**` |
| Comparison | `==`, `!=`, `<`, `>`, `<=`, `>=` |
| Logical | `and`, `or`, `not` |
| Null coalescing | `??` |
| Membership / type | `in`, `not in`, `is`, `is not` |
| Bitwise | `&`, `\|`, `^`, `<<`, `>>`, `~` |
