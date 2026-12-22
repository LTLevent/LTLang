# Proxy Events

Events available when LTLang runs on a **BungeeCord** or **Velocity** proxy, instead of a Paper game server. Both hosts are fully documented on their own dedicated pages — this page is a short index and comparison, since the two platforms' events are similar but not identical.

«Platform: BungeeCord, Velocity
API Type: Built-in Events (indexed here, fully documented on the BungeeCord and Velocity pages)
Source: `bungee/BungeeEventBridge.kt`, `velocity/VelocityEventBridge.kt`»

None of these events, on either platform, are cancellable.

---

## 1. Event Comparison

| Event | BungeeCord | Velocity |
|---|---|---|
| Player connects to the proxy | `on_player_connect` | `on_player_connect` |
| Player disconnects from the proxy | `on_player_disconnect` | `on_player_disconnect` |
| Player switches backend servers | `on_server_switch` | `on_server_switch` |
| Proxy configuration reloaded | `on_proxy_reload` | *(no equivalent)* |
| Proxy shutting down | *(no equivalent)* | `on_proxy_shutdown` |

**The fourth event genuinely differs between the two platforms** — BungeeCord has a reload event, Velocity has a shutdown event, and neither has the other's. If you're writing a script meant to run on both proxy types, don't assume these two are interchangeable; see the BungeeCord and Velocity pages for each platform's exact parameters and a full jackpot example.

---

## 2. What's Not Available Here

Proxy hosts have no access to blocks, entities, inventories, or items — none of the gameplay events documented in PlayerEvents, BlockEvents, EntityEvents, InventoryEvents, or WorldEvents apply here. A script meant to run on a proxy should stick to these four events plus the cross-platform APIs (StandardLibrary, HTTPAPI, DatabaseAPI, HashAPI — see GlobalNamespaces for which namespaces are "platformless").

---

## 3. See Also

- **BungeeCord** — full parameter details and a jackpot example for BungeeCord's four proxy events.
- **Velocity** — full parameter details and a jackpot example for Velocity's four proxy events.
- **GlobalNamespaces** — which APIs (`HTTP`, `Database`, `Hash`) work on every host, versus which (`Config`, `Economy`, `Potion`, etc.) are Paper-only.
