# ItemAPI

The ItemAPI covers creating item stacks and every common item operation: display name, lore, enchantments, custom model data, unbreakability, persistent custom tags, durability, item flags, Base64 serialization, and giving items directly to a player.

«Platform: Paper
API Type: Global Functions (constructors) + Object Type (`item`)
Source: `bridge/ItemApi.kt` (object `ItemApi`)»

Constructor functions (`item`, `createItem`, `material`, etc.) are global. Everything else is a method called on an `item` value.

---

## 1. How It Works

```
var sword = item("DIAMOND_SWORD", 1)
sword.setDisplayName("§6Flaming Sword")
sword.addLore("§7A blade wreathed in fire")
sword.addEnchantment("FIRE_ASPECT", 2)
sword.setUnbreakable(true)

player.getInventory().addItem(sword)
```

---

## 2. Creating Items

### material(name)

Validates a material name and returns it as an uppercase string. Raises an error if unrecognised. Useful for validating user input before constructing an item.

```
var validated = material("diamond_sword")   // "DIAMOND_SWORD"
```

### item(materialName, amount) / createItem(materialName, amount) / createItemStack(materialName, amount)

All three are identical — they create a new item stack.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `materialName` | String | Yes | Material name. Case-insensitive. |
| `amount` | Number | No | Stack amount. Defaults to `1`. |

```
var diamonds = item("DIAMOND", 64)
```

An unrecognised material name raises an error.

### isValidMaterial(name)

Returns whether a string is a recognised material name, without raising an error.

```
if isValidMaterial(userInput):
    var newItem = item(userInput)
```

### itemFromBase64(encoded)

Reconstructs an item from a Base64 string previously produced by `item.toBase64()`.

```
var restored = itemFromBase64(savedString)
```

Raises an error on invalid Base64 data or data that doesn't deserialize to an item.

---

## 3. Basic Properties

### item.getType() / item.setType(materialName)

Reads or changes the item's material.

```
print(sword.getType())
sword.setType("NETHERITE_SWORD")
```

### item.getAmount() / item.setAmount(amount)

Reads or changes the stack size.

```
sword.setAmount(1)
```

### item.isEmpty()

Returns `true` if the item is air or has an amount of `0` or less.

```
if item.isEmpty():
    print("Empty slot.")
```

### item.maxStackSize()

Returns the material's maximum stack size (e.g. `64` for most items, `1` for tools/armor).

```
print(sword.maxStackSize())
```

### item.clone()

Returns an independent copy of the item. Modifying the clone does not affect the original.

```
var copy = sword.clone()
```

### item.isSimilar(other)

Returns whether two items have the same type and metadata (ignoring stack amount).

```
if sword.isSimilar(otherItem):
    print("Same item type and enchantments/name/etc.")
```

---

## 4. Display Name and Lore

### item.getDisplayName() / item.setDisplayName(name)

Reads or sets the item's custom display name. `getDisplayName()` returns `null` if no custom name has been set (i.e., the item still shows its default material name).

```
sword.setDisplayName("§bFrostbite")
print(sword.getDisplayName())
```

**Setting a display name silently does nothing if the item has no item metadata available** (practically, this should only ever be an issue for `AIR`-type items).

### item.getLore()

Returns the lore lines as an array of strings (color codes preserved as plain text, not the raw formatting codes — colors are stripped to plain text by the underlying serializer).

```
for line in sword.getLore():
    print(line)
```

### item.setLore(lines)

Replaces all lore lines.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `lines` | Array of Strings | Yes | New lore, one entry per line. |

```
sword.setLore(["§7A legendary blade", "§7Forged in dragonfire"])
```

### item.addLore(line)

Appends one line to the existing lore.

```
sword.addLore("§7+10 Attack Damage")
```

### item.removeLore(index)

Removes the lore line at a given index (0-based). Does nothing if the index is out of range.

```
sword.removeLore(0)
```

### item.hasLore()

Returns whether the item currently has any lore set.

```
if sword.hasLore():
    print("Has lore.")
```

---

## 5. Enchantments

### item.addEnchantment(name, level)

Adds an enchantment, using "unsafe" enchanting internally — **this bypasses normal level caps and conflicting-enchantment rules**, so `addEnchantment("SHARPNESS", 999)` will succeed even though that's far beyond the vanilla maximum.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | String | Yes | Enchantment name (e.g. `"SHARPNESS"`, `"UNBREAKING"`). Case-insensitive. |
| `level` | Number | No | Enchantment level. Defaults to `1`. |

