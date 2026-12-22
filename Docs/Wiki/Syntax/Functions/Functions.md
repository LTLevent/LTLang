# Functions

LTLang has named function declarations, anonymous lambda expressions, default parameter values, variadic (rest) parameters, optional type annotations, and named arguments at call sites.

«Platform: All hosts
API Type: Language Syntax
Source: `parser/Parser.kt` (`functionDecl`, `parseParamList`, lambda parsing in `primaryExpr`), `ast/Ast.kt` (`FunctionDeclStmt`, `Param`, `LambdaExpr`, `ReturnStmt`)»

---

## 1. Declaring a Function

```
function greet(name):
    print("Hello, " + name + "!")

greet("Steve")
```

A function body is an indented block (Python-style indentation, not braces).

### Return values

```
function add(a, b):
    return a + b

var total = add(2, 3)
```

A `return` with no value returns `null`. A function with no `return` statement at all also returns `null` when it finishes.

---

## 2. Parameters

### Default values

```
function greet(name, greeting = "Hello"):
    print(greeting + ", " + name + "!")

greet("Steve")              // "Hello, Steve!"
greet("Steve", "Welcome")   // "Welcome, Steve!"
```

**Once one parameter has a default value, every parameter after it must also have one** (except a trailing vararg parameter, which is exempt from this rule) — this is enforced at parse time: `function f(a, b = 1, c):` raises a parse error ("Parameter 'c' must have a default value, since a previous parameter does").

### Variadic (rest) parameters

A parameter prefixed with `*` or `...` collects any number of extra positional arguments into one parameter:

```
function sum(*numbers):
    var total = 0
    for n in numbers:
        total += n
    return total

print(sum(1, 2, 3, 4))   // 10
```

Both `*numbers` and `...numbers` are accepted and behave the same way. **A variadic parameter must be the last parameter** — this is enforced at parse time ("A variadic parameter must be the last parameter").

### Type annotations

A parameter can optionally be annotated with a type name:

```
function damage(target: Player, amount: Number):
    print("Dealing " + amount + " damage to " + target.getName())
```

### Return type annotation

A function's own return type can optionally be declared after `->`, before the colon:

```
function double(n) -> Number:
    return n * 2
```

Type annotations (on parameters and return types) are part of the syntax the parser accepts; check your specific LTLang build/version for how strictly they're enforced versus treated as documentation-only hints.

---

## 3. Calling Functions

### Positional arguments

```
greet("Steve", "Welcome")
```

### Named arguments

An argument can be passed by name at the call site, matching it to a parameter regardless of position:

```
greet(greeting = "Welcome", name = "Steve")
```

Named and positional arguments can be mixed in a single call.

---

## 4. Lambdas (Anonymous Functions)

Two forms are available:

### Expression form (`=>`)

```
var double = lambda(n) => n * 2
print(double(5))   // 10
```

### Block form (`:`)

```
var greetLambda = lambda(name):
    var message = "Hello, " + name
    return message

print(greetLambda("Steve"))
```

Lambdas support the same parameter features as named functions — default values, variadic parameters, type annotations — since both use the same parameter-list parser.

```
var sum = lambda(*numbers):
    var total = 0
    for n in numbers:
        total += n
    return total
```

Lambdas are commonly passed to StandardLibrary's functional helpers (`map`, `filter`, `reduce`, `sort`, etc.):

```
var doubled = map([1, 2, 3], lambda(n) => n * 2)
var evens = filter([1, 2, 3, 4], lambda(n) => n % 2 == 0)
```

A **named function** can also be passed by its name as a string to anything expecting a callback (such as `delay`, `runAt`, `httpGetAsync`) — you don't need a lambda for that case.

---

## 5. Complete Example: A Small Utility Function

```
function formatPlayerInfo(player, showUuid = false):
    var info = player.getName() + " (Level " + getPlayerVar(player, "level") + 1 + ")"

    if showUuid:
        info = info + " [" + player.getUniqueId() + "]"

    return info

function infoCommand(sender, command):
    sender.sendMessage(formatPlayerInfo(sender, true))

registerSlashCommand("myinfo", "Shows your info", "infoCommand")
```

