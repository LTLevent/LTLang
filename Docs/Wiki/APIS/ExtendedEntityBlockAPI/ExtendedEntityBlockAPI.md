# ExtendedEntityBlockAPI

The ExtendedEntityBlockAPI adds extra methods directly onto the `entity` and `block` object types scripts already get from events and lookups — velocity control, passengers, persistent custom tags, fire ticks, and extended block inspection (block data strings, biome, drops, metadata, relative blocks).

«Platform: Paper
API Type: Object Type Extensions (`entity`, `block`)
Source: `bridge/ExtendedEntityBlockApi.kt` (object `ExtendedEntityBlockApi`)»

These are not global functions — they are methods you call directly on any `entity` or `block` value your script already has (from an event parameter, `getNearbyEntities`, `spawnEntity`, a location's block, etc.).

---

## 1. How It Works

```
on_entity_spawn(entity, entityType, location):
    entity.setPersistent(true)
    entity.setCustomTag("spawnedBy", "myScript")
    entity.launch(location.getDirection(), 1.5)
```

Methods that change entity or block state run on the main thread automatically. Methods that only read state run immediately, synchronously.

---

## 2. Entity: Basic Flags

### entity.setAI(value) / entity.hasAI()

Enables/disables AI. Only valid on living entities — calling `setAI` on a non-living entity raises a runtime error; `hasAI()` on a non-living entity returns `false` instead of erroring.

```
zombie.setAI(false)
print(zombie.hasAI())
```

### entity.setSilent(value) / entity.isSilent()

Suppresses the entity's ambient sounds. `value` defaults to `false` if omitted — calling `setSilent()` with no argument actually turns silence **off**.

```
entity.setSilent(true)
```

### entity.setInvulnerable(value) / entity.isInvulnerable()

Makes the entity immune to all damage. `value` defaults to `false` if omitted.

```
bossEntity.setInvulnerable(true)
```

### entity.setFireTicks(ticks) / entity.getFireTicks()

Sets or reads how many ticks the entity will remain on fire. `0` extinguishes immediately.

```
entity.setFireTicks(100)
print(entity.getFireTicks())
```

### entity.setPersistent(value) / entity.isPersistent()

Controls whether the entity is saved with the world and exempt from normal despawn rules. `value` defaults to `true` if omitted.

```
entity.setPersistent(true)
```

---

## 3. Entity: Nearby Entities and Passengers

### entity.getNearbyEntities(x, y, z)

Returns every entity within a box of half-extents `x`, `y`, `z` around this entity (not a sphere — a bounding box).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `x`, `y`, `z` | Number | No | Half-width of the search box on each axis. All default to `5.0`. |

```
for nearby in entity.getNearbyEntities(10, 5, 10):
    print(nearby.getType())
```

### entity.getPassengers()

Returns an array of entities currently riding this entity.

```
for passenger in boat.getPassengers():
    print(passenger.getType())
```

### entity.addPassenger(passenger) / entity.removePassenger(passenger)

Adds or removes a riding entity. Both return `true` if the operation succeeded (Bukkit itself decides this — for example, a vehicle already full, or an entity that can't ride this one, will fail silently by returning `false`).

```
if not boat.addPassenger(player):
    player.sendMessage("Could not board.")
```

### entity.eject()

Removes all passengers from this entity at once. Returns `true` if at least one passenger was ejected.

```
vehicle.eject()
```

### entity.getVehicle()

Returns the entity this entity is currently riding, or `null` if not riding anything.

```
var mount = player.getVehicle()

if mount != null:
    print("Riding: " + mount.getType())
```

---

## 4. Entity: Custom Persistent Tags

These store a string value directly on the entity's persistent data container, so it survives server restarts and chunk reloads (unlike a script-side map, which is lost on restart unless you save it yourself).

### entity.setCustomTag(key, value)

| Parameter | Type | Required | Description |
|---|---|---|---|
| `key` | String | Yes | Tag key. Automatically lowercased and sanitised (non `a-z0-9._-` characters become `_`) before storage. |
| `value` | String | No | Value to store. Defaults to an empty string. |

```
entity.setCustomTag("owner", player.getName())
```

### entity.getCustomTag(key)

Returns the stored value, or `null` if the key was never set (or if `key` is omitted).

```
var owner = entity.getCustomTag("owner")
```

### entity.hasCustomTag(key)

Returns whether a key has a stored value.

```
if entity.hasCustomTag("owner"):
    print("This entity has an owner tag.")
```

### entity.removeCustomTag(key)

Removes a stored tag. Returns `null` either way (success or key not present).

```
entity.removeCustomTag("owner")
```

Because the key is sanitised the same way every time, `"My Key"` and `"my-key"` are **not** the same stored key (spaces become underscores, but case and punctuation differences otherwise matter) — be consistent with the key string you use.

---

## 5. Entity: Velocity and Movement

### entity.addVelocity(vector) or entity.addVelocity(x, y, z)

Adds to the entity's current velocity (does not replace it).

```
entity.addVelocity(0, 0.5, 0)
```

### entity.launch(vector, power) or entity.launch(x, y, z, power)

Sets the entity's velocity to a direction (normalized automatically) times a power. If the direction has zero length, launches straight up instead.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `vector` or `x, y, z` | Vector or 3 numbers | Yes | Direction to launch toward. |
| `power` | Number | No | Speed multiplier. Defaults to `1.0`. |

```
entity.launch(player.getLocation().getDirection(), 2.0)
entity.launch(0, 1, 0, 1.5)
```

### entity.knockback(source, horizontal, vertical)

Pushes the entity away from a location or entity, horizontally in the direction away from `source`, plus a fixed vertical component.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `source` | Location or entity | Yes | Point to push away from. |
| `horizontal` | Number | No | Horizontal push strength. Defaults to `0.5`. |
| `vertical` | Number | No | Vertical push strength (same every time, not falloff-scaled). Defaults to `0.5`. |

```
entity.knockback(player.getLocation(), 1.0, 0.6)
```

### entity.pullTowards(target, strength)

Pulls the entity toward a location or entity, in a straight line (including vertically), at a constant strength regardless of distance.

```
entity.pullTowards(blackHoleLocation, 0.3)
```

### entity.stop()

Sets the entity's velocity to zero on all axes.

```
entity.stop()
```

### entity.getVelocityLength()

Returns the magnitude (speed) of the entity's current velocity vector.

```
if entity.getVelocityLength() > 2.0:
    print("Moving fast!")
```

---

## 6. Entity: Lifetime

### entity.getTicksLived() / entity.setTicksLived(ticks)

Reads or sets how many ticks the entity has existed. Some vanilla despawn rules key off this value for certain entity types.

```
print(entity.getTicksLived())
entity.setTicksLived(0)
```

---

## 7. Block: Data and Inspection

### block.getBlockData() / block.setBlockData(data)

Reads or writes the block's full data string (material plus block-state properties, e.g. `"minecraft:oak_stairs[facing=north,half=top]"`).

```
var data = block.getBlockData()
block.setBlockData("minecraft:redstone_wire[power=15]")
```

An invalid data string raises an error from Bukkit's own parser (`Bukkit.createBlockData`).

### block.getBiome()

Returns the biome name at this block's location.

```
print(block.getBiome())
```

### block.getTemperature()

Returns the block's biome temperature value (a decimal, used by vanilla for things like snow/ice formation).

```
print(block.getTemperature())
```

### block.isPassable()

Returns whether entities can move through this block (air, grass, open doors, etc.).

```
if block.isPassable():
    print("Can walk through.")
```

### block.getDrops(tool)

Returns the items this block would drop if broken, optionally as if broken with a specific tool (affecting fortune/silk touch/tool-requirement results).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `tool` | Item | No | Tool to simulate breaking with. If omitted, uses default (hand) drops. |

```
for drop in block.getDrops():
    print(drop.getType())

var pickaxeDrops = block.getDrops(diamondPickaxe)
```

### block.getRelative(...)

Returns a block offset from this one. Two calling forms:

```
block.getRelative(0, 1, 0)       // by dx, dy, dz
block.getRelative("UP")          // by face name: UP, DOWN, NORTH, SOUTH, EAST, WEST, etc.
```

If the first argument is a number, the three-number form is used. Otherwise, a block face name is expected; an unrecognised face name silently falls back to `UP` rather than raising an error.

---

## 8. Block: Metadata

Unlike custom tags on entities, this metadata uses Bukkit's `Metadata` system, which is tied to the plugin instance and is **not persistent** — it does not survive a server restart.

### block.setMetadata(key, value) / block.getMetadata(key) / block.removeMetadata(key)

```
block.setMetadata("claimedBy", player.getName())
print(block.getMetadata("claimedBy"))
block.removeMetadata("claimedBy")
```

`getMetadata` returns `null` if the key was never set on this block (or if multiple plugins set the same key, returns only the first registered value).

---

## 9. Complete Example: Tagged, Launched Mob

```
on_entity_spawn(entity, entityType, location):
    if entityType == "BLAZE":
        entity.setCustomTag("spawnReason", "arena")
        entity.setPersistent(true)
        entity.launch(0, 1, 0, 0.8)
```

---

## 10. Jackpot Example: Claimable Blocks and a Knockback Arena

This example combines block metadata for a claim system, entity custom tags for ownership tracking, and velocity methods for an arena ability.

```
// ---------- block claiming ----------
function claimBlockCommand(sender, command):
    var target = sender.getTargetBlock(10)

    if target == null:
        sender.sendMessage("No block in range.")
        return false

    var existingOwner = target.getMetadata("claimedBy")

    if existingOwner != null:
        sender.sendMessage("Already claimed by " + existingOwner)
        return false

    target.setMetadata("claimedBy", sender.getName())
    sender.sendMessage("Claimed this block. (Note: claims are lost on server restart.)")
    return true

registerSlashCommand("claim", "Claims the block you're looking at", "claimBlockCommand")
setSlashCommandPlayerOnly("claim", true)

function unclaimBlockCommand(sender, command):
    var target = sender.getTargetBlock(10)

    if target == null:
        sender.sendMessage("No block in range.")
        return false

    var owner = target.getMetadata("claimedBy")

    if owner != sender.getName():
        sender.sendMessage("You don't own this block.")
        return false

    target.removeMetadata("claimedBy")
    sender.sendMessage("Unclaimed.")
    return true

registerSlashCommand("unclaim", "Unclaims the block you're looking at", "unclaimBlockCommand")
setSlashCommandPlayerOnly("unclaim", true)

// ---------- block info ----------
function blockInfoCommand(sender, command):
    var target = sender.getTargetBlock(10)

    if target == null:
        sender.sendMessage("No block in range.")
        return false

    sender.sendMessage("Data: " + target.getBlockData())
    sender.sendMessage("Biome: " + target.getBiome())
    sender.sendMessage("Passable: " + target.isPassable())

    var owner = target.getMetadata("claimedBy")

    if owner != null:
        sender.sendMessage("Claimed by: " + owner)

    return true

registerSlashCommand("blockinfo", "Shows info about the targeted block", "blockInfoCommand")
setSlashCommandPlayerOnly("blockinfo", true)

// ---------- tagged arena mobs ----------
on_entity_spawn(entity, entityType, location):
    if entityType == "ZOMBIE" or entityType == "SKELETON":
        entity.setCustomTag("arenaMob", "true")
        entity.setPersistent(true)

function clearArenaMobs(center, radius):
    for nearby in center.getNearbyEntities(radius, radius, radius):
        if nearby.hasCustomTag("arenaMob"):
            nearby.remove()

function clearArenaCommand(sender, command):
    clearArenaMobs(sender.getLocation(), 20)
    sender.sendMessage("Cleared tagged arena mobs nearby.")

registerSlashCommand("cleararena", "Removes tagged arena mobs nearby", "clearArenaCommand")
setSlashCommandPermission("cleararena", "ltlang.admin")

// ---------- knockback ability ----------
function slamCommand(sender, command):
    var center = sender.getLocation()

    for nearby in center.getNearbyEntities(6, 4, 6):
        if nearby != sender:
            nearby.knockback(center, 1.5, 0.8)

    sender.getInventory()  // no-op placeholder for further logic
    sender.sendMessage("§6You slammed the ground!")

registerSlashCommand("slam", "Knocks back nearby entities", "slamCommand")
setSlashCommandPlayerOnly("slam", true)
setSlashCommandCooldown("slam", 8)

// ---------- pull ability ----------
function pullCommand(sender, command):
    var center = sender.getLocation()

    for nearby in center.getNearbyEntities(10, 6, 10):
        if nearby != sender:
            nearby.pullTowards(center, 0.4)

    sender.sendMessage("§dPulled nearby entities toward you!")

registerSlashCommand("pull", "Pulls nearby entities toward you", "pullCommand")
setSlashCommandPlayerOnly("pull", true)
setSlashCommandCooldown("pull", 10)
```

Things to try:

```
/claim
/blockinfo
/unclaim
/slam
/pull
/cleararena
```

---

## 11. Important Notes and Limitations

- Entity flag methods (`setAI`, `hasAI`) that require a living entity raise an error (`setAI`) or just return `false` (`hasAI`) on non-living entities — the two are not symmetric.
- `setSilent(value)` and `setInvulnerable(value)` both default `value` to `false` if omitted, which is the **opposite** convention from most other boolean setters in LTLang (which usually default to `true`). Always pass the value explicitly to avoid surprises.
- `setCustomTag`/`getCustomTag`/etc. persist with the entity (survive restarts); `setMetadata`/`getMetadata` on blocks do **not** persist (lost on restart) — do not assume the two systems behave the same way.
- Custom tag keys are automatically lowercased and sanitised (non `[a-z0-9._-]` characters become `_`). `"My Key"` becomes `"my_key"` internally — be consistent in how you spell keys across your script.
- `getRelative` silently defaults to the `UP` face if you pass an unrecognised face name string, rather than raising an error.
- `knockback`'s vertical component is a fixed value, not scaled by distance the way the horizontal component is — very close and very far pushes get the same vertical lift.
- `addPassenger`/`removePassenger` return `true`/`false` based on whether Bukkit's own vehicle rules allowed it; they do not raise an error for an invalid pairing, they just return `false`.

---

## 12. Method Reference: entity

| Method | Description |
|---|---|
| `setAI(value)` / `hasAI()` | Enable/disable or check AI (living entities only). |
| `setSilent(value)` / `isSilent()` | Suppress ambient sounds. |
| `setInvulnerable(value)` / `isInvulnerable()` | Damage immunity. |
| `setFireTicks(ticks)` / `getFireTicks()` | Fire duration. |
| `setPersistent(value)` / `isPersistent()` | Despawn exemption. |
| `getNearbyEntities(x, y, z)` | Entities in a bounding box around this one. |
| `getPassengers()` | Entities currently riding this one. |
| `addPassenger(entity)` / `removePassenger(entity)` | Add/remove a rider. |
| `eject()` | Removes all passengers. |
| `getVehicle()` | The entity this one is riding, or `null`. |
| `setCustomTag(key, value)` / `getCustomTag(key)` / `hasCustomTag(key)` / `removeCustomTag(key)` | Persistent string tags. |
| `addVelocity(vector)` | Adds to current velocity. |
| `launch(vector, power)` | Sets velocity to a normalized direction times power. |
| `knockback(source, horizontal, vertical)` | Pushes away from a point. |
| `pullTowards(target, strength)` | Pulls toward a point. |
| `stop()` | Zeroes velocity. |
| `getVelocityLength()` | Current speed. |
| `getTicksLived()` / `setTicksLived(ticks)` | Entity age in ticks. |

## 13. Method Reference: block

| Method | Description |
|---|---|
| `getBlockData()` / `setBlockData(data)` | Full block data string. |
| `getBiome()` | Biome name. |
| `getTemperature()` | Biome temperature value. |
| `isPassable()` | Whether entities can move through. |
| `getDrops(tool)` | Items this block would drop. |
| `getRelative(dx, dy, dz)` / `getRelative(face)` | Offset block by coordinates or face name. |
| `getMetadata(key)` / `setMetadata(key, value)` / `removeMetadata(key)` | Non-persistent block metadata. |
