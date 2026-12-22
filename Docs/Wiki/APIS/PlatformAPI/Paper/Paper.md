# Paper (Platform Overview)

**Paper is the primary, full-featured host for LTLang** — nearly every API page in this wiki (GameEventsAPI, ItemAPI, LocationVectorAPI, EffectsAPI, ScoreboardAPI, InventoryExtendedAPI, ControlAPI, ExtendedEntityBlockAPI, VillagerDispatchAPI, CommandAPI, and more) is Paper-specific functionality, registered through `LTLangPlugin` and `BukkitTypes.register()`. There is no separate "Paper API" module distinct from the rest of this wiki — this page exists only to clarify what "Paper" means as a platform, and to contrast it with the proxy hosts (BungeeCord, Velocity), which expose a much smaller, different set of events.

«Platform: Paper
API Type: Platform Overview (not a distinct module)
Source: `LTLangPlugin.kt`, `bridge/BukkitTypes.kt`, and nearly every file under `bridge/`»

---

## 1. What "Paper" Means Here

LTLang's Paper host is a Bukkit/Paper plugin (`LTLangPlugin`) that loads scripts and gives them access to full in-game state: players, entities, blocks, worlds, inventories, items, locations — everything a normal Bukkit plugin can touch. This is the host almost every example throughout this wiki assumes, since it's where the vast majority of LTLang's documented functionality lives.

```
on_join(player, joinMessage):
    player.sendMessage("Welcome!")
    player.getInventory().addItem(item("DIAMOND", 1))
```

---

## 2. What Makes Paper Different From the Proxy Hosts

| | Paper | BungeeCord / Velocity |
|---|---|---|
| Access to blocks, entities, inventories, items | Yes | No |
| Event catalogue | The full set in GameEventsAPI, InventoryExtendedAPI events, etc. | Four simple connection/switch events each (see BungeeCord, Velocity pages) |
| `Config`, `Economy`, `Potion`, `Particle`, `Sound`, `Explosion` namespaces | Available | Not available (Paper-only, per GlobalNamespaces) |
| `HTTP`, `Database`, `Hash` namespaces | Available | Available (these are "platformless") |
| StandardLibrary (math, strings, collections, regex) | Available | Available |

If you're writing a script meant to run on a proxy rather than a Paper server, most of this wiki's examples (anything touching `player.getInventory()`, blocks, locations, entities, or Paper-only namespaces) will not apply — see the BungeeCord or Velocity pages instead for what's actually available there.

---

## 3. Where to Actually Look

There is no separate index of "Paper-only" functions beyond what's already documented across this wiki's other pages — because Paper is the default, fully-featured host, essentially everything **not** specifically called out as proxy-only (on the BungeeCord/Velocity pages) or cross-platform (StandardLibrary, HTTPAPI, DatabaseAPI, HashAPI) is Paper-specific by default.

---

## 4. Important Notes and Limitations

- This page is intentionally an overview, not a function reference — Paper's actual functionality is documented across the rest of this wiki's API pages, not duplicated here.
- A script written assuming Paper-only features (items, inventories, blocks, the Paper-only namespaces) will fail or behave unexpectedly if that same script file is loaded on a BungeeCord or Velocity proxy instead.
