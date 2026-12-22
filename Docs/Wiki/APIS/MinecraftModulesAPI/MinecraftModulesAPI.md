# MinecraftModulesAPI

MinecraftModulesAPI bundles ten small feature modules — potions, particles, sounds, boss bars, a shared scoreboard, tab list, recipes, text/item displays, scoreboard teams, and world borders.

«Platform: Paper
API Type: Global Functions
Source: `bridge/MinecraftModulesApi.kt` (object `MinecraftModulesApi`)»

**Critical naming note — read this before using this API.** Every function in every module below is registered under its **bare short name** — `apply`, `clear`, `spawn`, `play`, `stop`, `show`, `hide`, `reset`, `setColor`, `setTitle`, `setSize`, and so on — **not** with a module prefix like `potion_apply` or `worldborder_setSize`, even though this page's section names and error messages describe them that way for clarity. This means:

- These are ordinary global functions, called exactly like any other (`apply(player, "speed", 200, 1)`, not `Potion.apply(...)` or `potion_apply(...)`).
- Because LTLang's function registry is a simple name-to-function map, **registering two functions with the same name means the second registration silently replaces the first** — there is no error, warning, or indication that this happened.
- If your script, another script, or a future version of this plugin registers a global function sharing one of these exact short names (`spawn`, `stop`, `clear`, `reset`, `show`, `hide`, `play`, `apply`, `line`, `setSize`, `setColor`, `setCenter`, `setTitle`, `setPrefix`, `setSuffix`, and all the others listed per-module below), whichever one registers **last during plugin startup wins**, and the other becomes completely inaccessible with no error.
- Because of this, **these names are not safe to assume are reserved for these purposes** — always verify with `print()` or testing that the function you're calling does what this page says, especially for the shortest/most generic names (`apply`, `spawn`, `play`, `stop`, `clear`, `show`, `hide`, `reset`).

Treat the examples below as showing *intended* behaviour based on registration order in this file, but be aware a name collision elsewhere in your server's full set of loaded scripts and plugins can silently redirect any of these.

---

## 1. Potion Module

### apply(player, typeName, duration, amplifier)

Applies a potion effect to a player.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `player` | Player | Yes | Target. |
| `typeName` | String | Yes | Potion effect name (e.g. `"speed"`, `"poison"`). Case-insensitive. |
| `duration` | Number | No | Ticks. Defaults to `200`. |
| `amplifier` | Number | No | Level (0-based). Defaults to `0`. |

```
apply(player, "speed", 200, 1)
```

An unrecognised effect name raises an error.

### clear(player)

Removes every active potion effect from a player.

```
clear(player)
```

### listPotionEffects(player)

