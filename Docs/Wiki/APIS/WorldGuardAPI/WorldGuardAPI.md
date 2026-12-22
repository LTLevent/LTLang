# WorldGuardAPI

WorldGuardAPI is a **read-only** bridge to the separate WorldGuard plugin's protected regions: checking which regions exist at a location, their owners/members/flags/bounds, and basic build-permission checks. **There are no functions to create, modify, or delete regions** — this API can only query region data that already exists; region management itself must be done through WorldGuard's own commands or API directly.

«Platform: Paper
API Type: Global Functions
Source: `bridge/WorldGuardApi.kt` (object `WorldGuardApi`)»

**Requires the separate WorldGuard plugin to be installed.** Without it, every function except `isWorldGuardAvailable()` raises a runtime error.

---

## 1. How It Works

```
if isWorldGuardAvailable():
    var regionIds = getRegionIds(player.getLocation())
    print("Regions here: " + regionIds)
else:
    print("WorldGuard is not installed.")
```

Every function that takes a `location` requires WorldGuard to be available, raising an error otherwise. Functions that also take a region `id` additionally return a safe default (`null`, `false`, an empty array, or `0`, depending on the function) if the region doesn't exist at that location — rather than raising a separate error for a missing region.

---

## 2. Availability

### isWorldGuardAvailable()

Returns whether WorldGuard is installed. Cached after the first check for the server's lifetime (same caching behavior as PlaceholderAPI's availability check).

```
if isWorldGuardAvailable():
    print("WorldGuard found.")
```

---

## 3. Finding Regions at a Location

### isRegionProtected(location)

Returns whether any region exists at a location (a quick boolean check).

```
if isRegionProtected(player.getLocation()):
    print("You're in a protected region.")
```

### hasAnyRegion(location)

Identical in effect to `isRegionProtected` — both check whether the applicable-regions count is greater than zero. Two names for the same check.

```
if hasAnyRegion(player.getLocation()):
    print("A region applies here.")
```

### getRegionIds(location)

Returns an array of every region ID that applies at a location (regions can overlap, so this can return more than one).

```
for regionId in getRegionIds(player.getLocation()):
    print(regionId)
```

### getRegionCount(location)

Returns the number of applicable regions at a location.

```
print(getRegionCount(player.getLocation()))
```

### isInRegion(location, regionId)

Returns whether a specific region (by ID, case-insensitive) applies at a location.

```
if isInRegion(player.getLocation(), "spawn"):
    print("In the spawn region.")
```

### getHighestPriorityRegion(location)

Returns the ID of the region with the highest priority among those applying at a location (WorldGuard regions have a priority value used to resolve overlapping-region conflicts), or `null` if none apply.

```
var topRegion = getHighestPriorityRegion(player.getLocation())
```

### getAllRegionIds(location)

Returns **every** region ID defined in the location's world, regardless of whether it applies at that specific location — `location` here is only used to determine which world to look in.

```
for regionId in getAllRegionIds(player.getLocation()):
    print(regionId)
```

### regionExists(location, regionId)

Returns whether a specific region ID exists in the location's world (again, `location` just selects the world).

```
if regionExists(somewhereInTheWorld, "arena"):
    print("The 'arena' region exists in this world.")
```

---

## 4. Region Details

All of these take a `location` (to resolve which world/region-manager to query) and a `regionId`, and return a default value (shown per function) if the region doesn't exist there.

### getRegionPriority(location, regionId)

Returns the region's priority number, or `null` if not found.

### getRegionType(location, regionId)

Returns the region's shape type name (e.g. `"CUBOID"`, `"POLYGON"`, `"GLOBAL"`), or `null`.

### getRegionBounds(location, regionId)

Returns a map with `minX`, `minY`, `minZ`, `maxX`, `maxY`, `maxZ`, or `null` if not found. For non-cuboid region types, this still returns the region's bounding box (its overall min/max extents), not its exact shape.

```
var bounds = getRegionBounds(location, "arena")
print(bounds.get("minX") + " to " + bounds.get("maxX"))
```

### getRegionArea(location, regionId)

Returns the volume of the region's bounding box (width × height × depth, each +1 to include both boundary blocks), or `0.0` if not found. Like `getRegionBounds`, this is the bounding-box volume, not the exact volume of a non-cuboid shape.

```
print(getRegionArea(location, "arena") + " cubic blocks (bounding box)")
```

### getRegionCenter(location, regionId)

Returns a `location` at the center of the region's bounding box, or `null` if not found.

```
var center = getRegionCenter(location, "arena")
```

### getRegionParent(location, regionId)

Returns the ID of the region's parent region (WorldGuard regions can be nested in a parent/child hierarchy), or `null` if it has no parent or doesn't exist.

```
print(getRegionParent(location, "arena-vip-section"))
```

