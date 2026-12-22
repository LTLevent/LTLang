# EventAPI

The EventAPI covers how LTLang dispatches `on_*` event handlers, how handler declarations can set priority and cancellation behaviour, how a handler cancels the underlying Bukkit event, and how scripts can fire their own custom events.

«Platform: Paper
API Type: Language Syntax (event handler declarations) + Global Functions
Source: `bridge/EventBridge.kt`, `bridge/ProgrammaticEvents.kt`, `runtime/ExecutionContext.kt`, `parser/Parser.kt` (`eventDecl`), `ast/Ast.kt` (`EventDeclStmt`)»

`cancelEvent`, `isEventCancelled` and `emit` are global functions. Priority, cancellation filtering and event aliasing are declared as **modifiers on the event handler itself**, in the script's syntax — not through function calls.

---

## 1. How It Works

Every `on_xyz(...)` block in a script is an event handler declaration. Behind the scenes, LTLang's `EventBridge` listens for the matching Bukkit event (for built-in events) and calls every script's matching handler, in priority order, each time that event fires. Handlers across *all* loaded scripts that listen to the same event name all run, one after another.

```
on_player_join(player, joinMessage):
    player.sendMessage("Welcome!")
```

Handler declarations support three optional modifiers, written after the parameter list and before the colon:

```
on_block_break(player, block) priority=high ignoreCancelled=true:
    player.sendMessage("You broke a block.")
```

| Modifier | Values | Default | Effect |
|---|---|---|---|
| `priority` | `lowest`, `low`, `normal`, `high`, `highest`, `monitor` | `normal` | Controls the order handlers for the same event run in, across **all** scripts. Lower-priority handlers run first; `monitor` runs last. |
| `ignoreCancelled` | `true` / `false` | `false` | If `true`, this handler does not run at all when the underlying Bukkit event has already been cancelled (by this or another handler, or by another plugin) before it got here. Only meaningful for cancellable events. |
| `alias` | an event name | none | Makes this handler also match under a different canonical event name (see section 5). |

All three can be combined on the same declaration, in any order, separated by spaces, e.g. `priority=highest ignoreCancelled=true alias=on_something_else`.

---

## 2. Priority Order

`priority` determines when, relative to other scripts' handlers for the *same event name*, this handler runs — it has nothing to do with whether the event itself is cancelled, only ordering.

```
on_player_join(player, joinMessage) priority=lowest:
    print("Runs first among on_player_join handlers.")

on_player_join(player, joinMessage) priority=monitor:
    print("Runs last. By convention, monitor handlers should only observe, not change, the outcome.")
```

Handlers run in this order across every loaded script: `lowest` → `low` → `normal` → `high` → `highest` → `monitor`. Within the same priority, order between different scripts is not guaranteed.

---

## 3. Cancelling an Event

### cancelEvent()

