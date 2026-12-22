# APIS

The APIS group documents every native API that LTLang exposes to scripts. Each sub-page lists the global functions, related events and object types for one area.

## Pages

| Page | Description |
|---|---|
| [BukkitTypesAPI](APIS/BukkitTypesAPI/BukkitTypesAPI.md) | Wrappers for Bukkit/Paper type conversions used by scripts. |
| [CommandAPI](APIS/CommandAPI/CommandAPI.md) | Registration and execution of plain commands (registerCommand, getCommand, executeCommand) and their helpers. |
| [ConfigAPI](APIS/ConfigAPI/ConfigAPI.md) | Reading and writing plugin and script configuration files through the Config namespace and config helpers. |
| [ControlAPI](APIS/ControlAPI/ControlAPI.md) | Runtime control helpers: hide/show players, cancel events and tasks, and stop execution. |
| [DatabaseAPI](APIS/DatabaseAPI/DatabaseAPI.md) | The Database namespace: connect, query, insert, update, transactions and table management. |
| [EconomyAPI](APIS/EconomyAPI/EconomyAPI.md) | The Economy namespace and currency helpers: balances, deposits, withdrawals and formatting. |
| [EffectsAPI](APIS/EffectsAPI/EffectsAPI.md) | Potion, particle, sound and explosion effects through their namespaces and helpers. |
| [EventAPI](APIS/EventAPI/EventAPI.md) | Event system helpers: how on_* handlers are dispatched and how cancellation works. |
| [ExtendedEntityBlockAPI](APIS/ExtendedEntityBlockAPI/ExtendedEntityBlockAPI.md) | Entity and block helper functions beyond the basic Bukkit wrappers. |
| [ExtensionAPI](APIS/ExtensionAPI/ExtensionAPI.md) | How Java/Kotlin extensions expose new functions, types and events to LTLang scripts. |
| [FileAPI](APIS/FileAPI/FileAPI.md) | File system helpers (file read/write, list, move, copy, delete, sizes and timestamps). |
| [GameEventsAPI](APIS/GameEventsAPI/GameEventsAPI.md) | Game event helpers that wrap Bukkit event fields for script handlers. |
| [GeneralUtilAPI](APIS/GeneralUtilAPI/GeneralUtilAPI.md) | General utilities such as formatting, numeric helpers and timing. |
| [GlobalFunctions](APIS/GlobalFunctions/GlobalFunctions.md) | The complete list of global functions available to every script without a namespace. |
| [GlobalNamespaces](APIS/GlobalNamespaces/GlobalNamespaces.md) | All global namespaces (Config, Economy, Potion, Particle, Sound, Explosion, HTTP, Database, Hash). |
| [HTTPAPI](APIS/HTTPAPI/HTTPAPI.md) | The HTTP namespace: build requests, send them and read responses. |
| [HashAPI](APIS/HashAPI/HashAPI.md) | The Hash namespace and hash helpers: SHA/MD5/HMAC, Base64, passwords and random values. |
| [InventoryExtendedAPI](APIS/InventoryExtendedAPI/InventoryExtendedAPI.md) | Extended inventory helpers and inventory GUI creation. |
| [ItemAPI](APIS/ItemAPI/ItemAPI.md) | Item creation and item stack helpers (createItem, createPotionItem and friends). |
| [LocationVectorAPI](APIS/LocationVectorAPI/LocationVectorAPI.md) | Location and vector helpers used for positions and movement. |
| [MinecraftModulesAPI](APIS/MinecraftModulesAPI/MinecraftModulesAPI.md) | Minecraft module helpers (world, chunk and game-level utilities). |
| [PlaceholderAPI](APIS/PlaceholderAPI/PlaceholderAPI.md) | Placeholder helpers for PlaceholderAPI integration. |
| [PlatformAPI](APIS/PlatformAPI/PlatformAPI.md) | Platform-level helpers that work across Paper, BungeeCord and Velocity. |
| [BungeeCord](APIS/PlatformAPI/BungeeCord/BungeeCord.md) | BungeeCord specific behaviour exposed through the platform layer. |
| [Paper](APIS/PlatformAPI/Paper/Paper.md) | Paper specific behaviour exposed through the platform layer. |
| [Velocity](APIS/PlatformAPI/Velocity/Velocity.md) | Velocity specific behaviour exposed through the platform layer. |
| [PlayerDataAPI](APIS/PlayerDataAPI/PlayerDataAPI.md) | Per-player and global variables (getPlayerVar, setPlayerVar, getServerVar, global variables). |
| [ProtocolAPI](APIS/ProtocolAPI/ProtocolAPI.md) | Protocol helpers. The current build provides a stub; see ProtocolApiStub in the source. |
| [ScoreboardAPI](APIS/ScoreboardAPI/ScoreboardAPI.md) | Scoreboard, team and objective helpers. |
| [SerializationAPI](APIS/SerializationAPI/SerializationAPI.md) | Serialization helpers (JSON conversion and object encoding). |
| [StandardLibrary](APIS/StandardLibrary/StandardLibrary.md) | Overview of the standard library. Details are in the StandardLibrary folder. |
| [SystemAPI](APIS/SystemAPI/SystemAPI.md) | System information: memory, TPS, uptime, server version and installed plugins. |
| [TypeAPI](APIS/TypeAPI/TypeAPI.md) | Type checks and conversions (bool, int, float, cast, is-type helpers). |
| [VillagerDispatchAPI](APIS/VillagerDispatchAPI/VillagerDispatchAPI.md) | Dispatch system: sends entities to locations and reports arrival, accept, cancel and complete events. |
| [WorldGuardAPI](APIS/WorldGuardAPI/WorldGuardAPI.md) | WorldGuard region helpers: region IDs, flags, members, owners and bounds. |
