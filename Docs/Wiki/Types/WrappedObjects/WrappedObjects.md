# Wrapped Objects

Every Bukkit/Java object that crosses into an LTLang script — a `Player`, a `Block`, a `World`, a plugin instance, and more — is represented as a **wrapped object**: a thin LTLang-side value that holds a type name and the real underlying Java/Kotlin object, with method calls routed through a registered `TypeHandler`. This page explains that mechanism, which underlies almost every object type documented across the rest of this wiki (`player`, `block`, `item`, `location`, `inventory`, etc.).

«Platform: All hosts
API Type: Core Value Model
Source: `api/WrappedObject.kt` (class `WrappedObject`), `runtime/Interpreter.kt` (`toLTValue`), `api/LTLangRegistry.kt` (`resolveTypeName`, `TypeHandler`)»

---

## 1. How It Works

When a Bukkit API call (through any of the APIs in this wiki) returns a Java/Kotlin object that isn't one of LTLang's native collection or primitive types, the interpreter's `toLTValue` conversion function looks up a registered type name for that object's Java class and wraps it:

```kotlin
val typeName = LTLangRegistry.resolveTypeName(value)
if (typeName != null) WrappedObject(typeName, value) else value
```

This is why a script can write `player.getName()` or `block.getType()` — `player` and `block` aren't special language constructs, they're wrapped objects whose type name (`"player"`, `"block"`) was registered by BukkitTypesAPI, GameTypeHandlers, LocationVectorAPI, and other bridge files, each adding methods to the relevant `TypeHandler`.

```
var player = getPlayer("Steve")
print(type(player))   // "player"
```

---

## 2. Identity and Equality

A `WrappedObject` compares equal to another only if **both** the type name and the underlying handle are equal:

```
var block1 = location1.getBlock()
var block2 = location1.getBlock()

print(block1 == block2)   // true, if both wrap the same underlying Bukkit Block at the same coordinates
```

Its string representation (`toString()`/`stringify()`) falls back to the underlying Java object's own `toString()`, or `"<typeName>"` if that's blank, `null`, or throws.

```
print(someWrappedThing)   // often something like the underlying object's Java toString, or "<typeName>" as a fallback
```

---

## 3. Multiple Files Can Extend the Same Wrapped Type

A single type name, such as `"player"`, isn't necessarily defined all in one place — several bridge files can each add more methods to the same registered type. For example, `player` gets its core methods from BukkitTypesAPI, and many more gameplay methods from other files (see BukkitTypesAPI's own notes on this). From a script's point of view, this is invisible — `player.someMethod()` just works, regardless of which file actually registered that particular method.

---

## 4. Wrapped Objects You'll Encounter

Nearly every non-primitive, non-collection value documented throughout this wiki is a wrapped object: `player`, `block`, `world`, `item`, `location`, `vector`, `inventory`, `config`, `database`, `request`/`response` (HTTPAPI), `bossbar`, `scoreboard`, and more. Each one's available methods are documented on its relevant API page — this page only explains the shared underlying mechanism, not any specific type's method list.

---

## 5. Complete Example: Checking What You Have

```
function describeValue(value):
    var typeName = type(value)

    if typeName == "player":
        print("This is a player: " + value.getName())
    elseif typeName == "block":
        print("This is a block: " + value.getType())
    else:
        print("This is a " + typeName)
```

---

## 6. Jackpot Example: A Generic Inspector Command

This example combines `type()`, wrapped-object equality, and a bit of reflection-like branching to build a small debugging tool that reports what kind of value something is.

```
function inspectValue(sender, value, label):
    var typeName = type(value)
    sender.sendMessage("§6" + label + ": §f" + typeName)

    if typeName == "player":
        sender.sendMessage("  Name: " + value.getName())
        sender.sendMessage("  Online: " + value.isOnline)
    elseif typeName == "block":
        sender.sendMessage("  Material: " + value.getType())
        sender.sendMessage("  Location: " + value.getLocation().toString())
    elseif typeName == "location":
        sender.sendMessage("  Coordinates: " + value.getBlockX() + ", " + value.getBlockY() + ", " + value.getBlockZ())
    elseif typeName == "item":
        sender.sendMessage("  Material: " + value.getType() + " x" + value.getAmount())
    else:
        sender.sendMessage("  (no specialized inspector for this type)")

function inspectCommand(sender, command):
    inspectValue(sender, sender, "You")
    inspectValue(sender, sender.getLocation(), "Your location")

    var target = sender.getTargetBlock(10)

    if target != null:
        inspectValue(sender, target, "Block you're looking at")

    var held = sender.getInventory().getItemInMainHand()

    if held != null and not held.isEmpty():
        inspectValue(sender, held, "Item in hand")

    return true

registerSlashCommand("inspect", "Inspects yourself and nearby values", "inspectCommand")
setSlashCommandPermission("inspect", "ltlang.admin")

// ---------- comparing wrapped objects for identity ----------
function sameBlockCommand(sender, command):
    var block1 = sender.getLocation().getBlock()
    var block2 = sender.getTargetBlock(1)

    if block2 != null and block1 == block2:
        sender.sendMessage("You're standing in the block you're looking at.")
    else:
        sender.sendMessage("Different blocks.")

    return true

registerSlashCommand("sameblock", "Compares two block references", "sameBlockCommand")
setSlashCommandPlayerOnly("sameblock", true)
```

Things to try:

```
/inspect
/sameblock
```

---

## 7. Important Notes and Limitations

- A wrapped object's equality compares both its registered type name and its underlying handle — two wrapped objects of different registered type names are never equal, even if their underlying Java objects happen to be the same instance.
- A wrapped object's `toString()`/`stringify()` output is not guaranteed to be especially readable — it falls back to the underlying Java object's own `toString()`, which varies widely between Bukkit types, or `"<typeName>"` if that fails or is blank.
- The same registered type name (e.g. `"player"`) commonly has its methods spread across several bridge files — there is no single canonical file to check for "every method `player` has"; consult the relevant API page for the functional area you need (inventory methods on InventoryExtendedAPI, location-related methods on LocationVectorAPI, etc.).
- `type(value)` is the reliable way to discover what a wrapped value actually is at runtime, when you're not sure — see GlobalFunctions for `type()`'s full behavior across every LTLang value kind, not just wrapped objects.

---

## 8. Reference

| Concept | Description |
|---|---|
| `WrappedObject(typeName, handle)` | The internal representation of any non-primitive, non-collection value. |
| `type(value)` | Returns a wrapped object's registered type name as a string (GlobalFunctions). |
| Equality | Two wrapped objects are equal only if both type name and underlying handle match. |
| String conversion | Falls back to the underlying Java object's `toString()`, or `"<typeName>"`. |