Cancels the Bukkit event currently being handled. Only valid inside an event handler for a **cancellable** event (see each event's own documentation page — not every `on_*` event can be cancelled).

```
on_block_break(player, block):
    if block.getType() == "BEDROCK":
        cancelEvent()
        player.sendMessage("You can't break bedrock.")
```

Calling `cancelEvent()` outside of an event handler, or inside a handler for an event that isn't cancellable, raises a runtime error (`"'event.cancel' can only be used inside an event handler"` or `"Event '...' is not cancellable"`).

### isEventCancelled()

Returns whether the current event has already been cancelled — either by an earlier handler calling `cancelEvent()`, or because another Bukkit plugin cancelled it before LTLang's handlers ran.

```
on_player_interact(player, action) priority=monitor:
    if isEventCancelled():
        print("Interaction was cancelled by something.")
```

Outside of an event handler, this always returns `false` rather than raising an error.

### ignoreCancelled and cancellation interact as follows

- If an earlier handler (any script, any priority before yours) calls `cancelEvent()`, and your handler has `ignoreCancelled=true`, your handler **does not run at all** for this event firing.
- If your handler does **not** set `ignoreCancelled` (the default, `false`), it still runs even if the event was already cancelled by an earlier handler — you can check `isEventCancelled()` yourself if you want to react to that.
- Calling `cancelEvent()` is permanent for that event firing — nothing can "un-cancel" it from script code.

---

## 4. Firing Custom Events

### emit(name, data)

Fires a script-defined (non-Bukkit) event by name, dispatched immediately to every script with a matching `on_name` handler, in priority order.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Event name. By convention, start it with `on_` so a receiving script can declare a normal-looking handler, though any string works. |
| `data` | Map | No | Values passed to the handler as named parameters. Keys become the parameter names handlers receive. |

```
emit("on_boss_defeated", {"boss": "Ender Dragon", "player": sender})
```

```
on_boss_defeated(boss, player):
    broadcast(player.getName() + " defeated " + boss + "!")
```

Events fired with `emit` are **not cancellable** — there is no underlying Bukkit event to cancel, so `cancelEvent()` inside a handler for an emitted event raises a runtime error, the same as calling it outside any handler.

`data` must be a map (or omitted); passing anything else raises a runtime error.

---

## 5. Event Aliases

### alias=other_name modifier

Makes a handler also respond when `other_name` fires, in addition to (or instead of, depending on how your handler is named) its own declared name. Internally, every event name is resolved to a "canonical" form before matching, so this is how a script can listen to an event under more than one spelling, or react to a renamed/legacy event name alongside the current one.

```
on_my_custom_name(player) alias=on_player_join:
    print("Fires whenever on_player_join fires, even though this handler is named differently.")
```

---

## 6. Complete Example: Protecting Spawn

```
on_block_break(player, block) priority=high ignoreCancelled=true:
    if isInSpawnRegion(block.getLocation()):
        cancelEvent()
        player.sendMessage("Spawn is protected.")

on_block_break(player, block) priority=monitor:
    if not isEventCancelled():
        print(player.getName() + " broke a block at " + block.getLocation())
```

---

## 7. Jackpot Example: Layered Protection and Custom Events

This example combines priority ordering, `ignoreCancelled`, manual cancellation checks, and a custom emitted event that other scripts can react to.

```
// ---------- region check stub ----------
function isProtected(location):
    return location.getBlockY() < 5  // pretend "bedrock layer" is protected

// ---------- first line of defense: early, strict ----------
on_block_break(player, block) priority=highest:
    if isProtected(block.getLocation()):
        cancelEvent()
        player.sendMessage("§cThis area is protected.")

// ---------- second check: skipped automatically if already cancelled ----------
on_block_break(player, block) priority=high ignoreCancelled=true:
    if not hasPermission(player, "ltlang.build"):
        cancelEvent()
        player.sendMessage("§cYou don't have building permission.")

// ---------- reward system: only runs if nothing cancelled the break ----------
var blocksBroken = {}

on_block_break(player, block) priority=normal ignoreCancelled=true:
    var uuid = player.getUniqueId()
    var count = (blocksBroken.get(uuid) or 0) + 1
    blocksBroken.set(uuid, count)

    if count % 50 == 0:
        emit("on_mining_milestone", {"player": player, "count": count})

// ---------- custom event reacting to the milestone ----------
on_mining_milestone(player, count):
    broadcast(player.getName() + " has broken " + count + " blocks!")
    player.sendMessage("§6Milestone reached: " + count + " blocks broken.")

// ---------- audit log: always runs last, observes final outcome ----------
on_block_break(player, block) priority=monitor:
    if isEventCancelled():
        print("[audit] " + player.getName() + "'s block break was cancelled.")
    else:
        print("[audit] " + player.getName() + " broke " + block.getType())

// ---------- a handler listening under an older/alias name ----------
on_legacy_block_break(player, block) alias=on_block_break:
    // This fires on every on_block_break too, useful when migrating
    // a script that used an older event name.
    pass
```

Things to try:

```
Break a block below Y=5 as a player without "ltlang.build" — only the highest-priority
handler's message appears; the permission check and reward handlers never run because
of ignoreCancelled=true.

Break 50 ordinary blocks as a permitted player — the milestone event fires and both
on_mining_milestone handlers (here, just one) run.
```

---

## 8. Important Notes and Limitations

- `priority`, `ignoreCancelled` and `alias` are **handler declaration syntax**, not function calls — they cannot be set or changed at runtime after a script has loaded.
- Priority ordering is global across every loaded script listening to the same event — one script's `monitor` handler always runs after another script's `lowest` handler for that same event.
- `cancelEvent()` only works inside a handler for a cancellable Bukkit event. Calling it for a non-cancellable event, for an event fired with `emit`, or outside of any handler raises a runtime error.
- `isEventCancelled()` is safe to call anywhere — it returns `false` outside of a handler rather than erroring.
- `emit`'s `data` argument must be a map; its keys become the parameter names the receiving handler sees, so names must match what the handler declares.
- A runtime error, an unhandled `throw`, or a script-stop exception inside one handler is caught and logged individually — it does not stop other scripts' handlers for the same event from running.
- `alias` matches events by *canonical* name resolution — exact behaviour for events with multiple existing aliases already registered by LTLang depends on how `canonicalEventName` resolves them; when in doubt, test with `print()` statements to confirm a handler actually fires for the alias you expect.

---

## 9. Function Reference

| Function | Description |
|---|---|
| `cancelEvent()` | Cancels the event currently being handled. |
| `isEventCancelled()` | Returns whether the current event is cancelled. |
| `emit(name, data)` | Fires a custom (non-Bukkit) event to matching handlers. |

## 10. Handler Modifier Reference

| Modifier | Values | Description |
|---|---|---|
| `priority=<level>` | `lowest`, `low`, `normal`, `high`, `highest`, `monitor` | Sets dispatch order relative to other handlers for the same event. |
| `ignoreCancelled=<bool>` | `true`, `false` | Skips this handler entirely if the event is already cancelled. |
| `alias=<event_name>` | any event name | Also matches this handler under another event name. |
