# LTLang Wiki

This wiki documents the LTLang 3.1.0 scripting language for Paper, BungeeCord and Velocity servers. It covers every global function, namespace, object type and event, explains the language syntax and runtime, and gives a Jackpot example at the end of each page.

## What is in each folder

| Folder | Contents |
|---|---|
| APIS | Native APIs: functions, namespaces and object types grouped by area |
| Commands | Built-in LTLang commands and developer tools |
| Configuration | Config files, plugin settings and script settings |
| Events | All event references (Player, Block, Entity, Inventory, World, Server, Custom, Proxy) |
| Examples | Basic, advanced, API, event and mini-project examples |
| Extensions | How to create and register extensions |
| Globals | Global functions and global namespaces |
| Platforms | Paper, BungeeCord and Velocity support |
| Runtime | Script lifecycle, scopes, scheduler, variables and error handling |
| StandardLibrary | Arrays, strings, math, regex, JSON, time, files and encoding |
| Syntax | Language syntax: functions, variables, loops, conditions, operators and classes |
| Types | Type system, coercion and wrapped objects |

## File locations

Every page is a Markdown file located at the same path as its folder. For example, `APIS/CommandAPI/CommandAPI.md` documents the command API.

### APIS
- `APIS/APIS.md`
- `APIS/WorldModificationAPI/WorldModificationAPI.md`
- `APIS/ExtendedEntityBlockAPI/ExtendedEntityBlockAPI.md`
- `APIS/HashAPI/HashAPI.md`
- `APIS/DatabaseAPI/DatabaseAPI.md`
- `APIS/GlobalNamespaces/GlobalNamespaces.md`
- `APIS/VillagerDispatchAPI/VillagerDispatchAPI.md`
- `APIS/EconomyAPI/EconomyAPI.md`
- `APIS/ProtocolAPI/ProtocolAPI.md`
- `APIS/PlayerDataAPI/PlayerDataAPI.md`
- `APIS/GeneralUtilAPI/GeneralUtilAPI.md`
- `APIS/ConfigAPI/ConfigAPI.md`
- `APIS/InventoryExtendedAPI/InventoryExtendedAPI.md`
- `APIS/ItemAPI/ItemAPI.md`
- `APIS/GlobalFunctions/GlobalFunctions.md`
- `APIS/StandardLibrary/StandardLibrary.md`
- `APIS/EventAPI/EventAPI.md`
- `APIS/SystemAPI/SystemAPI.md`
- `APIS/WorldGuardAPI/WorldGuardAPI.md`
- `APIS/SerializationAPI/SerializationAPI.md`
- `APIS/PlatformAPI/PlatformAPI.md`
- `APIS/PlatformAPI/BungeeCord/BungeeCord.md`
- `APIS/PlatformAPI/Paper/Paper.md`
- `APIS/PlatformAPI/Velocity/Velocity.md`
- `APIS/ExtensionAPI/ExtensionAPI.md`
- `APIS/CommandAPI/CommandAPI.md`
- `APIS/ControlAPI/ControlAPI.md`
- `APIS/FileAPI/FileAPI.md`
- `APIS/LocationVectorAPI/LocationVectorAPI.md`
- `APIS/EffectsAPI/EffectsAPI.md`
- `APIS/ScoreboardAPI/ScoreboardAPI.md`
- `APIS/MinecraftModulesAPI/MinecraftModulesAPI.md`
- `APIS/HTTPAPI/HTTPAPI.md`
- `APIS/TypeAPI/TypeAPI.md`
- `APIS/PlaceholderAPI/PlaceholderAPI.md`
- `APIS/BukkitTypesAPI/BukkitTypesAPI.md`
- `APIS/GameEventsAPI/GameEventsAPI.md`

### Commands
- `Commands/Commands.md`
- `Commands/LTLang/LTLang.md`
- `Commands/DevTools/DevTools.md`

### Configuration
- `Configuration/Configuration.md`
- `Configuration/PluginSettings/PluginSettings.md`
- `Configuration/ScriptSettings/ScriptSettings.md`
- `Configuration/ConfigFiles/ConfigFiles.md`

