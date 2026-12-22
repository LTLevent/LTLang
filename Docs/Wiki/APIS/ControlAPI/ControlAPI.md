# ControlAPI

The ControlAPI gives LTLang scripts low-level control over entity behaviour: AI, persistence, movement speed, equipment, gravity, invulnerability, glowing, targeting, TNT/creeper fuse timers, poison clouds, and player visibility toward other players.

«Platform: Paper
API Type: Global Functions
Source: `bridge/ControlApi.kt` (object `ControlApi`)»

All functions are global. No namespace or import is required. Every setter that changes entity state runs on the main server thread, so it is always safe to call from event handlers and scheduled tasks alike.

---

## 1. How It Works

Most functions take an entity as the first argument and either read or change one property of it.

```
on_entity_spawn(entity, entityType, location):
    if entityType == "ZOMBIE":
        setAI(entity, false)
        setEntityGlowing(entity, true)
```

Entities are validated per function: setters that need a *living* entity (one with AI, health, equipment) reject non-living entities such as dropped items or arrows with a runtime error; setters that work on any entity (persistence, gravity, silence, invulnerability, glowing, fuse) accept any entity type but will still raise an error if the specific property does not apply (for example, calling fuse functions on something that is neither TNT nor a creeper).

---

## 2. Persistence and Despawning

### setPersistent(entity, value)

Controls whether an entity is saved with the world and survives chunk unloads. Mobs spawned by scripts default to Bukkit's normal despawn rules unless this is set.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `entity` | Entity | Yes | Target entity. |
| `value` | Boolean | No | `true` makes the entity persistent. Defaults to `true` if omitted. |

```
setPersistent(mob, true)
```

### isPersistent(entity)

Returns whether the entity is currently persistent.

```
if isPersistent(mob):
    print("This mob will not despawn naturally.")
```

---

## 3. AI and Targeting

### setAI(entity, value)

Enables or disables an entity's AI (movement, pathing, attacking). Requires a living entity.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `entity` | LivingEntity | Yes | Target entity. |
| `value` | Boolean | No | `true` enables AI. Defaults to `true` if omitted. |

```
setAI(zombie, false)
```

An entity with AI disabled stands still and does not attack, but keeps its health, equipment and collision.

### getAI(entity)

Returns whether the entity currently has AI enabled.

```
print(getAI(zombie))
```

### setTarget(mob, target)

Forces a `Mob`-type entity (most hostile and neutral mobs) to target a specific living entity, or clears its target.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `mob` | Mob entity | Yes | The attacking mob. Must be a `Mob`-type entity; non-mob entities raise an error. |
| `target` | LivingEntity or null | No | Entity to target. Pass `null` to clear the current target. |

```
setTarget(zombie, player)
setTarget(zombie, null)
```

---

## 4. Movement and Equipment

### setEntitySpeed(entity, speed)

Sets the base value of the entity's movement-speed attribute. Requires a living entity that has a movement-speed attribute (most mobs and players do; some entities do not and will raise an error).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `entity` | LivingEntity | Yes | Target entity. |
| `speed` | Number | Yes | New base movement speed. |

```
setEntitySpeed(player, 0.4)
```

### getEntitySpeed(entity)

Returns the current base movement speed.

```
print(getEntitySpeed(zombie))
```

### setEntityEquipment(entity, slot, item)

Sets the item in one equipment slot of a living entity.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `entity` | LivingEntity | Yes | Target entity. Must have equipment slots (an entity type with no equipment raises an error). |
| `slot` | String | Yes | One of `"hand"`/`"mainhand"`, `"offhand"`, `"head"`/`"helmet"`, `"chest"`/`"chestplate"`, `"legs"`/`"leggings"`, `"feet"`/`"boots"`. Case-insensitive, underscores ignored. |
| `item` | Item, material name String, or null | No | Item to equip. A plain string is looked up as a material name. Pass `null` to clear the slot. |

```
setEntityEquipment(zombie, "head", "DIAMOND_HELMET")
setEntityEquipment(zombie, "mainhand", null)
```

An unrecognised slot name or an item value that cannot be resolved to an item raises a runtime error.

### getEntityEquipment(entity, slot)

Returns the item currently in a slot, or `null` if empty.

```
var helmet = getEntityEquipment(zombie, "head")
```

---

## 5. Fuses and Poison Clouds

### setFuse(entity, ticks) / getFuse(entity)

Sets or reads the fuse timer. Works only on primed TNT and creepers; any other entity raises an error. For TNT, this is the remaining fuse before explosion; for a creeper, this is its *maximum* fuse length (the time it takes between starting to hiss and exploding).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `entity` | TNTPrimed or Creeper | Yes | Target entity. |
| `ticks` | Number | Yes (setFuse only) | Fuse length in ticks (20 ticks = 1 second). |

```
setFuse(primedTnt, 40)
print(getFuse(creeper))
```

