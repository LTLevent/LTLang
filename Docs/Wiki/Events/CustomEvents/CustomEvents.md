# Custom Events

These events are dispatched by LTLang itself (via `ProgrammaticEvents.dispatch`), not by Bukkit — they come mainly from the slash command lifecycle (see CommandAPI for the full registration/handling system these notify about), plus the fully general-purpose `emit()` function any script can use to fire its own custom events.

«Platform: All hosts
API Type: Built-in Events + User-Defined Events
Source: `bridge/CommandApi.kt` (slash command lifecycle events), `bridge/EventBridge.kt` / `bridge/GlobalFunctions.kt` (`emit`)»

---

## 1. Slash Command Lifecycle Events

None of these are cancellable — they are notifications, not Bukkit events, so `cancelEvent()` has no effect inside any of their handlers.

| Event | Parameters | Fires When |
|---|---|---|
| `on_slash_command` | `name` | A slash command is registered (at script load, not when it's used). |
| `on_slash_command_preprocess` | (command context) | Before a command's handler runs, every time it's invoked. |
| `on_slash_command_permission_check` | `permission`, `allowed` | A permission requirement is checked for the command. |
| `on_slash_command_cooldown` | `remainingSeconds` | A player tries to use a command while still on cooldown. |
| `on_slash_command_unknown` | (none) | A command is invoked with no handler function bound. |
| `on_slash_command_subcommand` | `subcommand` | A registered subcommand matches. |
| `on_slash_command_argument` | `argument`, `value` | A registered argument matches and is parsed. |
| `on_slash_command_option` | `option`, `value` | A registered option matches and is parsed. |
| `on_slash_command_execute` | (none) | The handler function returns anything other than `false`. |
| `on_slash_command_complete` | (none) | The handler completes successfully. |
| `on_slash_command_cancel` | (none) | The handler returns `false`. |
| `on_slash_command_error` | `error` | The handler throws an error. |
| `on_slash_command_tab_complete` | (none) | Tab completion is requested for the command. |
| `on_slash_command_suggest` | `suggestions` | Static tab-completion suggestions are returned. |

```
on_slash_command_error(sender, command, error):
    print("Command '" + command.label + "' failed: " + error)
    sender.sendMessage("§cSomething went wrong running that command.")

on_slash_command_cooldown(sender, command, remainingSeconds):
    sender.sendMessage("§cWait " + remainingSeconds + " more seconds.")
```

For full detail on registering commands, cooldowns, permissions, subcommands, arguments, and tab completion, see CommandAPI — this page only documents the **notification events** those mechanisms fire along the way.

---

## 2. User-Defined Events (emit)

Any script can fire its own custom event using the global `emit(name, data)` function (fully documented on EventAPI), and any script (including the same one) can listen for it with a normal `on_*` handler:

```
emit("on_boss_defeated", {"boss": "Ender Dragon", "player": sender})
```

```
on_boss_defeated(boss, player):
    broadcast(player.getName() + " defeated " + boss + "!")
```

Events fired this way are **not cancellable** — there is no underlying Bukkit event to cancel, so `cancelEvent()` inside such a handler raises an error, exactly as it does for the slash command lifecycle events above.

---

## 3. Complete Example: Logging Every Command Outcome

```
on_slash_command_complete(sender, command):
    print(sender.getName() + " successfully ran /" + command.label)

on_slash_command_cancel(sender, command):
    print(sender.getName() + "'s /" + command.label + " was cancelled by its own handler")

on_slash_command_error(sender, command, error):
    print(sender.getName() + "'s /" + command.label + " errored: " + error)
```

---

## 4. Jackpot Example: Command Analytics and a Custom Achievement Event

This example combines every slash command lifecycle event into a small analytics system, plus a custom `emit()`-based achievement event other scripts could react to.

```
// ---------- command analytics ----------
var commandStats = {}

function recordOutcome(label, outcome):
    var stats = commandStats.get(label) or {"complete": 0, "cancel": 0, "error": 0, "cooldown": 0}
    stats.set(outcome, stats.get(outcome) + 1)
    commandStats.set(label, stats)

on_slash_command_complete(sender, command):
    recordOutcome(command.label, "complete")

on_slash_command_cancel(sender, command):
    recordOutcome(command.label, "cancel")

on_slash_command_error(sender, command, error):
    recordOutcome(command.label, "error")
    print("[CommandError] /" + command.label + ": " + error)

on_slash_command_cooldown(sender, command, remainingSeconds):
    recordOutcome(command.label, "cooldown")

on_slash_command_permission_check(sender, command, permission, allowed):
    if not allowed:
        print(sender.getName() + " was denied permission '" + permission + "' for /" + command.label)

function commandStatsCommand(sender, command):
    sender.sendMessage("§6--- Command Usage Stats ---")

    for label in commandStats.keys():
        var stats = commandStats.get(label)
        sender.sendMessage("/" + label + " — complete: " + stats.get("complete") + ", cancel: " + stats.get("cancel") + ", error: " + stats.get("error") + ", cooldown: " + stats.get("cooldown"))

    return true

registerSlashCommand("commandstats", "Shows slash command usage analytics", "commandStatsCommand")
setSlashCommandPermission("commandstats", "ltlang.admin")

// ---------- custom achievement event ----------
var unlockedAchievements = {}

function unlockAchievement(player, achievementId, title):
    var uuid = player.getUniqueId()
    var unlocked = unlockedAchievements.get(uuid) or {}

    if unlocked.has(achievementId):
        return   // already unlocked

    unlocked.set(achievementId, true)
    unlockedAchievements.set(uuid, unlocked)

    emit("on_achievement_unlocked", {"player": player, "achievementId": achievementId, "title": title})

on_achievement_unlocked(player, achievementId, title):
    broadcast("§6§l" + player.getName() + " unlocked: " + title + "!")
    Sound.playAt(player, "UI_TOAST_CHALLENGE_COMPLETE", 1.0, 1.0)

// ---------- wiring an achievement to a command success ----------
on_slash_command_complete(sender, command):
    if command.label == "firstcommand":
        unlockAchievement(sender, "ran_first_command", "Getting Started")
```

Things to try:

```
/commandstats
(run a few different commands, including ones that fail or hit a cooldown, then check /commandstats again)
```

---

## 5. Important Notes and Limitations

- None of the slash command lifecycle events, nor any `emit()`-fired event, are cancellable — `cancelEvent()` raises an error inside any of their handlers, the same error you'd get calling it outside any handler or inside a non-cancellable Bukkit event.
- `on_slash_command` fires once, at **registration** time (when `registerSlashCommand` runs, typically at script load) — it does not fire every time the command is actually used; for that, use `on_slash_command_preprocess`/`_complete`/`_cancel`/`_error` instead.
- `emit()`'s `data` map's keys become the parameter names your `on_*` handler receives — mismatched names between what you `emit` and what the handler declares means those parameters simply come through as `null`.
- Custom events fired with `emit()` are dispatched **synchronously and immediately** within the same call — there is no async/queued delivery for these.

---

## 6. Event Reference

See section 1 above for the full table of slash command lifecycle events, and EventAPI for `emit()`'s own documentation.