### getRegionFlag(location, regionId, flagName)

Returns the string value of a specific flag set on the region (e.g. `"pvp"`, `"build"`), or `null` if the flag isn't set, the flag name isn't recognised, or the region doesn't exist.

```
var pvpFlag = getRegionFlag(location, "arena", "pvp")
```

### getRegionFlags(location, regionId)

Returns every flag currently set on the region as a map of flag name to string value.

```
var flags = getRegionFlags(location, "arena")

for flagName in flags.keys():
    print(flagName + " = " + flags.get(flagName))
```

---

## 5. Ownership and Membership

### getRegionOwners(location, regionId) / getRegionMembers(location, regionId)

Return arrays of player UUID strings who are owners/members of the region. Returns an empty array if the region doesn't exist.

```
for ownerUuid in getRegionOwners(location, "myhouse"):
    print(ownerUuid)
```

### isRegionOwner(location, regionId, player)

Returns whether a specific player is an owner of the region.

```
if isRegionOwner(location, "myhouse", player):
    print("You own this region.")
```

### isRegionMember(location, regionId, player)

Returns whether a player is a **member or an owner** of the region (members and owners are both included in this check, unlike `isRegionOwner`, which is owners only).

```
if isRegionMember(location, "myhouse", player):
    print("You have access to this region.")
```

### isLocationInAnyRegionOwnedBy(location, player)

Returns whether any region applicable at a location is owned (specifically owned, not just a member) by a given player.

```
if isLocationInAnyRegionOwnedBy(location, player):
    print("This player owns a region here.")
```

---

## 6. Build Permission Check

### canPlayerBuild(location, player)

A simplified build-permission approximation: returns `true` if **no region applies** at the location (open world), or if the player is an owner or member of **any** applicable region. Returns `false` otherwise.

```
if not canPlayerBuild(blockLocation, player):
    cancelEvent()
    player.sendMessage("You can't build here.")
```

**This is a simplified check, not WorldGuard's actual build-permission resolution.** It does not account for: the region's actual `build` flag value (allow/deny/none), flag inheritance from parent regions, region priority resolution when regions overlap with conflicting settings, or any WorldGuard bypass permission a player might have (e.g. `worldguard.region.bypass`). For protection logic that must exactly match what WorldGuard itself would allow, you likely need a closer integration than this convenience function provides — treat it as a reasonable approximation for simple scripts, not a drop-in replacement for WorldGuard's own protection enforcement.

---

## 7. Complete Example: Simple Build Protection

```
on_block_place(player, block) ignoreCancelled=true:
    if not canPlayerBuild(block.getLocation(), player):
        cancelEvent()
        player.sendMessage("§cYou don't have permission to build here.")

on_block_break(player, block) ignoreCancelled=true:
    if not canPlayerBuild(block.getLocation(), player):
        cancelEvent()
        player.sendMessage("§cYou don't have permission to break blocks here.")
```

---

## 8. Jackpot Example: Region Info and PvP Zone Announcer

This example combines region lookup, flag checking, ownership/membership checks, and bounding-box info into a region-info command and a PvP-zone entry announcer.

```
// ---------- /whereami ----------
function whereAmICommand(sender, command):
    if not isWorldGuardAvailable():
        sender.sendMessage("WorldGuard is not installed.")
        return false

    var location = sender.getLocation()

    if not hasAnyRegion(location):
        sender.sendMessage("You are not in any protected region.")
        return true

    var regionIds = getRegionIds(location)
    var topRegion = getHighestPriorityRegion(location)

    sender.sendMessage("§6Regions here: " + regionIds)
    sender.sendMessage("§6Highest priority: " + topRegion)

    if isRegionMember(location, topRegion, sender):
        sender.sendMessage("§aYou have access to this region.")
    else:
        sender.sendMessage("§cYou do not have access to this region.")

    return true

registerSlashCommand("whereami", "Shows region info for your location", "whereAmICommand")
setSlashCommandPlayerOnly("whereami", true)

// ---------- /regioninfo ----------
function regionInfoCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /regioninfo <regionId>")
        return false

    if not isWorldGuardAvailable():
        sender.sendMessage("WorldGuard is not installed.")
        return false

    var regionId = command.getArgument(0)
    var location = sender.getLocation()

    if not regionExists(location, regionId):
        sender.sendMessage("No such region: " + regionId)
        return false

    var bounds = getRegionBounds(location, regionId)
    var owners = getRegionOwners(location, regionId)
    var members = getRegionMembers(location, regionId)
    var flags = getRegionFlags(location, regionId)

    sender.sendMessage("§6--- Region: " + regionId + " ---")
    sender.sendMessage("Type: " + getRegionType(location, regionId))
    sender.sendMessage("Priority: " + getRegionPriority(location, regionId))
    sender.sendMessage("Bounds: (" + bounds.get("minX") + "," + bounds.get("minY") + "," + bounds.get("minZ") + ") to (" + bounds.get("maxX") + "," + bounds.get("maxY") + "," + bounds.get("maxZ") + ")")
    sender.sendMessage("Owners: " + owners.size() + " | Members: " + members.size())

    if flags.keys().size() > 0:
        sender.sendMessage("Flags:")
        for flagName in flags.keys():
            sender.sendMessage("  " + flagName + " = " + flags.get(flagName))

    return true

registerSlashCommand("regioninfo", "Shows detailed info about a region", "regionInfoCommand")
setSlashCommandPlayerOnly("regioninfo", true)
setSlashCommandPermission("regioninfo", "ltlang.admin")

// ---------- PvP zone entry announcer ----------
var playerInPvpZone = {}

on_move(player, from, to):
    if not isWorldGuardAvailable():
        return

    var wasInPvp = playerInPvpZone.get(player.getUniqueId()) or false
    var isInPvp = false

    for regionId in getRegionIds(to):
        var pvpFlag = getRegionFlag(to, regionId, "pvp")
        if pvpFlag == "allow":
            isInPvp = true
            break

    if isInPvp and not wasInPvp:
        player.sendMessage("§c§lEntering PvP Zone!")
        playerInPvpZone.set(player.getUniqueId(), true)
    elif not isInPvp and wasInPvp:
        player.sendMessage("§a§lLeaving PvP Zone")
        playerInPvpZone.set(player.getUniqueId(), false)
```

