# Velocity (Platform-Specific Events)

When LTLang runs on a **Velocity** proxy (rather than a Paper game server), scripts get four proxy-specific events, closely paralleling BungeeCord's equivalents but with one naming difference on shutdown. For functions available everywhere (HTTP, Database, Hash, math, strings, etc.), see StandardLibrary and the "platformless" namespaces on GlobalNamespaces.

«Platform: Velocity proxy only
API Type: Built-in Events
Source: `velocity/VelocityEventBridge.kt` (class `VelocityEventBridge`)»

---

## 1. Events

### on_player_connect

Fires when a player finishes logging into the proxy. Parameter: `player`.

```
on_player_connect(player):
    print(player.getUsername() + " connected to the proxy.")
```

### on_player_disconnect

Fires when a player disconnects from the proxy. Parameter: `player`.

```
on_player_disconnect(player):
    print("A player disconnected.")
```

### on_server_switch

Fires when a player switches between backend servers. Parameters: `player`, `server` (the name of the server they connected to), `previousServer` (the name of the server they came from, or `null` if this is their first server since connecting).

```
on_server_switch(player, server, previousServer):
    print(player.getUsername() + " moved from " + previousServer + " to " + server)
```

### on_proxy_shutdown

Fires when the Velocity proxy itself is shutting down. **Note the different name from BungeeCord's `on_proxy_reload`** — Velocity's event here is tied to shutdown, not configuration reload; there is no direct Velocity equivalent of BungeeCord's reload event exposed through this bridge. No parameters.

```
on_proxy_shutdown():
    print("Proxy is shutting down.")
```

---

## 2. Complete Example: Cross-Server Welcome

```
on_player_connect(player):
    broadcast(player.getUsername() + " joined the network!")

on_server_switch(player, server, previousServer):
    if previousServer != null:
        print(player.getUsername() + " moved to " + server)
```

---

## 3. Jackpot Example: Proxy-Wide Activity Log

```
var activityLog = []

on_player_connect(player):
    activityLog.add({"event": "connect", "player": player.getUsername(), "time": now()})
    broadcast("§a" + player.getUsername() + " joined the network.")

on_player_disconnect(player):
    activityLog.add({"event": "disconnect", "player": player.getUsername(), "time": now()})

on_server_switch(player, server, previousServer):
    activityLog.add({"event": "switch", "player": player.getUsername(), "from": previousServer, "to": server, "time": now()})

on_proxy_shutdown():
    print("[Proxy] Shutting down with " + activityLog.size() + " logged activity entries.")

function activityCommand(sender, command):
    var recent = take(activityLog, 10)

    for entry in recent:
        sender.sendMessage(entry.get("event") + ": " + entry.get("player"))

    return true

registerSlashCommand("activity", "Shows recent proxy activity", "activityCommand")
```

---

## 4. Important Notes and Limitations

- These four events are specific to running under Velocity — Paper's much larger set of gameplay events documented in GameEventsAPI and elsewhere are **not** available here.
- **`on_proxy_shutdown` is not the same as BungeeCord's `on_proxy_reload`** — if you're writing a script intended to run on both Bungee and Velocity, do not assume these two events are interchangeable; one fires on config reload, the other on proxy shutdown.
- Velocity's player object exposes `getUsername()` (the Velocity API's own naming), which may differ from method names you're used to from Paper's `player.getName()` — check which host your script is targeting.
- `server`/`previousServer` in `on_server_switch` are plain server-name strings, not full location/world objects.
- None of these four events are cancellable.

---

## 5. Event Reference

| Event | Parameters | Trigger |
|---|---|---|
| `on_player_connect` | `player` | A player finishes logging into the proxy. |
| `on_player_disconnect` | `player` | A player disconnects from the proxy. |
| `on_server_switch` | `player`, `server`, `previousServer` | A player switches backend servers. |
| `on_proxy_shutdown` | (none) | The Velocity proxy is shutting down. |
