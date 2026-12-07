# LTLang Scoreboard, BossBar & Tab List Wiki

This page documents three related display APIs:

- **ScoreboardAPI** — sidebar scoreboards (the list of lines on the right side of the screen).
- **BossBarAPI** — the boss-style health bar at the top of the screen, in two flavors: a simple per-player bar (`sendBossBar`) and a named, shareable bar (`createBossBar`).
- **TabListAPI** — the player list header/footer shown when holding Tab.

Every function below is documented with a real, working example.

---

## Table of Contents

- [ScoreboardAPI](#scoreboardapi)
  - [The `scoreboard` Object](#the-scoreboard-object)
- [BossBarAPI](#bossbarapi)
  - [Simple Player BossBar](#simple-player-bossbar)
  - [Named BossBar](#named-bossbar)
  - [The `bossbar` Object](#the-bossbar-object)
- [TabListAPI](#tablistapi)
- [Full Example](#full-example)

---

## ScoreboardAPI

A scoreboard is created once with `createScoreboard()`, filled in with lines, and then shown to one or more players with `.show(player)`. The same scoreboard object can be shown to many players at once — it isn't per-player.

### `createScoreboard(title)`

Creates a new, empty sidebar scoreboard and returns a [`scoreboard`](#the-scoreboard-object) object. Nobody sees it until you call `.show(player)` on it.

```
var board = createScoreboard("My Server")
board.setLine(0, "Welcome!")
board.show(player)
```

### `removeScoreboard(board)`

Switches every player currently viewing `board` back to the server's main (empty) scoreboard, then unregisters it. Always call this before discarding a scoreboard you built with `createScoreboard`, especially if you rebuild it on a timer — otherwise the old objective leaks.

```
event on_quit(player):
    if hasPlayerVar(player, "scoreboard"):
        removeScoreboard(getPlayerVar(player, "scoreboard"))
```

---

### The `scoreboard` Object

#### `.setTitle(title)`

Changes the scoreboard's title (the bold line at the top).

```
var board = createScoreboard("Stats")
board.setTitle("Server Stats")
```

#### `.setLine(index, text)`

Sets line number `index` (0 = top line) to `text`. This is the recommended way to build a scoreboard — lines are ordered top-to-bottom by `index`, and calling `setLine` again on the same index safely replaces the old text instead of leaving a duplicate score behind.

```
var board = createScoreboard("Stats")
board.setLine(0, "Online: " + str(getOnlineCount()))
board.setLine(1, "TPS: " + str(getTPS()))
board.setLine(2, "")
board.setLine(3, "play.myserver.com")
board.show(player)
```

> Updating a line later — just call `setLine` again with the same index:
> ```
> board.setLine(0, "Online: " + str(getOnlineCount()))
> ```

#### `.setScore(entry, score)`

Lower-level alternative to `setLine`: directly sets the Minecraft score number for a given line of text. Unlike `setLine`, the display order follows the `score` value itself (higher score shows higher up), not insertion order. Prefer `.setLine()` unless you specifically need to control the raw score number (for example, showing an actual numeric score to the player).

```
var board = createScoreboard("Kills Leaderboard")
board.setScore("Steve", 12)
board.setScore("Alex", 7)
board.show(player)
```

> Don't mix `.setLine()` and `.setScore()` for the same entries on one scoreboard — they track line order differently and can conflict.

#### `.removeScore(entry)`

Removes a line by its exact text (as originally passed to `setLine`/`setScore`).

```
board.removeScore("Steve")
```

#### `.removeLine(index)`

Removes whatever line is currently at `index`.

```
board.removeLine(2)
```

#### `.show(player)`

Makes `player` see this scoreboard. Can be called for multiple players to share one scoreboard.

```
event on_join(player):
    var board = createScoreboard("Welcome")
    board.setLine(0, "Hello, " + player.name + "!")
    board.show(player)
```

#### `.hide(player)`

Switches `player` back to the server's main (empty) scoreboard, without affecting the scoreboard object itself (other players still viewing it are unaffected).

```
board.hide(player)
```

---

## BossBarAPI

There are two independent ways to show a boss bar. Pick whichever fits your use case:

| | `sendBossBar` (simple) | `createBossBar` (named) |
|---|---|---|
| Scope | One bar per player, managed automatically | One shared bar, shown to as many players as you want |
| Color / style | Always white, solid | Choosable color |
| Lookup later | Not directly — track it yourself if needed | `getBossBar(id)` by id |
| Cleanup | `removePlayerBossBar(player)`, and automatic on quit | `removeBossBar(id)`, and players are automatically detached on quit |

### Simple Player BossBar

#### `sendBossBar(player, title, progress)`

Shows (or updates) a boss bar for one player. `progress` is a number from `0.0` to `1.0`. Calling it again for the same player updates the existing bar instead of creating a new one.

```
sendBossBar(player, "Loading world...", 0.0)
delay(20, "updateLoadingBar")

function updateLoadingBar():
    for player in getPlayers():
        sendBossBar(player, "Loading world...", 0.5)
```

#### `removePlayerBossBar(player)`

Removes the player's simple boss bar, if any. This also happens automatically when the player disconnects, so you only need to call it to hide the bar early.

```
event on_quit(player):
    removePlayerBossBar(player)
```

```
delay(100, "hideWelcomeBar")

function hideWelcomeBar():
    for player in getPlayers():
        removePlayerBossBar(player)
```

---

### Named BossBar

#### `createBossBar(id, title, color)`

Creates a boss bar identified by `id` (any string you choose), shown to nobody until you `.addPlayer()` it. `color` is one of: `PINK`, `BLUE`, `RED`, `GREEN`, `YELLOW`, `PURPLE`, `WHITE` (case-insensitive; invalid names fall back to `WHITE`). Calling this again with the same `id` discards the old bar and makes a fresh one.

```
var bar = createBossBar("event-timer", "Event starts in 60s", "YELLOW")
bar.addPlayer(player)
```

#### `getBossBar(id)`

Looks up a previously created named bar by id, or returns `null` if it doesn't exist.

```
var bar = getBossBar("event-timer")
if bar != null:
    bar.setProgress(0.5)
```

#### `removeBossBar(id)`

Removes the named bar entirely (hides it from every player currently seeing it, and forgets the id).

```
removeBossBar("event-timer")
```

---

### The `bossbar` Object

Returned by `createBossBar` and `getBossBar`.

#### `.id`

The bar's id (only set for bars created with `createBossBar` — not for the simple per-player bars from `sendBossBar`).

```
var bar = createBossBar("event-timer", "Event", "RED")
log("Created bar with id: " + bar.id)
```

#### `.setTitle(title)`

```
bar.setTitle("Event ends in 10s!")
```

#### `.setProgress(progress)`

A number from `0.0` (empty) to `1.0` (full). Values outside that range are clamped automatically.

```
bar.setProgress(0.25)
```

#### `.setColor(color)`

Same color names as `createBossBar`. Invalid names are silently ignored (the bar keeps its current color).

```
bar.setColor("RED")
```

#### `.addPlayer(player)`

Makes `player` see this bar.

```
for player in getPlayers():
    bar.addPlayer(player)
```

#### `.removePlayer(player)`

Stops showing this bar to `player` (the bar itself still exists for other viewers).

```
bar.removePlayer(player)
```

#### `.show()`

Makes the bar visible again after `.hide()` (does not add/remove any players).

```
bar.show()
```

#### `.hide()`

Hides the bar from everyone currently viewing it, without removing anyone from its player list — calling `.show()` brings it back for the same players.

```
bar.hide()
```

---

## TabListAPI

### `setTabHeader(player, header, footer)`

Sets the text shown above and below the player list (seen while holding Tab).

```
event on_join(player):
    setTabHeader(player, "Welcome to MyServer", "play.myserver.com")
```

### `setTabListName(player, name)`

Changes how `player`'s own name is displayed in the tab list (does not change their actual name/nickname).

```
setTabListName(player, "[VIP] " + player.name)
```

---

## Full Example

A scoreboard that tracks online players and kills, plus a boss bar event timer:

```
global eventBossBar = null

function refreshStatsBoard(player):
    var board = createScoreboard("Server Stats")
    board.setLine(0, "Online: " + str(getOnlineCount()))
    board.setLine(1, "TPS: " + str(getTPS()))
    board.setLine(2, "")
    board.setLine(3, "play.myserver.com")
    board.show(player)
    setPlayerVar(player, "statsBoard", board)

event on_join(player):
    refreshStatsBoard(player)
    setTabHeader(player, "Welcome to MyServer", player.name)
    sendBossBar(player, "Welcome! Loading your data...", 1.0)
    delay(40, "clearJoinBar")

function clearJoinBar():
    for player in getPlayers():
        removePlayerBossBar(player)

event on_quit(player):
    if hasPlayerVar(player, "statsBoard"):
        removeScoreboard(getPlayerVar(player, "statsBoard"))

function startEventTimer():
    global eventBossBar = createBossBar("event-timer", "Event starts in 60s", "YELLOW")
    for player in getPlayers():
        eventBossBar.addPlayer(player)

function endEventTimer():
    removeBossBar("event-timer")

registerCommand("starttimer", "startTimerHandler")

function startTimerHandler(sender, command):
    startEventTimer()
    send(sender, "Event timer started.")
    return true
```
