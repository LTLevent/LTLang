# Player Events

Deep-dive companion to GameEventsAPI's player event catalogue, with exact, verified parameter names pulled directly from the registration source (not just the summary table there) and focused, realistic examples. See GameEventsAPI for the full list of every player event name at a glance; this page fills in precise detail for the ones scripts use most.

«Platform: Paper
API Type: Built-in Events
Source: `bridge/GameEvents.kt` (`registerPlayerEvents`)»

---

## 1. Exact Parameters for Commonly-Used Events

### on_join

`player`, `joinMessage` (string — the plain-text join message, with no color codes; may be `null` if another plugin suppressed it)

```
on_join(player, joinMessage):
    player.sendMessage("Welcome!")
```

### on_quit

`player`, `quitMessage` (string, may be `null`), `reason` (string — the `PlayerQuitEvent.QuitReason` name, e.g. `"DISCONNECTED"`, `"KICKED"`, `"TIMED_OUT"`, `"ERRONEOUS_STATE"`)

```
on_quit(player, quitMessage, reason):
    if reason == "TIMED_OUT":
        print(player.getName() + " timed out.")
```

### on_kick (cancellable)

`player`, `reason` (string, plain-text), `leaveMessage` (string, plain-text), `cause` (string — the `PlayerKickEvent.Cause` name)

```
on_kick(player, reason, leaveMessage, cause) ignoreCancelled=true:
    print(player.getName() + " was kicked: " + reason + " (cause: " + cause + ")")
```

### on_move (cancellable, fires extremely frequently)

`player`, `from` (location), `to` (location), `hasChangedPosition`, `hasChangedBlock`, `hasChangedOrientation`, `hasExplicitlyChangedPosition` (all boolean)

```
on_move(player, from, to, hasChangedBlock) ignoreCancelled=true:
    if hasChangedBlock:
        checkRegionEntry(player, to)
```

**Check `hasChangedBlock` before doing expensive per-move logic** — `on_move` fires on every tiny position update (including just turning your head, which still changes `from`/`to` slightly), but `hasChangedBlock` tells you when the player actually crossed into a new block, which is usually the meaningful threshold for region/zone checks.

### on_interact (cancellable)

`player`, `action` (string — e.g. `"RIGHT_CLICK_BLOCK"`, `"LEFT_CLICK_AIR"`), `item` (the item in hand, may be `null`), `block` (the clicked block, may be `null` if clicking air), `blockFace` (string), `hand` (string — `"HAND"` or `"OFF_HAND"`, may be `null`), `hasBlock`, `hasItem`, `isBlockInHand` (booleans), `interactionPoint` (location — the exact point clicked), `material` (string)

```
on_interact(player, action, item, block) ignoreCancelled=true:
    if action == "RIGHT_CLICK_BLOCK" and block != null and block.getType() == "CHEST":
        print(player.getName() + " opened a chest.")
```

### on_death

