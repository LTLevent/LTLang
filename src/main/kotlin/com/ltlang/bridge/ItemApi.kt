package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.RuntimeError
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

/**
 * Implements MaterialAPI (as a plain material(name) validator/constructor —
 * Bukkit materials are just string-named enum constants, so there is no
 * separate "material" object type) and the full ItemAPI, including custom
 * (plugin-namespaced) tags backed by Bukkit's PersistentDataContainer.
 */
object ItemApi {

    fun register(plugin: LTLangPlugin) {
        registerConstructors(plugin)
        registerItemType(plugin)
    }

    private fun registerConstructors(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("material") { _, args ->
            val name = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("material() expects a name")
            if (Material.getMaterial(name) == null) throw RuntimeError("Unknown material '$name'")
            name
        }
        r.registerGlobalFunction("item") { _, args -> buildItem(args) }
        r.registerGlobalFunction("createItem") { _, args -> buildItem(args) }
        r.registerGlobalFunction("createItemStack") { _, args -> buildItem(args) }
    }

    private fun buildItem(args: List<Any?>): WrappedObject {
        val materialName = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("item() expects a material name")
        val material = Material.getMaterial(materialName) ?: throw RuntimeError("Unknown material '$materialName'")
        val amount = (args.getOrNull(1) as? Number)?.toInt() ?: 1
        return WrappedObject("item", ItemStack(material, amount))
    }

    // ---- ItemAPI ----

