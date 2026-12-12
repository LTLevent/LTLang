# LTLang 2.0 Expansion Notes

This document records the additions in LTLang 2.0.0 release candidate. It does not mark unimplemented roadmap items as complete.

## Developer tools

- `/ltlang profiler` prints a runtime snapshot: JVM memory, loaded script count, scheduled task count, registered event/type counts, and registered global function count.
- The output explicitly is not a CPU sampling profiler. Per-function timings, allocation profiling, breakpoints, stepping, watches, and runtime variable mutation are not implemented by this command.
- Existing `compile`, `check`, `validate`, `ast`, `dump`, `inspect`, `events`, `modules`, `scripts`, and task inspection commands remain available.

## Standard library additions

### Math

- `math_factorial(n)`: factorial for integer values 0 through 20.
- `math_gcd(a, b)`: greatest common divisor.
- `math_lcm(a, b)`: least common multiple.
- `math_mapRange(value, inMin, inMax, outMin, outMax)`: maps a value between numeric ranges; rejects a zero-width input range.
- `math_normalize(value, length)`: returns value / length; rejects zero length.

### Collections

- `collection_range(start, end, step=1)`: creates a half-open integer range, with a 100,000-element safety ceiling.
- `collection_enumerate(array)`: returns index/value tuples.
- `collection_take(array, count)` and `collection_drop(array, count)`.
- `collection_chunk(array, size)`: splits into arrays of the requested positive size.
- `collection_first(array)`, `collection_last(array)`, `collection_count(array, value)`, `collection_shuffle(array)`.

### Types

- `type_toNumber(value)`, `type_toBoolean(value)`, `type_toString(value)`, `type_isIterable(value)`.

### Strings

- `string_count(value, needle)`, `string_substring(value, start, end?)`.

### Utilities

- `utility_randomUUID()`, `utility_timestamp()`, `utility_formatDuration(milliseconds)`, `utility_base64Encode(text)`, `utility_base64Decode(text)`.

### Regex

- `regex_validate(pattern)`, `regex_splitLimit(input, pattern, limit)`.

### Files

- `fileCopy(source, destination)`, `fileMove(source, destination)`, `fileSize(path)`, `fileExtension(path)`, `fileReadLines(path)`, `fileWriteLines(path, lines)`.
- File operations continue to resolve paths under the plugin data directory. `fileReadLines` rejects files larger than 8 MiB.

## Event additions

New event names registered in this build:

- `on_chat(player, message)`
- `on_command_preprocess(player, message)`
- `on_player_held_item_change(player, previous_slot, new_slot)`
- `on_projectile_hit(entity, hit_entity, hit_block)`
- `on_entity_combust(entity, duration)`
- `on_entity_regain_health(entity, amount)`
- `on_entity_pickup_item(entity, item)`
- `on_entity_drop_item(entity, item)`
- `on_entity_regain_air(entity, amount)`
- `on_block_fertilize(block, player)`
- `on_block_spread(block, source)`
- `on_block_from_to(block, destination)`
- `on_hanging_break(entity)`
- `on_hanging_place(entity, player)`
- `on_server_command(sender, command)`
- `on_server_list_ping(address)`
- `on_vehicle_damage(vehicle, attacker, damage)`
- `on_vehicle_destroy(vehicle, attacker)`
- `on_entity_enter_portal(entity, location)`
- `on_player_changed_world(player, from_world)`
- `on_player_locale_change(player)`
- `on_player_resource_pack_status(player, status)`

Some event payload properties can be absent depending on the concrete Bukkit event (for example, projectile hit entity/block). Scripts should null-check those values.

## Reliability and security notes

- File API canonical-path checks prevent traversal outside the plugin data folder.
- Script-scoped file helpers continue to constrain paths to the script directory.
- Added collection range and chunk helpers validate step/size and cap generated ranges.
- The file-line reader has an explicit size ceiling.
- Registry exposes read-only counts/names for diagnostics.

## Verification status

- Source-level review performed for the added registrations and helpers.
- A full Gradle build and Paper runtime integration test were not run in this environment. In particular, compile-time availability of Paper 1.21.11 event classes and runtime event payload behavior must be confirmed by building against the project's declared Paper API and testing on a disposable Paper server.
- Debugger breakpoints/stepping, bytecode compilation, true CPU profiling, comprehensive test suites, SQL migration/pooling, WebSocket/TCP/UDP, module isolation, and full sandbox/resource quotas remain future work.

## Additional API growth

- `config` objects gained `getString`, `getInt`, `getBoolean`, `getDouble`, and `getStringList`.
- Config paths are now canonicalized and constrained to the plugin data directory, including absolute-path inputs.
- `hashapi` gained `sha1`, `sha384`, `sha3_256`, `base64Encode`, and `base64Decode`.
- Serialization gained `isValidJSON`, `isValidYAML`, `toPrettyJSON`, `jsonKeys`, and `jsonGet`.
- WorldGuard integration gained `getRegionIds`, `getRegionCount`, `isInRegion`, `hasAnyRegion`, and `getRegionPriority`.
- Inventory objects gained `firstEmpty`, `isEmpty`, `containsItem`, `countItem`, and `removeAllItem`.
