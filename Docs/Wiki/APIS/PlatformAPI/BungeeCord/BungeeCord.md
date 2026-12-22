# BungeeCord (Platform-Specific Events)

When LTLang runs on a **BungeeCord** proxy (rather than a Paper game server), scripts get four proxy-specific events instead of Paper's gameplay events. This page documents those events specifically; for functions available everywhere (HTTP, Database, Hash, math, strings, etc.), see StandardLibrary and the "platformless" namespaces on GlobalNamespaces.

«Platform: BungeeCord proxy only
API Type: Built-in Events
Source: `bungee/BungeeEventBridge.kt` (class `BungeeEventBridge`)»

---

## 1. Events

### on_player_connect

Fires when a player finishes logging into the proxy. Parameter: `player`.

```
on_player_connect(player):
    print(player.getName() + " connected to the proxy.")
```

### on_player_disconnect

Fires when a player disconnects from the proxy entirely. Parameter: `player`.

```
on_player_disconnect(player):
    print(player.getName() + " disconnected.")
```

### on_server_switch

Fires when a player switches between backend servers behind the proxy. Parameters: `player`, `server` (the name of the server they switched to, or `null`), `previousServer` (the name of the server they came from, or `null` if this is their first server since connecting).

```
on_server_switch(player, server, previousServer):
    print(player.getName() + " moved from " + previousServer + " to " + server)
```

### on_proxy_reload

Fires when the proxy's configuration is reloaded (e.g. via BungeeCord's `/bungee reload` or equivalent). No parameters.

```
on_proxy_reload():
    print("Proxy configuration was reloaded.")
```

---

## 2. Complete Example: Cross-Server Welcome

```
on_player_connect(player):
    broadcast(player.getName() + " joined the network!")

on_server_switch(player, server, previousServer):
    if previousServer != null:
        print(player.getName() + " moved to " + server)
```

---

## 3. Jackpot Example: Proxy-Wide Activity Log

```
var activityLog = []

on_player_connect(player):
    activityLog.add({"event": "connect", "player": player.getName(), "time": now()})
    broadcast("§a" + player.getName() + " joined the network.")

on_player_disconnect(player):
    activityLog.add({"event": "disconnect", "player": player.getName(), "time": now()})

on_server_switch(player, server, previousServer):
    activityLog.add({"event": "switch", "player": player.getName(), "from": previousServer, "to": server, "time": now()})

on_proxy_reload():
    print("[Proxy] Configuration reloaded — activity log retained (" + activityLog.size() + " entries).")

function activityCommand(sender, command):
    var recent = take(activityLog, 10)

    for entry in recent:
        sender.sendMessage(entry.get("event") + ": " + entry.get("player"))

    return true

registerSlashCommand("activity", "Shows recent proxy activity", "activityCommand")
```

---

## 4. Important Notes and Limitations

- These four events are specific to running under BungeeCord — Paper's much larger set of gameplay events (block break, entity damage, inventory clicks, etc.) documented in GameEventsAPI and elsewhere are **not** available here, since a proxy has no access to in-game blocks, entities, or inventories.
- `server`/`previousServer` in `on_server_switch` are plain server-name strings (as configured in the proxy's own server list), not full world/location objects — there is no block/entity-level detail available at the proxy layer.
- Handler modifiers (`priority`, `ignoreCancelled`, `alias`) documented on EventAPI still apply to these events' declarations, except that none of these four events are cancellable (there is no `cancelEvent()` support here — `ignoreCancelled` has no practical effect since cancellation never applies).
- Errors inside a handler for these events are caught and logged per-script, the same resilience behavior as Paper-side event dispatch — one script's error doesn't stop other scripts' handlers for the same event from running.

---

## 5. Event Reference

| Event | Parameters | Trigger |
|---|---|---|
| `on_player_connect` | `player` | A player finishes logging into the proxy. |
| `on_player_disconnect` | `player` | A player disconnects from the proxy. |
| `on_server_switch` | `player`, `server`, `previousServer` | A player switches backend servers. |
| `on_proxy_reload` | (none) | The proxy's configuration is reloaded. |
