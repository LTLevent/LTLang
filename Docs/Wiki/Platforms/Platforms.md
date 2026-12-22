# Platforms

LTLang runs on three hosts: Paper (full-featured, nearly everything in this wiki), BungeeCord, and Velocity (both proxies, with a much smaller shared set of four connection/switch events each, which differ slightly between the two).

«Platform: All hosts
API Type: Overview
Source: `LTLangPlugin.kt`, `bungee/BungeeEventBridge.kt`, `velocity/VelocityEventBridge.kt`»

---

## 1. Pages in This Section

| Page | Covers |
|---|---|
| Paper | Overview of what makes Paper the primary host, and a comparison table against the proxy hosts |
| BungeeCord | BungeeCord's four proxy events, with a full jackpot example |
| Velocity | Velocity's four proxy events, with a full jackpot example |

See also ProxyEvents (Events section) for a side-by-side comparison of BungeeCord's and Velocity's events, and GlobalNamespaces for which namespaces (`HTTP`, `Database`, `Hash` — "platformless") work on every host versus which (`Config`, `Economy`, `Potion`, etc.) are Paper-only.