```
sword.addEnchantment("SHARPNESS", 5)
sword.addEnchantment("UNBREAKING", 10)   // allowed, even above vanilla's cap of 3
```

An unrecognised enchantment name raises an error.

### item.removeEnchantment(name)

Removes a specific enchantment. Does nothing (no error) if the name is unrecognised or the enchantment isn't present.

```
sword.removeEnchantment("SHARPNESS")
```

### item.getEnchantments()

Returns a map of enchantment name (uppercase) to level.

```
for name in sword.getEnchantments().keys():
    print(name + ": " + sword.getEnchantments().get(name))
```

### item.hasEnchantment(name)

Returns whether the item has a specific enchantment.

```
if sword.hasEnchantment("SHARPNESS"):
    print("Is sharp.")
```

### item.getEnchantmentLevel(name)

Returns the level of a specific enchantment, or `0` if not present. Raises an error if the name is unrecognised (unlike `hasEnchantment`, which just returns `false`).

```
print(sword.getEnchantmentLevel("SHARPNESS"))
```

---

## 6. Custom Model Data and Item Flags

### item.setCustomModelData(data) / item.getCustomModelData()

Sets or reads the custom model data number used by resource packs to show a custom model. `getCustomModelData()` returns `null` if none is set.

```
sword.setCustomModelData(1001)
```

### item.addItemFlag(flag) / item.removeItemFlag(flag) / item.hasItemFlag(flag) / item.getItemFlags()

Item flags hide parts of an item's tooltip (e.g. `"HIDE_ENCHANTS"`, `"HIDE_ATTRIBUTES"`, `"HIDE_UNBREAKABLE"`).

```
sword.addItemFlag("HIDE_ENCHANTS")
print(sword.hasItemFlag("HIDE_ENCHANTS"))

for flag in sword.getItemFlags():
    print(flag)
```

An unrecognised flag name raises an error for `addItemFlag`/`removeItemFlag`, but `hasItemFlag` just returns `false`.

---

## 7. Durability

### item.getDurability() / item.setDurability(damage)

Reads or sets the item's current *damage* value (not remaining durability — higher damage means more worn/closer to breaking).

```
print(sword.getDurability())
sword.setDurability(10)
```

Returns `0` (not an error) for items that don't have durability (most non-tool/armor items).

### item.getMaxDurability()

Returns the material's maximum durability value (`0` for materials without durability).

```
var remaining = sword.getMaxDurability() - sword.getDurability()
```

### item.isDamaged()

Returns whether the item currently has any damage.

```
if sword.isDamaged():
    print("This item has taken damage.")
```

### item.repair()

Resets damage to `0` (fully repairs the item).

```
sword.repair()
```

### item.setUnbreakable(value) / item.isUnbreakable()

Makes the item immune to durability loss.

```
sword.setUnbreakable(true)
```

---

## 8. Persistent Custom Tags

Stores a string value directly on the item's persistent data container (survives serialization, inventory moves, and server restarts).

### item.setCustomTag(key, value) / item.getCustomTag(key) / item.hasCustomTag(key) / item.removeCustomTag(key)

```
sword.setCustomTag("itemId", "legendary_sword_001")
print(sword.getCustomTag("itemId"))
```

Like the entity custom tags in ExtendedEntityBlockAPI, the key is automatically lowercased and sanitised (non `[a-z0-9._-]` characters become `_`). **`setCustomTag` raises an error if the item has no metadata available** (unlike `setDisplayName`, which silently does nothing in that case).

---

## 9. Serialization and Delivery

### item.toBase64()

Serializes the item to a Base64 string, suitable for storage (a database, a config file, a custom tag elsewhere) and later reconstruction with `itemFromBase64`.

```
var saved = sword.toBase64()
```

### item.giveTo(player)

Gives a clone of this item directly to a player's inventory.

```
sword.giveTo(player)
```

---

## 10. Complete Example: Custom Named Sword

