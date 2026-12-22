# Block Events

Exact, verified parameters for every block-related event, pulled directly from the registration source. Every one of these events includes `block` (the affected block itself) plus `location` and `world` convenience parameters in addition to whatever's listed below.

«Platform: Paper
API Type: Built-in Events
Source: `bridge/GameEvents.kt` (`registerBlockEvents`)»

---

## 1. on_block_break (cancellable)

`block`, `player`, `expToDrop` (number), `isDropItems` (boolean), `location`, `world`

```
on_block_break(player, block, expToDrop, isDropItems) ignoreCancelled=true:
    if block.getType() == "DIAMOND_ORE":
        print(player.getName() + " mined diamond ore, dropping " + expToDrop + " XP")
```

## 2. on_block_place (cancellable)

`block`, `player`, `blockAgainst` (the block this one was placed against), `blockPlaced` (same as `block`), `itemInHand`, `hand` (string), `canBuild` (boolean — whether Bukkit's own build check passed), `location`, `world`

```
on_block_place(player, block, blockAgainst, canBuild) ignoreCancelled=true:
    if not canBuild:
        player.sendMessage("You can't build there.")
```

## 3. on_block_interact (cancellable)

Shares the same underlying Bukkit event as `on_interact` (PlayerEvents), scoped specifically to clicking a block: `player`, `block`, `action` (string), `item`, `blockFace` (string), `hand` (string, may be `null`), `hasBlock`, `hasItem` (booleans)

```
on_block_interact(player, block, action) ignoreCancelled=true:
    if block.getType() == "LEVER":
        print(player.getName() + " flipped a lever.")
```

**Registering both `on_interact` and `on_block_interact` handlers runs both** for the same underlying click — they are two names for the same Bukkit event.

## 4. on_block_burn (cancellable)

`block`, `ignitingBlock` (the fire block causing this), `location`, `world`

```
on_block_burn(block, ignitingBlock) ignoreCancelled=true:
    if isProtected(block.getLocation()):
        cancelEvent()
```

## 5. on_block_fade (cancellable)

`block`, `newState` (string — the material type the block is fading into, e.g. ice melting into water), `location`, `world`

```
on_block_fade(block, newState) ignoreCancelled=true:
    if block.getType() == "ICE":
        cancelEvent()   // prevent ice from melting
```

## 6. on_block_form (cancellable)

`block`, `newState` (string — the material forming, e.g. snow layer, concrete from powder+water), `location`, `world`

## 7. on_block_grow (cancellable)

`block`, `newState` (string — the material the crop/sapling is growing into), `location`, `world`

```
on_block_grow(block, newState) ignoreCancelled=true:
    if newState == "WHEAT":
        print("Wheat grew at " + block.getLocation())
```

## 8. on_block_physics (cancellable, fires extremely frequently)

`block`, `changedType` (string — the material type whose physics check triggered this), `sourceBlock`, `location`, `world`

**This event fires constantly during normal gameplay** (any block update that triggers a physics recalculation) — avoid heavy logic in this handler, and consider whether you actually need it versus a more specific event.

## 9. on_block_piston (cancellable)

`block`, `direction` (string), `blocks` (array of blocks being pushed), `isSticky` (boolean), `location`, `world`

```
on_block_piston(block, direction, blocks, isSticky) ignoreCancelled=true:
    if blocks.size() > 10:
        cancelEvent()   // prevent extremely large piston pushes
```

## 10. on_block_fertilize (cancellable)

`block`, `player` (may be `null` if bone meal was applied by something other than a player), `blocks` (array of affected blocks), `location`, `world`

## 11. on_block_spread (cancellable)

`block`, `source` (the block spreading from), `newState` (string), `location`, `world`

```
on_block_spread(block, source, newState) ignoreCancelled=true:
    if newState == "FIRE":
        cancelEvent()   // prevent fire spread
```

## 12. on_block_from_to (cancellable, fires extremely frequently)

`block` (the source of the flow), `destination` (the block being flowed into — note the parameter name differs from "to"), `face` (string — direction of flow), `location`, `world`

```
on_block_from_to(block, destination, face) ignoreCancelled=true:
    if block.getType() == "LAVA" and isProtected(destination.getLocation()):
        cancelEvent()
```

**Like `on_block_physics`, this fires very frequently** for any fluid-containing world — be mindful of performance in this handler.

---

## 13. Complete Example: Simple Region Protection

```
function isProtected(location):
    return location.getBlockY() < 5

on_block_break(player, block) ignoreCancelled=true:
    if isProtected(block.getLocation()):
        cancelEvent()
        player.sendMessage("§cThis area is protected.")

on_block_place(player, block) ignoreCancelled=true:
    if isProtected(block.getLocation()):
        cancelEvent()
        player.sendMessage("§cYou can't build here.")
```

---

## 14. Jackpot Example: Anti-Griefing Toolkit

This example combines several block events into a small, practical anti-grief system: protecting a defined area, preventing fire/liquid spread into it, and logging piston-based block theft attempts.

```
const PROTECTED_MIN_Y = 0
const PROTECTED_MAX_Y = 10

function isInProtectedZone(location):
    return location.getBlockY() >= PROTECTED_MIN_Y and location.getBlockY() <= PROTECTED_MAX_Y

// ---------- block break/place protection ----------
on_block_break(player, block) priority=high ignoreCancelled=true:
    if isInProtectedZone(block.getLocation()) and not hasPermission(player, "ltlang.admin"):
        cancelEvent()
        player.sendMessage("§cThis zone is protected from breaking.")

on_block_place(player, block) priority=high ignoreCancelled=true:
    if isInProtectedZone(block.getLocation()) and not hasPermission(player, "ltlang.admin"):
        cancelEvent()
        player.sendMessage("§cThis zone is protected from building.")

// ---------- prevent fire/fluid spread into the zone ----------
on_block_burn(block, ignitingBlock) ignoreCancelled=true:
    if isInProtectedZone(block.getLocation()):
        cancelEvent()

on_block_spread(block, source, newState) ignoreCancelled=true:
    if newState == "FIRE" and isInProtectedZone(block.getLocation()):
        cancelEvent()

on_block_from_to(block, destination, face) ignoreCancelled=true:
    if isInProtectedZone(destination.getLocation()) and (block.getType() == "LAVA" or block.getType() == "WATER"):
        cancelEvent()

// ---------- piston theft detection ----------
on_block_piston(block, direction, blocks, isSticky) priority=monitor:
    for pushedBlock in blocks:
        if isInProtectedZone(pushedBlock.getLocation()):
            print("[AntiGrief] Piston at " + block.getLocation() + " attempted to push a block out of the protected zone!")
            break

// ---------- admin toggle ----------
function zoneInfoCommand(sender, command):
    sender.sendMessage("Protected Y range: " + PROTECTED_MIN_Y + " to " + PROTECTED_MAX_Y)
    sender.sendMessage("You are currently " + (isInProtectedZone(sender.getLocation()) ? "inside" : "outside") + " the zone.")
    return true

registerSlashCommand("zoneinfo", "Shows protected zone info", "zoneInfoCommand")
```

Things to try:

```
/zoneinfo
(try breaking/placing blocks within the protected Y range)
(try setting fire or placing a piston near the zone boundary)
```

---

## 15. Important Notes and Limitations

- `on_block_physics` and `on_block_from_to` both fire **extremely frequently** in normal gameplay — keep handlers for these as lightweight as possible, since heavy logic here can measurably affect server performance.
- `on_block_interact` and `on_interact` (PlayerEvents) are two names mapped to the **same underlying Bukkit event** — registering both fires both, for the same physical click.
- `on_block_from_to`'s second parameter is named `destination`, not `to` — a natural but incorrect guess when writing a handler from memory.
- `on_block_fertilize`'s `player` parameter can be `null` when bone meal effects are triggered by something other than a direct player action.

---

## 16. Event Reference

| Event | Cancellable | Key Parameters (beyond `block`, `location`, `world`) |
|---|---|---|
| `on_block_break` | Yes | `player`, `expToDrop`, `isDropItems` |
| `on_block_place` | Yes | `player`, `blockAgainst`, `blockPlaced`, `itemInHand`, `hand`, `canBuild` |
| `on_block_interact` | Yes | `player`, `action`, `item`, `blockFace`, `hand` |
| `on_block_burn` | Yes | `ignitingBlock` |
| `on_block_fade` | Yes | `newState` |
| `on_block_form` | Yes | `newState` |
| `on_block_grow` | Yes | `newState` |
| `on_block_physics` | Yes | `changedType`, `sourceBlock` |
| `on_block_piston` | Yes | `direction`, `blocks`, `isSticky` |
| `on_block_fertilize` | Yes | `player`, `blocks` |
| `on_block_spread` | Yes | `source`, `newState` |
| `on_block_from_to` | Yes | `destination`, `face` |
