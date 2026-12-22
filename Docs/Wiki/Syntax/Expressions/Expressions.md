# Expressions

This page covers LTLang's string interpolation syntax (a feature not obviously documented anywhere else), function/method call syntax, `await`, and a quick operator precedence summary tying together the Operators, Conditions, and Collections pages.

«Platform: All hosts
API Type: Language Syntax
Source: `parser/Parser.kt` (`parseStringLiteral`, `parseEmbeddedExpression`, `primaryExpr`, `ternaryExpr` through `orExpr` precedence chain), `ast/Ast.kt` (`AwaitExpr`, `CallExpr`)»

---

## 1. String Interpolation

**Every string literal supports embedded expressions**, using either `%expression%` or `{expression}` syntax — no special string prefix is needed, this applies to ordinary string literals automatically.

```
var name = "Steve"
var level = 5

print("Hello, %name%! You are level %level%.")
print("Hello, {name}! You are level {level}.")
```

Both forms are fully equivalent; mix them or pick one style consistently, whichever you prefer.

### Escaping literal `%` and `{`/`}`

Because `%...%` and `{...}` are treated as interpolation markers, a literal `%` or brace character that isn't meant to start an expression needs to be escaped by doubling it:

```
print("50%% off today!")      // prints: 50% off today!
print("Use the {{brackets}} syntax")  // prints: Use the {brackets} syntax
```

**A single un-doubled `%` followed later by another `%` on the same line, with non-blank content between them, is always treated as an embedded expression** — this is the most common gotcha with this feature. For example, `"Save 10%! Limited time"` is fine (only one `%`), but `"Save 10%-20% off"` would try to parse `-20` (the text between the two `%` characters) as an expression. When in doubt, always double literal percent signs: `"Save 10%%-20%% off"`.

### What can go inside `%...%` / `{...}`

Any valid expression — not just a bare variable name:

```
print("Total: %price * quantity%")
print("Status: {isOnline(player) ? "Online" : "Offline"}")
print("Name: {player.getName().toUpperCase()}")
```

A malformed expression inside the markers raises a parse error at compile time ("Invalid placeholder expression '...'"), not a silent failure at runtime.

---

## 2. Function and Method Calls

### Positional and named arguments

```
greet("Steve")
greet(name = "Steve", greeting = "Welcome")
```

See the Functions page for the full rules on default parameters, variadic parameters, and named arguments.

### Method calls and chaining

```
player.getInventory().addItem(item("DIAMOND", 5))
```

### Safe method calls

```
var result = possiblyNullValue?.someMethod()
```

See the Collections page for the full behavior of `?.` (safe navigation).

---

## 3. await

`await` is an expression keyword (not a function) that blocks until an `LTFuture` value resolves, returning its result (or re-raising its error at the `await` point if the underlying operation failed).

```
var future = httpGetFuture("https://example.com/api")
var result = await future
print(result.get("status"))
```

`await` is documented more fully, with examples, on the SystemAPI page (where the primary future-returning function, `httpGetFuture`, lives).

---

## 4. Operator Precedence (Summary)

From loosest (evaluated last) to tightest (evaluated first), based on the parser's own recursive-descent chain:

1. Ternary (`?:`)
2. Null coalescing (`??`)
3. Logical OR (`or`)
4. Logical AND (`and`)
5. Equality / `is` / `is not` (`==`, `!=`, `is`, `is not`)
6. Comparison (`<`, `>`, `<=`, `>=`)
7. Range (`..`)
8. Additive (`+`, `-`)
9. Multiplicative (`*`, `/`, `%`, `//`)
10. Unary (`-`, `+`, `not`, `~`)
11. Postfix (calls, indexing, member access, `?.`)
12. Primary (literals, identifiers, parenthesized expressions, `new`, `lambda`, etc.)

This means, for example, `a + b .. c + d` evaluates the `+` expressions first, then builds the range from their results (since range sits looser than additive but tighter than comparison in the chain); and `a == b and c == d` evaluates each equality first, then combines with `and`. When precedence is ever unclear in a specific expression, parenthesize explicitly — it costs nothing and removes any ambiguity for whoever reads the script later.

```
var inRange = (score >= 50) and (score <= 100)   // parenthesized for clarity, though precedence alone would also work here
```

---

## 5. Complete Example: Interpolated Status Message

```
function sendStatusMessage(player):
    var health = player.getHealth()
    var maxHealth = player.getMaxHealth()
    var percent = round((health / maxHealth) * 100)

    player.sendMessage("Health: %health%/%maxHealth% (%percent%%%)")
```

---

## 6. Jackpot Example: Rich Interpolated Announcements

This example combines string interpolation (both styles), await for an async lookup, method chaining, and precedence-aware expressions into a small announcement system.

```
function formatPlayerStatus(player):
    var kills = getPlayerVar(player, "kills") ?? 0
    var deaths = getPlayerVar(player, "deaths") ?? 0
    var kd = deaths == 0 ? kills : (kills / deaths)

    return "{player.getName()} — Kills: %kills% | Deaths: %deaths% | K/D: {round(kd * 100) / 100}"

function statusCommand(sender, command):
    sender.sendMessage(formatPlayerStatus(sender))
    return true

registerSlashCommand("status", "Shows your formatted status", "statusCommand")
setSlashCommandPlayerOnly("status", true)

// ---------- async lookup with interpolated result ----------
function weatherCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /weather <city>")
        return false

    var city = command.getArgument(0)
    var future = httpGetFuture("https://api.example.com/weather?city=" + httpUrlEncode(city))
    var result = await future

    if not httpIsSuccessful(result):
        sender.sendMessage("Could not fetch weather for %city%.")
        return false

    var data = parseJSON(httpGetBody(result))
    sender.sendMessage("Weather in {city}: {data.get("description")}, {data.get("temperature")}%%C")
    return true

registerSlashCommand("weather", "Looks up weather with an async call", "weatherCommand")

// ---------- announcement builder using interpolation + escaped percent ----------
function announceDiscount(item, percentOff):
    broadcast("§6%item% is now %percentOff%%% off! Limited time only.")

function discountCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /discount <item> <percent>")
        return false

    announceDiscount(command.getArgument(0), command.getArgument(1))
    return true

registerSlashCommand("discount", "Announces a discount", "discountCommand")
setSlashCommandPermission("discount", "ltlang.admin")
```

Things to try:

```
/status
/weather London
/discount diamonds 20
```

---

## 7. Important Notes and Limitations

- String interpolation applies to **every** string literal automatically — there is no special "f-string"-like prefix needed, and no way to opt out of it for a literal string that happens to contain an unescaped `%` or `{`/`}` other than doubling those characters.
- A literal `%` sign in ordinary text (prices, percentages) is a common source of surprise parse errors or wrong output — always double it (`%%`) unless you specifically intend interpolation.
- Malformed expressions inside `%...%`/`{...}` are caught at **parse time** (when the script loads), not at runtime when the string is actually built — a script with a broken interpolation expression will fail to load at all, with a clear error pointing at the broken placeholder.
- `await` only works on `LTFuture` values; using it on anything else is a type error at the point of evaluation.
- When precedence is unclear, parenthesize — it's free and removes ambiguity regardless of whether you have the exact precedence table memorized.

---

## 8. Reference

| Syntax | Description |
|---|---|
| `"text %expr% more text"` | String interpolation, percent-delimited. |
| `"text {expr} more text"` | String interpolation, brace-delimited (identical behavior to `%...%`). |
| `%%` / `{{` / `}}` | Escaped literal `%` / `{` / `}` inside a string. |
| `await futureValue` | Blocks until an `LTFuture` resolves, returning its result. |
