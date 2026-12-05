# Events

Events allow scripts to execute code when specific actions or changes occur in the Minecraft server.

Events are defined using the `event` keyword.

## Event Syntax

```ltlang
event on_join(player):
    send(player, "Welcome to the server!")
````

### Player Events

| Event              | Description                                             |
| ------------------ | ------------------------------------------------------- |
| on_join            | Triggered when a player joins the server.               |
| on_quit            | Triggered when a player leaves the server.              |
| on_kick            | Triggered when a player is kicked.                      |
| on_death           | Triggered when a player dies.                           |
| on_respawn         | Triggered when a player respawns.                       |
| on_damage          | Triggered when a player takes damage.                   |
| on_heal            | Triggered when a player is healed.                      |
| on_teleport        | Triggered when a player teleports.                      |
| on_move            | Triggered when a player moves.                          |
| on_chat            | Reserved event name for chat-related handling.          |
| on_command         | Triggered when a player executes a command.             |
| on_interact        | Triggered when a player interacts.                      |
| on_sneak           | Triggered when a player's sneaking state changes.       |
| on_sprint          | Triggered when a player's sprinting state changes.      |
| on_fly             | Triggered when a player's flying state changes.         |
| on_drop            | Triggered when a player drops an item.                  |
| on_pickup          | Triggered when a player picks up an item.               |
| on_consume         | Triggered when a player consumes an item.               |
| on_xp_change       | Triggered when a player's experience changes.           |
| on_level_change    | Triggered when a player's level changes.                |
| on_gamemode_change | Triggered when a player's game mode changes.            |
| on_food_change     | Triggered when a player's food level changes.           |
| on_bed_enter       | Triggered when a player enters a bed.                   |
| on_hand_swap       | Triggered when a player swaps items between hands.      |
| on_item_break      | Triggered when a player's item breaks.                  |
| on_item_damage     | Triggered when an item takes durability damage.         |
| on_item_held       | Triggered when a player changes their held hotbar slot. |
| on_advancement     | Triggered when a player earns an advancement.           |
| on_recipe_discover | Triggered when a player discovers a recipe.             |

### Block Events

| Event             | Description                                        |
| ----------------- | -------------------------------------------------- |
| on_block_break    | Triggered when a block is broken.                  |
| on_block_place    | Triggered when a block is placed.                  |
| on_block_interact | Triggered when a block is interacted with.         |
| on_block_burn     | Triggered when a block burns.                      |
| on_block_fade     | Triggered when a block fades or changes naturally. |
| on_block_form     | Triggered when a block forms.                      |
| on_block_grow     | Triggered when a block grows.                      |
| on_block_physics  | Triggered when block physics are updated.          |
| on_piston         | Triggered when a piston extends or retracts.       |

### World Events

| Event             | Description                               |
| ----------------- | ----------------------------------------- |
| on_explosion      | Triggered when an explosion occurs.       |
| on_weather_change | Triggered when the world weather changes. |
| on_time_change    | Triggered when the world time changes.    |
| on_chunk_load     | Triggered when a chunk loads.             |
| on_chunk_unload   | Triggered when a chunk unloads.           |
| on_world_load     | Triggered when a world loads.             |
| on_world_unload   | Triggered when a world unloads.           |
| on_world_save     | Triggered when a world is saved.          |

### Entity Events

| Event              | Description                                                  |
| ------------------ | ------------------------------------------------------------ |
| on_entity_spawn    | Triggered when an entity spawns.                             |
| on_entity_death    | Triggered when an entity dies.                               |
| on_entity_target   | Triggered when an entity targets another entity.             |
| on_entity_explode  | Triggered when an entity causes an explosion.                |
| on_entity_interact | Triggered when an entity is interacted with.                 |
| on_entity_mount    | Triggered when an entity mounts a vehicle or another entity. |
| on_entity_dismount | Triggered when an entity dismounts.                          |
| on_vehicle_enter   | Triggered when an entity enters a vehicle.                   |
| on_vehicle_exit    | Triggered when an entity exits a vehicle.                    |

### Server Events

| Event             | Description                          |
| ----------------- | ------------------------------------ |
| on_server_start   | Triggered when the server starts.    |
| on_server_stop    | Triggered when the server stops.     |
| on_plugin_enable  | Triggered when a plugin is enabled.  |
| on_plugin_disable | Triggered when a plugin is disabled. |

### HTTP Events

| Event            | Description                                         |
| ---------------- | --------------------------------------------------- |
| on_http_response | Triggered when an HTTP request receives a response. |
| on_http_error    | Triggered when an HTTP request encounters an error. |

### Task Events

| Event            | Description                                          |
| ---------------- | ---------------------------------------------------- |
| on_task_complete | Triggered when a scheduled task completes.           |
| on_task_error    | Triggered when a scheduled task encounters an error. |

### Examples

### Welcome Message

```ltlang
event on_join(player):
    send(player, "Welcome to LT Network!")
```

### Player Leave Message

```ltlang
event on_quit(player):
    broadcast(player.name + " left the server.")
```

### Block Break

```ltlang
event on_block_break(player, block):
    print(player.name + " broke " + block.type)
```

### Player Death

```ltlang
event on_death(player):
    broadcast(player.name + " died!")
```

### Entity Spawn

```ltlang
event on_entity_spawn(entity):
    print("Entity spawned: " + entity.type)
```

### Server Startup

```ltlang
event on_server_start():
    print("LTLang server scripts are ready!")
```

### HTTP Response

```ltlang
event on_http_response(response):
    print(httpGetStatus(response))
```

### Scheduled Task Completion

```ltlang
event on_task_complete(task):
    print("Task completed!")
```

### Notes

* Events are registered using the `event` keyword.

* Event parameters depend on the event implementation.

* Event execution may depend on the Minecraft server thread.

* Event cancellation and available event properties depend on the underlying event handler implementation.
