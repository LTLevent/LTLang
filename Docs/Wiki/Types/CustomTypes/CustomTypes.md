# Custom Types

A **custom type** in LTLang is any `class` a script declares itself (see Classes for the full declaration syntax). This page explains how a declared class and its instances are represented at runtime, and how they compare to the built-in wrapped object types.

«Platform: All hosts
API Type: Core Value Model
Source: `runtime` (`LTClass`, `LTInstance`), `runtime/Interpreter.kt` (`instantiate`)»

---

## 1. LTClass and LTInstance

When a script declares `class Something: ...`, the interpreter builds an `LTClass` value holding the class's fields, methods, and superclass link. Each `new Something(...)` call creates a fresh `LTInstance` — an object holding its own field values, linked back to the `LTClass` that defines its behavior.

```
class Pet:
    var name

    function constructor(name):
        this.name = name

var rex = new Pet("Rex")
print(type(rex))   // the class's own name, e.g. "Pet" — not a generic "object" or "instance" label
```

`type(value)` for a custom-class instance returns the **class's own name**, letting you distinguish between instances of different user-defined classes the same way you'd distinguish built-in types.

---

## 2. Custom Types vs. Wrapped Objects

| | Custom Type (`class`) | Wrapped Object (`player`, `block`, etc.) |
|---|---|---|
| Declared by | Your own script | Built-in bridge files (BukkitTypesAPI, GameTypeHandlers, etc.) |
| Backing value | An `LTInstance` holding LTLang-native field values | A real Java/Kotlin Bukkit object, wrapped |
| Methods | Written directly in LTLang, in the class body | Implemented in Kotlin, exposed through a `TypeHandler` |
| Can you create new ones from a script? | Yes, with `new ClassName(...)` | No — you only receive them from the game/API (a `player` comes from an event or lookup, never `new player(...)`) |

A script cannot define new methods on `player`/`block`/etc. — those are closed, built-in types. A script **can** freely define its own classes with any fields and methods it needs, and even wrap/compose built-in wrapped objects as fields inside a custom class:

```
class TrackedEntity:
    var entity
    var customLabel

    function constructor(entity, customLabel):
        this.entity = entity
        this.customLabel = customLabel

    function describe():
        return this.customLabel + ": " + this.entity.getType()
```

---

## 3. Equality

Two `LTInstance`s are generally considered equal only if they're the same instance (reference equality), unless a class is specifically marked `data` (see Classes) and the interpreter provides value-based equality for `data` classes — verify this directly against your build if your script's logic depends on structural equality between two separately-constructed instances.

```
var a = new Pet("Rex")
var b = new Pet("Rex")

print(a == b)   // likely false — two separate instances, even with identical field values, unless data-class equality applies
```

---

## 4. Complete Example: A Simple Custom Value Type

```
class Coordinates:
    var x
    var y
    var z

    function constructor(x, y, z):
        this.x = x
        this.y = y
        this.z = z

    function toLocationIn(world):
        return location(world, this.x, this.y, this.z)

    function distanceTo(other):
        var dx = this.x - other.x
        var dy = this.y - other.y
        var dz = this.z - other.z
        return sqrt(dx * dx + dy * dy + dz * dz)

var pointA = new Coordinates(0, 64, 0)
var pointB = new Coordinates(10, 64, 10)

print(pointA.distanceTo(pointB))
```

---

## 5. Jackpot Example: A Custom Quest Object Wrapping Built-In Types

This example defines a custom class that wraps built-in wrapped objects (`player`, `location`) as fields, combining custom and built-in types naturally.

```
class Quest:
    var id
    var title
    var targetLocation
    var reward
    var assignedPlayers

    function constructor(id, title, targetLocation, reward):
        this.id = id
        this.title = title
        this.targetLocation = targetLocation
        this.reward = reward
        this.assignedPlayers = {}

    function assignTo(player):
        this.assignedPlayers.set(player.getUniqueId(), true)
        player.sendMessage("§6New quest: " + this.title)

    function isAssignedTo(player):
        return this.assignedPlayers.has(player.getUniqueId())

    function checkCompletion(player):
        if not this.isAssignedTo(player):
            return false

        var distance = player.getLocation().distance(this.targetLocation)

        if distance < 3:
            this.complete(player)
            return true

        return false

    function complete(player):
        this.assignedPlayers.remove(player.getUniqueId())
        depositBalance(player, this.reward)
        player.sendMessage("§aQuest complete: " + this.title + "! +" + this.reward + " coins")

// ---------- quest registry ----------
var activeQuests = []

function createDeliveryQuest(id, title, world, x, y, z, reward):
    var targetLoc = location(world, x, y, z)
    var quest = new Quest(id, title, targetLoc, reward)
    activeQuests.add(quest)
    return quest

function findQuest(id):
    return findIn(activeQuests, lambda(q): return q.id == id)

// ---------- /quest accept ----------
function questAcceptCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /quest accept <id>")
        return false

    var quest = findQuest(command.getArgument(0))

    if quest == null:
        sender.sendMessage("No such quest.")
        return false

    quest.assignTo(sender)
    return true

registerSlashCommand("questaccept", "Accepts a quest", "questAcceptCommand")
setSlashCommandPlayerOnly("questaccept", true)

// ---------- periodic completion check ----------
function checkAllQuests():
    for onlinePlayer in getOnlinePlayers():
        for quest in activeQuests:
            quest.checkCompletion(onlinePlayer)

    delay(20 * 5, "checkAllQuests")   // every 5 seconds

delay(20 * 5, "checkAllQuests")

// ---------- setup ----------
on_script_load():
    createDeliveryQuest("deliver1", "Deliver the Package", getWorld("world"), 100, 64, 100, 50)
```

Things to try:

```
/questaccept deliver1
(walk to the quest's target location)
```

---

## 6. Important Notes and Limitations

- `type(instance)` returns the **declaring class's name** for a custom-type instance — a reliable way to distinguish instances of different user-defined classes, the same way `type(player)` returns `"player"` for a built-in wrapped object.
- Scripts cannot add new methods to built-in wrapped types (`player`, `block`, etc.) — only to their own declared classes. If you need "extra" behavior tied to a built-in object, wrap it as a field inside your own custom class instead (as the jackpot example does with `Quest.targetLocation`).
- Equality between two separately-constructed instances of the same class is generally reference equality (same object), not automatic field-by-field comparison — verify `data` class behavior directly if your logic depends on value equality between instances.
- A custom class's fields can hold any LTLang value, including wrapped objects (`player`, `location`, `item`) and other custom-class instances — there's no restriction on what a field can store.

---

## 7. Reference

| Concept | Description |
|---|---|
| `LTClass` | The runtime representation of a declared `class` — its fields, methods, superclass. |
| `LTInstance` | One instance created with `new ClassName(...)`, holding its own field values. |
| `type(instance)` | Returns the declaring class's own name. |
| See Classes | Full declaration syntax: fields, methods, constructors, inheritance, interfaces, abstract classes. |
