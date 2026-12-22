# Scopes

How variable lookup, assignment, and `const` protection actually work under the hood — a simple parent-chained scope structure that explains the behavior documented on the Variables page.

«Platform: All hosts
API Type: Runtime Internals
Source: `runtime/Scope.kt` (class `Scope`)»

---

## 1. The Scope Chain

A `Scope` is a simple name-to-value map with an optional link to a parent scope:

```kotlin
class Scope(val parent: Scope? = null) {
    private val values = HashMap<String, Any?>()
    private val constants = HashSet<String>()
    // ...
}
```

Every block, function call, and loop body that introduces new local variables creates a **child scope** linking back to its enclosing scope. Reading or assigning a variable walks from the current scope outward through parents until a match is found (or none is, which raises an error).

```
var outer = "I'm in the outer scope"

function demo():
    // this function body runs in a child scope
    print(outer)   // found by walking up to the outer scope
```

---

## 2. define vs. defineConst

| Scope Method | Effect |
|---|---|
| `define(name, value)` | Declares/overwrites a name as an ordinary (mutable) variable — used by `var`. |
| `defineConst(name, value)` | Declares a name and marks it immutable — used by `const`. |

Calling `define` on a name that was previously `defineConst`'d in the **same** scope removes its const-protection (the implementation clears the name from the constants set when `define` is called) — but this only matters if you redeclare the exact same name with `var` after it was declared `const` in the same scope, which is unusual and not something normal scripts do deliberately.

---

## 3. get, has, assign — How Lookup Actually Works

### get(name)

Walks from the current scope outward through each `parent` link, returning the first scope's stored value for that name. If no scope in the chain has the name, raises `RuntimeError("Undefined variable 'name'")`.

### has(name)

Same walk, but only checks for presence — returns `true`/`false`, never raises.

### assign(name, value)

Walks the same chain looking for which scope **already has** the name declared, then writes the new value there. If that scope marked the name as a constant, raises `RuntimeError("Cannot reassign const 'name'")` instead of writing. If no scope in the chain has the name at all, raises `RuntimeError("Undefined variable 'name'")` — **assignment never creates a new variable**, it only updates an existing declaration found somewhere in the chain.

This is precisely why, as the Variables page states, assigning to a name that was never declared with `var`/`const`/`global` raises an error rather than silently creating a new variable — `assign` specifically requires finding an existing declaration to write to.

---

## 4. root() — What global Actually Does

```kotlin
fun root(): Scope {
    var scope = this
    while (scope.parent != null) scope = scope.parent!!
    return scope
}
```

`global name = value` (Variables page) calls `scope.root().define(name, value)` — walking all the way up the parent chain to the outermost scope and declaring the variable there, rather than in whatever local scope the `global` statement happens to be written in. This is why a `global` declared deep inside a nested function body is still visible from completely different parts of the same script that share that same root scope.

---

## 5. child() — Creating Nested Scopes

```kotlin
fun child(): Scope = Scope(this)
```

Every construct that introduces its own local variable bindings (a function call, typically a loop body or block, depending on how the interpreter structures execution) creates a child scope this way, linking back to wherever it was created from.

---

## 6. Complete Example: Demonstrating the Chain

```
var topLevel = "top"

function outer():
    var middle = "middle"

    function inner():
        var innermost = "innermost"
        print(topLevel)    // found by walking: inner -> outer -> top-level scope
        print(middle)      // found by walking: inner -> outer scope
        print(innermost)   // found immediately in inner's own scope

    inner()

outer()
```

---

## 7. Jackpot Example: Scope-Aware Counter Utilities

This example demonstrates the practical difference between a plain local `var`, a `global`, and PlayerDataAPI's cross-script variable store, all side by side.

```
// ---------- plain local var: only visible within this function's own call ----------
function countThisCallOnly():
    var localCount = 0
    localCount += 1
    return localCount   // always returns 1 — localCount doesn't persist between calls

// ---------- global: persists across calls, visible to this whole script's scope chain ----------
global scriptWideCounter = 0

function incrementScriptCounter():
    scriptWideCounter += 1
    return scriptWideCounter

// ---------- setGlobalVar: persists across calls AND across different script files ----------
function incrementCrossScriptCounter():
    var current = getGlobalVar("crossScriptCounter") ?? 0
    current += 1
    setGlobalVar("crossScriptCounter", current)
    return current

function demoCommand(sender, command):
    sender.sendMessage("countThisCallOnly(): " + countThisCallOnly())        // always 1
    sender.sendMessage("incrementScriptCounter(): " + incrementScriptCounter())  // increases each call, this script only
    sender.sendMessage("incrementCrossScriptCounter(): " + incrementCrossScriptCounter())  // increases each call, shared across ALL scripts

    return true

registerSlashCommand("scopedemo", "Demonstrates scope vs. cross-script state", "demoCommand")
setSlashCommandPermission("scopedemo", "ltlang.admin")
```

Things to try:

```
/scopedemo
/scopedemo
/scopedemo
```

Running `/scopedemo` three times shows: `countThisCallOnly()` always prints `1`, `incrementScriptCounter()` prints `1`, `2`, `3`, and `incrementCrossScriptCounter()` also prints `1`, `2`, `3` — but if you had a *second* script file also calling `incrementCrossScriptCounter`, its counter would keep counting from where this one left off, while a second script's own `global scriptWideCounter` would be completely separate from this one's.

---

## 8. Important Notes and Limitations

- Variable lookup and assignment both walk the **entire parent chain** on every access — deeply nested scopes with very long chains (unusual in practice, but possible with heavy nesting) could theoretically add a small amount of lookup overhead, though this is rarely a practical concern.
- `assign` (ordinary `name = value`) never creates a new binding — it only succeeds if some scope in the chain already declared that name. This is the root mechanism behind the "Undefined variable" error for assigning to an undeclared name.
- `global` writes to the scope chain's **root**, which is specific to the current script's own independent scope tree (see ScriptLifecycle) — it is not a server-wide shared location, unlike PlayerDataAPI's `setGlobalVar`.
- `const` protection is tracked per-scope, per-name — reassigning a `const` anywhere along the chain that originally declared it raises an error; only a fresh `define()` of the exact same name in the exact same scope clears that protection, which normal script code doesn't do deliberately.

---

## 9. Reference

| Scope Method | Description |
|---|---|
| `define(name, value)` | Declares/overwrites an ordinary (mutable) variable in this scope. |
| `defineConst(name, value)` | Declares an immutable variable in this scope. |
| `get(name)` | Walks the chain outward, returns the first match, or raises an error. |
| `has(name)` | Same walk, returns `true`/`false`. |
| `assign(name, value)` | Walks the chain to find an existing declaration and updates it; raises an error if not found or if it's a `const`. |
| `root()` | Walks all the way to the outermost scope (used by `global`). |
| `child()` | Creates a new scope linked to this one as its parent. |