Returns an array of active potion effect names (lowercase, as the game's internal key, e.g. `"speed"`).

```
for effect in listPotionEffects(player):
    print(effect)
```

### createPotionItem(typeName)

Creates a `POTION` item pre-set to a given potion type (e.g. a Potion of Healing). Returns the item even if the type name doesn't resolve — in that case, the item is a plain, unconfigured potion rather than one raising an error.

```
var healthPotion = createPotionItem("healing")
```

---

## 2. Particle Module

### spawn(location, particleName, count, offsetX, offsetY, offsetZ, speed)

Spawns particles at a location.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Where to spawn. |
| `particleName` | String | Yes | Particle name. Case-insensitive. |
| `count` | Number | No | Particle count. Defaults to `1`. |
| `offsetX`, `offsetY`, `offsetZ` | Number | No | Random spread on each axis. All default to `0.0`. |
| `speed` | Number | No | Particle speed/extra data. Defaults to `0.0`. |

```
spawn(player.getLocation(), "FLAME", 10, 0.5, 0.5, 0.5, 0.1)
```

An unrecognised particle name raises an error.

### line(from, to, particleName, step)

Draws a straight line of particles between two locations.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `from`, `to` | Location | Yes | Line endpoints. |
| `particleName` | String | No | Particle name. Defaults to `"FLAME"`. |
| `step` | Number | No | Distance between particles along the line, in blocks. Defaults to `0.25`. |

```
line(player.getLocation(), target.getLocation(), "CRIT", 0.3)
```

Identical in spirit to EffectsAPI's `Particle.line`, but a separate implementation under a different (colliding-prone) name.

---

## 3. Sound Module

### play(location, soundName, volume, pitch)

Plays a sound at a location, audible to everyone nearby.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `location` | Location | Yes | Where to play. |
| `soundName` | String | Yes | Sound enum name. |
| `volume`, `pitch` | Number | No | Both default to `1.0`. |

```
play(player.getLocation(), "ENTITY_PLAYER_LEVELUP", 1.0, 1.0)
```

Unlike EffectsAPI's `Sound.play`, **this does not fall back to a raw sound key for unrecognised names** — an unrecognised `soundName` raises an error here.

### playToPlayer(player, soundName, volume, pitch)

Plays a sound specifically for one player, at their own current location.

```
playToPlayer(player, "ENTITY_EXPERIENCE_ORB_PICKUP", 1.0, 1.0)
```

### stop(player, soundName)

Stops a named sound for a player, or all sounds if `soundName` is omitted or unrecognised (an unrecognised name is silently ignored here, unlike `play`, which raises an error for the same situation).

```
stop(player, "MUSIC_DISC_CAT")
stop(player)
```

---

## 4. Boss Bar Module

Boss bars are tracked server-wide by a string ID you choose, in an in-memory map — **not persisted across server restarts**.

### createBossbar(id, title, colorName, styleName)

| Parameter | Type | Required | Description |
|---|---|---|---|
| `id` | String | Yes | Your own identifier for this bar, used by every other boss bar function. |
| `title` | String | No | Bar text. Defaults to empty. |
| `colorName` | String | No | Bar color (e.g. `"RED"`, `"BLUE"`). Defaults to `"WHITE"`. Falls back silently to white if unrecognised. |
| `styleName` | String | No | Bar style (e.g. `"SOLID"`, `"SEGMENTED_10"`). Defaults to `"SOLID"`. Falls back silently to solid if unrecognised. |

```
createBossbar("boss-fight", "§cDragon Lord", "RED", "SEGMENTED_10")
```

### setProgress(id, progress) / setTitle(id, title)

Updates a bar's fill amount (clamped to `0.0`-`1.0`) or title. Does nothing if `id` doesn't exist.

```
setProgress("boss-fight", 0.75)
setTitle("boss-fight", "§cDragon Lord §7(75%)")
```

### bossbarAddPlayer(id, player) / bossbarRemovePlayer(id, player)

Adds/removes a player from seeing the bar.

```
bossbarAddPlayer("boss-fight", player)
```

### setVisible(id, visible)

Shows/hides the bar for everyone currently added to it. `visible` defaults to `true`.

```
setVisible("boss-fight", false)
```

### removeBossbar(id)

Removes the bar entirely for all viewers and forgets its ID.

```
removeBossbar("boss-fight")
```

---

## 5. Scoreboard Module

Manages a single shared sidebar scoreboard (one objective, named `ltlang_main` internally) — **not a per-player or multi-board system**. See ScoreboardAPI for a more complete, object-based scoreboard system if you need multiple independent boards.

### createSharedScoreboard(displayName)

Creates (if not already created) the shared sidebar objective.

```
createSharedScoreboard("Server Stats")
```

### setLine(text, score)

Sets one line's score (which also determines its sort order in the sidebar).

```
setLine("Players Online: 12", 10)
```

### removeLine(text)

Removes a line.

```
removeLine("Players Online: 12")
```

### show(player) / hide(player)

Shows the shared board to a player, or restores their scoreboard to the server's normal main scoreboard.

```
show(player)
hide(player)
```

---

## 6. Tab List Module

### setHeader(player, header, footer)

Sets the tab list header/footer text shown above and below the player list.

```
setHeader(player, "§6Welcome to the Server", "§7play.example.com")
```

### setPlayerListName(player, name)

Sets how a player's name appears in the tab list (not their actual username). Defaults to the player's real name if `name` is omitted.

```
setPlayerListName(player, "§c[Admin] " + player.getName())
```

---

## 7. Recipe Module

### addShaped(key, result, shape, ingredients)

Registers a shaped crafting recipe.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `key` | String | Yes | Unique recipe identifier. |
| `result` | Item or material name | Yes | Output item. |
| `shape` | Array of up to 3 strings | Yes | Shape rows, e.g. `["AAA", "ABA", "AAA"]`. |
| `ingredients` | Map | Yes | Maps each shape symbol to a material name. |

```
addShaped("my_sword", item("DIAMOND_SWORD"), ["A", "A", "B"], {"A": "DIAMOND", "B": "STICK"})
```

An unrecognised material name in `ingredients` raises an error.

### addShapeless(key, result, ingredients)

Registers a shapeless recipe (ingredients in any arrangement).

| Parameter | Type | Required | Description |
|---|---|---|---|
| `key` | String | Yes | Unique recipe identifier. |
| `result` | Item or material name | Yes | Output item. |
| `ingredients` | Array of material names | Yes | Required ingredients. |

```
addShapeless("my_mix", item("GOLDEN_APPLE"), ["APPLE", "GOLD_INGOT", "GOLD_INGOT"])
```

### removeRecipe(key)

Removes a previously registered recipe by its key.

```
removeRecipe("my_sword")
```

---

## 8. Display Module

Uses Minecraft's text/item display entities (invisible armor-stand-like entities that render floating text or items).

### spawnText(location, text)

Spawns a floating text display entity. Returns the entity.

```
var sign = spawnText(player.getLocation(), "§6Shop Here!")
```

### setText(displayEntity, text)

Updates a text display entity's text.

```
setText(sign, "§6Shop Closed")
```

### spawnItem(location, item)

Spawns a floating item display entity showing an item model. Returns the entity.

```
var floatingDiamond = spawnItem(player.getLocation(), item("DIAMOND"))
```

---

## 9. Team Module (Scoreboard Teams)

Teams group players for colored names, prefixes/suffixes, and friendly-fire rules — stored on the same shared scoreboard as the Scoreboard module above.

### createTeam(name)

Creates (or fetches, if it already exists) a scoreboard team.

```
createTeam("red_team")
```

### teamAddPlayer(name, player) / teamRemovePlayer(name, player)

Adds/removes a player from a team (by player name internally, as scoreboard teams work).

```
teamAddPlayer("red_team", player)
```

### setColor(name, colorName)

Sets the team's name color. Unrecognised color names fall back silently to white.

```
setColor("red_team", "red")
```

### setPrefix(name, prefix) / setSuffix(name, suffix)

Sets text shown before/after team members' names.

```
setPrefix("red_team", "§c[Red] ")
```

### setFriendlyFire(name, allowed)

Controls whether team members can damage each other. Defaults to `false` if omitted.

```
setFriendlyFire("red_team", false)
```

### removeTeam(name)

Unregisters a team entirely.

```
removeTeam("red_team")
```

---

## 10. World Border Module

### setSize(world, size) / getSize(world)

Sets/reads the border's current size (diameter, in blocks).

```
setSize(world, 1000)
print(getSize(world))
```

### setSizeGradual(world, size, seconds)

Gradually shrinks/grows the border to a new size over time.

```
setSizeGradual(world, 500, 300)
```

### setCenter(world, x, z) / getCenter(world)

Sets/reads the border's center point. `getCenter` returns a map with `x` and `z`.

```
setCenter(world, 0, 0)
var center = getCenter(world)
```

### getMaxSize()

Returns the theoretical maximum border size Bukkit allows (not the current size).

### setWarningDistance(world, blocks) / getWarningDistance(world)

Sets/reads how many blocks before the border edge the warning effect starts showing. Default when setting is `5`.

### setWarningTime(world, seconds) / getWarningTime(world)

Sets/reads how many seconds before a shrinking border reaches a player's location the warning effect starts showing. Default when setting is `15`.

### setDamageAmount(world, amount) / getDamageAmount(world)

Sets/reads how much damage per second is dealt to entities outside the border. Default when setting is `0.2`.

### isInside(world, location)

Returns whether a location is inside the current border.

```
if not isInside(world, player.getLocation()):
    player.sendMessage("You're outside the border!")
```

### reset(world)

Resets the border to its default size and center.

```
reset(world)
```

---

## 11. Complete Example: Shrinking Arena Border

```
function startArenaShrink(world):
    setCenter(world, 0, 0)
    setSize(world, 500)
    setSizeGradual(world, 50, 120)
    createBossbar("arena-timer", "§cBorder Shrinking!", "RED", "SOLID")

    for onlinePlayer in getOnlinePlayers():
        bossbarAddPlayer("arena-timer", onlinePlayer)

function arenaCommand(sender, command):
    startArenaShrink(sender.getWorld())
    sender.sendMessage("Arena border shrinking has begun!")

registerSlashCommand("arenastart", "Starts the arena border shrink", "arenaCommand")
setSlashCommandPermission("arenastart", "ltlang.admin")
```

---

## 12. Jackpot Example: Team Battle Arena

This example combines teams, the shared scoreboard, boss bars, the world border, and potion effects for a simple two-team battle event.

```
var battleActive = false

// ---------- setup ----------
function setupTeams():
    createTeam("red")
    setColor("red", "red")
    setPrefix("red", "§c[Red] ")
    setFriendlyFire("red", false)

    createTeam("blue")
    setColor("blue", "blue")
    setPrefix("blue", "§9[Blue] ")
    setFriendlyFire("blue", false)

function setupScoreboard():
    createSharedScoreboard("§6Team Battle")
    setLine("§cRed: 0", 2)
    setLine("§9Blue: 0", 1)

var redScore = 0
var blueScore = 0

function updateScoreboard():
    removeLine("§cRed: " + (redScore - 1))
    removeLine("§9Blue: " + (blueScore - 1))
    setLine("§cRed: " + redScore, 2)
    setLine("§9Blue: " + blueScore, 1)

// ---------- /battle start ----------
function battleStartCommand(sender, command):
    if battleActive:
        sender.sendMessage("A battle is already active.")
        return false

    setupTeams()
    setupScoreboard()
    createBossbar("battle", "§6Team Battle in Progress", "YELLOW", "SOLID")

    var world = sender.getWorld()
    setCenter(world, 0, 0)
    setSize(world, 200)

    var onlinePlayers = getOnlinePlayers()
    var index = 0

    for onlinePlayer in onlinePlayers:
        if index % 2 == 0:
            teamAddPlayer("red", onlinePlayer)
        else:
            teamAddPlayer("blue", onlinePlayer)

        show(onlinePlayer)
        bossbarAddPlayer("battle", onlinePlayer)
        apply(onlinePlayer, "resistance", 200, 1)

        index = index + 1

    battleActive = true
    broadcast("§6The team battle has begun!")
    return true

registerSlashCommand("battle", "Starts/stops the team battle", "battleStartCommand")
setSlashCommandPermission("battle", "ltlang.admin")

// ---------- scoring ----------
on_death(player, reason, killer):
    if not battleActive:
        return

    if killer == null:
        return

    // Simplified: assumes the killer's team membership is tracked via scoreboard team lookup,
    // which this simplified example does not implement in full — see TeamAPI/ScoreboardAPI for
    // a more complete real team-membership lookup.
    redScore = redScore + 1
    updateScoreboard()
    setProgress("battle", (redScore + blueScore) / 20.0)

// ---------- /battle end ----------
function battleEndCommand(sender, command):
    if not battleActive:
        sender.sendMessage("No battle is active.")
        return false

    removeBossbar("battle")
    removeTeam("red")
    removeTeam("blue")
    reset(sender.getWorld())

    for onlinePlayer in getOnlinePlayers():
        hide(onlinePlayer)
        clear(onlinePlayer)

    battleActive = false
    broadcast("§6The team battle has ended! Red: " + redScore + " - Blue: " + blueScore)
    return true

registerSlashCommand("battleend", "Ends the current battle", "battleEndCommand")
setSlashCommandPermission("battleend", "ltlang.admin")
```

Things to try:

```
/battlestart
(have players fight)
/battleend
```

---

## 13. Important Notes and Limitations

- **Re-read section 0 above before relying on any function name here** — every single function in this file is registered under a short, generic bare name with no module prefix, making name collisions with other scripts or future plugin updates a real, silent risk.
- The Scoreboard module manages exactly one shared sidebar objective (`ltlang_main`). It is not a per-player system — every player who is `show()`n the board sees the same lines. For independent per-player or multiple simultaneous scoreboards, see ScoreboardAPI.
- Boss bars and teams created here are stored in plain in-memory maps and are **lost on server restart** — recreate them in your script's startup logic if persistence across restarts matters.
- The Sound module's `play` function raises an error for an unrecognised sound name; its `stop` function silently ignores one. Compare this to EffectsAPI's `Sound.play`, which falls back to a raw sound key instead of raising an error — the two Sound implementations behave differently.
- `createPotionItem` with an unrecognised potion type name does not raise an error — it returns a plain, unconfigured potion item instead.
- Color names passed to `createBossbar` or `setColor` (teams) silently fall back to white on an unrecognised name, rather than raising an error.
- World border functions operate on a specific `world` value you pass in — they are per-world, unlike the Scoreboard/Boss Bar/Team modules, which are shared across the whole server regardless of world.

---

## 14. Function Reference

| Module | Functions |
|---|---|
| Potion | `apply(player, typeName, duration, amplifier)`, `clear(player)`, `listPotionEffects(player)`, `createPotionItem(typeName)` |
| Particle | `spawn(location, particleName, count, offsetX, offsetY, offsetZ, speed)`, `line(from, to, particleName, step)` |
| Sound | `play(location, soundName, volume, pitch)`, `playToPlayer(player, soundName, volume, pitch)`, `stop(player, soundName)` |
| Boss Bar | `createBossbar(id, title, colorName, styleName)`, `setProgress(id, progress)`, `setTitle(id, title)`, `bossbarAddPlayer(id, player)`, `bossbarRemovePlayer(id, player)`, `removeBossbar(id)`, `setVisible(id, visible)` |
| Scoreboard | `createSharedScoreboard(displayName)`, `setLine(text, score)`, `removeLine(text)`, `show(player)`, `hide(player)` |
| Tab List | `setHeader(player, header, footer)`, `setPlayerListName(player, name)` |
| Recipe | `addShaped(key, result, shape, ingredients)`, `addShapeless(key, result, ingredients)`, `removeRecipe(key)` |
| Display | `spawnText(location, text)`, `setText(displayEntity, text)`, `spawnItem(location, item)` |
| Team | `createTeam(name)`, `teamAddPlayer(name, player)`, `teamRemovePlayer(name, player)`, `setColor(name, colorName)`, `setPrefix(name, prefix)`, `setSuffix(name, suffix)`, `setFriendlyFire(name, allowed)`, `removeTeam(name)` |
| World Border | `setSize`, `getSize`, `setSizeGradual`, `setCenter`, `getCenter`, `getMaxSize`, `setWarningDistance`, `getWarningDistance`, `setWarningTime`, `getWarningTime`, `setDamageAmount`, `getDamageAmount`, `isInside`, `reset` (all take `world` as first argument) |
