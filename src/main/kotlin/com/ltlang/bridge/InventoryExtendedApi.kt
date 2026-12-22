package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Keyed
import org.bukkit.event.inventory.*
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.InventoryHolder

object InventoryExtendedApi {

    fun register(plugin: LTLangPlugin) {
        registerInventoryExtensions(plugin)
        registerInventoryEvents(plugin)
    }

    private fun registerInventoryExtensions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("inventory")
            .method("getTitle") { _, instance, _ ->

                null
            }
            .method("setTitle") { _, _, _ ->
                throw RuntimeError("setTitle() is not supported on an existing inventory; recreate it with createInventory(size, title) instead")
            }
            .method("getSize") { _, instance, _ -> (instance as Inventory).size.toLong() }
            .method("setItemName") { _, instance, args ->
                val inventory = instance as Inventory
                val slot = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setItemName() expects a slot number")
                val name = args.getOrNull(1)?.toString() ?: ""
                val item = inventory.getItem(slot) ?: return@method null
                item.itemMeta = item.itemMeta?.also { it.displayName(net.kyori.adventure.text.Component.text(name)) }
                GlobalFunctions.runOnMain(plugin) { inventory.setItem(slot, item) }
                null
            }
            .method("fill") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "fill")
                GlobalFunctions.runOnMain(plugin) {
                    for (i in 0 until inventory.size) inventory.setItem(i, item.clone())
                }
                null
            }
            .method("clearSlot") { _, instance, args ->
                val inventory = instance as Inventory
                val slot = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("clearSlot() expects a slot number")
                GlobalFunctions.runOnMain(plugin) { inventory.setItem(slot, null) }
                null
            }
            .method("getHolder") { _, instance, _ ->
                val holder: InventoryHolder? = (instance as Inventory).holder
                when (holder) {
                    is org.bukkit.entity.Player -> holder
                    null -> null
                    else -> WrappedObject("inventoryholder", holder)
                }
            }
            .method("getViewers") { _, instance, _ ->
                LTArray((instance as Inventory).viewers.map { it as Any? }.toMutableList())
            }
            .method("firstEmpty") { _, instance, _ -> (instance as Inventory).firstEmpty().toLong() }
            .method("isEmpty") { _, instance, _ -> (instance as Inventory).contents.all { it == null || it.type.isAir } }
            .method("containsItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "containsItem")
                inventory.contents.any { it != null && it.isSimilar(item) }
            }
            .method("countItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "countItem")
                inventory.contents.filterNotNull().filter { it.isSimilar(item) }.sumOf { it.amount }.toLong()
            }
            .method("removeAllItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "removeAllItem")
                val removed = inventory.contents.filterNotNull().filter { it.isSimilar(item) }.sumOf { it.amount }.toLong()
                GlobalFunctions.runOnMain(plugin) {
                    for (slot in 0 until inventory.size) {
                        val current = inventory.getItem(slot)
                        if (current != null && current.isSimilar(item)) inventory.setItem(slot, null)
                    }
                }
                removed
            }
            .method("clearAll") { _, instance, _ ->
                val inventory = instance as Inventory
                GlobalFunctions.runOnMain(plugin) { inventory.clear() }
                null
            }
            .method("addItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "addItem")
                var leftover = 0
                GlobalFunctions.runOnMain(plugin) { leftover = inventory.addItem(item).values.sumOf { it.amount } }
                leftover.toLong()
            }
            .method("getItem") { _, instance, args ->
                val inventory = instance as Inventory
                val slot = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("getItem() expects a slot number")
                inventory.getItem(slot)?.let { WrappedObject("item", it) }
            }
            .method("isFull") { _, instance, _ -> (instance as Inventory).firstEmpty() == -1 }
            .method("findItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemArg(args, 0, "findItem")
                val slot = inventory.contents.indexOfFirst { it != null && it.isSimilar(item) }
                if (slot < 0) null else slot.toLong()
            }
            .method("toArray") { _, instance, _ ->
                LTArray((instance as Inventory).contents.map { it?.let { item -> WrappedObject("item", item) } }.toMutableList())
            }
        r.registerType(type)
    }

    private fun itemArg(args: List<Any?>, index: Int, methodName: String): ItemStack = when (val value = args.getOrNull(index)) {
        is ItemStack -> value
        is WrappedObject -> value.handle as? ItemStack ?: throw RuntimeError("$methodName() expects an item")
        else -> throw RuntimeError("$methodName() expects an item")
    }

    private fun registerInventoryEvents(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        fun param(name: String, type: String, getter: (Any) -> Any?) = EventParamSpec(name, type, getter)
        fun inventoryClickParams() = listOf(
            param("player", "player") { (it as InventoryClickEvent).whoClicked },
            param("inventory", "inventory") { (it as InventoryClickEvent).view.topInventory },
            param("clickedInventory", "inventory") { (it as InventoryClickEvent).clickedInventory },
            param("bottomInventory", "inventory") { (it as InventoryClickEvent).view.bottomInventory },
            param("item", "item") { (it as InventoryClickEvent).currentItem },
            param("cursor", "item") { (it as InventoryClickEvent).cursor },
            param("slot", "int") { (it as InventoryClickEvent).slot.toLong() },
            param("rawSlot", "int") { (it as InventoryClickEvent).rawSlot.toLong() },
            param("click", "string") { (it as InventoryClickEvent).click.name },
            param("action", "string") { (it as InventoryClickEvent).action.name },
            param("hotbarButton", "int") { (it as InventoryClickEvent).hotbarButton.toLong() },
            param("shiftClick", "boolean") { (it as InventoryClickEvent).isShiftClick },
            param("slotType", "string") { (it as InventoryClickEvent).slotType.name },
            param("isLeftClick", "boolean") { (it as InventoryClickEvent).isLeftClick },
            param("isRightClick", "boolean") { (it as InventoryClickEvent).isRightClick },
            param("title", "string") { PlainTextComponentSerializer.plainText().serialize((it as InventoryClickEvent).view.title()) },
            param("viewers", "array") { LTArray((it as InventoryClickEvent).viewers.toMutableList<Any?>()) }
        )
        r.registerEvent(
            EventDefinition("on_inventory_click", inventoryClickParams(), true, InventoryClickEvent::class.java)
        ) { raw -> (raw as InventoryClickEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_drag",
                listOf(
                    param("player", "player") { (it as InventoryDragEvent).whoClicked },
                    param("inventory", "inventory") { (it as InventoryDragEvent).view.topInventory },
                    param("item", "item") { (it as InventoryDragEvent).oldCursor },
                    param("cursor", "item") { (it as InventoryDragEvent).cursor },
                    param("slots", "array") { LTArray((it as InventoryDragEvent).newItems.keys.map { slot -> slot.toLong() }.toMutableList()) },
                    param("rawSlots", "array") { LTArray((it as InventoryDragEvent).rawSlots.map { slot -> slot.toLong() }.toMutableList()) },
                    param("bottomInventory", "inventory") { (it as InventoryDragEvent).view.bottomInventory },
                    param("oldCursor", "item") { (it as InventoryDragEvent).oldCursor },
                    param("dragType", "string") { (it as InventoryDragEvent).type.name },
                    param("newItems", "map") { LTMap(LinkedHashMap((it as InventoryDragEvent).newItems.mapKeys { k -> k.key.toLong() as Any }.mapValues { v -> v.value as Any? })) },
                    param("title", "string") { PlainTextComponentSerializer.plainText().serialize((it as InventoryDragEvent).view.title()) },
                    param("viewers", "array") { LTArray((it as InventoryDragEvent).viewers.toMutableList<Any?>()) }
                ),
                true,
                InventoryDragEvent::class.java
            )
        ) { raw -> (raw as InventoryDragEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_open",
                listOf(
                    param("player", "player") { (it as InventoryOpenEvent).player },
                    param("inventory", "inventory") { (it as InventoryOpenEvent).inventory },
                    param("bottomInventory", "inventory") { (it as InventoryOpenEvent).view.bottomInventory },
                    param("title", "string") { PlainTextComponentSerializer.plainText().serialize((it as InventoryOpenEvent).view.title()) },
                    param("viewers", "array") { LTArray((it as InventoryOpenEvent).viewers.toMutableList<Any?>()) }
                ),
                true,
                InventoryOpenEvent::class.java
            )
        ) { raw -> (raw as InventoryOpenEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_close",
                listOf(
                    param("player", "player") { (it as InventoryCloseEvent).player },
                    param("inventory", "inventory") { (it as InventoryCloseEvent).inventory },
                    param("bottomInventory", "inventory") { (it as InventoryCloseEvent).view.bottomInventory },
                    param("reason", "string") { (it as InventoryCloseEvent).reason.name },
                    param("title", "string") { PlainTextComponentSerializer.plainText().serialize((it as InventoryCloseEvent).view.title()) },
                    param("viewers", "array") { LTArray((it as InventoryCloseEvent).viewers.toMutableList<Any?>()) }
                ),
                false,
                InventoryCloseEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_inventory_move_item",
                listOf(
                    param("item", "item") { (it as InventoryMoveItemEvent).item },
                    param("source", "inventory") { (it as InventoryMoveItemEvent).source },
                    param("destination", "inventory") { (it as InventoryMoveItemEvent).destination },
                    param("initiator", "inventory") { (it as InventoryMoveItemEvent).initiator }
                ),
                true,
                InventoryMoveItemEvent::class.java
            )
        ) { raw -> (raw as InventoryMoveItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_craft",
                inventoryClickParams() + listOf(
                    param("result", "item") { (it as CraftItemEvent).recipe.result },
                    param("recipe", "string") { ((it as CraftItemEvent).recipe as? Keyed)?.key?.toString() ?: "CUSTOM" },
                    param("craftingInventory", "inventory") { (it as CraftItemEvent).inventory },
                    param("matrix", "array") { LTArray((it as CraftItemEvent).inventory.matrix.toMutableList<Any?>()) }
                ),
                true,
                CraftItemEvent::class.java
            )
        ) { raw -> (raw as CraftItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_prepare_craft",
                listOf(
                    param("inventory", "inventory") { (it as PrepareItemCraftEvent).inventory },
                    param("item", "item") { (it as PrepareItemCraftEvent).inventory.result },
                    param("result", "item") { (it as PrepareItemCraftEvent).inventory.result },
                    param("repair", "boolean") { (it as PrepareItemCraftEvent).isRepair },
                    param("player", "player") { (it as PrepareItemCraftEvent).view.player },
                    param("recipe", "string") { ((it as PrepareItemCraftEvent).recipe as? Keyed)?.key?.toString() },
                    param("matrix", "array") { LTArray((it as PrepareItemCraftEvent).inventory.matrix.toMutableList<Any?>()) },
                    param("viewers", "array") { LTArray((it as PrepareItemCraftEvent).viewers.toMutableList<Any?>()) }
                ),
                false,
                PrepareItemCraftEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_inventory_furnace_smelt",
                listOf(
                    param("source", "item") { (it as FurnaceSmeltEvent).source },
                    param("item", "item") { (it as FurnaceSmeltEvent).result },
                    param("result", "item") { (it as FurnaceSmeltEvent).result },
                    param("block", "block") { (it as FurnaceSmeltEvent).block },
                    param("location", "location") { (it as FurnaceSmeltEvent).block.location },
                    param("world", "world") { (it as FurnaceSmeltEvent).block.world }
                ),
                true,
                FurnaceSmeltEvent::class.java
            )
        ) { raw -> (raw as FurnaceSmeltEvent).isCancelled = true }
    }
}
