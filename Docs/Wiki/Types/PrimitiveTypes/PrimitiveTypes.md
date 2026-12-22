# Primitive Types

LTLang's basic value types: numbers, strings, booleans, and `null`. This page covers how these are actually represented internally, since that representation explains several behaviors documented on other pages (why `5 == 5.0`, why whole-number arithmetic stays whole, etc.).

«Platform: All hosts
API Type: Core Value Types
Source: `runtime/Interpreter.kt` (`toLTValue`, `normalizeNumber`, `stringify`, `truthy`)»

---

## 1. Numbers

LTLang has exactly one conceptual "number" type at the script level, but two internal representations:

- **Whole numbers** are stored as 64-bit integers (`Long` internally).
- **Decimal numbers** are stored as 64-bit floating point (`Double` internally).

```
var wholeNumber = 42
var decimal = 42.5
```

Every number that enters the script runtime — from a literal, from a Bukkit value crossing into LTLang, or from arithmetic — is **normalized**: a native Java `Int`, `Short`, or `Byte` becomes a `Long`; a native `Float` becomes a `Double`. Scripts never see these smaller native types directly.

### Equality is by value, not by representation

```
print(5 == 5.0)    // true
```

This is consistent everywhere numbers are compared: `==`, `switch` case matching, map/set key lookups, and `type()` checks all treat `5` and `5.0` as equal in value, even though they're stored differently.

### Arithmetic keeps whole numbers whole

Arithmetic between two whole numbers produces a whole-number result, **unless the actual mathematical result has a fractional part**:

```
print(10 + 5)     // 15      (whole)
print(10 / 2)     // 5       (whole — exact division)
print(10 / 3)     // 3.3333333333333335   (decimal — inexact)
```

This is why StandardLibrary's math functions (`ceil`, `floor`, `trunc`) and similar functions return whole numbers when their result has no fractional part — the underlying rule is the same one described here.

---

## 2. Strings

Ordinary text values, written with double quotes. Every string literal supports interpolation (`%expr%` / `{expr}`) — see the Expressions page for the full detail, since this is a significant, easy-to-miss feature.

```
var name = "Steve"
var greeting = "Hello, %name%!"
```

Strings participate in `+` as concatenation whenever either operand is a string — see the Operators page for the exact rule.

### String-to-value conversion in other contexts

A plain string can sometimes stand in for something more structured — for example, `isFunction(value)` treats a string as callable (since a function can be referenced by name as a string in some APIs, like `registerSlashCommand("name", "description", "handlerFunctionName")`). Don't assume a string is "just text" everywhere; check what a given function expects.

---

## 3. Booleans

```
var isActive = true
var isBanned = false
```

Booleans participate directly in truthiness (a boolean's truthiness is simply itself) and in all logical/comparison operators — see the Conditions page for the complete truthiness table covering every type.

---

## 4. null

The absence of a value.

```
var empty = null

if empty == null:
    print("It's null.")
```

`null` is falsy (see Conditions), and `??` (null coalesce, see Operators) specifically checks for `null` rather than general falsiness — an important distinction from `or`.

Many LTLang functions return `null` to signal "nothing found" / "not set" / "no value" rather than raising an error — a pattern used consistently across almost every API in this wiki (`map.get(missingKey)`, `getPlayer(unknownName)`, `config.getString(missingKey)`, and so on).

---

## 5. Complete Example: Safe Numeric Input Handling

```
function parsePositiveNumber(input):
    if not isNumeric(input):
        return null

    var value = toNumber(input)

    if value <= 0:
        return null

    return value
```

---

## 6. Jackpot Example: A Small Type-Aware Calculator Command

This example combines number normalization behavior, string interpolation, truthiness, and `null` handling into a small calculator command that validates its input carefully.

```
function safeDivide(a, b):
    if b == 0:
        return null   // avoid a divide-by-zero error surfacing to the player

    return a / b

function calcCommand(sender, command):
    if command.arguments.size() < 3:
        sender.sendMessage("Usage: /calc <a> <op> <b>")
        return false

    var aInput = command.getArgument(0)
    var op = command.getArgument(1)
    var bInput = command.getArgument(2)

    if not isNumeric(aInput) or not isNumeric(bInput):
        sender.sendMessage("Both values must be numbers.")
        return false

    var a = toNumber(aInput)
    var b = toNumber(bInput)
    var result = null

    switch op:
        case "+" => result = a + b
        case "-" => result = a - b
        case "*" => result = a * b
        case "/" => result = safeDivide(a, b)
        default:
            sender.sendMessage("Unknown operator: " + op + " (use +, -, *, /)")
            return false

    if result == null:
        sender.sendMessage("Cannot divide by zero.")
        return false

    sender.sendMessage("%a% %op% %b% = {result}")

    if result == a + b and a == 5 and b == 5.0:
        sender.sendMessage("(Note: 5 and 5.0 are treated as equal values in LTLang.)")

    return true

registerSlashCommand("calc", "A simple calculator", "calcCommand")
```

Things to try:

```
/calc 10 + 5
/calc 10 / 3
/calc 10 / 0
/calc five + 5
```

---

## 7. Important Notes and Limitations

- There is effectively one "number" type conceptually, but two representations internally (whole vs. decimal) — arithmetic results shift between them automatically based on whether the mathematical result is exact.
- Equality between numbers is always by value — `5`, `5.0`, and any other representation of the same numeric value compare equal everywhere in the language.
- `null` is the universal "nothing here" signal across almost every API — check for it explicitly rather than assuming a function always returns a usable value.
- `??` checks specifically for `null`; truthiness-based operators (`or`, `if`, `while`) treat `0`, `""`, and empty collections as falsy too — these are genuinely different checks (see Operators and Conditions).

---

## 8. Reference

| Type | Example | Notes |
|---|---|---|
| Whole number | `42`, `-7` | Stored as a 64-bit integer; stays whole through exact arithmetic. |
| Decimal number | `42.5`, `3.14` | Stored as a 64-bit float; any inexact arithmetic result becomes this. |
| String | `"hello"` | Supports `%expr%`/`{expr}` interpolation automatically. |
| Boolean | `true`, `false` | Participates directly in truthiness. |
| `null` | `null` | The universal "no value" signal; falsy; specifically checked by `??`. |