---

## 6. Jackpot Example: A Small Function-Based Event Pipeline

This example combines named functions, default parameters, variadic parameters, lambdas, and named arguments into a small reusable validation/processing pipeline.

```
// ---------- validation helpers (lambdas stored in variables) ----------
var isPositive = lambda(n) => n > 0
var isValidName = lambda(name) => not isBlank(name) and len(name) <= 16

// ---------- a function using default + variadic params ----------
function logEvent(category, message, severity = "info", *tags):
    var line = "[" + severity.toUpperCase() + "] " + category + ": " + message

    if tags.size() > 0:
        line = line + " (" + join(tags, ", ") + ")"

    print(line)
    return line

// ---------- a function taking other functions as arguments ----------
function validateAndProcess(value, validator, onValid, onInvalid = null):
    if validator(value):
        return onValid(value)

    if onInvalid != null:
        return onInvalid(value)

    return null

// ---------- named-argument call demonstrating flexible ordering ----------
function createPlayerRecord(name, level = 1, balance = 0.0):
    return {"name": name, "level": level, "balance": balance}

function registerCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /register <name>")
        return false

    var inputName = command.getArgument(0)

    var result = validateAndProcess(
        inputName,
        isValidName,
        lambda(name):
            logEvent("registration", "Valid name accepted", "info", "player", "register")
            return createPlayerRecord(name = name, balance = 100.0)
        ,
        lambda(name):
            logEvent("registration", "Invalid name rejected", "warn", "player", "register")
            return null
    )

    if result == null:
        sender.sendMessage("Invalid name: " + inputName)
        return false

    sender.sendMessage("Registered: " + result.get("name") + " (balance: " + result.get("balance") + ")")
    return true

registerSlashCommand("register", "Registers a validated player record", "registerCommand")

// ---------- combining it all with StandardLibrary's functional helpers ----------
function summarizeScores(scores):
    var positiveScores = filter(scores, isPositive)
    var doubled = map(positiveScores, lambda(n) => n * 2)
    var total = reduce(doubled, lambda(acc, n) => acc + n, 0)

    logEvent("scoring", "Summarized " + scores.size() + " scores", "info", "summary")
    return total

function scoreTestCommand(sender, command):
    var result = summarizeScores([10, -5, 20, -3, 15])
    sender.sendMessage("Summary result: " + result)

registerSlashCommand("scoretest", "Tests the scoring pipeline", "scoreTestCommand")
```

Things to try:

```
/register Steve
/register ""           (rejected: blank name)
/scoretest
```

---

## 7. Important Notes and Limitations

- Once a parameter has a default value, every later parameter (except a trailing variadic one) must also have a default — enforced as a parse error, not something you discover only at call time.
- A variadic parameter (`*name` or `...name`) must be the last parameter in the list — a parse error otherwise.
- Function bodies use Python-style indentation (`INDENT`/`DEDENT` tokens from consistent indentation), not explicit braces or `end` keywords — inconsistent indentation inside a block will cause a parse error.
- Both `lambda(params) => expr` and `lambda(params): <block>` are valid; the arrow form implicitly wraps the expression in a `return`, so you don't write `return` yourself in that form.
- A function with no explicit `return` returns `null` — there is no implicit "last expression is the return value" behavior the way some other scripting languages work.
- Type annotations on parameters and return types are accepted by the parser; treat exact runtime enforcement as something to verify directly rather than assume strictly type-checked, since the annotation's enforcement depends on the interpreter's own type-checking behavior.

---

## 8. Reference

| Syntax | Description |
|---|---|
| `function name(params) -> ReturnType:` | Named function declaration, with optional return type. |
| `return value` / `return` | Returns a value, or `null` if omitted. |
| `name = default` (in a parameter list) | Default parameter value. |
| `*name` / `...name` (in a parameter list) | Variadic (rest) parameter — must be last. |
| `name: TypeName` (in a parameter list) | Type-annotated parameter. |
| `lambda(params) => expr` | Expression-form lambda. |
| `lambda(params): <block>` | Block-form lambda. |
| `func(argName = value, ...)` | Named arguments at a call site, mixable with positional arguments. |