`player`, `reason` (string — the last damage cause's name, or `"CUSTOM"` if none recorded), `killer` (player, may be `null`), `drops` (array of items), `droppedExp`, `newExp`, `newLevel`, `newTotalExp` (numbers), `keepInventory`, `keepLevel` (booleans), `deathMessage` (string, may be `null`), `location`

```
on_death(player, reason, killer, drops, deathMessage):
    if killer != null:
        broadcast(player.getName() + " was slain by " + killer.getName())
```

### on_damage (cancellable)

`attacker` (entity, often `null` — only set for `EntityDamageByEntityEvent`-sourced damage, same value as `damager`), `victim` (entity — the one taking damage), `damage`, `finalDamage` (numbers), `cause` (string), `damager` (entity, may be `null`), `blockDamager` (block, may be `null` — set only when damage came from a block source), `isCritical` (boolean, `false` unless the damage came from an entity and was a critical hit)

```
on_damage(attacker, victim, damage, finalDamage, cause, isCritical) ignoreCancelled=true:
    if isCritical:
        Particle.spawn(victim.getLocation(), "CRIT", 10)
```

### on_pickup_item (cancellable)

`player` (the entity that picked it up, wrapped as a generic entity if it's not actually a player — always check before calling player-only methods), `entity` (the same value, untyped), `item` (the picked-up item stack), `itemEntity` (the dropped-item entity itself), `remaining` (number — how much was left on the ground, if the pickup was partial)

```
on_pickup_item(player, item, remaining):
    if remaining > 0:
        print("Picked up some of the stack, " + remaining + " remain on the ground.")
```

**Non-player entities (mobs picking up items) also fire this event** — `player` here is misleadingly named; it is not guaranteed to actually be a `Player`. Check `isPlayer` or similar before treating it as one.

### on_food_level_change (cancellable)

`player` (same non-player caveat as `on_pickup_item` above), `entity`, `foodLevel` (number), `item` (the item causing the change, if any, may be `null`)

```
on_food_level_change(player, foodLevel) ignoreCancelled=true:
    if foodLevel < 6:
        player.sendMessage("§cYou're getting hungry!")
```

---

## 2. Other Player Events (See GameEventsAPI for the Full List)

`on_respawn`, `on_teleport`, `on_sneak`, `on_sprint`, `on_fly`, `on_drop_item`, `on_consume`, `on_level_change`, `on_exp_change`, `on_game_mode_change`, `on_player_bed_enter`, `on_player_bed_leave`, `on_player_swap_hand`, `on_player_item_break`, `on_player_item_damage`, `on_player_item_held`, `on_player_advancement`, `on_player_recipe_discover`, `on_chat`, `on_command_preprocess` are all registered the same way with their own specific parameter sets — see GameEventsAPI's "Player Events" table for the full catalogue of names and cancellability, since reproducing every one here in equal depth would simply duplicate that page.

---

## 3. Complete Example: Welcome Kit on First Join

```
on_join(player, joinMessage):
    if not hasPlayerVar(player, "hasJoinedBefore"):
        player.getInventory().addItem(item("WOODEN_SWORD", 1))
        player.getInventory().addItem(item("BREAD", 5))
        player.sendMessage("§6Welcome! Here's a starter kit.")
        setPlayerVar(player, "hasJoinedBefore", true)
```

---

## 4. Jackpot Example: AFK Detection and Combat Logging

This example combines `on_move` (with the `hasChangedBlock` guard), `on_interact`, `on_damage`, and `on_quit` into a small AFK-detection and combat-logout prevention system.

```
var lastActivity = {}
var inCombat = {}

function markActive(player):
    lastActivity.set(player.getUniqueId(), now())

function isAfk(player):
    var last = lastActivity.get(player.getUniqueId())

    if last == null:
        return false

    return (now() - last) > 300   // 5 minutes

// ---------- activity tracking ----------
on_move(player, from, to, hasChangedBlock) ignoreCancelled=true:
    if hasChangedBlock:
        markActive(player)

on_interact(player, action, item, block) ignoreCancelled=true:
    markActive(player)

on_chat(message, player, rawMessage) ignoreCancelled=true:
    markActive(player)

// ---------- combat tagging ----------
on_damage(attacker, victim, damage, finalDamage, cause, damager, blockDamager, isCritical) ignoreCancelled=true:
    if victim != null and isPlayer(victim):
        inCombat.set(victim.getUniqueId(), now())
        markActive(victim)

    if attacker != null and isPlayer(attacker):
        inCombat.set(attacker.getUniqueId(), now())
        markActive(attacker)

function isInCombat(player):
    var last = inCombat.get(player.getUniqueId())

    if last == null:
        return false

    return (now() - last) < 15

// ---------- preventing combat-logout abuse ----------
on_quit(player, quitMessage, reason):
    if isInCombat(player):
        broadcast("§c" + player.getName() + " disconnected during combat!")
        // A real implementation might also apply a punishment the next time they join.

// ---------- periodic AFK check ----------
function checkAfkPlayers():
    for onlinePlayer in getOnlinePlayers():
        if isAfk(onlinePlayer) and not hasPlayerVar(onlinePlayer, "afkNotified"):
            broadcast(onlinePlayer.getName() + " is now AFK.")
            setPlayerVar(onlinePlayer, "afkNotified", true)
        elif not isAfk(onlinePlayer) and hasPlayerVar(onlinePlayer, "afkNotified"):
            removePlayerVar(onlinePlayer, "afkNotified")

    delay(20 * 30, "checkAfkPlayers")   // every 30 seconds

delay(20 * 30, "checkAfkPlayers")

function combatStatusCommand(sender, command):
    sender.sendMessage("In combat: " + isInCombat(sender))
    sender.sendMessage("AFK: " + isAfk(sender))
    return true

registerSlashCommand("mystatus", "Shows your combat/AFK status", "combatStatusCommand")
setSlashCommandPlayerOnly("mystatus", true)
```

Things to try:

```
/mystatus
(stand still for 5 minutes to trigger AFK detection)
(take damage, then disconnect to see the combat-logout warning)
```

---

## 5. Important Notes and Limitations

- `on_move` fires on nearly every packet update, including pure head-turns with no block change — always check `hasChangedBlock` (or compare `from`/`to` block coordinates yourself) before running expensive logic inside this handler.
- `on_pickup_item`'s and `on_food_level_change`'s `player` parameter is **not guaranteed to be a `Player`** — non-player living entities fire these events too (a zombie picking up a dropped item, a mob's hunger-like mechanics in modded contexts), despite the parameter's name.
- `on_damage`'s `attacker` and `damager` carry the same value — both exist because of how the underlying event's inheritance works (`EntityDamageEvent` vs. `EntityDamageByEntityEvent`); use whichever name reads better in your script.
- `on_death`'s `reason` falls back to the string `"CUSTOM"` if no damage cause was recorded on the entity — don't assume it's always a recognized Bukkit damage-cause name.

---

## 6. Event Reference

See GameEventsAPI's "Player Events" and "Death, Damage and Combat Events" tables for the complete list of event names and cancellability; this page documents exact parameter details for the ones shown in section 1 above.
