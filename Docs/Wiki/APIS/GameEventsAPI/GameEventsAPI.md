# GameEventsAPI

GameEventsAPI is not a set of callable functions — it is the registration of every built-in Bukkit game event (player, block, entity, vehicle, world, server, hanging) as an `on_*` handler scripts can declare. This page explains how that dispatch works and lists every event it registers; the modifiers (`priority`, `ignoreCancelled`, `alias`) and the `cancelEvent()`/`isEventCancelled()` functions used inside these handlers are documented fully on the EventAPI page.

«Platform: Paper
API Type: Built-in Event Registrations
Source: `bridge/GameEvents.kt` (object `GameEvents`)»

---

## 1. How It Works

Each event below is registered once, mapping an LTLang event name (e.g. `on_join`) to a Bukkit event class (e.g. `PlayerJoinEvent`) and a fixed list of parameters your handler receives. When that Bukkit event fires, every loaded script's matching `on_*` handler runs, in priority order (see EventAPI).

```
on_join(player, joinMessage):
    player.sendMessage("Welcome, " + player.getName() + "!")

on_block_break(player, block) ignoreCancelled=true:
    print(player.getName() + " broke " + block.getType())
```

Only events marked **Cancellable: Yes** below can have `cancelEvent()` called inside their handler. Calling it for a non-cancellable event raises a runtime error.

---

## 2. Player Events

| Event | Cancellable | Extra Parameters |
|---|---|---|
| `on_join` | No | `joinMessage` |
| `on_quit` | No | `quitMessage`, `reason` |
| `on_kick` | Yes | `reason`, `leaveMessage`, `cause` |
| `on_respawn` | No | `respawnLocation`, `isBedSpawn`, `isAnchorSpawn`, `respawnReason` |
| `on_teleport` | Yes | `from`, `to`, `cause` |
| `on_move` | Yes | `from`, `to`, `hasChangedPosition`, `hasChangedBlock`, `hasChangedOrientation`, `hasExplicitlyChangedPosition` |
| `on_interact` | Yes | `action`, `item`, `block`, `blockFace`, `hand`, `hasBlock`, `hasItem`, `isBlockInHand`, `interactionPoint`, `material` |
| `on_sneak` | Yes | `isSneaking` |
| `on_sprint` | Yes | `isSprinting` |
| `on_fly` | Yes | `isFlying` |
| `on_drop_item` | Yes | `item`, `itemDrop` |
| `on_pickup_item` | Yes | `player` (or entity if not a player), `entity`, `item`, `itemEntity`, `remaining` |
| `on_consume` | Yes | `item`, `hand`, `replacement` |
| `on_level_change` | No | `oldLevel`, `newLevel` |
| `on_exp_change` | No | `amount` |
| `on_game_mode_change` | Yes | `newGameMode`, `cause` |
| `on_food_level_change` | Yes | `player` (or entity), `entity`, `foodLevel`, `item` |
| `on_player_bed_enter` | Yes | `bed`, `bedEnterResult` |
| `on_player_bed_leave` | No | `bed`, `shouldSetSpawnLocation` |
| `on_player_swap_hand` | Yes | `mainHandItem`, `offHandItem` |
| `on_player_item_break` | No | `brokenItem` |
| `on_player_item_damage` | Yes | `item`, `damage`, `originalDamage` |
| `on_player_item_held` | No | `previousSlot`, `newSlot`, `previousItem`, `newItem` |
| `on_player_held_item_change` | No | same shape as `on_player_item_held` |
| `on_player_advancement` | No | `advancement`, `message` |
| `on_player_recipe_discover` | No | `recipe` |
| `on_player_changed_world` | No | (world-change details) |
| `on_player_locale_change` | No | (new locale) |
| `on_player_resource_pack_status` | No | (resource pack status) |
| `on_chat` | Yes | (chat message, recipients) |
| `on_command_preprocess` | Yes | (raw command text) |