### Events
- `Events/WorldEvents/WorldEvents.md`
- `Events/ProxyEvents/ProxyEvents.md`
- `Events/CustomEvents/CustomEvents.md`
- `Events/PlayerEvents/PlayerEvents.md`
- `Events/BlockEvents/BlockEvents.md`
- `Events/ServerEvents/ServerEvents.md`
- `Events/InventoryEvents/InventoryEvents.md`
- `Events/EntityEvents/EntityEvents.md`

### Examples
- `Examples/Examples.md`
- `Examples/Basic/Basic.md`
- `Examples/Events/Events.md`
- `Examples/MiniProjects/MiniProjects.md`
- `Examples/APIs/APIs.md`
- `Examples/Advanced/Advanced.md`

### Extensions
- `Extensions/Extensions.md`
- `Extensions/RegisteringEvents/RegisteringEvents.md`
- `Extensions/RegisteringFunctions/RegisteringFunctions.md`
- `Extensions/RegisteringTypes/RegisteringTypes.md`
- `Extensions/ExtensionLifecycle/ExtensionLifecycle.md`
- `Extensions/CreatingExtensions/CreatingExtensions.md`

### Globals
- `Globals/Globals.md`
- `Globals/GlobalNamespaces/GlobalNamespaces.md`
- `Globals/GlobalNamespaces/Sound/Sound.md`
- `Globals/GlobalNamespaces/Explosion/Explosion.md`
- `Globals/GlobalNamespaces/Potion/Potion.md`
- `Globals/GlobalNamespaces/Particle/Particle.md`
- `Globals/GlobalFunctions/GlobalFunctions.md`
- `Globals/GlobalFunctions/ServerInfo/ServerInfo.md`
- `Globals/GlobalFunctions/Scheduler/Scheduler.md`
- `Globals/GlobalFunctions/Player/Player.md`
- `Globals/GlobalFunctions/Variables/Variables.md`
- `Globals/GlobalFunctions/Command/Command.md`
- `Globals/GlobalFunctions/Core/Core.md`
- `Globals/GlobalFunctions/Media/Media.md`

### Platforms
- `Platforms/Platforms.md`
- `Platforms/BungeeCord/BungeeCord.md`
- `Platforms/Paper/Paper.md`
- `Platforms/Velocity/Velocity.md`

### Runtime
- `Runtime/Runtime.md`
- `Runtime/ScriptManager/ScriptManager.md`
- `Runtime/ScriptLifecycle/ScriptLifecycle.md`
- `Runtime/ExecutionContext/ExecutionContext.md`
- `Runtime/Scheduler/Scheduler.md`
- `Runtime/Variables/Variables.md`
- `Runtime/Scopes/Scopes.md`
- `Runtime/ErrorHandling/ErrorHandling.md`

### StandardLibrary
- `StandardLibrary/StandardLibrary.md`
- `StandardLibrary/Arrays/Arrays.md`
- `StandardLibrary/Math/Math.md`
- `StandardLibrary/Regex/Regex.md`
- `StandardLibrary/Files/Files.md`
- `StandardLibrary/Strings/Strings.md`
- `StandardLibrary/Types/Types.md`
- `StandardLibrary/Utilities/Utilities.md`
- `StandardLibrary/JSON/JSON.md`
- `StandardLibrary/Encoding/Encoding.md`
- `StandardLibrary/Time/Time.md`
- `StandardLibrary/Collections/Collections.md`

### Syntax
- `Syntax/Syntax.md`
- `Syntax/Functions/Functions.md`
- `Syntax/Operators/Operators.md`
- `Syntax/Loops/Loops.md`
- `Syntax/Conditions/Conditions.md`
- `Syntax/Classes/Classes.md`
- `Syntax/Variables/Variables.md`
- `Syntax/Expressions/Expressions.md`
- `Syntax/Collections/Collections.md`

### Types
- `Types/Types.md`
- `Types/PrimitiveTypes/PrimitiveTypes.md`
- `Types/CustomTypes/CustomTypes.md`
- `Types/WrappedObjects/WrappedObjects.md`
- `Types/TypeCoercion/TypeCoercion.md`
- `Types/Collections/Collections.md`

## How to read the wiki

1. Start with Runtime and Syntax to learn how scripts run and how the language works.
2. Read Events to learn how scripts react to game activity.
3. Use APIS and Globals as reference when you need a specific function or namespace.
4. Copy the Jackpot example at the bottom of each page to see the feature in use.
