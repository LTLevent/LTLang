# BukkitTypesAPI

This file defines the foundational `player` and `message` object types and the `on_message` chat event, and is also where the plugin wires together and registers every other bridge module (HTTP, Database, Config, Items, Effects, etc.) at startup. The small set of `player`/`message` methods documented here are only the ones defined **in this specific file** — the `player` type is extended with many more gameplay methods elsewhere (see section 4).

«Platform: Paper
API Type: Object Types (`player`, `message`) + Global Function (`broadcast`) + Built-in Event
Source: `bridge/BukkitTypes.kt` (object `BukkitTypes`)»

---

## 1. How It Works

```
on_join(player, joinMessage):
    player.sendMessage("Welcome!")
    print("Ping: " + player.getPing())
```

---

## 2. Player: Core Methods (Defined Here)

### player.name (property) / player.uuid (property) / player.isOnline (property)

```
print(player.name)
print(player.uuid)
print(player.isOnline)
```

### player.sendMessage(text)

Sends a chat message to the player. Safe to call even if the player has disconnected between when you obtained the reference and when this runs (checks `isOnline` internally and does nothing if they've left) — always runs on the main thread automatically, even if called from an async context.

```
player.sendMessage("Hello!")
```

### player.sendActionBar(text)

Sends text to the action bar (the small text above the hotbar), rather than the chat.

```
player.sendActionBar("§6+10 Gold")
```

### player.kick(reason)

Disconnects the player with a reason message. `reason` defaults to `"Kicked"` if omitted.

```
player.kick("You have been removed from the server.")
```

### player.getPing()

Returns the player's current connection ping in milliseconds.

```
print(player.getPing() + "ms")
```

---

## 3. Message Type

A `message` wraps Minecraft's rich text component type (used for signed chat messages, among other things) and lets scripts read it as plain text.

### message.content (property)

Returns the plain-text content, with all formatting/components stripped.

```
on_message(message, player, rawMessage):
    print(message.content)
```

### message.isEmpty() / message.length() / message.toUpperCase()

Convenience checks/transforms on the plain-text content.

```
if message.isEmpty():
    cancelEvent()
```

---

## 4. Where the Rest of the `player` Type's Methods Live

The `player` type shown here is intentionally minimal. Scripts routinely call many more methods on a `player` value — `getInventory()`, `teleport()`, `getLocation()`, `getWorld()`, `getGameMode()`, `addPotionEffect()`, `getTargetBlock()`, and so on — all of which are added to the same `player` type by **other** bridge files (most importantly `GameTypeHandlers.kt`, which this file loads as part of plugin startup) rather than being defined in this file. If a `player` method you're using isn't listed above, it's documented under whichever API page covers that functionality (for example, inventory-related methods under InventoryExtendedAPI, movement/location methods under LocationVectorAPI, potion effects under EffectsAPI).

---

## 5. broadcast(text)

Sends a message to every online player and the console.

```
broadcast("§6A server-wide event has started!")
```

Like `player.sendMessage`, this always runs on the main thread automatically.

---

## 6. on_message (Chat Event)

Fires when a player sends a chat message. **Cancellable.**

| Parameter | Description |
|---|---|
| `message` | The chat message as a `message` object. |
| `player` | The sender. |
| `rawMessage` | The message as plain text (equivalent to `message.content`). |
| `originalMessage` | The message as it was before any other plugin modified it, also as a `message` object. |
| `isAsynchronous` | Whether this event fired off the main thread (chat events in modern Paper typically do). |
| `viewers` | Array of players who will see this message (before cancellation). |
| `signedMessage` | The cryptographically-signed version of the message text (used by the server's chat-signing system). |

```
on_message(message, player, rawMessage):
    if containsBannedWord(rawMessage):
        cancelEvent()
        player.sendMessage("Please keep chat appropriate.")
```

Because this event is commonly asynchronous (`isAsynchronous` is often `true`), be cautious about doing anything inside this handler that requires the main thread — most LTLang API functions that touch game state already handle this for you by internally dispatching to the main thread, but be aware this event itself may be running off it.

---

## 7. Complete Example: Simple Chat Filter

```
on_message(message, player, rawMessage):
    if rawMessage.toLowerCase().contains("badword"):
        cancelEvent()
        player.sendMessage("§cYour message was blocked.")
```

---

## 8. Jackpot Example: Chat Logging and Announcement System

This example combines the chat event, message inspection, and the `broadcast` function into a simple moderation and announcement toolkit.

```
var chatLog = []
var mutedPlayers = {}

// ---------- chat moderation ----------
on_message(message, player, rawMessage):
    if mutedPlayers.has(player.getUniqueId()):
        cancelEvent()
        player.sendMessage("§cYou are currently muted.")
        return

    if message.isEmpty():
        cancelEvent()
        return

    chatLog.add({"player": player.getName(), "message": rawMessage, "time": now()})

    if chatLog.size() > 500:
        chatLog = drop(chatLog, chatLog.size() - 500)

// ---------- /mute ----------
function muteCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /mute <player>")
        return false

    var targetName = command.getArgument(0)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    mutedPlayers.set(target.getUniqueId(), true)
    sender.sendMessage("Muted " + targetName)
    target.sendMessage("§cYou have been muted.")
    return true

registerSlashCommand("mute", "Mutes a player", "muteCommand")
setSlashCommandPermission("mute", "ltlang.admin")

function unmuteCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /unmute <player>")
        return false

    var targetName = command.getArgument(0)
    var target = getPlayer(targetName)

    if target == null:
        sender.sendMessage("Player not found: " + targetName)
        return false

    mutedPlayers.remove(target.getUniqueId())
    sender.sendMessage("Unmuted " + targetName)
    target.sendMessage("§aYou have been unmuted.")
    return true

registerSlashCommand("unmute", "Unmutes a player", "unmuteCommand")
setSlashCommandPermission("unmute", "ltlang.admin")

// ---------- /recentchat ----------
function recentChatCommand(sender, command):
    var recent = take(chatLog, 10)

    sender.sendMessage("§6--- Recent Chat ---")

    for entry in recent:
        sender.sendMessage(entry.get("player") + ": " + entry.get("message"))

    return true

registerSlashCommand("recentchat", "Shows recent chat messages", "recentChatCommand")
setSlashCommandPermission("recentchat", "ltlang.admin")

// ---------- server-wide announcements ----------
function announceCommand(sender, command):
    var message = command.getFullText().replace("announce ", "")
    broadcast("§6[Announcement] §f" + message)
    return true

registerSlashCommand("announce", "Sends a server-wide announcement", "announceCommand")
setSlashCommandPermission("announce", "ltlang.admin")
```

Things to try:

```
/mute Steve
(Steve tries to chat - blocked)
/unmute Steve
/recentchat
/announce Server restarting in 10 minutes
```

---

## 9. Important Notes and Limitations

- The `player` type's methods documented on this page are only those defined in this specific source file — most of a `player`'s functionality (inventory, location, world, game mode, health, etc.) comes from other bridge files that extend the same type. If a method isn't listed here, check the API page for the relevant functional area.
- `on_message` is frequently asynchronous (`isAsynchronous` reflects this) because modern Paper chat events run off the main thread by default — be mindful of thread-safety when doing heavy logic inside this handler, though most LTLang functions that touch game state handle main-thread dispatch internally.
- `player.sendMessage`/`player.sendActionBar`/`player.kick`/`broadcast` all automatically dispatch to the main thread if called from elsewhere, so you don't need to wrap these calls yourself even from an async event handler like `on_message`.
- `message.content` and `rawMessage` (the event parameter) return the same plain-text value — use whichever is more convenient in context.
- `originalMessage` reflects the message **before** any earlier plugin/handler modified it; `message` reflects its current (possibly already-modified) state at the point your handler runs, which matters if your handler runs after another plugin's chat-formatting logic.

---

## 10. Reference

| Item | Description |
|---|---|
| `player.name` / `player.uuid` / `player.isOnline` (properties) | Basic identity/status. |
| `player.sendMessage(text)` | Sends a chat message. |
| `player.sendActionBar(text)` | Sends action bar text. |
| `player.kick(reason)` | Disconnects the player. |
| `player.getPing()` | Connection ping in ms. |
| `message.content` (property) | Plain-text content. |
| `message.isEmpty()` / `message.length()` / `message.toUpperCase()` | Plain-text convenience methods. |
| `broadcast(text)` | Sends to every online player and the console. |
| `on_message` (event, cancellable) | Fires on chat; parameters `message`, `player`, `rawMessage`, `originalMessage`, `isAsynchronous`, `viewers`, `signedMessage`. |
