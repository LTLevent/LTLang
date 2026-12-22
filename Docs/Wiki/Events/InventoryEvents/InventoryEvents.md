# Inventory Events

All inventory-related events (click, drag, open, close, item movement, crafting, furnace smelting) are fully documented on InventoryExtendedAPI, alongside the `inventory` object type's own methods — this page is a short index pointing there, since the events and the type they operate on are tightly coupled and best understood together.

«Platform: Paper
API Type: Built-in Events (indexed here, fully documented on InventoryExtendedAPI)
Source: `bridge/InventoryExtendedApi.kt`»

---

## 1. Event Index

| Event | Cancellable | Fires When |
|---|---|---|
| `on_inventory_click` | Yes | A player clicks a slot in any open inventory. |
| `on_inventory_drag` | Yes | A player drags an item across multiple slots. |
| `on_inventory_open` | Yes | A player opens an inventory. |
| `on_inventory_close` | No | A player closes an inventory. |
| `on_inventory_move_item` | Yes | An item moves automatically between inventories (hoppers, droppers). |
| `on_inventory_craft` | Yes | A player takes a crafted result from a crafting grid. |
| `on_inventory_prepare_craft` | No | The crafting result slot would update, before the player takes anything. |
| `on_inventory_furnace_smelt` | Yes | A furnace finishes smelting an item. |

See InventoryExtendedAPI's "Inventory Events" section for the full parameter list of each event, plus the `inventory` type's own methods (`fill`, `addItem`, `containsItem`, `getTitle`/`setTitle` — note `getTitle` always returns `null` and `setTitle` always errors, see that page for why) that these events commonly work alongside.

---

## 2. Quick Example

```
on_inventory_click(player, inventory, item, slot) ignoreCancelled=true:
    if inventory.getSize() == 9 and inventory.containsItem("BARRIER"):
        cancelEvent()   // this is a custom menu, not a real inventory to interact with
```

For a complete GUI-menu jackpot example (pagination, click routing, cleanup on close), see InventoryExtendedAPI section 8.
