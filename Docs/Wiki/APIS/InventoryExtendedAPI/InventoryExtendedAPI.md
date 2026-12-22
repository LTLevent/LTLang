# InventoryExtendedAPI

The InventoryExtendedAPI adds extra methods onto the `inventory` object type (item queries, fill/clear helpers, slot search) and registers every inventory-related Bukkit event: clicks, drags, opens, closes, item movement between inventories, and crafting.

«Platform: Paper
API Type: Object Type Extension (`inventory`) + Built-in Events
Source: `bridge/InventoryExtendedApi.kt` (object `InventoryExtendedApi`)»

Methods are called on any `inventory` value your script already has (from `createInventory()`, `player.getInventory()`, or an event's `inventory` parameter).

---

## 1. How It Works

```
var menu = createInventory(27, "Shop")
menu.fill("GRAY_STAINED_GLASS_PANE")
menu.setItem(13, "DIAMOND_SWORD")

on_inventory_click(player, inventory, clickedInventory, item, cursor, slot):
    if inventory == menu:
        cancelEvent()
        player.sendMessage("You clicked slot " + slot)
```

---

## 2. Inventory Title — Important Limitation

### inventory.getTitle()

**Always returns `null`.** This method exists on the `inventory` type but its implementation is empty — there is currently no way to read an inventory's title back from an existing `inventory` object through this method. If you need to know a GUI's title, track it yourself in a script-side variable when you create the inventory.

```
var menu = createInventory(27, "Shop")
print(menu.getTitle())   // always null, NOT "Shop"
```

### inventory.setTitle(title)

**Always raises a runtime error**: `"setTitle() is not supported on an existing inventory; recreate it with createInventory(size, title) instead"`. There is no way to rename an inventory's title after creation — you must create a new inventory with the desired title and move items into it.

```
menu.setTitle("New Title")   // always raises an error
```

---

## 3. Basic Inspection

### inventory.getSize()

Returns the number of slots.

```
print(menu.getSize())
```

### inventory.isEmpty()

Returns `true` if every slot is empty (or holds an air item).

```
if menu.isEmpty():
    print("Nothing in here.")
```

### inventory.isFull()

Returns `true` if there is no empty slot (`firstEmpty()` would return `-1`).

```
if menu.isFull():
    print("No room left.")
```

### inventory.firstEmpty()

Returns the index of the first empty slot, or `-1` if none.

```
var slot = menu.firstEmpty()
```

### inventory.getHolder()

Returns the inventory's holder (for example, the player for a player inventory, a chest block's holder for a block inventory), or `null` for a plain custom inventory. A player holder is returned as a normal `player` value; other holder types come back as a generic `inventoryholder` wrapped value.

```
var holder = menu.getHolder()
```

### inventory.getViewers()

Returns an array of players currently viewing this inventory.

```
for viewer in menu.getViewers():
    viewer.sendMessage("Menu updated!")
```

---

## 4. Reading and Writing Items

### inventory.getItem(slot)

Returns the item in a slot, or `null` if empty.

```
var item = menu.getItem(0)
```

### inventory.setItemName(slot, name)

Renames the item currently in a slot (sets its display name). Does nothing if the slot is empty.

```
menu.setItemName(13, "§6Legendary Sword")
```

### inventory.clearSlot(slot)

Empties one slot.

```
menu.clearSlot(5)
```

### inventory.clearAll()

Empties every slot.

```
menu.clearAll()
```

### inventory.fill(item)

Fills every slot with a copy of the given item.

| Parameter | Type | Required | Description |
|---|---|---|---|
| `item` | Item or material name String | Yes | Item to fill with. |

```
menu.fill("GRAY_STAINED_GLASS_PANE")
```

### inventory.addItem(item)

Adds an item, stacking into existing compatible slots first, then filling empty slots. Returns the amount that did **not** fit (0 if everything fit).

```
var leftover = menu.addItem(diamondSword)

if leftover > 0:
    print(leftover + " items could not fit.")
```

---

## 5. Searching and Counting

### inventory.containsItem(item)

Returns whether at least one slot holds a similar item (same type/meta, ignoring stack amount).

```
if menu.containsItem("DIAMOND_SWORD"):
    print("Has a diamond sword.")
```

### inventory.countItem(item)

Returns the total stacked amount of a similar item across all slots.

```
print(menu.countItem("DIAMOND"))
```

### inventory.findItem(item)

Returns the slot index of the first similar item found, or `null` if none.

```
var slot = menu.findItem("DIAMOND_SWORD")
```

### inventory.removeAllItem(item)

Removes every similar item from every slot. Returns the total amount removed.

```
var removed = menu.removeAllItem("ROTTEN_FLESH")
```

### inventory.toArray()

Returns the entire inventory's contents as an array (one entry per slot, `null` for empty slots).

```
for item in menu.toArray():
    if item != null:
        print(item.getType())
```

---

## 6. Inventory Events

### on_inventory_click

