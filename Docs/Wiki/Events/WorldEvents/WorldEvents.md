# World Events

Exact, verified parameters for world lifecycle, chunk, weather, time, and vehicle events.

«Platform: Paper
API Type: Built-in Events
Source: `bridge/GameEvents.kt` (`registerWorldEvents`, `registerVehicleEvents`)»

---

## 1. World Lifecycle

### on_world_load / on_world_unload / on_world_save

All three take only `world` — no other parameters. **None of the three are cancellable.**

```
on_world_load(world):
    print("World loaded: " + world.getName())

on_world_save(world):
    print("World saved: " + world.getName())
```

---

## 2. Chunks

### on_chunk_load (not cancellable, fires frequently)

`world`, `x` (chunk X coordinate, number), `z` (chunk Z coordinate, number), `isNewChunk` (boolean — whether this chunk is being generated for the first time)

```
on_chunk_load(world, x, z, isNewChunk):
    if isNewChunk:
        print("New chunk generated at " + x + ", " + z)
```

### on_chunk_unload (not cancellable, fires frequently)

`world`, `x`, `z` (numbers), `isSaveChunk` (boolean — whether this chunk will be saved to disk on unload)

**Both chunk events fire very often on an active server** — avoid heavy logic in these handlers.

---

## 3. Weather and Time

### on_weather_change (cancellable)

`world`, `toWeatherState` (boolean — `true` if weather is starting, `false` if it's clearing), `cause` (string)

```
on_weather_change(world, toWeatherState, cause) ignoreCancelled=true:
    if toWeatherState:
        broadcast("The weather is turning stormy in " + world.getName())
```

### on_time_change (cancellable)

`world`, `skipAmount` (number — ticks being skipped), `skipReason` (string — e.g. `"SLEEP"`, `"COMMAND"`)

```
on_time_change(world, skipAmount, skipReason) ignoreCancelled=true:
    if skipReason == "SLEEP":
        broadcast("The night has been skipped by sleeping players.")
```

---

## 4. Vehicles

### on_vehicle_enter / on_vehicle_exit (not cancellable)

Both: `entity` (same as `entered`/`exited`), `vehicle`, `entered` or `exited` (the entity getting in/out — these are duplicate parameter names for the same value, for naming-style flexibility)

```
on_vehicle_enter(entity, vehicle):
    if isPlayer(entity):
        entity.sendMessage("You entered a " + vehicle.getType())
```

### on_vehicle_damage (cancellable)

`vehicle`, `attacker` (entity, may be `null`), `damage` (number), `location`

### on_vehicle_destroy (cancellable)

`vehicle`, `attacker` (entity, may be `null`), `location`

```
on_vehicle_destroy(vehicle, attacker, location) ignoreCancelled=true:
    if attacker != null and isPlayer(attacker):
        print(attacker.getName() + " destroyed a " + vehicle.getType() + " at " + location)
```

---

## 5. Complete Example: Weather and World Save Logging

```
on_world_save(world):
    print(world.getName() + " was saved at " + timestampToDate(now()))

on_weather_change(world, toWeatherState, cause) ignoreCancelled=true:
    broadcast("§7[" + world.getName() + "] Weather is " + (toWeatherState ? "starting" : "clearing"))
```

---

## 6. Jackpot Example: Multi-World Event Dashboard

This example combines world lifecycle, chunk, weather, and vehicle events into a small monitoring dashboard across all worlds.

```
var chunkLoadCounts = {}
var worldWeatherState = {}

// ---------- tracking chunk activity ----------
on_chunk_load(world, x, z, isNewChunk):
    var worldName = world.getName()
    var count = (chunkLoadCounts.get(worldName) or 0) + 1
    chunkLoadCounts.set(worldName, count)

    if isNewChunk:
        print("[WorldMonitor] New chunk generated in " + worldName + " at (" + x + ", " + z + ")")

// ---------- tracking weather per world ----------
on_weather_change(world, toWeatherState, cause) ignoreCancelled=true:
    worldWeatherState.set(world.getName(), toWeatherState)

// ---------- preventing time skips during an event ----------
var eventInProgress = false

on_time_change(world, skipAmount, skipReason) ignoreCancelled=true:
    if eventInProgress and skipReason == "SLEEP":
        cancelEvent()
        broadcastTo("", "§cTime skip is disabled during the active event.")

// ---------- vehicle destruction logging ----------
var vehiclesDestroyed = 0

on_vehicle_destroy(vehicle, attacker, location) ignoreCancelled=true:
    vehiclesDestroyed += 1

    if attacker != null and isPlayer(attacker):
        print("[WorldMonitor] " + attacker.getName() + " destroyed a " + vehicle.getType() + " at " + location)

// ---------- dashboard command ----------
function worldMonitorCommand(sender, command):
    sender.sendMessage("§6--- World Monitor ---")

    for worldName in chunkLoadCounts.keys():
        var weather = worldWeatherState.get(worldName)
        var weatherText = weather == null ? "unknown" : (weather ? "stormy" : "clear")
        sender.sendMessage(worldName + ": " + chunkLoadCounts.get(worldName) + " chunks loaded this session, weather: " + weatherText)

    sender.sendMessage("Vehicles destroyed this session: " + vehiclesDestroyed)
    return true

registerSlashCommand("worldmonitor", "Shows world activity dashboard", "worldMonitorCommand")
setSlashCommandPermission("worldmonitor", "ltlang.admin")

// ---------- world lifecycle logging ----------
on_world_load(world):
    print("[WorldMonitor] World loaded: " + world.getName())

on_world_unload(world):
    print("[WorldMonitor] World unloaded: " + world.getName())
```

Things to try:

```
/worldmonitor
(wait for weather to change naturally, or use /weather commands if available)
```

---

## 7. Important Notes and Limitations

- `on_world_load`/`on_world_unload`/`on_world_save` take only `world` — there is no additional detail (such as load/unload reason) available through this event beyond knowing which world it was.
- `on_chunk_load`/`on_chunk_unload` fire very frequently on an active, explored server — keep handlers lightweight.
- `on_vehicle_enter`/`on_vehicle_exit` provide the same entity value under two parameter names (`entity` and `entered`/`exited`) for convenience — they are not two different things.
- None of the world lifecycle events are cancellable; weather, time, vehicle damage, and vehicle destroy events are.

---

## 8. Event Reference

| Event | Cancellable | Parameters |
|---|---|---|
| `on_world_load` / `on_world_unload` / `on_world_save` | No | `world` |
| `on_chunk_load` | No | `world`, `x`, `z`, `isNewChunk` |
| `on_chunk_unload` | No | `world`, `x`, `z`, `isSaveChunk` |
| `on_weather_change` | Yes | `world`, `toWeatherState`, `cause` |
| `on_time_change` | Yes | `world`, `skipAmount`, `skipReason` |
| `on_vehicle_enter` | No | `entity`/`entered`, `vehicle` |
| `on_vehicle_exit` | No | `entity`/`exited`, `vehicle` |
| `on_vehicle_damage` | Yes | `vehicle`, `attacker`, `damage`, `location` |
| `on_vehicle_destroy` | Yes | `vehicle`, `attacker`, `location` |
