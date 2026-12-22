# Examples by Event

An index into the best worked examples for LTLang's event system, organized by event group. Each Events page already contains a full "Jackpot Example" — this page just points you to the right one.

«Platform: Paper
API Type: Example Index»

---

## 1. By Event Group

| I want an example of... | See |
|---|---|
| AFK detection, combat tagging, and combat-logout prevention | PlayerEvents |
| Anti-griefing region protection using block events | BlockEvents |
| A protected museum using entity/hanging events | EntityEvents |
| A custom shop GUI using inventory events | InventoryEvents (via InventoryExtendedAPI) |
| A world activity dashboard using chunk/weather/vehicle events | WorldEvents |
| A startup/shutdown persistence cycle | ServerEvents |
| Command analytics and a custom achievement event | CustomEvents |
| Cross-server activity logging on a proxy | BungeeCord, Velocity |

---

## 2. Handler Modifiers in Action

Every example above that needs ordering or cancellation-awareness demonstrates `priority=`/`ignoreCancelled=`/`alias=` — see EventAPI for the full explanation of these modifiers, and BlockEvents' anti-grief example specifically for a layered `priority=high` → `priority=normal` → `priority=monitor` handler chain in practice.

---

## 3. Minimal Pattern Reference

```
// Simple, non-cancellable event:
on_join(player, joinMessage):
    player.sendMessage("Welcome!")

// Cancellable event with a guard:
on_block_break(player, block) ignoreCancelled=true:
    if isProtected(block.getLocation()):
        cancelEvent()

// Custom event:
emit("on_my_custom_thing", {"player": player, "value": 42})

on_my_custom_thing(player, value):
    print("Got: " + value)
```
