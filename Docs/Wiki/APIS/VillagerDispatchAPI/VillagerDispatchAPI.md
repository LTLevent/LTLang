# VillagerDispatchAPI

Despite its name, this is a general-purpose **entity management and dispatch system** that works on any non-player living entity (villagers, mobs, animals) — not villagers specifically. When active, it takes over AI for managed entities: giving them a "home" point they wander back toward, basic combat against valid enemies, and a player-facing selection UI (using held items) to send an entity walking to a chosen location.

«Platform: Paper
API Type: Global Functions + Built-in Behavior System + Config-Driven Settings
Source: `bridge/VillagerDispatchApi.kt` (object `VillagerDispatchApi`)»

This system is largely **configuration-driven** (see section 2) and runs its own internal tick loop and event listeners once enabled — it is not purely a set of functions you call; it actively manages entity AI in the background.

---

## 1. How It Works

When `villager.auto-manage` is enabled in config (see below), every `Villager` entity (and any entity your script explicitly manages with `setEntityHome`) gets its vanilla AI disabled and replaced by this system's own movement logic: wandering back toward a "home" point if it strays too far, fighting back against nearby enemies, and defending itself at night.

A player can then physically dispatch a managed entity to a location:

```
startEntityDispatch(player, villager)
// Player's hotbar is replaced with a selection tool, an accept tool, and a cancel tool.
// Player right-clicks a block with the selection tool to pick a destination,
// then right-clicks with the accept tool to send the entity there.
```

---

## 2. Configuration

Behavior is controlled entirely through the plugin's config file (read once at startup via `ConfigManager`, not re-read live) — there are no functions to change these settings at runtime.

| Config Path | Default | Description |
|---|---|---|
| `villager.auto-manage` | `true` | Whether every spawned/loaded `Villager` is automatically taken under management. |
| `villager.dispatch.vision-radius` | `16.0` | How far a managed entity on a mission looks for enemies. |
| `villager.dispatch.arrive-radius` | `1.5` | How close to the mission target counts as "arrived". |
| `villager.dispatch.hold-ticks` | `200` | How long an entity waits at its arrival point before the mission is considered complete. |
| `villager.territory-radius` | `24.0` | How far a managed entity (not on a mission) can wander from home before being walked back. |
| `villager.move-speed` | `0.2` | Movement speed used by this system's own walking logic. |
| `villager.combat.attack-damage` | `4.0` | Damage dealt per attack. |
| `villager.combat.reach` | `2.5` | Attack range. |
| `villager.combat.attack-cooldown-ticks` | `20` | Ticks between attacks. |
| `villager.night.start` / `villager.night.end` | `13000` / `23000` | Minecraft time-of-day range (ticks) during which non-hostile managed entities will defend themselves against nearby hostile mobs even without a mission. |
| `villager.night.defense-radius` | `8.0` | Vision radius used for the above night-defense behavior. |
| `villager.dispatch.tools.selection` / `.accept` / `.cancel` | `ARROW` / `LIME_DYE` / `RED_DYE` | Materials used for the three hotbar tools during dispatch selection. |

---

## 3. Starting and Managing Dispatch

### startEntityDispatch(player, entity)

Begins the dispatch selection flow for a player and a managed (non-player, living) entity. **Must be called on the main server thread.**

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player | Yes | The player who will select a destination. |
| `entity` | LivingEntity (not a player) | Yes | The entity to dispatch. |

```
startEntityDispatch(player, villager)
```

While selecting, the player's **entire inventory is cleared and replaced** with three tools (slot 0: selection tool, slot 7: accept, slot 8: cancel), and the player's original inventory, held slot, and location are saved to a per-player state file (so they can be restored even if the player disconnects mid-selection). The player cannot move position (only look around), teleport, drop items, swap hands, break/place blocks, click inventories, or shoot projectiles while selecting — all of these are blocked while a selection is active.