All player events include `player` as their first parameter automatically.

---

## 3. Death, Damage and Combat Events

| Event | Cancellable | Extra Parameters |
|---|---|---|
| `on_death` | No | `player`, `reason`, `killer`, `drops`, `droppedExp`, `newExp`, `newLevel`, `newTotalExp`, `keepInventory`, `keepLevel`, `deathMessage`, `location` |
| `on_damage` / `on_entity_damage` | Yes | `attacker`, `victim`, `damage`, `finalDamage`, `cause`, `damager`, `blockDamager`, `isCritical` |
| `on_entity_death` | No | (dying entity, drops) |
| `on_heal` / `on_entity_regain_health` | Yes | (entity, amount, regain reason) |
| `on_entity_combust` | Yes | (entity, duration) |
| `on_entity_target` | Yes | (entity, target, reason) |
| `on_entity_regain_air` | Yes | (entity, new air amount) |

`on_death`'s `reason` comes from the entity's last damage cause (or `"CUSTOM"` if none is recorded). `on_damage`'s `attacker`/`damager` are only non-null when the damage source was another entity.

---

## 4. Block Events

| Event | Cancellable | Notes |
|---|---|---|
| `on_block_break` | Yes | Player breaking a block. |
| `on_block_place` | Yes | Player placing a block. |
| `on_block_burn` | Yes | Fire spreading to/destroying a block. |
| `on_block_fade` | Yes | Ice melting, fire burning out, etc. |
| `on_block_fertilize` | Yes | Bone meal use. |
| `on_block_form` | Yes | Snow forming, concrete forming from powder + water, etc. |
| `on_block_from_to` | Yes | Fluid flow. |
| `on_block_grow` | Yes | Crop/sapling growth. |
| `on_block_interact` | Yes | Same underlying event as `on_interact`, scoped to clicking a block. |
| `on_block_physics` | Yes | Block physics updates (fires very frequently — be careful with heavy logic here). |
| `on_block_piston` | Yes | Piston extend/retract. |
| `on_block_spread` | Yes | Grass spread, fire spread, mushroom spread, etc. |

---

## 5. Entity and Hanging Events

| Event | Cancellable | Notes |
|---|---|---|
| `on_entity_spawn` | Yes | A non-player entity spawns. |
| `on_entity_explode` / `on_explosion` | Yes | Both map to `EntityExplodeEvent`. |
| `on_entity_interact` | Yes | Player right-clicking an entity. |
| `on_entity_mount` / `on_entity_dismount` | Yes | Entity mounting/dismounting a vehicle or another entity. |
| `on_entity_drop_item` | Yes | Non-player entity drops an item (e.g. mob loot). |
| `on_entity_enter_portal` | No | Entity walks into a portal. |
| `on_hanging_break` | Yes | Item frame/painting broken. |
| `on_hanging_place` | Yes | Item frame/painting placed. |

---

## 6. Vehicle, World and Server Events

| Event | Cancellable | Notes |
|---|---|---|
| `on_vehicle_enter` / `on_vehicle_exit` | No | Entering/exiting a boat, minecart, etc. |
| `on_vehicle_damage` / `on_vehicle_destroy` | Yes | Vehicle takes damage / is destroyed. |
| `on_world_load` / `on_world_unload` / `on_world_save` | Varies | World lifecycle events. |
| `on_chunk_load` / `on_chunk_unload` | No | Chunk lifecycle events — fire very frequently. |
| `on_weather_change` | Yes | Weather starting/stopping. |
| `on_time_change` | Yes | Time skip (sleeping through the night, `/time set`, etc.). |
| `on_plugin_enable` / `on_plugin_disable` | No | Another plugin enabling/disabling. |
| `on_server_command` | Yes | A command run from the console. |
| `on_server_list_ping` | No | A client pinging the server list (MOTD, player count display). |

---

## 7. Complete Example: Welcome and Protection

