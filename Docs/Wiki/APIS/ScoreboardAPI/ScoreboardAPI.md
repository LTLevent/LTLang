# ScoreboardAPI

ScoreboardAPI provides independent, per-board `scoreboard` objects (unlike MinecraftModulesAPI's single shared sidebar board), a separate named boss bar system, and tab list header/footer/name functions.

«Platform: Paper
API Type: Global Functions + Object Types (`scoreboard`, `bossbar`)
Source: `bridge/ScoreboardApi.kt` (object `ScoreboardApi`)»

**Naming collision warning:** this file registers `createBossBar`, `getBossBar`, and `removeBossBar` (capital `B` in "Bar"), which are distinct functions from MinecraftModulesAPI's `createBossbar`/`removeBossbar` (lowercase `b` in "bar"). These are two **separate, independent** boss bar systems with similarly-spelled but different names — be careful which one you're calling. This file's versions create standalone `bossbar` objects you hold a reference to directly, rather than tracking them by a string ID the way MinecraftModulesAPI's boss bar functions do.

---

## 1. How It Works

```
var board = createScoreboard("§6My Server")
board.setLine(0, "§7Welcome!")
board.setLine(1, "Players: " + getOnlinePlayers().size())

board.show(player)
```

Each call to `createScoreboard` makes an entirely independent scoreboard — unlike MinecraftModulesAPI's single shared board, you can create as many of these as you want, show different ones to different players, and manage them completely separately.

---

## 2. Creating and Managing Scoreboards

### createScoreboard(title)

Creates a new, independent scoreboard with a sidebar objective.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `title` | String | No | Sidebar title. Defaults to `"Scoreboard"`. |

```
var board = createScoreboard("§6Stats")
```

### board.setTitle(title)

Changes the sidebar title after creation (unlike `inventory.setTitle()` elsewhere in LTLang, which always fails — this one works).

```
board.setTitle("§6Updated Title")
```

### board.getTitle()

Returns the current title.

```
print(board.getTitle())
```

### removeScoreboard(board)

Unregisters a scoreboard entirely and restores every player currently viewing it back to the server's normal main scoreboard.

```
removeScoreboard(board)
```

---

## 3. Lines (Indexed Rows)

Lines are a convenience layer over raw scoreboard entries/scores, letting you address rows by index (0 = typically shown at the bottom, with higher score values shown higher — LTLang computes scores so later-added lines display in a sensible stacked order).

### board.setLine(index, text)

Sets (or replaces) the text at a line index. If text at that index already existed and differs, the old entry's score is cleared first.

```
board.setLine(0, "§7Line at the bottom")
board.setLine(1, "§7Line above it")
```

### board.removeLine(index)

Removes whatever line is at a specific index.

```
board.removeLine(1)
```

### board.getLines()

Returns every line's text, ordered by index.

```
for line in board.getLines():
    print(line)
```

---

## 4. Raw Scores (By Entry Text)

A lower-level alternative to lines — set scores directly by the exact text entry, without index-based bookkeeping.

### board.setScore(entry, score)

Sets a score directly for a text entry. If this entry text matches an existing indexed line, that line's tracked text is kept in sync; otherwise, it's just a raw score entry outside the line-index system.

```
board.setScore("Kills: 10", 5)
```

### board.getScore(entry)

Returns the current score for a text entry, or `null` if not set.

```
print(board.getScore("Kills: 10"))
```

### board.removeScore(entry) / board.resetScore(entry)

Both remove a specific text entry's score. They are equivalent; `removeScore` additionally cleans up the line-index bookkeeping if this entry was tracked as a line, while `resetScore` only clears the raw score.

```
board.removeScore("Kills: 10")
```

### board.getEntries()

Returns every raw entry string currently scored on this scoreboard (lines and any entries set directly via `setScore`).

```
for entry in board.getEntries():
    print(entry)
```

### board.clear()

Removes every tracked line (does not necessarily clear raw entries set only via `setScore` that were never tracked as a line — see Limitations).

```
board.clear()
```

---

## 5. Showing to Players

### board.show(player)

Makes this scoreboard the one a player sees.

```
board.show(player)
```

### board.hide(player)

Restores the player to the server's normal main scoreboard (does not require the board instance to match — any `board.hide(player)` call restores the default).

```
board.hide(player)
```

---

## 6. Boss Bars (Named Objects)

### createBossBar(id, title, colorName)

Creates a boss bar, tracked internally by a string ID (used for cleanup bookkeeping, not required for later access — you work with the returned `bossbar` object directly). **Creating a new bar with an ID that's already in use automatically removes the old one first.**

| Parameter | Type | Required | Description |
|---|---|---|---|
| `id` | String | Yes | Internal tracking ID. |
| `title` | String | No | Bar title. Defaults to empty. |
| `colorName` | String | No | Bar color. Defaults to `"WHITE"`; unrecognised names silently fall back to white. |

```
var bar = createBossBar("welcome-bar", "§6Welcome!", "GOLD")
```

Style is always `SOLID` — there is no style parameter here (unlike MinecraftModulesAPI's `createBossbar`, which does accept one).

### getBossBar(id)

Retrieves a previously created boss bar by its ID, or `null` if not found (or not currently tracked).

```
var existing = getBossBar("welcome-bar")
```

### removeBossBar(id)

Removes a boss bar by ID, hiding it from all current viewers.

```
removeBossBar("welcome-bar")
```

### bar.setTitle(title) / bar.setProgress(progress) / bar.setColor(colorName)

```
bar.setTitle("§6Loading...")
bar.setProgress(0.5)
bar.setColor("RED")
```

`setProgress` clamps to `0.0`-`1.0`. `setColor` with an unrecognised name silently does nothing (leaves the color unchanged), unlike `createBossBar`'s initial color, which falls back to white.

### bar.addPlayer(player) / bar.removePlayer(player)

```
bar.addPlayer(player)
bar.removePlayer(player)
```

### bar.show() / bar.hide()

Shows/hides the bar for everyone currently added to it (toggles visibility, doesn't change who's added).

```
bar.hide()
bar.show()
```

### bar.id (property)

Returns this bar's tracking ID (the one passed to `createBossBar`), or `null` if it was created some other way.

```
print(bar.id)
```

**Boss bars created here are automatically removed from a player when that player quits** (this file registers its own quit listener for cleanup) — you don't need to manually clean these up on disconnect the way you might with other systems.

---

## 7. Tab List

### setTabHeader(player, header, footer)

Sets tab list header/footer text for a player.

```
setTabHeader(player, "§6Welcome", "§7play.example.com")
```

### setTabListName(player, name)

Sets how a player's name displays in the tab list.

```
setTabListName(player, "§c[VIP] " + player.getName())
```

---

## 8. Complete Example: Live Player Count Board

```
var liveBoard = createScoreboard("§6Server Info")

function updateLiveBoard():
    liveBoard.setLine(0, "§7Online: " + getOnlinePlayers().size())
    liveBoard.setLine(1, "§7TPS: Good")

on_join(player, joinMessage):
    updateLiveBoard()
    liveBoard.show(player)

on_quit(player, quitMessage, reason):
    updateLiveBoard()
```

---

## 9. Jackpot Example: Per-Player Dynamic Scoreboard with Boss Bar Announcements

This example combines per-player scoreboards (not a shared one), lines updated dynamically, and boss bars for timed announcements.

```
var playerBoards = {}

// ---------- per-player scoreboard ----------
function getOrCreateBoard(player):
    var uuid = player.getUniqueId()

    if playerBoards.has(uuid):
        return playerBoards.get(uuid)

    var board = createScoreboard("§6" + player.getName())
    playerBoards.set(uuid, board)
    return board

function refreshBoard(player):
    var board = getOrCreateBoard(player)

    board.setLine(0, "§7-----------")
    board.setLine(1, "§fKills: " + (getPlayerVar(player, "kills") or 0))
    board.setLine(2, "§fDeaths: " + (getPlayerVar(player, "deaths") or 0))
    board.setLine(3, "§fOnline: " + getOnlinePlayers().size())
    board.setLine(4, "§7-----------")

on_join(player, joinMessage):
    var board = getOrCreateBoard(player)
    refreshBoard(player)
    board.show(player)

on_quit(player, quitMessage, reason):
    var uuid = player.getUniqueId()

    if playerBoards.has(uuid):
        removeScoreboard(playerBoards.get(uuid))
        playerBoards.remove(uuid)

on_death(player, reason, killer):
    var deaths = (getPlayerVar(player, "deaths") or 0) + 1
    setPlayerVar(player, "deaths", deaths)
    refreshBoard(player)

    if killer != null:
        var kills = (getPlayerVar(killer, "kills") or 0) + 1
        setPlayerVar(killer, "kills", kills)
        refreshBoard(killer)

// ---------- timed boss bar announcement ----------
function announceWithBar(message, seconds):
    var bar = createBossBar("announcement", message, "YELLOW")

    for onlinePlayer in getOnlinePlayers():
        bar.addPlayer(onlinePlayer)

    var elapsed = 0

    function tick():
        elapsed = elapsed + 1
        var progress = 1.0 - (elapsed / seconds)
        bar.setProgress(progress)

        if elapsed >= seconds:
            removeBossBar("announcement")
        else:
            scheduleDelayed(tick, 20)

    tick()

function announceCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /announce <message>")
        return false

    var message = command.getFullText().replace("announce ", "")
    announceWithBar(color("&6" + message), 10)
    return true

registerSlashCommand("announce", "Makes a timed boss bar announcement", "announceCommand")
setSlashCommandPermission("announce", "ltlang.admin")

// ---------- tab list setup ----------
on_join(player, joinMessage):
    setTabHeader(player, "§6§lMy Server", "§7Enjoy your stay!")
    setTabListName(player, player.getName())
```

Things to try:

```
/announce Double XP weekend starting now!
(watch the boss bar countdown)
```

---

## 10. Important Notes and Limitations

- This file's `createBossBar`/`getBossBar`/`removeBossBar` (capital B in "Bar") are **completely separate** from MinecraftModulesAPI's `createBossbar`/`removeBossbar` (lowercase b). They track boss bars in different internal maps and are not interchangeable — a bar created with one system cannot be retrieved or managed with the other's functions.
- `board.clear()` removes tracked **lines** specifically; raw entries set only through `setScore` (never passed through `setLine`) may not be fully cleaned up by `clear()` — prefer tracking everything as lines if you plan to clear a board wholesale.
- `bar.setColor` with an unrecognised color name silently does nothing (leaves the previous color), while `createBossBar`'s initial color falls back to white on an unrecognised name — these two failure modes are not the same.
- Boss bars created via `createBossBar` are automatically removed from a disconnecting player by a built-in quit listener — you do not need to call `bar.removePlayer` manually on quit, though doing so is harmless.
- `createBossBar` with an ID already in use silently removes and replaces the old bar with that ID first — there is no error or warning for reusing an ID.
- Per-board, per-player scoreboards created with `createScoreboard` are **not persisted** — if you want a player's board contents to survive their own disconnect/reconnect, rebuild it (as in the jackpot example's `refreshBoard`) rather than expecting state to carry over automatically.

---

## 11. Function Reference

| Function | Description |
|---|---|
| `createScoreboard(title)` | Creates an independent scoreboard. |
| `removeScoreboard(board)` | Unregisters a scoreboard, restores viewers to default. |
| `createBossBar(id, title, colorName)` | Creates a named boss bar object. |
| `getBossBar(id)` | Retrieves a boss bar by ID. |
| `removeBossBar(id)` | Removes a boss bar by ID. |
| `setTabHeader(player, header, footer)` | Sets tab list header/footer. |
| `setTabListName(player, name)` | Sets tab list display name. |

## 12. Method Reference: scoreboard

| Method | Description |
|---|---|
| `setTitle(title)` / `getTitle()` | Sidebar title. |
| `setLine(index, text)` / `removeLine(index)` / `getLines()` | Indexed line management. |
| `setScore(entry, score)` / `getScore(entry)` / `removeScore(entry)` / `resetScore(entry)` | Raw entry score management. |
| `getEntries()` | All raw entries currently scored. |
| `clear()` | Removes tracked lines. |
| `show(player)` / `hide(player)` | Display control. |

## 13. Method Reference: bossbar

| Method / Property | Description |
|---|---|
| `id` (property) | The bar's tracking ID. |
| `setTitle(title)` / `setProgress(progress)` / `setColor(colorName)` | Appearance. |
| `addPlayer(player)` / `removePlayer(player)` | Viewer management. |
| `show()` / `hide()` | Visibility toggle. |