    private fun registerItemType(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("item")
            // "type" and "amount" properties already registered by GameTypeHandlers
            .method("getType") { _, instance, _ -> (instance as ItemStack).type.name }
            .method("setType") { _, instance, args ->
                val item = instance as ItemStack
                val name = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("setType() expects a material name")
                item.type = Material.getMaterial(name) ?: throw RuntimeError("Unknown material '$name'")
                null
            }
            .method("getAmount") { _, instance, _ -> (instance as ItemStack).amount.toLong() }
            .method("setAmount") { _, instance, args ->
                (instance as ItemStack).amount = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setAmount() expects a number")
                null
            }
            .method("getDisplayName") { _, instance, _ ->
                val item = instance as ItemStack
                val meta = item.itemMeta ?: return@method null
                if (meta.hasDisplayName()) plainText(meta.displayName()!!) else null
            }
            .method("setDisplayName") { _, instance, args ->
                val item = instance as ItemStack
                val name = args.getOrNull(0)?.toString() ?: ""
                item.itemMeta = item.itemMeta?.also { it.displayName(net.kyori.adventure.text.Component.text(name)) }
                null
            }
            .method("getLore") { _, instance, _ ->
                val item = instance as ItemStack
                val lore = item.itemMeta?.lore() ?: return@method LTArray()
                LTArray(lore.map { plainText(it) as Any? }.toMutableList())
            }
            .method("setLore") { _, instance, args ->
                val item = instance as ItemStack
                val lore = (args.getOrNull(0) as? LTArray)?.items?.map { net.kyori.adventure.text.Component.text(it?.toString() ?: "") }
                    ?: throw RuntimeError("setLore() expects an array of strings")
                item.itemMeta = item.itemMeta?.also { it.lore(lore) }
                null
            }
            .method("addLore") { _, instance, args ->
                val item = instance as ItemStack
                val line = args.getOrNull(0)?.toString() ?: ""
                val meta = item.itemMeta
                val lore = (meta?.lore() ?: mutableListOf()).toMutableList()
                lore.add(net.kyori.adventure.text.Component.text(line))
                item.itemMeta = meta?.also { it.lore(lore) }
                null
            }
            .method("removeLore") { _, instance, args ->
                val item = instance as ItemStack
                val index = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("removeLore() expects an index")
                val meta = item.itemMeta
                val lore = (meta?.lore() ?: mutableListOf()).toMutableList()
                if (index in lore.indices) lore.removeAt(index)
                item.itemMeta = meta?.also { it.lore(lore) }
                null
            }
            .method("addEnchantment") { _, instance, args ->
                val item = instance as ItemStack
                val enchantName = args.getOrNull(0)?.toString() ?: throw RuntimeError("addEnchantment() expects an enchantment name")
                val level = (args.getOrNull(1) as? Number)?.toInt() ?: 1
                val enchantment = enchantmentOf(enchantName) ?: throw RuntimeError("Unknown enchantment '$enchantName'")
                item.addUnsafeEnchantment(enchantment, level)
                null
            }
            .method("removeEnchantment") { _, instance, args ->
                val item = instance as ItemStack
                val enchantName = args.getOrNull(0)?.toString() ?: throw RuntimeError("removeEnchantment() expects an enchantment name")
                val enchantment = enchantmentOf(enchantName) ?: return@method null
                item.removeEnchantment(enchantment)
                null
            }
            .method("getEnchantments") { _, instance, _ ->
                val map = com.ltlang.runtime.LTMap()
                for ((enchantment, level) in (instance as ItemStack).enchantments) {
                    map.entries[enchantment.key.key.uppercase()] = level.toLong()
                }
                map
            }
            .method("hasEnchantment") { _, instance, args ->
                val enchantName = args.getOrNull(0)?.toString() ?: return@method false
                val enchantment = enchantmentOf(enchantName) ?: return@method false
                (instance as ItemStack).containsEnchantment(enchantment)
            }
            .method("setCustomModelData") { _, instance, args ->
                val item = instance as ItemStack
                val data = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setCustomModelData() expects a number")
                item.itemMeta = item.itemMeta?.also { it.setCustomModelData(data) }
                null
            }
            .method("getCustomModelData") { _, instance, _ ->
                val meta = (instance as ItemStack).itemMeta
                if (meta != null && meta.hasCustomModelData()) meta.customModelData.toLong() else null
            }
            .method("setUnbreakable") { _, instance, args ->
                val item = instance as ItemStack
                val value = (args.getOrNull(0) as? Boolean) ?: false
                item.itemMeta = item.itemMeta?.also { it.isUnbreakable = value }
                null
            }
            .method("isUnbreakable") { _, instance, _ -> (instance as ItemStack).itemMeta?.isUnbreakable ?: false }
            .method("setCustomTag") { _, instance, args ->
                val item = instance as ItemStack
                val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("setCustomTag() expects a key")
                val value = args.getOrNull(1)?.toString() ?: ""
                val meta = item.itemMeta ?: throw RuntimeError("Item has no metadata to tag")
                meta.persistentDataContainer.set(namespacedKey(plugin, key), PersistentDataType.STRING, value)
                item.itemMeta = meta
                null
            }
            .method("getCustomTag") { _, instance, args ->
                val key = args.getOrNull(0)?.toString() ?: return@method null
                (instance as ItemStack).itemMeta?.persistentDataContainer?.get(namespacedKey(plugin, key), PersistentDataType.STRING)
            }
            .method("hasCustomTag") { _, instance, args ->
                val key = args.getOrNull(0)?.toString() ?: return@method false
                (instance as ItemStack).itemMeta?.persistentDataContainer?.has(namespacedKey(plugin, key), PersistentDataType.STRING) ?: false
            }
            .method("removeCustomTag") { _, instance, args ->
                val item = instance as ItemStack
                val key = args.getOrNull(0)?.toString() ?: return@method null
                val meta = item.itemMeta ?: return@method null
                meta.persistentDataContainer.remove(namespacedKey(plugin, key))
                item.itemMeta = meta
                null
            }
            .method("isSimilar") { _, instance, args ->
                val other = itemArg(args, 0, "isSimilar")
                (instance as ItemStack).isSimilar(other)
            }
            .method("clone") { _, instance, _ -> WrappedObject("item", (instance as ItemStack).clone()) }
        r.registerType(type)
    }

    private fun plainText(component: net.kyori.adventure.text.Component): String =
        net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(component)

    @Suppress("DEPRECATION")
    private fun enchantmentOf(name: String): Enchantment? {
        val key = NamespacedKey.minecraft(name.lowercase())
        return runCatching { org.bukkit.Registry.ENCHANTMENT.get(key) }.getOrNull()
            ?: Enchantment.getByKey(key)
    }

    private fun namespacedKey(plugin: LTLangPlugin, key: String): NamespacedKey =
        NamespacedKey(plugin, key.lowercase().replace(Regex("[^a-z0-9._-]"), "_"))

    private fun itemArg(args: List<Any?>, index: Int, methodName: String): ItemStack = when (val value = args.getOrNull(index)) {
        is ItemStack -> value
        is WrappedObject -> value.handle as? ItemStack ?: throw RuntimeError("$methodName() expects an item")
        else -> throw RuntimeError("$methodName() expects an item")
    }
}