Things to try:

```
/whereami
/regioninfo spawn
(walk in and out of a region flagged pvp=allow)
```

---

## 9. Important Notes and Limitations

- **This API cannot create, edit, or delete regions** — it is query-only. All region management must happen through WorldGuard's own commands (`/rg define`, etc.) or a direct WorldGuard API integration outside LTLang.
- `canPlayerBuild` is a **simplified approximation**, not WorldGuard's actual protection logic — it doesn't check the region's `build` flag, flag inheritance, region priority conflict resolution, or WorldGuard bypass permissions. Don't rely on it as a complete replacement for WorldGuard's own enforcement if exact behavior matching matters.
- `isRegionProtected` and `hasAnyRegion` are identical — both just check whether the applicable region count is greater than zero.
- `isRegionMember` includes **both owners and members** in its check; `isRegionOwner` is owners only — these are not the same check despite similar names.
- Every function taking just a `regionId` and a `location` returns a safe default (`null`, `false`, `0`, `0.0`, or an empty array/map, depending on the function) if that specific region doesn't exist — it does not raise an error for an unknown region ID, only for WorldGuard being completely unavailable.
- `getRegionBounds`/`getRegionArea` always describe the region's **bounding box**, even for non-cuboid shapes (polygons, etc.) — these are not exact-shape measurements for irregularly-shaped regions.
- `on_move` (used in the PvP zone example) fires extremely frequently — calling WorldGuard lookup functions inside it on every movement can be noticeably expensive on a busy server; consider throttling or only checking when the player's block position actually changes.

---

## 10. Function Reference

| Function | Description |
|---|---|
| `isWorldGuardAvailable()` | Returns whether WorldGuard is installed (cached). |
| `isRegionProtected(location)` / `hasAnyRegion(location)` | Whether any region applies (identical functions). |
| `getRegionIds(location)` | IDs of regions applying at a location. |
| `getRegionCount(location)` | Count of applicable regions. |
| `isInRegion(location, regionId)` | Whether a specific region applies. |
| `getHighestPriorityRegion(location)` | ID of the top-priority applicable region. |
| `getAllRegionIds(location)` | Every region ID in the location's world. |
| `regionExists(location, regionId)` | Whether a region ID exists in that world. |
| `getRegionPriority(location, regionId)` | Region's priority number. |
| `getRegionType(location, regionId)` | Region's shape type name. |
| `getRegionBounds(location, regionId)` | Region's bounding box as a map. |
| `getRegionArea(location, regionId)` | Bounding box volume. |
| `getRegionCenter(location, regionId)` | Center of the bounding box as a location. |
| `getRegionParent(location, regionId)` | Parent region's ID. |
| `getRegionFlag(location, regionId, flagName)` | One flag's value. |
| `getRegionFlags(location, regionId)` | All flags as a map. |
| `getRegionOwners(location, regionId)` / `getRegionMembers(location, regionId)` | Owner/member UUIDs. |
| `isRegionOwner(location, regionId, player)` | Owner-only check. |
| `isRegionMember(location, regionId, player)` | Owner-or-member check. |
| `isLocationInAnyRegionOwnedBy(location, player)` | Whether the player owns any applicable region. |
| `canPlayerBuild(location, player)` | Simplified build-permission approximation. |