```
on_join(player, joinMessage):
    player.sendMessage("Welcome to the server!")

on_block_break(player, block) ignoreCancelled=true:
    if block.getY() < 5:
        cancelEvent()
        player.sendMessage("You can't break blocks that low.")
```

---

## 8. Jackpot Example: Combat Logger and Event Dashboard

This example combines several built-in events — join/quit, damage, death, block break — into a small combat-tracking and logging system.

```
// ---------- combat state ----------
var inCombat = {}

function markInCombat(player):
    inCombat.set(player.getUniqueId(), currentTimeMillis())

function isInCombat(player):
    var last = inCombat.get(player.getUniqueId())

    if last == null:
        return false

    return (currentTimeMillis() - last) < 15000

// ---------- combat tagging ----------
on_damage(attacker, victim, damage, finalDamage, cause, damager, blockDamager, isCritical):
    if victim != null and isPlayer(victim):
        markInCombat(victim)

    if attacker != null and isPlayer(attacker):
        markInCombat(attacker)

// ---------- prevent logging out mid-combat ----------
on_quit(player, quitMessage, reason):
    if isInCombat(player):
        broadcast(player.getName() + " disconnected during combat!")

// ---------- death logging ----------
on_death(player, reason, killer, drops, droppedExp, newExp, newLevel, newTotalExp, keepInventory, keepLevel, deathMessage, location):
    if killer != null:
        broadcast(player.getName() + " was slain by " + killer.getName())
    else:
        broadcast(player.getName() + " died (" + reason + ")")

// ---------- protected-area block breaking ----------
function isProtectedY(y):
    return y < 5

on_block_break(player, block) priority=high ignoreCancelled=true:
    if isProtectedY(block.getY()):
        cancelEvent()
        player.sendMessage("§cThis layer is protected.")

on_block_break(player, block) priority=monitor:
    if not isEventCancelled():
        print("[log] " + player.getName() + " broke " + block.getType() + " at " + block.getLocation())

// ---------- weather announcer ----------
on_weather_change(player):
    pass  // on_weather_change does not include a player; see source for its actual parameters

// ---------- plugin lifecycle logging ----------
on_plugin_enable():
    print("A plugin was enabled.")

on_plugin_disable():
    print("A plugin was disabled.")
```

---

## 9. Important Notes and Limitations

- This page lists the full catalogue of built-in events GameEventsAPI registers; for the handler modifiers (`priority`, `ignoreCancelled`, `alias`) and the `cancelEvent()`/`isEventCancelled()` functions, see the EventAPI page.
- Some events share the same underlying Bukkit event class under two different LTLang names (`on_entity_explode` and `on_explosion` both map to `EntityExplodeEvent`; `on_block_interact` maps to the same `PlayerInteractEvent` as `on_interact`). Registering handlers for both names for the same underlying firing will run **both** handlers.
- High-frequency events — `on_move`, `on_block_physics`, `on_chunk_load`/`on_chunk_unload` — fire extremely often. Keep handler logic for these as lightweight as possible to avoid noticeable server lag.
- `on_pickup_item` and `on_food_level_change` pass `player` as `null`-coerced-to-entity when the entity involved is not actually a player (for example, a zombie picking up an item) — check the type before assuming `player` methods are available.
- Not every event's exact extra-parameter list is reproduced in full above where the source only sketches it (`on_chat`, `on_command_preprocess`, `on_player_changed_world`, `on_player_locale_change`, `on_player_resource_pack_status`, `on_weather_change`) — print the parameters your handler receives if you need the exact set for one of these while scripting.

---

## 10. See Also

- **EventAPI** — `cancelEvent()`, `isEventCancelled()`, `emit()`, and the `priority`/`ignoreCancelled`/`alias` handler modifiers used with every event on this page.
- **CommandAPI** — the `on_command` event (console/player raw command interception) and all `on_slash_command_*` events, which are separate from the events listed here.
