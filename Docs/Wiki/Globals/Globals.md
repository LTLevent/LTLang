# Globals

An index into the two always-available global surfaces every LTLang script has, with no import needed: GlobalFunctions (plain functions like `print`, `getPlayer`, `delay`) and GlobalNamespaces (the capitalized namespace objects like `Config`, `HTTP`, `Potion`).

«Platform: All hosts
API Type: Overview (fully documented on GlobalFunctions and GlobalNamespaces)
Source: `bridge/GlobalFunctions.kt`, `bridge/GlobalNamespaces.kt`»

---

## 1. GlobalFunctions

Plain, bare-name functions covering logging, type conversion, math, player/world lookup, moderation, media shortcuts, the scheduler, and server info. Fully documented on GlobalFunctions.

```
print("Hello")
var target = getPlayer("Steve")
delay(100, "myCallback")
```

## 2. GlobalNamespaces

Capitalized namespace objects (`Config`, `Economy`, `Potion`, `Particle`, `Sound`, `Explosion`, `HTTP`, `Database`, `Hash`) bundling related methods together. Fully documented on GlobalNamespaces, with each namespace's methods detailed on its own API page.

```
var cfg = Config.create()
Potion.apply(player, "SPEED", 200, 1)
```

## 3. Also Always Available

Beyond these two, every script also automatically has: StandardLibrary's functions (math, strings, collections, regex), PlayerDataAPI's variable-store functions, and EventAPI's `cancelEvent`/`isEventCancelled`/`emit`. None of these require any special setup either — "globals" in the narrower sense of this page specifically refers to the two groups above, as those are what the codebase itself names `GlobalFunctions` and `GlobalNamespaces`.
