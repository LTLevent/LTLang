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
        r.registerGlobalFunction("itemFromBase64") { _, args ->
            val encoded = args.getOrNull(0)?.toString() ?: throw RuntimeError("itemFromBase64() expects a base64 string")
            val bytes = try {
                java.util.Base64.getDecoder().decode(encoded)
            } catch (_: IllegalArgumentException) {
                throw RuntimeError("itemFromBase64() received invalid Base64 data")
            }
            val item = org.bukkit.util.io.BukkitObjectInputStream(java.io.ByteArrayInputStream(bytes)).use { it.readObject() as ItemStack }
            WrappedObject("item", item)
        }
        r.registerGlobalFunction("isValidMaterial") { _, args ->
            val name = args.getOrNull(0)?.toString()?.uppercase() ?: return@registerGlobalFunction false
            Material.getMaterial(name) != null
        }
    }

    private fun buildItem(args: List<Any?>): WrappedObject {
        val materialName = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("item() expects a material name")
        val material = Material.getMaterial(materialName) ?: throw RuntimeError("Unknown material '$materialName'")
        val amount = (args.getOrNull(1) as? Number)?.toInt() ?: 1
        return WrappedObject("item", ItemStack(material, amount))
    }

    private fun registerItemType(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("item")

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
                val enchantment = enchantment(enchantName) ?: throw RuntimeError("Unknown enchantment '$enchantName'")
                item.addUnsafeEnchantment(enchantment, level)
                null
            }
            .method("removeEnchantment") { _, instance, args ->
                val item = instance as ItemStack
                val enchantName = args.getOrNull(0)?.toString() ?: throw RuntimeError("removeEnchantment() expects an enchantment name")
                val enchantment = enchantment(enchantName) ?: return@method null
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
                val enchantment = enchantment(enchantName) ?: return@method false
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
            .method("addItemFlag") { _, instance, args ->
                val item = instance as ItemStack
                val name = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("addItemFlag() expects a flag name")
                val flag = runCatching { org.bukkit.inventory.ItemFlag.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown item flag '$name'")
                item.itemMeta = item.itemMeta?.also { it.addItemFlags(flag) }
                null
            }
            .method("isEmpty") { _, instance, _ -> (instance as ItemStack).type.isAir || instance.amount <= 0 }
            .method("maxStackSize") { _, instance, _ -> (instance as ItemStack).maxStackSize.toLong() }
            .method("removeItemFlag") { _, instance, args ->
                val item = instance as ItemStack
                val name = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("removeItemFlag() expects a flag name")
                val flag = runCatching { org.bukkit.inventory.ItemFlag.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown item flag '$name'")
                item.itemMeta = item.itemMeta?.also { it.removeItemFlags(flag) }
                null
            }
            .method("hasItemFlag") { _, instance, args ->
                val name = args.getOrNull(0)?.toString()?.uppercase() ?: return@method false
                val flag = runCatching { org.bukkit.inventory.ItemFlag.valueOf(name) }.getOrNull() ?: return@method false
                (instance as ItemStack).itemMeta?.hasItemFlag(flag) ?: false
            }
            .method("hasLore") { _, instance, _ -> (instance as ItemStack).itemMeta?.hasLore() ?: false }
            .method("getEnchantmentLevel") { _, instance, args ->
                val enchantName = args.getOrNull(0)?.toString() ?: throw RuntimeError("getEnchantmentLevel() expects an enchantment name")
                val enchantment = enchantment(enchantName) ?: throw RuntimeError("Unknown enchantment '$enchantName'")
                (instance as ItemStack).getEnchantmentLevel(enchantment).toLong()
            }
            .method("getDurability") { _, instance, _ ->
                val item = instance as ItemStack
                val meta = item.itemMeta as? org.bukkit.inventory.meta.Damageable
                meta?.damage?.toLong() ?: 0L
            }
            .method("setDurability") { _, instance, args ->
                val item = instance as ItemStack
                val damage = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setDurability() expects a damage value")
                item.itemMeta = (item.itemMeta as? org.bukkit.inventory.meta.Damageable)?.also { it.damage = damage }
                null
            }
            .method("getMaxDurability") { _, instance, _ -> (instance as ItemStack).type.maxDurability.toLong() }
            .method("repair") { _, instance, _ ->
                val item = instance as ItemStack
                item.itemMeta = (item.itemMeta as? org.bukkit.inventory.meta.Damageable)?.also { it.damage = 0 }
                null
            }
            .method("isDamaged") { _, instance, _ ->
                val item = instance as ItemStack
                val meta = item.itemMeta as? org.bukkit.inventory.meta.Damageable
                (meta?.damage ?: 0) > 0
            }
            .method("getItemFlags") { _, instance, _ ->
                LTArray((instance as ItemStack).itemMeta?.itemFlags?.map { it.name as Any? }?.toMutableList() ?: mutableListOf())
            }
            .method("toBase64") { _, instance, _ ->
                val item = instance as ItemStack
                val out = java.io.ByteArrayOutputStream()
                org.bukkit.util.io.BukkitObjectOutputStream(out).use { it.writeObject(item) }
                java.util.Base64.getEncoder().encodeToString(out.toByteArray())
            }
            .method("giveTo") { _, instance, args ->
                val item = instance as ItemStack
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("giveTo() expects a player")
                GlobalFunctions.runOnMain(plugin) { player.inventory.addItem(item.clone()) }
                null
            }
        r.registerType(type)
    }

    private fun plainText(component: net.kyori.adventure.text.Component): String =
        net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(component)

    @Suppress("DEPRECATION")
    private fun enchantment(name: String): Enchantment? {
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
