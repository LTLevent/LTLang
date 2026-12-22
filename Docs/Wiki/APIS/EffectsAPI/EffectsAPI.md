# EffectsAPI

The EffectsAPI bundles four related namespaces for player- and world-facing feedback: potion effects, particles, sounds, and explosions. All four are registered from the same source file and share the same calling conventions.

«Platform: Paper
API Type: Object Namespaces (`potionapi`, `particleapi`, `soundapi`, `explosionapi`) + one global function (`createPotion`)
Source: `bridge/EffectsApi.kt` (object `EffectsApi`)»

Every function below that changes world or player state runs on the main server thread automatically.

---

## 1. How It Works

Each namespace is a collection of methods called the same way regardless of which one you use:

```
Particle.spawn(player.getLocation(), "FLAME", 20)
Sound.play(player.getLocation(), "ENTITY_EXPERIENCE_ORB_PICKUP", 1.0, 1.0)
Potion.apply(player, "SPEED", 200, 1)
Explosion.createVisual(player.getLocation())
```

(The exact namespace names available to your script — `Particle`, `Sound`, `Potion`, `Explosion` or otherwise — depend on how your script imports/exposes namespaces; check your project's namespace bindings. The method names and behaviour below are fixed regardless.)

---

## 2. Potion Effects

### createPotion(type, duration, amplifier)

Creates a standalone `potioneffect` value without applying it to anyone. Useful for building a list of effects to apply later, or passing to other APIs that accept potion effect objects.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `type` | String | Yes | Potion effect type name, e.g. `"SPEED"`, `"POISON"`, `"REGENERATION"`. Case-insensitive. |
| `duration` | Number | No | Duration in ticks. Defaults to `200` (10 seconds). |
| `amplifier` | Number | No | Effect level, 0-based (amplifier `1` = level II). Defaults to `0`. |

```
var speedBoost = createPotion("SPEED", 600, 1)
```

An unrecognised `type` name raises a runtime error.

### Potion.apply(player, type, duration, amplifier)

Applies a potion effect directly to a player.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player | Yes | Target player. |
| `type` | String | Yes | Potion effect type name. |
| `duration` | Number | No | Duration in ticks. Defaults to `200`. |
| `amplifier` | Number | No | Effect level. Defaults to `0`. |

```
Potion.apply(player, "REGENERATION", 100, 2)
```

### Potion.remove(player, type)

Removes one specific active potion effect from a player. Does nothing (no error) if the type name is unrecognised or the player doesn't have that effect.

```
Potion.remove(player, "POISON")
```

### Potion.removeAll(player) / Potion.clear(player)

Both remove every active potion effect from a player. They behave identically.

```
Potion.clear(player)
```

### Potion.has(player, type)

Returns whether a player currently has a specific potion effect active.

```
if Potion.has(player, "SPEED"):
    print("Player is sped up.")
```

### Potion.get(player, type)

Returns the active `potioneffect` object for a type, or `null` if not active.

```
var effect = Potion.get(player, "SPEED")

if effect != null:
    print("Amplifier: " + effect.amplifier)
    print("Remaining ticks: " + effect.duration)
```

### potioneffect object

| Property | Type | Description |
|---|---|---|
| `duration` | Number | Remaining duration in ticks. |
| `amplifier` | Number | Effect level (0-based). |
| `type` | String | Effect type name. |

---

## 3. Particles

### Particle.spawn(location, particle, count)

Spawns particles visible to everyone near a location.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Where to spawn. |
| `particle` | String | Yes | Particle name, e.g. `"FLAME"`, `"HEART"`, `"CLOUD"`. Case-insensitive. |
| `count` | Number | No | Number of particles. Defaults to `10`. |

```
Particle.spawn(player.getLocation(), "HEART", 15)
```

An unrecognised particle name raises a runtime error.

### Particle.spawnForPlayer(player, location, particle, count)

Same as `spawn`, but visible to only one player (uses Bukkit's per-player particle send, so other players nearby do not see it).

```
Particle.spawnForPlayer(player, targetLocation, "SMOKE", 5)
```

### Particle.spawnForAll(location, particle, count)

Same as `spawn`, but explicitly sends to every currently online player individually, rather than relying on normal view-distance broadcast.

```
Particle.spawnForAll(bossLocation, "EXPLOSION_EMITTER", 1)
```

### Particle.circle(location, particle, radius)

Draws a flat circle of particles in the X/Z plane around a location, at the location's Y height. Uses 36 points around the circle.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Circle center. |
| `particle` | String | Yes | Particle name. |
| `radius` | Number | No | Circle radius in blocks. Defaults to `1.0`. |

```
Particle.circle(player.getLocation(), "FLAME", 3.0)
```

### Particle.line(start, end, particle)

Draws a straight line of particles between two locations. The number of points scales with distance (roughly 4 particles per block).

```
Particle.line(player.getLocation(), target.getLocation(), "CRIT")
```

### Particle.sphere(location, particle, radius)

Draws a 3D sphere surface of particles (16 latitude steps × 16 longitude steps = 256 points, regardless of radius).

```
Particle.sphere(center, "END_ROD", 4.0)
```

### Particle.helix(location, particle, radius, height)

Draws a rising spiral of particles (40 points, 2 full rotations) from `location` upward by `height`.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Base of the helix. |
| `particle` | String | Yes | Particle name. |
| `radius` | Number | No | Helix radius. Defaults to `1.0`. |
| `height` | Number | No | Total height climbed. Defaults to `2.0`. |

```
Particle.helix(player.getLocation(), "PORTAL", 1.5, 4.0)
```

### Particle.colored(location, red, green, blue) / Particle.dust(location, red, green, blue, size)

Spawns a single colored `DUST` particle. `colored` is a shortcut for `dust` with a fixed size of `1.0`.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Where to spawn. |
| `red`, `green`, `blue` | Number | No | 0-255 color channels. All default to `255` (white). |
| `size` | Number | No (`dust` only) | Particle scale. Defaults to `1.0`. |

```
Particle.colored(player.getLocation(), 255, 0, 0)
Particle.dust(player.getLocation(), 0, 255, 255, 2.0)
```

Color values outside 0-255 are clamped automatically.

### Particle.isValidParticle(name)

Returns whether a string is a recognised particle name.

```
if Particle.isValidParticle(userInput):
    Particle.spawn(location, userInput, 10)
```

### Particle.getAvailableParticles()

Returns an array of every particle name the server's Bukkit version supports.

```
for name in Particle.getAvailableParticles():
    print(name)
```

### Related global function: playParticle(location, particle)

A separate, simpler global function (registered elsewhere in LTLang's global functions, not part of this namespace) that spawns 10 particles of a type at a location, with no count or style control. Silently does nothing if the location or particle name is invalid — it does not raise an error like the namespace methods do.

```
playParticle(player.getLocation(), "FLAME")
```

---

## 4. Sounds

### Sound.play(location, soundName, volume, pitch)

Plays a sound at a location, audible to everyone nearby.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Where to play. |
| `soundName` | String | Yes | Sound enum name (e.g. `"ENTITY_PLAYER_LEVELUP"`) or a custom/resource sound key. |
| `volume` | Number | No | Volume. Defaults to `1.0`. |
| `pitch` | Number | No | Pitch. Defaults to `1.0`. |

```
Sound.play(player.getLocation(), "ENTITY_PLAYER_LEVELUP", 1.0, 1.0)
```

If `soundName` does not match a known Bukkit `Sound` enum value, it is passed through as a raw sound key in lowercase (useful for resource-pack or namespaced custom sounds) instead of raising an error.

### Sound.playAt(player, soundName, volume, pitch)

Plays a sound at the player's own current location, for that player specifically.

```
Sound.playAt(player, "UI_BUTTON_CLICK", 0.5, 1.2)
```

### Sound.playForAll(soundName, volume, pitch)

Plays a sound at every currently online player's own location (so it sounds the same distance/direction for each listener, rather than coming from one fixed point).

```
Sound.playForAll("ENTITY_ENDER_DRAGON_GROWL", 1.0, 0.8)
```

### Sound.stop(player, soundName)

Stops a specific sound currently playing for a player, or every sound if `soundName` is omitted or unrecognised.

```
Sound.stop(player, "MUSIC_DISC_CAT")
Sound.stop(player)
```

### Sound.stopAll(player)

Stops every sound for a player. Equivalent to calling `Sound.stop(player)` with no sound name.

```
Sound.stopAll(player)
```

### Sound.getAvailableSounds()

Returns an array of every `Sound` enum name the server's Bukkit version supports.

```
for name in Sound.getAvailableSounds():
    print(name)
```

### Related global functions: playSound(player, soundName) / stopSound(player, soundName)

Simpler global equivalents (registered elsewhere) with fixed volume/pitch of `1.0`. `playSound` silently does nothing if the player or sound name is invalid. `stopSound` stops a named sound, or all sounds if the name is omitted/unrecognised.

```
playSound(player, "ENTITY_EXPERIENCE_ORB_PICKUP")
stopSound(player, "MUSIC_DISC_CAT")
```

---

## 5. Explosions

### Explosion.create(location, power, options)

Creates an explosion. By default (`damage: false`), this produces a **visual-and-sound-only** explosion with no block damage and no entity damage, regardless of `power` — `power` only matters when `damage: true`.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Explosion center. |
| `power` | Number | No | Explosion strength, used only when `damage: true`. Also used to compute the default fling radius (`power * 2`). Defaults to `4.0`. |
| `options` | Map | No | See below. |

`options` keys (all optional):

| Key | Type | Default | Description |
|---|---|---|---|
| `breakBlocks` | Boolean | `false` | Whether the explosion destroys blocks. |
| `setFire` | Boolean | `false` | Whether the explosion sets blocks on fire. |
| `damage` | Boolean | `false` | If `true`, creates a real Bukkit explosion (block damage per `breakBlocks`, entity damage, using `power`). If `false`, only a particle + sound effect plays — nothing is damaged by the explosion call itself. |
| `flingPower` | Number | `0.0` | If greater than `0`, nearby living entities are flung outward (see `Explosion.fling` below) after the explosion. |
| `flingRadius` | Number | `power * 2` | Radius used for the fling, if `flingPower` is set. |

```
Explosion.create(player.getLocation(), 4.0, {"breakBlocks": true, "setFire": false, "damage": true})

Explosion.create(player.getLocation(), 4.0, {"flingPower": 2.0})
```

### Explosion.fling(location, radius, power)

Flings every nearby living entity away from a point, with strength falling off by distance. Does **not** create any visual explosion or play any sound by itself.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Center point. |
| `radius` | Number | No | Search radius in blocks. Defaults to `5.0`. |
| `power` | Number | No | Base fling strength at the center (strength falls off toward the edge of the radius, down to 10% at the edge). Defaults to `1.5`. |

```
Explosion.fling(player.getLocation(), 6.0, 2.0)
```

### Explosion.createVisual(location)

Plays just the explosion particle and sound, with no damage, no block breaking, and no fling — equivalent to `Explosion.create(location)` with all options at their defaults.

```
Explosion.createVisual(player.getLocation())
```

### Explosion.createForPlayer(player, location)

Same visual-and-sound-only explosion as `createVisual`, but sent to one specific player only.

```
Explosion.createForPlayer(player, remoteLocation)
```

### Explosion.createSmokeless(location)

Plays only the explosion sound — no particle, no block/entity effect.

```
Explosion.createSmokeless(player.getLocation())
```

### Explosion.flingPlayer(player, location, power)

Flings a single player away from a point (rather than every nearby entity).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player | Yes | Player to fling. |
| `location` | Location | Yes | Center point to fling away from. |
| `power` | Number | No | Fling strength. Defaults to `1.5`. |

```
Explosion.flingPlayer(player, bombLocation, 2.5)
```

---

## 6. Complete Example: Level-Up Feedback

```
function levelUpEffects(player):
    Sound.playAt(player, "ENTITY_PLAYER_LEVELUP", 1.0, 1.0)
    Particle.circle(player.getLocation(), "HAPPY_VILLAGER", 1.5)
    Potion.apply(player, "GLOWING", 60, 0)

on_player_level_change(player, oldLevel, newLevel):
    if newLevel > oldLevel:
        levelUpEffects(player)
```

---

## 7. Jackpot Example: Ability Kit with Visual Feedback

This example combines potion effects, particle trails, sound cues, and a fling-based "shockwave" ability, all gated behind a command with a cooldown.

```
// ---------- /ability dash ----------
function dashCommand(sender, command):
    var direction = sender.getLocation().getDirection()
    var current = sender.getVelocity()

    sender.setVelocity(current.add(direction.multiply(2.0)))
    Potion.apply(sender, "SPEED", 60, 2)

    Particle.line(sender.getLocation(), sender.getLocation().add(direction.multiply(-3)), "CLOUD")
    Sound.playAt(sender, "ENTITY_BAT_TAKEOFF", 1.0, 1.5)

    sender.sendMessage("§bDash!")

// ---------- /ability shockwave ----------
function shockwaveCommand(sender, command):
    var location = sender.getLocation()

    Explosion.createVisual(location)
    Particle.circle(location, "CRIT", 0.5)
    Particle.circle(location, "CRIT", 2.0)
    Particle.circle(location, "CRIT", 4.0)
    Sound.play(location, "ENTITY_GENERIC_EXPLODE", 1.5, 1.3)

    Explosion.fling(location, 5.0, 1.8)

    sender.sendMessage("§6Shockwave released!")

// ---------- /ability heal ----------
function healCommand(sender, command):
    Potion.apply(sender, "REGENERATION", 100, 2)
    Potion.apply(sender, "GLOWING", 40, 0)

    Particle.sphere(sender.getLocation().add(0, 1, 0), "HEART", 1.0)
    Sound.playAt(sender, "ENTITY_PLAYER_LEVELUP", 0.6, 1.8)

    sender.sendMessage("§dHealing aura activated.")

// ---------- /ability bomb ----------
function bombCommand(sender, command):
    var target = sender.getTargetBlock(20).getLocation()

    Particle.helix(target, "FLAME", 1.0, 3.0)
    Sound.play(target, "ENTITY_TNT_PRIMED", 1.0, 1.0)

    Explosion.create(target, 3.0, {"breakBlocks": false, "setFire": false, "damage": false, "flingPower": 1.5, "flingRadius": 6.0})

    sender.sendMessage("§cBomb deployed.")

// ---------- dispatcher ----------
var cooldowns = {}

function onCooldown(player, ability, seconds):
    var key = player.getUniqueId() + ":" + ability
    var last = cooldowns.get(key)

    if last == null:
        return false

    var remaining = seconds - (currentTimeMillis() / 1000 - last)
    return remaining > 0

function setCooldown(player, ability):
    var key = player.getUniqueId() + ":" + ability
    cooldowns.set(key, currentTimeMillis() / 1000)

function abilityCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /ability <dash|shockwave|heal|bomb>")
        return false

    var ability = command.getArgument(0).toLowerCase()

    if onCooldown(sender, ability, 5):
        sender.sendMessage("§c" + ability + " is on cooldown.")
        return false

    if ability == "dash":
        dashCommand(sender, command)
    elif ability == "shockwave":
        shockwaveCommand(sender, command)
    elif ability == "heal":
        healCommand(sender, command)
    elif ability == "bomb":
        bombCommand(sender, command)
    else:
        sender.sendMessage("Unknown ability: " + ability)
        return false

    setCooldown(sender, ability)
    return true

function abilitySuggestions(player, args):
    return ["dash", "shockwave", "heal", "bomb"]

registerSlashCommand("ability", "Uses a visual ability", "abilityCommand")
setSlashCommandPlayerOnly("ability", true)
setSlashCommandTabCompleter("ability", "abilitySuggestions")
```

Things to try:

```
/ability dash
/ability shockwave
/ability heal
/ability bomb
```

---

## 8. Important Notes and Limitations

- `createPotion`, and unrecognised particle/potion-type/sound names in the namespace methods, raise a runtime error. The simpler related global functions (`playParticle`, `playSound`, `stopSound`) fail silently instead — they return `null` and do nothing rather than erroring.
- `Explosion.create` with `damage: false` (the default) never breaks blocks or damages entities, **regardless of the `power` value** — `power` is only used when `damage: true`, or indirectly to compute a default fling radius.
- `Explosion.fling` and the `flingPower` option only affect **living entities** (players and mobs); items, projectiles, and other non-living entities are unaffected.
- `Particle.sphere` always uses a fixed 16×16 point grid regardless of radius — very large spheres will look sparse, very small ones may look denser than expected.
- `Sound.play`/`Sound.playAt`/`Sound.playForAll` fall back to playing the name as a raw lowercase sound key if it doesn't match a Bukkit `Sound` enum value, which supports custom resource-pack sounds but also means a typo in a vanilla sound name won't raise an error — it will just not play audibly.
- Color channel values passed to `Particle.colored`/`Particle.dust` are clamped to 0-255 automatically rather than raising an error for out-of-range input.

---

## 9. Function Reference

| Function | Description |
|---|---|
| `createPotion(type, duration, amplifier)` | Creates a standalone potion effect value. |
| `playParticle(location, particle)` | Simplified global particle spawn (10 particles, silent on failure). |
| `playSound(player, soundName)` | Simplified global sound play (volume/pitch 1.0, silent on failure). |
| `stopSound(player, soundName)` | Simplified global sound stop. |

## 10. Namespace Reference: Potion

| Method | Description |
|---|---|
| `apply(player, type, duration, amplifier)` | Applies a potion effect to a player. |
| `remove(player, type)` | Removes one effect type from a player. |
| `removeAll(player)` / `clear(player)` | Removes all effects from a player. |
| `has(player, type)` | Returns whether an effect is active. |
| `get(player, type)` | Returns the active `potioneffect`, or `null`. |

## 11. Namespace Reference: Particle

| Method | Description |
|---|---|
| `spawn(location, particle, count)` | Spawns particles visible to everyone nearby. |
| `spawnForPlayer(player, location, particle, count)` | Spawns particles visible to one player only. |
| `spawnForAll(location, particle, count)` | Spawns particles explicitly sent to every online player. |
| `circle(location, particle, radius)` | Draws a flat circle of particles. |
| `line(start, end, particle)` | Draws a line of particles. |
| `sphere(location, particle, radius)` | Draws a sphere surface of particles. |
| `helix(location, particle, radius, height)` | Draws a rising spiral of particles. |
| `colored(location, red, green, blue)` | Spawns one colored dust particle, size 1.0. |
| `dust(location, red, green, blue, size)` | Spawns one colored dust particle with a custom size. |
| `isValidParticle(name)` | Returns whether a name is a known particle. |
| `getAvailableParticles()` | Returns all supported particle names. |

## 12. Namespace Reference: Sound

| Method | Description |
|---|---|
| `play(location, soundName, volume, pitch)` | Plays a sound at a location. |
| `playAt(player, soundName, volume, pitch)` | Plays a sound at a player's location, for that player. |
| `playForAll(soundName, volume, pitch)` | Plays a sound at every online player's own location. |
| `stop(player, soundName)` | Stops a named sound, or all sounds if omitted. |
| `stopAll(player)` | Stops all sounds for a player. |
| `getAvailableSounds()` | Returns all supported sound names. |

## 13. Namespace Reference: Explosion

| Method | Description |
|---|---|
| `create(location, power, options)` | Creates an explosion, visual-only by default. |
| `fling(location, radius, power)` | Flings nearby living entities outward. |
| `createVisual(location)` | Plays explosion particle + sound only, no damage. |
| `createForPlayer(player, location)` | Same as `createVisual`, for one player only. |
| `createSmokeless(location)` | Plays only the explosion sound. |
| `flingPlayer(player, location, power)` | Flings a single player away from a point. |
