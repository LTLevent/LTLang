# Basic Examples

Small, complete scripts demonstrating one concept at a time — a good starting point if you're new to LTLang. Every example here is short enough to read in full and understand immediately.

«Platform: Paper
API Type: Example Scripts»

---

## 1. Hello World

```
on_join(player, joinMessage):
    player.sendMessage("Hello, " + player.getName() + "!")
```

The simplest possible script — one event handler, one message.

---

## 2. A Basic Command

```
function pingCommand(sender, command):
    sender.sendMessage("Pong!")

registerSlashCommand("ping", "Replies with pong", "pingCommand")
```

See CommandAPI for the full command registration system (arguments, permissions, cooldowns, tab completion).

---

## 3. Variables and a Counter

```
global joinCount = 0

on_join(player, joinMessage):
    joinCount += 1
    broadcast(player.getName() + " is join number " + joinCount + " this session.")
```

See Variables for `global` versus a plain `var`, and the difference from PlayerDataAPI's cross-script `setGlobalVar`.

---

## 4. A Simple Condition

```
function checkLevel(player):
    var level = getPlayerVar(player, "level") ?? 1

    if level < 10:
        print(player.getName() + " is a beginner.")
    elseif level < 30:
        print(player.getName() + " is intermediate.")
    else:
        print(player.getName() + " is advanced.")
```

See Conditions for `if`/`elseif`/`else` and Operators for `??`.

---

## 5. Looping Over Online Players

```
function greetEveryoneCommand(sender, command):
    for onlinePlayer in getOnlinePlayers():
        onlinePlayer.sendMessage("Hello from " + sender.getName() + "!")

registerSlashCommand("greetall", "Greets everyone online", "greetEveryoneCommand")
```

See Loops for `for...in` and what's iterable.

---

## 6. A Simple Function

```
function formatHealth(player):
    return round(player.getHealth()) + "/" + round(player.getMaxHealth()) + " HP"

function healthCommand(sender, command):
    sender.sendMessage(formatHealth(sender))

registerSlashCommand("health", "Shows your health", "healthCommand")
setSlashCommandPlayerOnly("health", true)
```

See Functions for parameters, defaults, and return values.

---

## 7. Giving an Item

```
function giveSwordCommand(sender, command):
    var sword = item("DIAMOND_SWORD", 1)
    sword.setDisplayName("§6Starter Sword")
    sword.giveTo(sender)
    sender.sendMessage("Here's your sword!")

registerSlashCommand("givesword", "Gives you a sword", "giveSwordCommand")
setSlashCommandPlayerOnly("givesword", true)
```

See ItemAPI for the full item-building reference.

---

## 8. A Basic Map

```
var prices = {"diamond": 250, "emerald": 100, "iron": 20}

function priceCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /price <item>")
        return false

    var itemName = command.getArgument(0).toLowerCase()

    if prices.has(itemName):
        sender.sendMessage(itemName + " costs " + prices.get(itemName))
    else:
        sender.sendMessage("Unknown item: " + itemName)

    return true

registerSlashCommand("price", "Shows an item's price", "priceCommand")
```

See Collections for map/array/set/tuple literal syntax.

---

## 9. String Interpolation

```
function statusCommand(sender, command):
    var name = sender.getName()
    var health = round(sender.getHealth())

    sender.sendMessage("%name%'s health: %health%")

registerSlashCommand("status", "Shows your status", "statusCommand")
setSlashCommandPlayerOnly("status", true)
```

See Expressions for the full `%expr%`/`{expr}` interpolation rules, including how to escape a literal `%`.

---

## Where to Go Next

Once these feel comfortable, see Advanced for examples combining multiple concepts, APIs (this section) for examples organized by specific API, and MiniProjects for complete, practical small systems.
