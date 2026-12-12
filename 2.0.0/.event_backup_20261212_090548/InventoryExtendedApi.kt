package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.RuntimeError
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
            param("shiftClick", "boolean") { (it as InventoryClickEvent).isShiftClick }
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
                    param("rawSlots", "array") { LTArray((it as InventoryDragEvent).rawSlots.map { slot -> slot.toLong() }.toMutableList()) }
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
                    param("inventory", "inventory") { (it as InventoryOpenEvent).inventory }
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
                    param("inventory", "inventory") { (it as InventoryCloseEvent).inventory }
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
            EventDefinition("on_inventory_craft", inventoryClickParams(), true, CraftItemEvent::class.java)
        ) { raw -> (raw as CraftItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_inventory_prepare_craft",
                listOf(
                    param("inventory", "inventory") { (it as PrepareItemCraftEvent).inventory },
                    param("item", "item") { (it as PrepareItemCraftEvent).inventory.result },
                    param("result", "item") { (it as PrepareItemCraftEvent).inventory.result },
                    param("repair", "boolean") { (it as PrepareItemCraftEvent).isRepair }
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
                    param("result", "item") { (it as FurnaceSmeltEvent).result }
                ),
                true,
                FurnaceSmeltEvent::class.java
            )
        ) { raw -> (raw as FurnaceSmeltEvent).isCancelled = true }
    }
}