### createPoisonCloud(location, duration, radius)

Spawns an `AreaEffectCloud` at a location that applies Poison (amplifier 1, 100 ticks per tick of exposure) to anything inside it.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Where to spawn the cloud. |
| `duration` | Number | Yes | Cloud lifetime in ticks. |
| `radius` | Number | Yes | Cloud radius in blocks. |

```
createPoisonCloud(player.getLocation(), 200, 3.0)
```

---

## 6. Other Entity Flags

### setEntityGravity(entity, value) / hasEntityGravity(entity)

Enables or disables gravity on any entity.

```
setEntityGravity(armorStand, false)
print(hasEntityGravity(armorStand))
```

### setEntitySilent(entity, value)

Suppresses the entity's ambient sounds.

```
setEntitySilent(zombie, true)
```

### setEntityInvulnerable(entity, value) / isEntityInvulnerable(entity)

Makes the entity immune to all damage.

```
setEntityInvulnerable(bossMob, true)
print(isEntityInvulnerable(bossMob))
```

### setEntityGlowing(entity, value)

Gives the entity the glowing outline effect (as from a Glowing potion effect, but without the effect itself).

```
setEntityGlowing(targetMob, true)
```

All four of these accept `value` optionally; when omitted, each defaults to `true`.

---

## 7. Player Visibility

### hidePlayer(viewer, target) / showPlayer(viewer, target)

Hides or shows one player to another specific player (not a global vanish — other players still see `target` normally).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `viewer` | Player | Yes | The player who will stop/start seeing `target`. |
| `target` | Player | Yes | The player being hidden or shown. |

```
hidePlayer(staffMember, griefer)
showPlayer(staffMember, griefer)
```

`hidePlayer` dispatches `on_player_hide`; `showPlayer` dispatches `on_player_show`. Both events receive `player` (the viewer) and `target`.

---

## 8. Complete Example: Tougher Zombies

```
on_entity_spawn(entity, entityType, location):
    if entityType == "ZOMBIE":
        setAI(entity, true)
        setEntitySpeed(entity, 0.35)
        setEntityEquipment(entity, "head", "IRON_HELMET")
        setEntityEquipment(entity, "mainhand", "IRON_SWORD")
        setEntityGlowing(entity, true)
        setPersistent(entity, true)
```

---

## 9. Jackpot Example: Arena Boss Encounter

This example combines AI control, targeting, equipment, invulnerability windows, a poison-cloud attack, fuse manipulation on summoned TNT, and staff-only visibility tools, all wired through a boss fight command.

```
// ---------- shared state ----------
var activeBoss = null
var bossPhase = 0

function announce(message):
    broadcast("§8[§4Boss§8] §f" + message)

// ---------- spawning the boss ----------
function spawnBoss(location):
    var boss = spawnEntity(location, "ZOMBIE")

    setEntitySpeed(boss, 0.3)
    setEntityEquipment(boss, "head", "NETHERITE_HELMET")
    setEntityEquipment(boss, "mainhand", "NETHERITE_SWORD")
    setEntityGlowing(boss, true)
    setPersistent(boss, true)
    setEntityInvulnerable(boss, true)

    activeBoss = boss
    bossPhase = 1

    announce("A boss has awakened!")
    return boss

// ---------- phase control ----------
function enterPhaseTwo():
    if activeBoss == null:
        return

    bossPhase = 2
    setEntityInvulnerable(activeBoss, false)
    setEntitySpeed(activeBoss, 0.45)

    announce("The boss enters its second phase!")
    createPoisonCloud(activeBoss.getLocation(), 200, 5.0)

function findNearestPlayer(entity):
    var nearest = null
    var nearestDistance = 999999.0

    for player in getOnlinePlayers():
        var distance = player.getLocation().distance(entity.getLocation())
        if distance < nearestDistance:
            nearestDistance = distance
            nearest = player

    return nearest

function retargetBoss():
    if activeBoss == null:
        return

    var target = findNearestPlayer(activeBoss)
    if target != null:
        setTarget(activeBoss, target)

// ---------- primed TNT support attack ----------
function dropSlowTnt(location):
    var tnt = spawnEntity(location, "PRIMED_TNT")
    setFuse(tnt, 60)
    return tnt

// ---------- /boss ----------
function bossCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /boss <spawn|phase2|retarget|tnt|status>")
        return false

    var action = command.getArgument(0).toLowerCase()

    if action == "spawn":
        spawnBoss(sender.getLocation())
        sender.sendMessage("Boss spawned.")
        return true

    if action == "phase2":
        enterPhaseTwo()
        return true

    if action == "retarget":
        retargetBoss()
        sender.sendMessage("Boss retargeted.")
        return true

    if action == "tnt":
        if activeBoss == null:
            sender.sendMessage("No active boss.")
            return false
        dropSlowTnt(activeBoss.getLocation())
        sender.sendMessage("Dropped slow-fuse TNT at the boss.")
        return true

    if action == "status":
        if activeBoss == null:
            sender.sendMessage("No active boss.")
        else:
            sender.sendMessage("Phase: " + bossPhase)
            sender.sendMessage("Invulnerable: " + isEntityInvulnerable(activeBoss))
            sender.sendMessage("Speed: " + getEntitySpeed(activeBoss))
        return true

    sender.sendMessage("Unknown action: " + action)
    return false

registerSlashCommand("boss", "Controls the arena boss encounter", "bossCommand")
setSlashCommandPermission("boss", "ltlang.admin")
setSlashCommandUsage("boss", "/boss <spawn|phase2|retarget|tnt|status>")

// ---------- /vanish (staff-only hide) ----------
function vanishCommand(sender, command):
    for player in getOnlinePlayers():
        if player != sender:
            hidePlayer(player, sender)
    sender.sendMessage("You are now hidden from all players.")

function unvanishCommand(sender, command):
    for player in getOnlinePlayers():
        if player != sender:
            showPlayer(player, sender)
    sender.sendMessage("You are visible again.")

registerSlashCommand("vanish", "Hides you from all other players", "vanishCommand")
setSlashCommandPermission("vanish", "ltlang.staff")
setSlashCommandPlayerOnly("vanish", true)

registerSlashCommand("unvanish", "Makes you visible again", "unvanishCommand")
setSlashCommandPermission("unvanish", "ltlang.staff")
setSlashCommandPlayerOnly("unvanish", true)

// ---------- visibility logging ----------
on_player_hide(player, target):
    print(player.getName() + " can no longer see " + target.getName())

on_player_show(player, target):
    print(player.getName() + " can see " + target.getName() + " again")
```