Raises an error if: `player` is already selecting a target, the entity is already on a mission, or the entity is already being selected by another player (frozen).

### cancelEntityDispatch(player)

Cancels a player's in-progress selection, restoring their inventory/location. Returns `true` if a selection was cancelled, `false` if the player wasn't selecting anything. **Must be called on the main server thread.**

```
cancelEntityDispatch(player)
```

### isEntityDispatchSelecting(player)

Returns whether a player is currently in the selection flow.

```
if isEntityDispatchSelecting(player):
    print("Still selecting a destination.")
```

### getEntityDispatchTarget(player)

Returns the location a player has picked (but not yet confirmed) during selection, or `null` if none chosen yet.

```
var pending = getEntityDispatchTarget(player)
```

### getActiveDispatchSelections()

Returns an array of player UUID strings currently in the selection flow.

```
for playerId in getActiveDispatchSelections():
    print(playerId)
```

---

## 4. Missions

### isEntityDispatched(entity)

Returns whether a managed entity currently has an active mission (a confirmed destination it's walking to).

```
if isEntityDispatched(villager):
    print("On a mission.")
```

### getEntityMission(entity)

Returns the entity's current mission destination location, or `null` if not on a mission.

```
var destination = getEntityMission(villager)
```

### recallEntity(entity) / forceCompleteDispatch(entity)

Both immediately end a mission (as if the entity had just arrived and waited out `hold-ticks`), firing `on_entity_dispatch_complete`. Both are identical in effect — two names for the same operation. Returns `false` if the entity has no active mission. **Must be called on the main server thread.**

```
recallEntity(villager)
```

### getDispatchedEntities()

Returns an array of every managed entity currently on a mission.

```
for entity in getDispatchedEntities():
    print(entity.getType() + " heading to " + getEntityMission(entity))
```

---

## 5. Home and Management State

### setEntityHome(entity, location) / getEntityHome(entity) / clearEntityHome(entity)

Sets/reads/clears an entity's "home" point — the location it wanders back toward when it strays beyond `villager.territory-radius` with no active mission. Calling `setEntityHome` also brings the entity under management if it wasn't already. **`setEntityHome`/`clearEntityHome` must be called on the main server thread.**

```
setEntityHome(myPet, player.getLocation())
print(getEntityHome(myPet))
clearEntityHome(myPet)
```

An entity's home is first set automatically (to its spawn location) the moment it comes under management, if it didn't already have one.

### isEntityManaged(entity)

Returns whether an entity is currently under this system's AI management (AI disabled, movement controlled by this system).

```
if isEntityManaged(villager):
    print("This villager's AI is managed.")
```

### getManagedEntityCount()

Returns the total number of currently managed entities (across the whole server).

```
print(getManagedEntityCount())
```

### isEntityFrozen(entity)

Returns whether an entity is currently "frozen" — meaning a player has it selected in an active dispatch selection, so it holds still and isn't moved by the system's own logic until the selection ends.

```
if isEntityFrozen(villager):
    print("Someone is currently selecting this entity.")
```

### getEntityEnemy(entity)

Returns the entity currently being targeted as an enemy by a managed entity (through this system's own combat logic, not Bukkit's native targeting), or `null`.

```
var enemy = getEntityEnemy(villager)
```

---

## 6. Events

### on_entity_dispatch_start

Fires when a player begins selecting a destination. Parameters: `player`, `entity`.

### on_entity_dispatch_accept

Fires when a player confirms a destination. Parameters: `player`, `entity`, `location`.

### on_entity_dispatch_cancel

Fires when a player cancels selection. Parameters: `player`, `entity` (may be `null` if the entity is no longer valid).

### on_entity_arrive

Fires once, the moment a dispatched entity reaches its destination (before the `hold-ticks` wait period begins). Parameters: `entity`, `location`.

### on_entity_dispatch_complete

Fires when a mission fully completes — either naturally (after arriving and waiting out `hold-ticks`) or forced via `recallEntity`/`forceCompleteDispatch`. Parameters: `entity`, `location`.

---

## 7. Complete Example: Simple Delivery Quest

```
on_entity_dispatch_complete(entity, location):
    broadcast(entity.getType() + " has arrived at its destination!")

function sendVillagerCommand(sender, command):
    var nearbyVillagers = filter(getNearbyEntities(sender.getLocation(), 10), function(e):
        return e.getType() == "VILLAGER"
    )

    if nearbyVillagers.size() == 0:
        sender.sendMessage("No villagers nearby.")
        return false

    startEntityDispatch(sender, nearbyVillagers.get(0))
    return true

registerSlashCommand("senddelivery", "Starts dispatching a nearby villager", "sendVillagerCommand")
setSlashCommandPlayerOnly("senddelivery", true)
```

---

## 8. Jackpot Example: Guard Post Assignment System

This example combines home-setting, mission tracking, dispatch events, and status commands to build a simple "assign a guard to a post" system using managed mobs.

```
var guardPosts = {}   // post name -> location

// ---------- /guardpost set ----------
function guardPostSetCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /guardpost set <name>")
        return false

    var name = command.getArgument(0)
    guardPosts.set(name, sender.getLocation())
    sender.sendMessage("Guard post '" + name + "' set.")
    return true

// ---------- /guardpost assign ----------
function guardPostAssignCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /guardpost assign <name>")
        return false

    var name = command.getArgument(0)

    if not guardPosts.has(name):
        sender.sendMessage("No such guard post: " + name)
        return false

    var nearbyEntities = getNearbyEntities(sender.getLocation(), 10)
    var guard = null

    for candidate in nearbyEntities:
        if candidate.getType() == "IRON_GOLEM" and not isEntityDispatched(candidate):
            guard = candidate
            break

    if guard == null:
        sender.sendMessage("No available iron golem nearby.")
        return false

    var postLocation = guardPosts.get(name)
    setEntityHome(guard, postLocation)

    sender.sendMessage("Assigned a golem to guard post '" + name + "'.")
    return true

registerSlashCommand("guardpost", "Manages guard post assignments", "guardPostAssignCommand")
setSlashCommandPermission("guardpost", "ltlang.admin")

// ---------- /guardstatus ----------
function guardStatusCommand(sender, command):
    sender.sendMessage("§6--- Guard Status ---")
    sender.sendMessage("Total managed entities: " + getManagedEntityCount())

    var dispatched = getDispatchedEntities()
    sender.sendMessage("Entities on missions: " + dispatched.size())

    for entity in dispatched:
        var mission = getEntityMission(entity)
        var enemy = getEntityEnemy(entity)
        var status = entity.getType() + " -> " + mission.getBlockX() + "," + mission.getBlockY() + "," + mission.getBlockZ()

        if enemy != null:
            status = status + " (engaging " + enemy.getType() + ")"

        sender.sendMessage(status)

    return true

registerSlashCommand("guardstatus", "Shows managed entity status", "guardStatusCommand")
setSlashCommandPermission("guardstatus", "ltlang.admin")

// ---------- dispatch event logging ----------
on_entity_dispatch_start(player, entity):
    print(player.getName() + " started dispatching a " + entity.getType())

on_entity_dispatch_accept(player, entity, location):
    print(player.getName() + " sent a " + entity.getType() + " to " + location)

on_entity_arrive(entity, location):
    print(entity.getType() + " arrived at its destination")

on_entity_dispatch_complete(entity, location):
    broadcast("A " + entity.getType() + " completed its mission.")

// ---------- recall all on shutdown-like command ----------
function recallAllCommand(sender, command):
    var recalled = 0

    for entity in getDispatchedEntities():
        if recallEntity(entity):
            recalled = recalled + 1

    sender.sendMessage("Recalled " + recalled + " entities.")
    return true

registerSlashCommand("recallall", "Recalls all dispatched entities", "recallAllCommand")
setSlashCommandPermission("recallall", "ltlang.admin")
```

Things to try:

```
/guardpost set frontgate
/guardpost assign frontgate
/guardstatus
/recallall
```

---

## 9. Important Notes and Limitations

- **This system takes over AI entirely** for managed entities — once managed, an entity's vanilla wandering/pathing AI is disabled and replaced by this system's own (simpler) movement logic. Unmanaging isn't directly exposed as a function; the entity stays managed until it dies or the server restarts (`agents` is cleared on restart, at which point entities would need to be re-managed, e.g. by `setEntityHome` being called again or `villager.auto-manage` re-processing them).
- While a player is in dispatch selection, their **entire inventory is replaced** with the three tool items, and a wide range of actions are blocked (movement beyond looking around, teleporting, dropping items, swapping hands, breaking/placing blocks, clicking inventories, shooting). Their original state is saved to a per-player file and restored on cancel/accept/disconnect — but be aware this is a fairly invasive UI takeover while active.
- If a player disconnects mid-selection, their saved inventory/location state is restored automatically **the next time they join** (not immediately on disconnect) — their inventory is safely held in a file until then.
- `recallEntity` and `forceCompleteDispatch` are identical functions under two names — use whichever reads better.
- Configuration (vision radius, move speed, combat stats, tool materials, etc.) is read once at startup from the plugin's config and cannot be changed by scripts at runtime — to change behavior, edit the config file and restart/reload the plugin.
- Several functions (`startEntityDispatch`, `cancelEntityDispatch`, `recallEntity`, `forceCompleteDispatch`, `setEntityHome`, `clearEntityHome`) explicitly require the main server thread and raise an error if called from elsewhere (for example, inside an async HTTP callback before it's handed back to the main thread).
- `living(value, fn)` internally rejects players — none of these functions work on player entities; they're exclusively for mobs, animals, villagers, and similar non-player living entities.
- The default UI text (tool names, chat messages) in the underlying implementation is in Turkish and is not currently configurable through LTLang script code.

---

## 10. Function Reference

| Function | Description |
|---|---|
| `startEntityDispatch(player, entity)` | Begins dispatch selection for a player and entity. |
| `cancelEntityDispatch(player)` | Cancels an in-progress selection. |
| `isEntityDispatchSelecting(player)` | Returns whether a player is selecting. |
| `getEntityDispatchTarget(player)` | Returns the player's chosen (unconfirmed) destination. |
| `getActiveDispatchSelections()` | Returns player UUIDs currently selecting. |
| `isEntityDispatched(entity)` | Returns whether an entity has an active mission. |
| `getEntityMission(entity)` | Returns an entity's mission destination, or `null`. |
| `recallEntity(entity)` / `forceCompleteDispatch(entity)` | Ends a mission immediately (identical functions). |
| `getDispatchedEntities()` | Returns all entities currently on a mission. |
| `setEntityHome(entity, location)` / `getEntityHome(entity)` / `clearEntityHome(entity)` | Manages an entity's home point. |
| `isEntityManaged(entity)` | Returns whether an entity is under AI management. |
| `getManagedEntityCount()` | Total managed entity count. |
| `isEntityFrozen(entity)` | Returns whether an entity is currently selected by a player. |
| `getEntityEnemy(entity)` | Returns the entity currently being targeted as an enemy. |

## 11. Event Reference

| Event | Parameters | Trigger |
|---|---|---|
| `on_entity_dispatch_start` | `player`, `entity` | A player begins selecting a destination. |
| `on_entity_dispatch_accept` | `player`, `entity`, `location` | A player confirms a destination. |
| `on_entity_dispatch_cancel` | `player`, `entity` | A player cancels selection. |
| `on_entity_arrive` | `entity`, `location` | A dispatched entity reaches its destination. |
| `on_entity_dispatch_complete` | `entity`, `location` | A mission fully completes (naturally or forced). |
