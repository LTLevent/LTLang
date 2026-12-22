# Events

LTLang scripts react to Minecraft and plugin activity through **events**. A script declares a function whose name starts with `on_` and whose parameters match the event's parameter list — LTLang calls that function automatically when the event fires.

```
on_join(player, joinMessage):
    player.sendMessage("Welcome!")
```

«Platform: All hosts (coverage varies by host — see each page)
API Type: Event System Overview
Source: `bridge/GameEvents.kt`, `bridge/EventBridge.kt`, `bridge/InventoryExtendedApi.kt`, `bungee/BungeeEventBridge.kt`, `velocity/VelocityEventBridge.kt`»

---

## 1. How Events Work

1. The server fires a Bukkit event (for example `PlayerJoinEvent`), or a script fires a custom one with `emit()`.
2. LTLang looks up the registered event definition and builds each parameter from the raw event object.
3. Every loaded script that defines the matching `on_*` function is called with those values, in priority order (see EventAPI).
4. Events marked **cancellable** can be stopped with `cancelEvent()`. Handler modifiers (`priority`, `ignoreCancelled`, `alias`) control ordering and cancellation-aware filtering — all fully documented on EventAPI.

---

## 2. Event Groups

| Page | Contents |
|---|---|
| PlayerEvents | Join, quit, move, kick, death/damage, interact, item pickup/drop, food level, and more player-specific events, with exact verified parameters |
| BlockEvents | Block break, place, burn, grow, physics, piston, spread, fluid flow |
| EntityEvents | Non-player entity spawn/death/damage/targeting, hanging (item frame/painting) events |
| InventoryEvents | Inventory click, drag, open, close, item movement, crafting, furnace smelting (fully documented on InventoryExtendedAPI) |
| WorldEvents | World load/unload/save, chunk load/unload, weather, time skip, vehicles |
| ServerEvents | Plugin enable/disable, a script's own load event, scheduled task completion/error |
| CustomEvents | Slash command lifecycle notifications, plus the general-purpose `emit()` mechanism for user-defined events |
| ProxyEvents | BungeeCord and Velocity player connect/disconnect/switch and proxy lifecycle (fully documented on the BungeeCord and Velocity pages) |

---

## 3. Naming Rule

Event names are always lowercase with underscores, such as `on_player_item_held`. The name in your script must match exactly, or the handler is simply never called — there is no fuzzy matching or warning for a near-miss name.

---

## 4. Handler Modifiers (Full Detail on EventAPI)

```
on_block_break(player, block) priority=high ignoreCancelled=true alias=on_legacy_break:
    ...
```

- `priority` — dispatch order relative to other scripts' handlers for the same event (`lowest` to `monitor`).
- `ignoreCancelled` — skip this handler entirely if the event was already cancelled by an earlier handler.
- `alias` — also match this handler under another event name.

See EventAPI for the complete explanation and examples of all three.