Fires when a player clicks a slot in any open inventory. **Cancellable.**

Parameters: `player`, `inventory` (the top/opened inventory), `clickedInventory` (which inventory was actually clicked — may differ from `inventory` for the player's own bottom inventory), `bottomInventory`, `item` (item in the clicked slot), `cursor` (item on the player's cursor), `slot`, `rawSlot`, `click` (click type name), `action` (resulting inventory action name), `hotbarButton`, `shiftClick`, `slotType`, `isLeftClick`, `isRightClick`, `title`, `viewers`.

```
on_inventory_click(player, inventory, clickedInventory, item, slot):
    if inventory == myMenu:
        cancelEvent()
        if item != null:
            player.sendMessage("You clicked " + item.getType())
```

### on_inventory_drag

Fires when a player drags an item across multiple slots. **Cancellable.**

Parameters: `player`, `inventory`, `item` (old cursor item), `cursor`, `slots` (array of affected slot indices), `rawSlots`, `bottomInventory`, `oldCursor`, `dragType`, `newItems` (map of slot to the item that would be placed there), `title`, `viewers`.

### on_inventory_open / on_inventory_close

Fire when a player opens or closes an inventory. `on_inventory_open` is **cancellable**; `on_inventory_close` is **not**.

Parameters (open): `player`, `inventory`, `bottomInventory`, `title`, `viewers`.
Parameters (close): `player`, `inventory`, `bottomInventory`, `reason` (close reason name), `title`, `viewers`.

```
on_inventory_close(player, inventory, reason):
    if inventory == myMenu:
        print(player.getName() + " closed the menu: " + reason)
```

### on_inventory_move_item

Fires when an item moves automatically between inventories (hoppers, droppers moving items into containers). **Cancellable.**

Parameters: `item`, `source`, `destination`, `initiator` (the inventory that triggered the move, which may differ from `source`).

```
on_inventory_move_item(item, source, destination, initiator):
    if item.getType() == "TNT":
        cancelEvent()
```

### on_inventory_craft

Fires when a player takes a crafted result out of a crafting grid. **Cancellable.** Includes all `on_inventory_click` parameters plus: `result`, `recipe` (recipe key, or `"CUSTOM"` for non-keyed recipes), `craftingInventory`, `matrix` (the 3x3 (or 2x2) ingredient layout as an array).

```
on_inventory_craft(player, result, recipe):
    print(player.getName() + " crafted " + result.getType())
```

### on_inventory_prepare_craft

Fires whenever the crafting result slot would update (every time an ingredient changes), before the player takes anything. **Not cancellable** (cannot block the preview, only observe it).

Parameters: `inventory`, `item`/`result` (the would-be crafted result), `repair` (whether this is a repair-type combination), `player`, `recipe`, `matrix`, `viewers`.

### on_inventory_furnace_smelt

Fires when a furnace finishes smelting an item. **Cancellable.**

Parameters: `source` (the item being smelted), `item`/`result` (the resulting item), `block` (the furnace), `location`, `world`.

```
on_inventory_furnace_smelt(source, result, block):
    if source.getType() == "RAW_IRON":
        print("Smelted iron at " + block.getLocation())
```

---

## 7. Complete Example: Simple Confirmation Menu

```
function openConfirmMenu(player):
    var menu = createInventory(9, "Confirm?")
    menu.fill("GRAY_STAINED_GLASS_PANE")
    menu.setItem(3, "LIME_WOOL")
    menu.setItem(5, "RED_WOOL")
    player.openInventory(menu)
    return menu

on_inventory_click(player, inventory, item, slot):
    if inventory.getSize() == 9 and inventory.containsItem("LIME_WOOL"):
        cancelEvent()

        if item != null and item.getType() == "LIME_WOOL":
            player.sendMessage("Confirmed!")
            player.closeInventory()
        elif item != null and item.getType() == "RED_WOOL":
            player.sendMessage("Cancelled.")
            player.closeInventory()
```

---

## 8. Jackpot Example: Paginated Shop GUI

