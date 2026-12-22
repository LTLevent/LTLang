# Advanced Examples

Scripts combining several language features and APIs together — classes, error handling, the scheduler, and cross-script state. These assume familiarity with the Basic examples and the Syntax section.

«Platform: Paper
API Type: Example Scripts»

---

## 1. A Class-Based Cooldown Manager

Combines Classes, maps, and GeneralUtilAPI's `now()`.

```
class CooldownManager:
    var cooldowns

    function constructor():
        this.cooldowns = {}

    function isOnCooldown(player, key, seconds):
        var mapKey = player.getUniqueId() + ":" + key
        var last = this.cooldowns.get(mapKey)

        if last == null:
            return false

        return (now() - last) < seconds

    function setCooldown(player, key):
        var mapKey = player.getUniqueId() + ":" + key
        this.cooldowns.set(mapKey, now())

    function remaining(player, key, seconds):
        var mapKey = player.getUniqueId() + ":" + key
        var last = this.cooldowns.get(mapKey)

        if last == null:
            return 0

        return max(0, seconds - (now() - last))

var abilityCooldowns = new CooldownManager()

function fireballCommand(sender, command):
    if abilityCooldowns.isOnCooldown(sender, "fireball", 10):
        sender.sendMessage("On cooldown: " + abilityCooldowns.remaining(sender, "fireball", 10) + "s left")
        return false

    abilityCooldowns.setCooldown(sender, "fireball")
    Particle.spawn(sender.getLocation(), "FLAME", 20)
    sender.sendMessage("Fireball cast!")
    return true

registerSlashCommand("fireball", "Casts a fireball (10s cooldown)", "fireballCommand")
setSlashCommandPlayerOnly("fireball", true)
```

---

## 2. Resilient External API Integration

Combines `try`/`catch`/`finally` (ErrorHandling), HTTPAPI, and JSON parsing.

```
function fetchPlayerStatsFromApi(username):
    try:
        var response = httpGet("https://api.example.com/stats/" + httpUrlEncode(username))

        if not httpIsSuccessful(response):
            return null

        return parseJSON(httpGetBody(response))
    catch(error):
        print("Failed to fetch stats for " + username + ": " + error)
        return null
    finally:
        print("Stats fetch attempt completed for " + username)

function statsCommand(sender, command):
    var data = fetchPlayerStatsFromApi(sender.getName())

    if data == null:
        sender.sendMessage("Could not fetch your stats right now.")
        return false

    sender.sendMessage("Rank: " + data.get("rank"))
    return true

registerSlashCommand("apistats", "Shows externally-tracked stats", "statsCommand")
setSlashCommandPlayerOnly("apistats", true)
```

---

## 3. A Scheduled, Self-Rescheduling Task

Combines GlobalFunctions' scheduler, PlayerDataAPI, and formatted output.

```
function broadcastServerStats():
    var memory = getServerMemory()
    broadcast("§7[Server] " + getOnlinePlayers().size() + " online, " + round(getTPS() * 10) / 10 + " TPS, " + memory.get("used") + "MB used")

    delay(20 * 60 * 10, "broadcastServerStats")   // every 10 minutes

delay(20 * 60 * 10, "broadcastServerStats")
```

---

## 4. Custom Events for Loose Coupling Between Scripts

Combines `emit()` (EventAPI) with a second, independent script listening for it.

```
// ---------- in a "combat" script ----------
function recordKill(killer, victim):
    var totalKills = (getPlayerVar(killer, "kills") ?? 0) + 1
    setPlayerVar(killer, "kills", totalKills)

    if totalKills % 10 == 0:
        emit("on_kill_milestone", {"player": killer, "milestone": totalKills})

on_death(player, reason, killer):
    if killer != null:
        recordKill(killer, player)
```

```
// ---------- in a completely separate "rewards" script ----------
on_kill_milestone(player, milestone):
    var reward = milestone * 5
    depositBalance(player, reward)
    player.sendMessage("§6Milestone! " + milestone + " kills — reward: " + reward)
```

Two independently-loaded scripts, communicating only through `emit()` — see ScriptLifecycle for why this is necessary (scripts don't share ordinary variable scope).

---

## 5. A Small Inheritance Hierarchy for Shop Items

Combines Classes (inheritance, abstract methods) with EconomyAPI.

```
abstract class ShopItem:
    var name
    var price

    function constructor(name, price):
        this.name = name
        this.price = price

    abstract function deliver(player)

    function purchase(player):
        if not hasBalance(player, this.price):
            player.sendMessage("You can't afford " + this.name + ".")
            return false

        withdrawBalance(player, this.price)
        this.deliver(player)
        player.sendMessage("Purchased " + this.name + "!")
        return true

class ItemReward extends ShopItem:
    var materialName

    function constructor(name, price, materialName):
        super.constructor(name, price)
        this.materialName = materialName

    override function deliver(player):
        player.getInventory().addItem(item(this.materialName, 1))

class PermissionReward extends ShopItem:
    var node

    function constructor(name, price, node):
        super.constructor(name, price)
        this.node = node

    override function deliver(player):
        grant(player, this.node)

var shopCatalog = [
    new ItemReward("Diamond", 250, "DIAMOND"),
    new PermissionReward("VIP Trial (session)", 1000, "myplugin.vip")
]

function shopCommand(sender, command):
    if command.arguments.size() < 1:
        for shopItem in shopCatalog:
            sender.sendMessage(shopItem.name + " - " + shopItem.price)
        return true

    var index = toNumber(command.getArgument(0))
    var shopItem = shopCatalog.get(index)

    if shopItem == null:
        sender.sendMessage("Invalid item number.")
        return false

    return shopItem.purchase(sender)

registerSlashCommand("advshop", "Advanced polymorphic shop", "shopCommand")
setSlashCommandPlayerOnly("advshop", true)
```

---

## Where to Go Next

See MiniProjects for these ideas taken to a complete, practical system, and APIs (this section) for examples organized by the specific API they demonstrate.
