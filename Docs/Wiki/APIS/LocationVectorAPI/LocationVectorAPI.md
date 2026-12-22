# LocationVectorAPI

The LocationVectorAPI covers creating and manipulating `location` and `vector` values: coordinates, distance, direction, arithmetic, rotation, and conversion between the two types.

«Platform: Paper
API Type: Global Functions (constructors) + Object Types (`location`, `vector`)
Source: `bridge/LocationVectorApi.kt` (object `LocationVectorApi`)»

---

## 1. How It Works

```
var spawn = location(world, 0, 100, 0)
var offset = vector(5, 0, 5)

var target = spawn.add(offset)
print(target.getX() + ", " + target.getY() + ", " + target.getZ())
```

`location` methods that return a new location (`add`, `subtract`, `clone`, `midpoint`, `addXYZ`) always operate on a **clone**, leaving the original unchanged, unless noted otherwise. `vector` methods behave the same way.

---

## 2. Creating Locations and Vectors

### location(world, x, y, z, yaw, pitch)

| Parameter | Type | Required | Description |
|---|---|---|---|
| `world` | World, world name String, or world value | Yes | World for the location. |
| `x`, `y`, `z` | Number | Yes | Coordinates. |
| `yaw`, `pitch` | Number | No | Facing direction. Both default to `0`. |

```
var loc = location(player.getWorld(), 100, 64, -200)
var facingLoc = location(world, 0, 70, 0, 90, 0)
```

An unresolvable world (unknown name, or not a world value) raises an error.

### vector(x, y, z)

| Parameter | Type | Required | Description |
|---|---|---|---|
| `x`, `y`, `z` | Number | No | Components. All default to `0`. |

```
var v = vector(1, 0, 0)
```

### locationFromString(text)

Parses a location from a comma-separated string: `"world,x,y,z[,yaw,pitch]"`.

```
var loc = locationFromString("world,100,64,-200")
var facingLoc = locationFromString("world,100,64,-200,90,0")
```

Raises an error if the world is unknown, if fewer than 4 parts are given, or if x/y/z aren't valid numbers. `yaw`/`pitch` default to `0` if omitted or unparsable.

### vectorBetween(from, to)

Returns a vector representing the direction and distance from one location to another (`to - from`).

```
var direction = vectorBetween(player.getLocation(), target.getLocation())
```

---

## 3. Location: Coordinates

### location.getX() / getY() / getZ() / setX(value) / setY(value) / setZ(value)

Read/write raw (double-precision) coordinates. **Setters mutate the location in place** (unlike `add`/`subtract`, which return a new clone).

```
loc.setY(loc.getY() + 1)
```

### location.getBlockX() / getBlockY() / getBlockZ()

Return the coordinates rounded down to whole block numbers.

```
print(loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ())
```

### location.getYaw() / setYaw(value) / getPitch() / setPitch(value)

Read/write facing direction in degrees.

```
loc.setYaw(180)
```

### location.getWorld() / location.getWorldName()

`getWorld()` returns the world value; `getWorldName()` returns just its name as a string.

```
print(loc.getWorldName())
```

---

## 4. Location: Arithmetic and Distance

### location.add(...) / location.subtract(...)

Two calling forms — pass a vector, or three separate numbers:

```
var moved = loc.add(vector(1, 0, 0))
var moved2 = loc.add(1, 0, 0)
```

Both return a new location; the original `loc` is unchanged.

### location.addXYZ(x, y, z)

Equivalent to `add(x, y, z)` — always takes three separate numbers (no vector form). Returns a new location.

```
var moved = loc.addXYZ(0, 1, 0)
```

### location.distance(other) / location.distanceSquared(other)

Returns the straight-line distance (or squared distance, cheaper to compute, useful for comparisons) between two locations.

```
print(player.getLocation().distance(target.getLocation()))
```

