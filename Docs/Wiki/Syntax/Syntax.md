# Syntax

LTLang is a Python-indentation-style scripting language (colons + indented blocks, no braces) built specifically for writing Minecraft server automation scripts. This page is the index into the language's core syntax; each linked page covers one area in full depth, with real grammar details pulled directly from the lexer and parser.

«Platform: All hosts
API Type: Language Overview
Source: `lexer/Lexer.kt`, `parser/Parser.kt`, `ast/Ast.kt`»

---

## 1. A Taste of the Syntax

```
import nothing_needed_for_builtins

const MAX_LEVEL = 100
global totalJoins = 0

class Player:
    var name
    var level = 1

    function constructor(name):
        this.name = name

    function levelUp():
        if this.level < MAX_LEVEL:
            this.level += 1
            print("{this.name} leveled up to {this.level}!")

on_join(player, joinMessage):
    totalJoins += 1
    player.sendMessage("Welcome! You are join #%totalJoins%.")

function greetAllCommand(sender, command):
    for onlinePlayer in getOnlinePlayers():
        onlinePlayer.sendMessage("Hello from " + sender.getName() + "!")

registerSlashCommand("greetall", "Greets everyone online", "greetAllCommand")
```

---

## 2. Pages in This Section

| Page | Covers |
|---|---|
| Variables | `var`, `const`, `global`, destructuring, assignment operators |
| Functions | `function` declarations, lambdas, default/variadic/typed parameters, named arguments |
| Conditions | `if`/`elseif`/`else`, `switch`, ternary expressions, truthiness rules |
| Loops | `while`, `for...in`, `break`/`continue`, the execution step/time/recursion limits |
| Operators | Arithmetic, comparison, logical, bitwise, `??`, `in`/`is`, and how `+` handles strings |
| Collections | Array/map/set/tuple literals, the `{}` map-vs-set ambiguity, slicing, spread, ranges, `?.` |
| Classes | `class`, `extends`, `implements`, `abstract`, `static`, visibility, constructors |
| Expressions | String interpolation (`%expr%`/`{expr}`), `await`, call syntax, operator precedence |

---

## 3. Other Syntax Worth Knowing (Covered Elsewhere)

A handful of real, useful syntax constructs are documented on other pages because they're tightly coupled to the feature they support, rather than being general-purpose syntax:

| Construct | Documented On |
|---|---|
| `on_event_name(...) priority=... ignoreCancelled=... alias=...` (event handler modifiers) | EventAPI |
| `try: ... catch(e): ... finally: ...` | (see below) |
| `pass` (no-op statement) | (see below) |
| `import module_name` | (see below) |
| `async function name(...):` | (see below) |
| `assert condition, "message"` | (see below) |
| `enum Name: A, B, C` | (see below) |
| `delete target` | (see below) |

### try / catch / finally

```
try:
    riskyOperation()
catch(error):
    print("Something went wrong: " + error)
finally:
    cleanup()
```

At least one of `catch` or `finally` is required after a `try` block — a bare `try:` with neither raises a parse error. The catch parameter can be written with or without parentheses (`catch(error):` or `catch error:`).

### pass

A no-op placeholder statement, useful where a block is syntactically required but there's genuinely nothing to do yet:

```
on_weather_change(player):
    pass   // not implemented yet
```

### import

```
import some_module
```

Imports another script/module by name. Exact resolution (file-based, by script name, etc.) depends on how your project organizes multiple script files — check your project's own script-loading conventions.

### async function

```
async function fetchData(url):
    var future = httpGetFuture(url)
    return await future
```

Declares a function intended to be used with `await`-based flows, parallel to `function`'s ordinary declaration syntax.

### assert

```
assert amount > 0, "Amount must be positive"
```

Raises a runtime error with the given message (or a default "Assertion failed" message if omitted) if the condition is falsy.

### enum

```
enum Difficulty: EASY, NORMAL, HARD
```

Declares a set of named constant values, accessible as `Difficulty.EASY`, `Difficulty.NORMAL`, etc.

### delete

```
delete someMap["key"]
```

Removes an entry/element from an indexable target — a syntax-level alternative to calling a collection's own `.remove()`/`.delete()`-style method, depending on the target type.

---

## 4. Where to Go Next

If you're new to LTLang, start with Variables and Conditions, then Functions and Loops — these four cover the everyday core of writing any script. Collections and Operators fill in the data-manipulation details you'll need almost immediately after. Classes and the "other syntax" table above are for more structured, larger scripts.
