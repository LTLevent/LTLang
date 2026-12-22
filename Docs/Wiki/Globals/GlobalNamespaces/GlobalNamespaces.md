# GlobalNamespaces

This file is the single authoritative place that defines the exact, capitalized identifier names scripts use to access namespace-style APIs (`Config`, `Economy`, `Potion`, etc.). It does not implement any functionality itself — each namespace's actual methods are implemented in, and documented on, its own API page.

«Platform: Paper
API Type: Namespace Identifier Registration
Source: `bridge/GlobalNamespaces.kt` (object `GlobalNamespaces`)»

---

## 1. How It Works

Every LTLang script automatically has these exact capitalized names available, with no import needed:

```
var cfg = Config.create()
cfg.load("settings.yml")

Potion.apply(player, "SPEED", 200, 1)
Particle.spawn(player.getLocation(), "FLAME", 10)
Sound.play(player.getLocation(), "ENTITY_PLAYER_LEVELUP", 1.0, 1.0)
Explosion.createVisual(player.getLocation())

var response = HTTP.get("https://example.com")
var db = Database.create()
var hash = Hash.sha256("data")

if isEconomyAvailable():
    Economy.deposit(player, 100)
```

**These capitalized names (`Config`, `Economy`, `Potion`, `Particle`, `Sound`, `Explosion`, `HTTP`, `Database`, `Hash`) are the canonical, guaranteed-correct identifiers for these namespaces.** Where other API pages' examples refer to these namespaces with lowercase or differently-cased placeholder names (for example, writing `config()` as a function call, or using a lowercase `hashapi`/`economyapi`-style name as a stand-in), treat the capitalized names on this page as authoritative for the actual namespace object identifiers themselves; a global *constructor function* like `config()` (lowercase, parentheses, documented on ConfigAPI) is a separate, additional way some of these same features are exposed, not necessarily identical in form to the namespace object's own methods.

---

## 2. All Namespaces

| Namespace | Documented On |
|---|---|
| `Config` | ConfigAPI |
| `Economy` | EconomyAPI |
| `Potion` | EffectsAPI |
| `Particle` | EffectsAPI |
| `Sound` | EffectsAPI |
| `Explosion` | EffectsAPI |
| `HTTP` | HTTPAPI |
| `Database` | DatabaseAPI |
| `Hash` | HashAPI |

`HTTP`, `Database`, and `Hash` are installed as "platformless" — available in every LTLang host environment (Paper, Bungee, Velocity), since they don't depend on Minecraft-specific game state. `Config`, `Economy`, `Potion`, `Particle`, `Sound`, and `Explosion` are installed only where the fuller platform context (e.g. a Paper server) is available.

---

## 3. Complete Example: Using Several Namespaces Together

```
function rewardPlayer(player, amount):
    if isEconomyAvailable():
        Economy.deposit(player, amount)

    Potion.apply(player, "GLOWING", 60, 0)
    Particle.circle(player.getLocation(), "HAPPY_VILLAGER", 1.5)
    Sound.playAt(player, "ENTITY_PLAYER_LEVELUP", 1.0, 1.0)

on_death(player, reason, killer):
    if killer != null:
        rewardPlayer(killer, 10)
```

---

## 4. Jackpot Example: Cross-Namespace Reward and Logging System

This example uses most of the namespaces together: HTTP to report an event externally, Database to log it locally, Hash to create a verification token, and the gameplay namespaces for feedback.

```
var eventDb = Database.create()
eventDb.connect("events.db")
eventDb.createTable("reward_events", "id INTEGER PRIMARY KEY AUTOINCREMENT, player TEXT, amount REAL, token TEXT, timestamp INTEGER")

function grantReward(player, amount):
    var token = Hash.randomHex(16)

    if isEconomyAvailable():
        Economy.deposit(player, amount)

    eventDb.insert("reward_events", {
        "player": player.getName(),
        "amount": amount,
        "token": token,
        "timestamp": now()
    })

    Potion.apply(player, "GLOWING", 40, 0)
    Particle.circle(player.getLocation(), "TOTEM_OF_UNDYING", 1.0)
    Sound.playAt(player, "ENTITY_PLAYER_LEVELUP", 1.0, 1.2)

    player.sendMessage("§6You received a reward! Verification token: " + token)

    // report externally (fire-and-forget)
    var payload = {"player": player.getName(), "amount": amount, "token": token}
    HTTP.post("https://example.com/webhook/rewards", payload)

function rewardCommand(sender, command):
    if command.arguments.size() < 2:
        sender.sendMessage("Usage: /reward <player> <amount>")
        return false

    var targetName = command.getArgument(0)
    var amount = command.getArgument(1)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    grantReward(target, amount)
    sender.sendMessage("Reward granted to " + targetName)
    return true

registerSlashCommand("reward", "Grants a reward with full logging", "rewardCommand")
setSlashCommandPermission("reward", "ltlang.admin")

function rewardHistoryCommand(sender, command):
    var rows = eventDb.query("SELECT * FROM reward_events WHERE player = '" + sender.getName() + "' ORDER BY timestamp DESC LIMIT 5")

    sender.sendMessage("§6Your recent rewards:")

    for row in rows:
        sender.sendMessage(row.get("amount") + " (token: " + row.get("token") + ")")

    return true

registerSlashCommand("rewardhistory", "Shows your recent reward history", "rewardHistoryCommand")
setSlashCommandPlayerOnly("rewardhistory", true)
```

Things to try:

```
/reward Steve 100
/rewardhistory
```

---

## 5. Important Notes and Limitations

- This file only defines *which identifier names* exist — it has no methods, parameters, or behavior of its own. Always consult the linked API page (ConfigAPI, EconomyAPI, EffectsAPI, HTTPAPI, DatabaseAPI, HashAPI) for what a namespace's methods actually do.
- `HTTP`, `Database`, and `Hash` are available in every LTLang host (including non-Minecraft hosts like Bungee/Velocity, if LTLang runs there); the other six namespaces require the fuller Paper platform context.
- Namespace identifiers are capitalized (`Config`, not `config`); don't confuse them with any lowercase global constructor function of a similar name documented on the same API's own page — the two can coexist as different ways to reach the same feature area.

---

## 6. Reference

| Capitalized Namespace | Scope | Documented On |
|---|---|---|
| `Config` | Paper only | ConfigAPI |
| `Economy` | Paper only | EconomyAPI |
| `Potion` | Paper only | EffectsAPI |
| `Particle` | Paper only | EffectsAPI |
| `Sound` | Paper only | EffectsAPI |
| `Explosion` | Paper only | EffectsAPI |
| `HTTP` | All hosts | HTTPAPI |
| `Database` | All hosts | DatabaseAPI |
| `Hash` | All hosts | HashAPI |
