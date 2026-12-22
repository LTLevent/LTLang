# Entity Events

Exact, verified parameters for every non-player-specific entity and hanging (item frame/painting) event, pulled directly from the registration source. For the entity-management/dispatch system's own events (`on_entity_dispatch_start`, `on_entity_arrive`, etc.), see VillagerDispatchAPI — those are a separate, custom system, not part of this built-in catalogue.

«Platform: Paper
API Type: Built-in Events
Source: `bridge/GameEvents.kt` (`registerEntityEvents`, `registerHangingEvents`)»

---

## 1. on_entity_spawn (cancellable)

`entity`, `location`, `entityType` (string), `world`

```
on_entity_spawn(entity, entityType, location) ignoreCancelled=true:
    if entityType == "ZOMBIE":
        entity.setCustomTag("spawnTime", now())
```

## 2. on_entity_death (not cancellable)

`entity`, `killer` (player, may be `null`), `drops` (array), `droppedExp` (number), `location`, `cause` (string, falls back to `"CUSTOM"` if no damage cause was recorded)

```
on_entity_death(entity, killer, drops, droppedExp):
    if killer != null:
        print(killer.getName() + " killed a " + entity.getType())
```

## 3. on_entity_damage / on_entity_target / on_entity_explode

`on_entity_damage` (cancellable): `entity`, `attacker` (may be `null`), `damage` (number) — a trimmed-down alternative to PlayerEvents' fuller `on_damage`.

`on_entity_target` (cancellable): `entity`, `target` (entity, may be `null` if the target is being cleared), `reason` (string)

```
on_entity_target(entity, target, reason) ignoreCancelled=true:
    if target != null and isPlayer(target) and hasPermission(target, "ltlang.notarget"):
        cancelEvent()
```

`on_entity_explode` (same underlying event as `on_explosion`, cancellable): `entity`, `location`, `blocks` (array of affected blocks), `yield` (number — the fraction of blocks that will actually drop items), `world`

```
on_entity_explode(entity, location, blocks, yield) ignoreCancelled=true:
    if entity.getType() == "CREEPER" and isProtected(location):
        cancelEvent()
```

## 4. on_entity_interact (cancellable)

A player right-clicking an entity. `player`, `entity` (same as `rightClicked`), `rightClicked`, `hand` (string)

```
on_entity_interact(player, entity, hand) ignoreCancelled=true:
    if entity.getType() == "VILLAGER":
        print(player.getName() + " is talking to a villager.")
```

## 5. on_entity_mount / on_entity_dismount (both cancellable)

`on_entity_mount`: `entity` (the one mounting), `mount` (the vehicle/entity being mounted)

`on_entity_dismount`: `entity`, `dismounted` (the vehicle/entity being left)

```
on_entity_mount(entity, mount) ignoreCancelled=true:
    if mount.getType() == "MINECART" and not hasPermission(entity, "ltlang.minecart"):
        cancelEvent()
```

## 6. on_entity_combust (cancellable)

`entity`, `duration` (number — how long it will burn, in seconds), `combusterEntity` (entity, may be `null` — set if another entity caused the fire), `combusterBlock` (block, may be `null` — set if a block, like lava, caused it)

```
on_entity_combust(entity, duration, combusterBlock) ignoreCancelled=true:
    if combusterBlock != null and combusterBlock.getType() == "CAMPFIRE":
        print(entity.getType() + " caught fire from a campfire.")
```

## 7. on_entity_regain_health (cancellable)

`entity`, `amount` (number), `regainReason` (string), `isFastRegen` (boolean — whether this is the natural passive-health-regen type)

## 8. on_entity_pickup_item / on_entity_drop_item (both cancellable)

Non-player-specific equivalents of PlayerEvents' `on_pickup_item`/`on_drop_item`.

`on_entity_pickup_item`: `entity`, `item`, `itemEntity`, `remaining` (number)

`on_entity_drop_item`: `entity`, `item`, `itemDrop` (the dropped-item entity)

## 9. on_entity_regain_air (cancellable)

`entity`, `amount` (number — new air/breath level)

```
on_entity_regain_air(entity, amount) ignoreCancelled=true:
    if amount > 300:
        cancelEvent()   // cap air regain for some custom mechanic
```

## 10. on_entity_enter_portal (not cancellable)

`entity`, `location`, `portalType` (string — e.g. `"NETHER"`, `"ENDER"`), `world`

```
on_entity_enter_portal(entity, portalType):
    if portalType == "NETHER" and isPlayer(entity):
        print(entity.getName() + " is entering the Nether.")
```

---

## 11. Hanging Entity Events (Item Frames, Paintings)

### on_hanging_break (cancellable)

`entity`, `cause` (string), `remover` (entity, may be `null` — set only when another entity caused the break), `location`

```
on_hanging_break(entity, cause, remover) ignoreCancelled=true:
    if remover != null and isPlayer(remover) and isProtected(entity.getLocation()):
        cancelEvent()
```

### on_hanging_place (cancellable)