```
function createLegendarySword():
    var sword = item("NETHERITE_SWORD", 1)
    sword.setDisplayName("§6§lExcalibur")
    sword.setLore(["§7A sword of legend", "§7Wielded by heroes of old"])
    sword.addEnchantment("SHARPNESS", 10)
    sword.addEnchantment("UNBREAKING", 5)
    sword.setUnbreakable(true)
    sword.setCustomTag("itemId", "excalibur")
    return sword

function giveSwordCommand(sender, command):
    createLegendarySword().giveTo(sender)
    sender.sendMessage("You received Excalibur!")

registerSlashCommand("givesword", "Gives you a legendary sword", "giveSwordCommand")
setSlashCommandPermission("givesword", "ltlang.admin")
```

---

## 11. Jackpot Example: Custom Item Registry with Identification

This example combines item construction, custom tags for identification, enchantments, durability checks, Base64 storage for a "mail" system, and a command to identify held items.

```
// ---------- custom item definitions ----------
function createCustomItem(itemId):
    if itemId == "flame_blade":
        var sword = item("DIAMOND_SWORD", 1)
        sword.setDisplayName("§c§lFlame Blade")
        sword.setLore(["§7Burns enemies on hit", "§8Custom Item"])
        sword.addEnchantment("FIRE_ASPECT", 3)
        sword.addEnchantment("SHARPNESS", 5)
        sword.setCustomModelData(2001)
        sword.setCustomTag("customItemId", "flame_blade")
        return sword

    if itemId == "frost_bow":
        var bow = item("BOW", 1)
        bow.setDisplayName("§b§lFrost Bow")
        bow.setLore(["§7Arrows freeze enemies", "§8Custom Item"])
        bow.addEnchantment("POWER", 5)
        bow.setCustomModelData(2002)
        bow.setCustomTag("customItemId", "frost_bow")
        return bow

    return null

// ---------- /give custom item ----------
function giveCustomCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /givecustom <itemId>")
        return false

    var itemId = command.getArgument(0).toLowerCase()
    var customItem = createCustomItem(itemId)

    if customItem == null:
        sender.sendMessage("Unknown custom item: " + itemId)
        return false

    customItem.giveTo(sender)
    sender.sendMessage("Received: " + customItem.getDisplayName())
    return true

registerSlashCommand("givecustom", "Gives a custom item", "giveCustomCommand")
setSlashCommandPermission("givecustom", "ltlang.admin")

function customItemSuggestions(player, args):
    return ["flame_blade", "frost_bow"]

setSlashCommandTabCompleter("givecustom", "customItemSuggestions")

// ---------- /identify ----------
function identifyCommand(sender, command):
    var held = sender.getInventory().getItemInMainHand()

    if held == null or held.isEmpty():
        sender.sendMessage("You're not holding anything.")
        return false

    sender.sendMessage("§6--- Item Info ---")
    sender.sendMessage("Type: " + held.getType())
    sender.sendMessage("Amount: " + held.getAmount())

    if held.hasCustomTag("customItemId"):
        sender.sendMessage("Custom ID: " + held.getCustomTag("customItemId"))

    if held.hasLore():
        sender.sendMessage("Lore:")
        for line in held.getLore():
            sender.sendMessage("  " + line)

    var enchants = held.getEnchantments()

    if enchants.keys().size() > 0:
        sender.sendMessage("Enchantments:")
        for name in enchants.keys():
            sender.sendMessage("  " + name + " " + enchants.get(name))

    if held.getMaxDurability() > 0:
        sender.sendMessage("Durability: " + (held.getMaxDurability() - held.getDurability()) + "/" + held.getMaxDurability())

    return true

registerSlashCommand("identify", "Shows info about your held item", "identifyCommand")
setSlashCommandPlayerOnly("identify", true)

// ---------- mail system using Base64 serialization ----------
var mailbox = {}

function sendItemMail(fromPlayer, toPlayerName, itemToSend):
    var encoded = itemToSend.toBase64()
    var messages = mailbox.get(toPlayerName) or []
    messages.add({"from": fromPlayer.getName(), "item": encoded, "sentAt": now()})
    mailbox.set(toPlayerName, messages)

function mailCommand(sender, command):
    if command.arguments.size() < 1:
        sender.sendMessage("Usage: /mail <send|claim>")
        return false

    var action = command.getArgument(0).toLowerCase()

    if action == "send":
        var targetName = command.getArgument(1)
        var held = sender.getInventory().getItemInMainHand()

        if held == null or held.isEmpty():
            sender.sendMessage("You're not holding anything to send.")
            return false

        sendItemMail(sender, targetName, held.clone())
        sender.sendMessage("Sent " + held.getType() + " to " + targetName)
        return true

    if action == "claim":
        var messages = mailbox.get(sender.getName())

        if messages == null or messages.size() == 0:
            sender.sendMessage("No mail waiting.")
            return true

        for mail in messages:
            var restoredItem = itemFromBase64(mail.get("item"))
            restoredItem.giveTo(sender)
            sender.sendMessage("Claimed an item from " + mail.get("from"))

        mailbox.set(sender.getName(), [])
        return true

    sender.sendMessage("Unknown action: " + action)
    return false

registerSlashCommand("mail", "Sends or claims item mail", "mailCommand")
setSlashCommandPlayerOnly("mail", true)
```