**Both raise an error if the two locations are in different worlds** (Bukkit's own `distance`/`distanceSquared` throw in that case) — check `isInWorld`/world equality first if locations might be in different worlds.

### location.isWithinDistance(other, range)

Returns whether two locations are within `range` of each other. Unlike `distance`, this returns `false` for locations in different worlds rather than raising an error.

```
if player.getLocation().isWithinDistance(target.getLocation(), 10):
    print("Close enough!")
```

### location.midpoint(other)

Returns the point halfway between two locations. **Raises an error if the two locations are in different worlds** (division/addition on cross-world locations isn't meaningful).

```
var middle = loc.midpoint(otherLoc)
```

### location.isInWorld(world)

Returns whether the location is in a specific world (by world identity, not just name).

```
if loc.isInWorld(player.getWorld()):
    print("Same world as the player.")
```

---

## 5. Location: Direction and Blocks

### location.getDirection() / location.setDirection(vector)

Reads the unit vector the location's yaw/pitch points toward, or sets yaw/pitch to face a direction vector.

```
var facing = loc.getDirection()
loc.setDirection(vector(0, 0, 1))
```

### location.getBlock()

Returns the `block` at this location.

```
var block = loc.getBlock()
```

### location.toCenterLocation()

Returns a new location offset to the horizontal center of its block (adds 0.5 to X and Z, leaves Y unchanged — this does **not** center vertically).

```
var centered = loc.toCenterLocation()
```

### location.getChunk()

**Returns the chunk's coordinates as a string** in the form `"chunkX,chunkZ"` — not a chunk object with its own methods.

```
print(loc.getChunk())   // e.g. "6,-13"
```

### location.isChunkLoaded()

Returns whether the chunk containing this location is currently loaded.

```
if loc.isChunkLoaded():
    print("Chunk is loaded.")
```

---

## 6. Location: Conversion

### location.toVector()

Returns a `vector` with the same X/Y/Z (world, yaw, and pitch are dropped).

```
var v = loc.toVector()
```

### location.clone()

Returns an independent copy.

### location.toString()

Returns a string in the same format `locationFromString` accepts: `"world,x,y,z,yaw,pitch"`. Useful for storing a location as plain text (in a config, database, or custom tag) and reconstructing it later.

```
var saved = loc.toString()
var restored = locationFromString(saved)
```

---

## 7. Vector: Components

### vector.x / vector.y / vector.z (properties) and vector.getX() / getY() / getZ() / setX(value) / setY(value) / setZ(value)

Both property access and getter/setter methods work; setters mutate in place.

```
print(v.x)
v.setX(5)
```

---

## 8. Vector: Arithmetic

### vector.add(other) / vector.subtract(other)

Both return a new vector.

```
var sum = v1.add(v2)
```

### vector.multiply(scalar)

Scales the vector by a number. Returns a new vector.

```
var scaled = v.multiply(2.0)
```

### vector.divide(scalar)

Divides each component by a number. Returns a new vector. **Raises an error if `scalar` is exactly `0`.**

```
var halved = v.divide(2.0)
```

### vector.normalize()

Returns a new unit-length vector in the same direction. If the original vector has zero length, Bukkit's own normalize behaviour applies (this can produce `NaN` components — check `isZero()` first if the input could be a zero vector).

```
var direction = v.normalize()
```

### vector.isNormalized()

Returns whether the vector is already (approximately) unit length.

```
if not v.isNormalized():
    v = v.normalize()
```

### vector.isZero()

Returns whether the vector has zero length in every component.

```
if v.isZero():
    print("No direction.")
```

---

## 9. Vector: Geometry

### vector.length() / vector.lengthSquared()

Magnitude (or squared magnitude, cheaper, useful for comparisons).

```
print(v.length())
```

### vector.distance(other) / vector.distanceSquared(other)

Distance between two vectors treated as points.

```
print(v1.distance(v2))
```

### vector.dot(other)

Dot product.

```
print(v1.dot(v2))
```

### vector.cross(other)

Cross product. Returns a new vector perpendicular to both inputs.

```
var perpendicular = v1.cross(v2)
```

### vector.angle(other)

Angle between two vectors, in radians.

```
print(v1.angle(v2))
```

### vector.rotateAroundX(angle) / rotateAroundY(angle) / rotateAroundZ(angle)

Rotates the vector around an axis by `angle` radians. Returns a new vector.

```
var rotated = v.rotateAroundY(Math.PI / 2)
```

### vector.midpoint(other)

Midpoint between two vectors treated as points. Returns a new vector.

---

## 10. Vector: Conversion

### vector.toLocation(world)

Converts to a `location` in the given world, with yaw/pitch at `0`.

```
var loc = v.toLocation(player.getWorld())
```

### vector.toArray()

Returns `[x, y, z]` as an array.

```
var components = v.toArray()
```

### vector.clone()

Returns an independent copy.

---

## 11. Complete Example: Teleport Pad

```
function teleportToward(player, direction, distance):
    var moveVector = direction.normalize().multiply(distance)
    var destination = player.getLocation().add(moveVector)
    player.teleport(destination)

function dashCommand(sender, command):
    teleportToward(sender, sender.getLocation().getDirection(), 10)

registerSlashCommand("dash", "Teleports you forward", "dashCommand")
setSlashCommandPlayerOnly("dash", true)
```

---

## 12. Jackpot Example: Waypoint System with Saved Locations

This example combines location serialization (`toString`/`locationFromString`), distance checks, direction vectors, and vector math to build a simple persistent waypoint system.

```
var waypointsDb = database()
waypointsDb.connect("waypoints.db")
waypointsDb.createTable("waypoints", "owner TEXT, name TEXT, location TEXT, PRIMARY KEY (owner, name)")

// ---------- /waypoint set ----------
function waypointSetCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /waypoint set <name>")
        return false

    var name = command.getArgument(0)
    var loc = sender.getLocation()

    waypointsDb.upsert("waypoints", {
        "owner": sender.getUniqueId(),
        "name": name,
        "location": loc.toString()
    }, "name")

    sender.sendMessage("Waypoint '" + name + "' saved at " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ())
    return true

// ---------- /waypoint tp ----------
function waypointTpCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /waypoint tp <name>")
        return false

    var name = command.getArgument(0)
    var row = waypointsDb.get("waypoints", "owner = '" + sender.getUniqueId() + "' AND name = '" + name + "'")

    if row == null:
        sender.sendMessage("No waypoint named '" + name + "'")
        return false

    var destination = locationFromString(row.get("location"))
    sender.teleport(destination)
    sender.sendMessage("Teleported to '" + name + "'")
    return true

// ---------- /waypoint distance ----------
function waypointDistanceCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /waypoint distance <name>")
        return false

    var name = command.getArgument(0)
    var row = waypointsDb.get("waypoints", "owner = '" + sender.getUniqueId() + "' AND name = '" + name + "'")

    if row == null:
        sender.sendMessage("No waypoint named '" + name + "'")
        return false

    var target = locationFromString(row.get("location"))

    if not sender.getLocation().isInWorld(target.getWorld()):
        sender.sendMessage("That waypoint is in a different world.")
        return true

    var distance = sender.getLocation().distance(target)
    sender.sendMessage("Distance to '" + name + "': " + distance + " blocks")
    return true

// ---------- /waypoint compass ----------
function waypointCompassCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /waypoint compass <name>")
        return false

    var name = command.getArgument(0)
    var row = waypointsDb.get("waypoints", "owner = '" + sender.getUniqueId() + "' AND name = '" + name + "'")

    if row == null:
        sender.sendMessage("No waypoint named '" + name + "'")
        return false

    var target = locationFromString(row.get("location"))

    if not sender.getLocation().isInWorld(target.getWorld()):
        sender.sendMessage("That waypoint is in a different world.")
        return true

    var direction = vectorBetween(sender.getLocation(), target)

    if direction.isZero():
        sender.sendMessage("You're already there!")
        return true

    var normalized = direction.normalize()
    sender.sendMessage("Direction: " + normalized.x + ", " + normalized.y + ", " + normalized.z)
    sender.sendMessage("Distance: " + direction.length() + " blocks")
    return true

// ---------- /waypoint list ----------
function waypointListCommand(sender, command):
    var rows = waypointsDb.query("SELECT name FROM waypoints WHERE owner = '" + sender.getUniqueId() + "'")

    if rows.size() == 0:
        sender.sendMessage("You have no saved waypoints.")
        return true

    sender.sendMessage("§6Your waypoints:")

    for row in rows:
        sender.sendMessage("§f- " + row.get("name"))

    return true

// ---------- dispatcher ----------
function waypointCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /waypoint <set|tp|distance|compass|list> [name]")
        return false

    var action = command.getArgument(0).toLowerCase()

    if action == "set":
        return waypointSetCommand(sender, command)
    if action == "tp":
        return waypointTpCommand(sender, command)
    if action == "distance":
        return waypointDistanceCommand(sender, command)
    if action == "compass":
        return waypointCompassCommand(sender, command)
    if action == "list":
        return waypointListCommand(sender, command)

    sender.sendMessage("Unknown action: " + action)
    return false

registerSlashCommand("waypoint", "Manages personal waypoints", "waypointCommand")
setSlashCommandPlayerOnly("waypoint", true)
setSlashCommandUsage("waypoint", "/waypoint <set|tp|distance|compass|list> [name]")
```

Things to try:

```
/waypoint set home
/waypoint list
/waypoint distance home
/waypoint compass home
/waypoint tp home
```

---

## 13. Important Notes and Limitations

- `location.distance()`, `distanceSquared()`, and `midpoint()` all **raise an error** when the two locations are in different worlds. `isWithinDistance()` returns `false` instead of raising an error in that same situation — prefer it, or check `isInWorld` first, when locations might cross worlds.
- `location.getChunk()` returns a plain `"x,z"` string, not a chunk object — there is no way to query chunk-level data (entities in chunk, load state beyond the location's own `isChunkLoaded()`) through this return value alone.
- `vector.divide(0)` raises an error rather than producing infinity or `NaN`.
- `vector.normalize()` on a zero-length vector follows Bukkit's own behaviour, which can produce `NaN` components — call `isZero()` first if the vector might have zero length (for example, the result of `vectorBetween` when two locations are identical).
- Location setters (`setX`, `setY`, `setZ`, `setYaw`, `setPitch`, `setDirection`) mutate the location object in place; arithmetic methods (`add`, `subtract`, `addXYZ`, `clone`, `midpoint`, `toCenterLocation`) return a new location and leave the original unchanged. The same in-place-vs-clone split applies to `vector`'s setters vs. its arithmetic methods.
- `toCenterLocation()` only centers the X and Z axes (adds 0.5 to each) — it does not change Y at all, so it does not "center" a location vertically within a block.

---

## 14. Function Reference

| Function | Description |
|---|---|
| `location(world, x, y, z, yaw, pitch)` | Creates a location. |
| `vector(x, y, z)` | Creates a vector. |
| `locationFromString(text)` | Parses `"world,x,y,z[,yaw,pitch]"`. |
| `vectorBetween(from, to)` | Returns the vector from one location to another. |

## 15. Method Reference: location

| Method | Description |
|---|---|
| `getX()` / `getY()` / `getZ()` / `setX()` / `setY()` / `setZ()` | Raw coordinates. |
| `getBlockX()` / `getBlockY()` / `getBlockZ()` | Whole-block coordinates. |
| `getYaw()` / `setYaw()` / `getPitch()` / `setPitch()` | Facing direction. |
| `getWorld()` / `getWorldName()` | World value / name. |
| `add(...)` / `subtract(...)` / `addXYZ(x,y,z)` | Arithmetic (returns new location). |
| `distance(other)` / `distanceSquared(other)` | Distance (errors across worlds). |
| `isWithinDistance(other, range)` | Distance check, safe across worlds. |
| `midpoint(other)` | Midpoint (errors across worlds). |
| `isInWorld(world)` | World identity check. |
| `getDirection()` / `setDirection(vector)` | Facing vector. |
| `getBlock()` | Block at this location. |
| `toCenterLocation()` | Centers X/Z only. |
| `getChunk()` | Chunk coordinates as a string. |
| `isChunkLoaded()` | Chunk load state. |
| `toVector()` | Converts to a vector. |
| `clone()` | Independent copy. |
| `toString()` | Serializes for `locationFromString`. |

## 16. Method Reference: vector

| Method | Description |
|---|---|
| `x` / `y` / `z` (properties), `getX()` / `getY()` / `getZ()` / `setX()` / `setY()` / `setZ()` | Components. |
| `add(other)` / `subtract(other)` / `multiply(scalar)` / `divide(scalar)` | Arithmetic (returns new vector). |
| `normalize()` / `isNormalized()` / `isZero()` | Normalization. |
| `length()` / `lengthSquared()` | Magnitude. |
| `distance(other)` / `distanceSquared(other)` | Distance as points. |
| `dot(other)` / `cross(other)` / `angle(other)` | Geometry. |
| `rotateAroundX/Y/Z(angle)` | Rotation. |
| `midpoint(other)` | Midpoint as points. |
| `toLocation(world)` | Converts to a location. |
| `toArray()` | Returns `[x, y, z]`. |
| `clone()` | Independent copy. |