`entity`, `player`, `block` (the block it's attached to), `blockFace` (string), `itemStack`, `hand` (string, may be `null`)

```
on_hanging_place(entity, player, block) ignoreCancelled=true:
    if isProtected(block.getLocation()):
        cancelEvent()
        player.sendMessage("§cYou can't place that here.")
```

---

## 12. Complete Example: Custom Mob Marking

```
on_entity_spawn(entity, entityType, location) ignoreCancelled=true:
    if entityType == "ZOMBIE" or entityType == "SKELETON":
        entity.setCustomTag("isCustomMob", "true")
        entity.setPersistent(true)

on_entity_death(entity, killer, drops, droppedExp):
    if entity.hasCustomTag("isCustomMob") and killer != null:
        depositBalance(killer, 10)
        killer.sendMessage("§6+10 coins for defeating a marked mob!")
```

---

## 13. Jackpot Example: Protected Museum With Hanging Art

This example combines `on_entity_explode`, `on_entity_target`, `on_hanging_break`, and `on_hanging_place` into a small museum-protection system where paintings and item frames can't be broken and hostile mobs can't target anyone inside.

```
function isInMuseum(location):
    return location.getWorldName() == "world" and location.getBlockY() >= 60 and location.getBlockY() <= 70

// ---------- no combat inside the museum ----------
on_entity_target(entity, target, reason) ignoreCancelled=true:
    if target != null and isInMuseum(entity.getLocation()):
        cancelEvent()

// ---------- no explosions inside the museum ----------
on_entity_explode(entity, location, blocks, yield) ignoreCancelled=true:
    if isInMuseum(location):
        cancelEvent()

// ---------- protect hanging art ----------
on_hanging_break(entity, cause, remover) ignoreCancelled=true:
    if isInMuseum(entity.getLocation()):
        cancelEvent()

        if remover != null and isPlayer(remover):
            remover.sendMessage("§cMuseum exhibits cannot be removed.")

on_hanging_place(entity, player, block) ignoreCancelled=true:
    if isInMuseum(block.getLocation()) and not hasPermission(player, "ltlang.curator"):
        cancelEvent()
        player.sendMessage("§cOnly curators can place exhibits here.")

// ---------- curator tools ----------
function addExhibitCommand(sender, command):
    if not isInMuseum(sender.getLocation()):
        sender.sendMessage("You must be inside the museum to use this.")
        return false

    sender.sendMessage("You may now place exhibits here as a curator.")
    return true

registerSlashCommand("addexhibit", "Allows placing exhibits (curator only)", "addExhibitCommand")
setSlashCommandPermission("addexhibit", "ltlang.curator")

// ---------- pacify mobs that wander in ----------
on_entity_spawn(entity, entityType, location) ignoreCancelled=true:
    if isInMuseum(location) and (entityType == "ZOMBIE" or entityType == "SKELETON" or entityType == "CREEPER"):
        entity.setAI(false)
        entity.setInvulnerable(true)
```

Things to try:

```
/addexhibit
(try breaking an item frame or painting inside the museum area)
(spawn a hostile mob inside - it should be AI-disabled and invulnerable)
```

---

## 14. Important Notes and Limitations

- `on_entity_damage` is a trimmed-down version of what PlayerEvents documents as `on_damage` (same underlying `EntityDamageEvent`) — use whichever name's parameter set fits your handler, but note they share the same underlying Bukkit event, so registering both fires both for the same damage instance.
- `on_entity_explode` and `on_explosion` (documented on GameEventsAPI) are two names for the **same** `EntityExplodeEvent` — registering handlers under both names runs both for the same explosion.
- `on_entity_target`'s `target` can be `null`, representing the mob's target being cleared rather than set — check for `null` before assuming a new target is always present.
- `on_hanging_break`'s `remover` is `null` unless the break was specifically caused by another entity (a block explosion or natural decay wouldn't set it) — don't assume it's always populated.
- Entity-management/dispatch events (villager/mob AI takeover, mission dispatch) are an entirely separate system from this page's built-in Bukkit event wrapping — see VillagerDispatchAPI for those.

---

## 15. Event Reference

| Event | Cancellable | Key Parameters |
|---|---|---|
| `on_entity_spawn` | Yes | `entity`, `location`, `entityType`, `world` |
| `on_entity_death` | No | `entity`, `killer`, `drops`, `droppedExp`, `location`, `cause` |
| `on_entity_damage` | Yes | `entity`, `attacker`, `damage` |
| `on_entity_target` | Yes | `entity`, `target`, `reason` |
| `on_entity_explode` / `on_explosion` | Yes | `entity`, `location`, `blocks`, `yield`, `world` |
| `on_entity_interact` | Yes | `player`, `entity`, `rightClicked`, `hand` |
| `on_entity_mount` | Yes | `entity`, `mount` |
| `on_entity_dismount` | Yes | `entity`, `dismounted` |
| `on_entity_combust` | Yes | `entity`, `duration`, `combusterEntity`, `combusterBlock` |
| `on_entity_regain_health` | Yes | `entity`, `amount`, `regainReason`, `isFastRegen` |
| `on_entity_pickup_item` | Yes | `entity`, `item`, `itemEntity`, `remaining` |
| `on_entity_drop_item` | Yes | `entity`, `item`, `itemDrop` |
| `on_entity_regain_air` | Yes | `entity`, `amount` |
| `on_entity_enter_portal` | No | `entity`, `location`, `portalType`, `world` |
| `on_hanging_break` | Yes | `entity`, `cause`, `remover`, `location` |
| `on_hanging_place` | Yes | `entity`, `player`, `block`, `blockFace`, `itemStack`, `hand` |