Things to try:

```
/givecustom flame_blade
/identify
/mail send Steve
/mail claim
```

---

## 12. Important Notes and Limitations

- `addEnchantment` uses unsafe enchanting internally — it bypasses vanilla level caps and conflicting-enchantment rules entirely. There is no built-in validation against "too high" or "conflicting" enchantment combinations.
- `setCustomTag` on an item **raises an error** if the item has no metadata (practically never an issue except for `AIR`), while `setDisplayName`/`setLore`/`addLore` **silently do nothing** in the same situation. These two failure modes are not consistent with each other — don't assume one implies the other.
- Custom tag keys are automatically lowercased and sanitised the same way as ExtendedEntityBlockAPI's entity tags — be consistent in how you spell keys.
- `getDurability()`/`setDurability()` represent *damage taken*, not remaining durability — a freshly-crafted item has `0` durability (damage), and a fully-worn item approaches `getMaxDurability()`.
- `mailbox` and other plain script-side maps in the jackpot example are lost on server restart — combine with DatabaseAPI or ConfigAPI for persistence across restarts.
- `toBase64()`/`itemFromBase64()` serialize the complete item (type, amount, all metadata, enchantments, custom tags) — ideal for storing items in a database or config as plain text.
- `isSimilar` ignores stack amount but compares everything else (display name, lore, enchantments, custom model data, custom tags) — two items that look identical but have different custom tags are **not** considered similar.

---

## 13. Function Reference

| Function | Description |
|---|---|
| `material(name)` | Validates and normalises a material name. |
| `item(materialName, amount)` / `createItem(...)` / `createItemStack(...)` | Creates a new item stack (all identical). |
| `isValidMaterial(name)` | Returns whether a material name is recognised. |
| `itemFromBase64(encoded)` | Reconstructs an item from a Base64 string. |

## 14. Method Reference: item

| Method | Description |
|---|---|
| `getType()` / `setType(materialName)` | Material. |
| `getAmount()` / `setAmount(amount)` | Stack size. |
| `isEmpty()` | Whether the item is air or amount ≤ 0. |
| `maxStackSize()` | Material's max stack size. |
| `clone()` | Independent copy. |
| `isSimilar(other)` | Compares type + metadata, ignoring amount. |
| `getDisplayName()` / `setDisplayName(name)` | Custom display name. |
| `getLore()` / `setLore(lines)` / `addLore(line)` / `removeLore(index)` / `hasLore()` | Lore lines. |
| `addEnchantment(name, level)` / `removeEnchantment(name)` | Enchantment management (unsafe). |
| `getEnchantments()` / `hasEnchantment(name)` / `getEnchantmentLevel(name)` | Enchantment inspection. |
| `setCustomModelData(data)` / `getCustomModelData()` | Custom model data number. |
| `addItemFlag(flag)` / `removeItemFlag(flag)` / `hasItemFlag(flag)` / `getItemFlags()` | Tooltip hide flags. |
| `getDurability()` / `setDurability(damage)` / `getMaxDurability()` / `isDamaged()` / `repair()` | Durability. |
| `setUnbreakable(value)` / `isUnbreakable()` | Unbreakable flag. |
| `setCustomTag(key, value)` / `getCustomTag(key)` / `hasCustomTag(key)` / `removeCustomTag(key)` | Persistent custom tags. |
| `toBase64()` | Serializes to a Base64 string. |
| `giveTo(player)` | Gives a clone to a player. |