Things to try:

```
/boss spawn
/boss status
/boss tnt
/boss phase2
/boss retarget

/vanish
/unvanish
```

---

## 10. Important Notes and Limitations

- Functions that require a *living* entity (`setAI`, `setTarget`, `setEntitySpeed`, `setEntityEquipment`, `getAI`, `getEntitySpeed`, `getEntityEquipment`) raise a runtime error when given a non-living entity such as a dropped item, arrow, or experience orb.
- `setTarget` requires the first argument to be a `Mob`-type entity specifically. Many passive entities (armor stands, item frames) are not `Mob`s and will raise an error even though they are living or entities.
- `setFuse`/`getFuse` only work on primed TNT and creepers. For a creeper, the value is its *maximum* fuse length, not a countdown already in progress.
- `setEntityEquipment` with an unknown slot name, or with a string that doesn't match a valid material name, raises a runtime error.
- `hidePlayer`/`showPlayer` affect visibility for one specific viewer only — they do not hide the target from everyone, and they do not stop the target from seeing the viewer.
- All state-changing calls run on the main thread automatically; you do not need to wrap them yourself even when calling from asynchronous contexts.

---

## 11. Function Reference

| Function | Description |
|---|---|
| `setPersistent(entity, value)` | Sets whether an entity persists through chunk unloads. |
| `isPersistent(entity)` | Returns whether an entity is persistent. |
| `setAI(entity, value)` | Enables or disables entity AI. |
| `getAI(entity)` | Returns whether AI is enabled. |
| `setTarget(mob, target)` | Forces a mob to target (or stop targeting) an entity. |
| `setEntitySpeed(entity, speed)` | Sets movement speed. |
| `getEntitySpeed(entity)` | Returns movement speed. |
| `setEntityEquipment(entity, slot, item)` | Sets an equipment slot. |
| `getEntityEquipment(entity, slot)` | Returns the item in an equipment slot. |
| `setFuse(entity, ticks)` | Sets a TNT/creeper fuse. |
| `getFuse(entity)` | Returns a TNT/creeper fuse value. |
| `createPoisonCloud(location, duration, radius)` | Spawns a poison area-effect cloud. |
| `hidePlayer(viewer, target)` | Hides one player from another. |
| `showPlayer(viewer, target)` | Shows a previously hidden player. |
| `setEntityGravity(entity, value)` | Sets whether an entity is affected by gravity. |
| `hasEntityGravity(entity)` | Returns whether gravity is enabled. |
| `setEntitySilent(entity, value)` | Suppresses an entity's ambient sounds. |
| `setEntityInvulnerable(entity, value)` | Sets damage immunity. |
| `isEntityInvulnerable(entity)` | Returns whether an entity is invulnerable. |
| `setEntityGlowing(entity, value)` | Sets the glowing outline effect. |

## 12. Event Reference

| Event | Parameters | Trigger |
|---|---|---|
| `on_player_hide` | `player`, `target` | `hidePlayer` is called. |
| `on_player_show` | `player`, `target` | `showPlayer` is called. |