This example combines inventory creation, fill/clear, click handling, and custom tracking (since `getTitle()` doesn't work) to build a simple multi-page shop menu.

```
// ---------- shop data ----------
var shopPages = [
    {"DIAMOND": 250, "EMERALD": 100, "IRON_INGOT": 20},
    {"GOLD_INGOT": 35, "NETHERITE_SCRAP": 500, "ANCIENT_DEBRIS": 600}
]

// ---------- tracking menus manually, since inventory.getTitle() always returns null ----------
var openShopMenus = {}   // maps inventory -> {player: ..., page: ...}

function buildShopPage(page):
    var menu = createInventory(27, "Shop - Page " + (page + 1))
    menu.fill("GRAY_STAINED_GLASS_PANE")

    var items = shopPages.get(page)
    var slot = 10

    for itemName in items.keys():
        menu.setItem(slot, itemName)
        menu.setItemName(slot, itemName + " - " + items.get(itemName) + " coins")
        slot = slot + 1

    if page > 0:
        menu.setItem(18, "ARROW")
        menu.setItemName(18, "Previous Page")

    if page < shopPages.size() - 1:
        menu.setItem(26, "ARROW")
        menu.setItemName(26, "Next Page")

    return menu

function openShop(player, page):
    var menu = buildShopPage(page)
    openShopMenus.set(menu, {"player": player, "page": page})
    player.openInventory(menu)

function shopCommand(sender, command):
    openShop(sender, 0)

registerSlashCommand("shop", "Opens the item shop", "shopCommand")
setSlashCommandPlayerOnly("shop", true)

// ---------- click handling ----------
on_inventory_click(player, inventory, item, slot):
    var session = openShopMenus.get(inventory)

    if session == null:
        return

    cancelEvent()

    if item == null:
        return

    if slot == 18:
        openShop(player, session.get("page") - 1)
        return

    if slot == 26:
        openShop(player, session.get("page") + 1)
        return

    var page = session.get("page")
    var prices = shopPages.get(page)
    var itemType = item.getType()

    if prices.has(itemType):
        var price = prices.get(itemType)

        if hasBalance(player, price):
            withdrawBalance(player, price)
            player.getInventory().addItem(itemType)
            player.sendMessage("Bought " + itemType + " for " + price)
        else:
            player.sendMessage("You can't afford that.")

// ---------- cleanup on close ----------
on_inventory_close(player, inventory):
    if openShopMenus.has(inventory):
        openShopMenus.remove(inventory)

// ---------- furnace bonus ----------
on_inventory_furnace_smelt(source, result, block):
    if source.getType() == "RAW_GOLD":
        createPoisonCloud(block.getLocation(), 1, 0.1)   // placeholder flair effect
```

Things to try:

```
/shop
(click an item to buy it)
(click the arrows to change pages)
```

---

## 9. Important Notes and Limitations

- **`inventory.getTitle()` always returns `null` and `inventory.setTitle()` always raises an error.** Track an inventory's title yourself (in a map keyed by the inventory object, as in the jackpot example) if your script needs to know or change it after creation.
- `containsItem`/`countItem`/`findItem`/`removeAllItem` all compare items using Bukkit's "similar" check (type and metadata, ignoring stack size) — two stacks of the same enchanted sword with different amounts are considered the "same" item for these purposes, but two swords with different enchantments are not.
- `addItem` follows normal Bukkit stacking rules (fills existing compatible stacks before empty slots) and returns leftover amount rather than raising an error when the inventory is full.
- `on_inventory_click`'s `clickedInventory` can be `null` when a player clicks outside any inventory (e.g., clicking in the void outside a GUI) — always check for `null` before calling methods on it.
- `on_inventory_prepare_craft` cannot be used to block a crafting preview — it is not cancellable; use `on_inventory_craft` (which is cancellable) to actually prevent a craft from completing.
- `on_inventory_move_item`'s `initiator` and `source` can differ — `initiator` is the inventory that triggered the move (e.g. a hopper), while `source` is where the item is being taken from.

---

## 10. Method Reference: inventory

| Method | Description |
|---|---|
| `getTitle()` | Always returns `null` (not implemented). |
| `setTitle(title)` | Always raises an error (not supported). |
| `getSize()` | Number of slots. |
| `isEmpty()` / `isFull()` | Whether every/no slot is empty. |
| `firstEmpty()` | Index of first empty slot, or `-1`. |
| `getHolder()` | The inventory's holder, or `null`. |
| `getViewers()` | Players currently viewing. |
| `getItem(slot)` | Item in a slot, or `null`. |
| `setItemName(slot, name)` | Renames the item in a slot. |
| `clearSlot(slot)` / `clearAll()` | Empties one/all slots. |
| `fill(item)` | Fills every slot with copies of an item. |
| `addItem(item)` | Adds an item, returns leftover amount. |
| `containsItem(item)` / `countItem(item)` / `findItem(item)` | Search/count by similar item. |
| `removeAllItem(item)` | Removes all similar items, returns amount removed. |
| `toArray()` | Returns contents as an array. |

## 11. Event Reference

| Event | Cancellable | Key Parameters |
|---|---|---|
| `on_inventory_click` | Yes | `player`, `inventory`, `clickedInventory`, `item`, `cursor`, `slot`, `click`, `action` |
| `on_inventory_drag` | Yes | `player`, `inventory`, `cursor`, `slots`, `dragType`, `newItems` |
| `on_inventory_open` | Yes | `player`, `inventory`, `title` |
| `on_inventory_close` | No | `player`, `inventory`, `reason` |
| `on_inventory_move_item` | Yes | `item`, `source`, `destination`, `initiator` |
| `on_inventory_craft` | Yes | all click params + `result`, `recipe`, `matrix` |
| `on_inventory_prepare_craft` | No | `inventory`, `result`, `repair`, `player`, `matrix` |
| `on_inventory_furnace_smelt` | Yes | `source`, `result`, `block`, `location` |
