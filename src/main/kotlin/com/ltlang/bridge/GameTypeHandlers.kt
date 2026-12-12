package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.util.Vector

/**
 * Registers the type handlers backing PlayerAPI, WorldAPI, BlockAPI,
 * InventoryAPI and EntityAPI: every instance method in the spec list
 * (player.getName(), world.setTime(time), block.setType(material), ...).
 */
object GameTypeHandlers {

    fun register(plugin: LTLangPlugin) {
        registerPlayerType(plugin)
        registerWorldType(plugin)
        registerBlockType(plugin)
        registerInventoryType(plugin)
        registerEntityType(plugin)
    }

    // ---- PlayerAPI ----

    private fun registerPlayerType(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        val type = TypeHandler("player")
            .property("name") { _, instance -> (instance as Player).name }
            .property("uuid") { _, instance -> (instance as Player).uniqueId.toString() }
            .property("isOnline") { _, instance -> (instance as Player).isOnline }
            .method("sendMessage") { _, instance, args ->
                val player = instance as Player
                val message = args.getOrNull(0)?.toString() ?: "null"
                GlobalFunctions.runOnMain(plugin) { if (player.isOnline) player.sendMessage(message) }
                null
            }
            .method("getName") { _, instance, _ -> (instance as Player).name }
            .method("getUUID") { _, instance, _ -> (instance as Player).uniqueId.toString() }
            .method("getHealth") { _, instance, _ -> (instance as Player).health }
            .method("setHealth") { _, instance, args ->
                val player = instance as Player
                val value = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("setHealth() expects a number")
                GlobalFunctions.runOnMain(plugin) { player.health = value.coerceIn(0.0, player.maxHealth) }
                null
            }
            .method("getMaxHealth") { _, instance, _ -> (instance as Player).maxHealth }
            .method("setMaxHealth") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("setMaxHealth() expects a number")
                GlobalFunctions.runOnMain(plugin) { (instance as Player).maxHealth = value }
                null
            }
            .method("getFoodLevel") { _, instance, _ -> (instance as Player).foodLevel.toLong() }
            .method("setFoodLevel") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setFoodLevel() expects a number")
                GlobalFunctions.runOnMain(plugin) { (instance as Player).foodLevel = value }
                null
            }
            .method("getLevel") { _, instance, _ -> (instance as Player).level.toLong() }
            .method("setLevel") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setLevel() expects a number")
                GlobalFunctions.runOnMain(plugin) { (instance as Player).level = value }
                null
            }
            .method("getExp") { _, instance, _ -> (instance as Player).exp.toDouble() }
            .method("setExp") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toFloat() ?: throw RuntimeError("setExp() expects a number")
                GlobalFunctions.runOnMain(plugin) { (instance as Player).exp = value.coerceIn(0f, 1f) }
                null
            }
            .method("getGameMode") { _, instance, _ -> (instance as Player).gameMode.name }
            .method("setGameMode") { _, instance, args ->
                val name = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("setGameMode() expects a mode name")
                val mode = runCatching { GameMode.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown game mode '$name'")
                GlobalFunctions.runOnMain(plugin) { (instance as Player).gameMode = mode }
                null
            }
            .method("getWorld") { _, instance, _ -> WrappedObject("world", (instance as Player).world) }
            .method("getLocation") { _, instance, _ -> WrappedObject("location", (instance as Player).location) }
            .method("teleport") { _, instance, args ->
                val player = instance as Player
                val location = GlobalFunctions.locationOf(args.getOrNull(0)) ?: throw RuntimeError("teleport() expects a location")
                GlobalFunctions.runOnMain(plugin) { player.teleport(location) }
                null
            }
            .method("getInventory") { _, instance, _ -> WrappedObject("inventory", (instance as Player).inventory) }
            .method("getItemInHand") { _, instance, _ ->
                val item = (instance as Player).inventory.itemInMainHand
                if (item.type == Material.AIR) null else WrappedObject("item", item)
            }
            .method("getPing") { _, instance, _ -> (instance as Player).ping.toLong() }
            .method("getAddress") { _, instance, _ -> (instance as Player).address?.address?.hostAddress }
            .method("isOnline") { _, instance, _ -> (instance as Player).isOnline }
            .method("isOp") { _, instance, _ -> (instance as Player).isOp }
            .method("isFlying") { _, instance, _ -> (instance as Player).isFlying }
            .method("setFlying") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: false
                GlobalFunctions.runOnMain(plugin) { (instance as Player).isFlying = value }
                null
            }
            .method("isSneaking") { _, instance, _ -> (instance as Player).isSneaking }
            .method("isSprinting") { _, instance, _ -> (instance as Player).isSprinting }
            .method("hasPermission") { _, instance, args ->
                (instance as Player).hasPermission(args.getOrNull(0)?.toString() ?: "")
            }
            .method("addPermission") { _, instance, args ->
                val player = instance as Player
                val perm = args.getOrNull(0)?.toString() ?: throw RuntimeError("addPermission() expects a permission")
                GlobalFunctions.runOnMain(plugin) {
                    player.addAttachment(plugin).setPermission(perm, true)
                }
                null
            }
            .method("removePermission") { _, instance, args ->
                val player = instance as Player
                val perm = args.getOrNull(0)?.toString() ?: throw RuntimeError("removePermission() expects a permission")
                GlobalFunctions.runOnMain(plugin) {
                    player.addAttachment(plugin).setPermission(perm, false)
                }
                null
            }
            .method("kick") { _, instance, args ->
                val player = instance as Player
                val reason = args.getOrNull(0)?.toString() ?: "Kicked"
                GlobalFunctions.runOnMain(plugin) { player.kick(net.kyori.adventure.text.Component.text(reason)) }
                null
            }
            .method("ban") { _, instance, args ->
                val player = instance as Player
                val reason = args.getOrNull(0)?.toString()
                GlobalFunctions.runOnMain(plugin) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "ban player.name " + (reason ?: "Banned").toString().replace("\n", " "))
                    player.kick(net.kyori.adventure.text.Component.text(reason ?: "Banned"))
                }
                null
            }
            .method("damage") { _, instance, args ->
                val player = instance as Player
                val amount = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("damage() expects a number")
                GlobalFunctions.runOnMain(plugin) { player.damage(amount) }
                null
            }
            .method("heal") { _, instance, args ->
                val player = instance as Player
                val amount = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("heal() expects a number")
                GlobalFunctions.runOnMain(plugin) { player.health = (player.health + amount).coerceIn(0.0, player.maxHealth) }
                null
            }
            .method("setVelocity") { _, instance, args ->
                val player = instance as Player
                val vec = vectorOf(args.getOrNull(0)) ?: throw RuntimeError("setVelocity() expects a vector")
                GlobalFunctions.runOnMain(plugin) { player.velocity = vec }
                null
            }
            .method("playSound") { _, instance, args ->
                val player = instance as Player
                val soundName = args.getOrNull(0)?.toString() ?: return@method null
                val sound = runCatching { org.bukkit.Sound.valueOf(soundName.uppercase()) }.getOrNull()
                GlobalFunctions.runOnMain(plugin) {
                    if (sound != null) player.playSound(player.location, sound, 1f, 1f)
                    else player.playSound(player.location, soundName.lowercase(), 1f, 1f)
                }
                null
            }
            .method("playEffect") { _, instance, args ->
                val player = instance as Player
                val effect = runCatching { org.bukkit.Effect.valueOf(args.getOrNull(0)?.toString()?.uppercase() ?: "") }.getOrNull()
                    ?: return@method null
                GlobalFunctions.runOnMain(plugin) { player.playEffect(player.location, effect, null) }
                null
            }
            .method("sendActionBar") { _, instance, args ->
                val player = instance as Player
                val message = args.getOrNull(0)?.toString() ?: ""
                GlobalFunctions.runOnMain(plugin) { player.sendActionBar(net.kyori.adventure.text.Component.text(message)) }
                null
            }
            .method("sendTitle") { _, instance, args ->
                val player = instance as Player
                val title = args.getOrNull(0)?.toString() ?: ""
                val subtitle = args.getOrNull(1)?.toString() ?: ""
                GlobalFunctions.runOnMain(plugin) {
                    player.showTitle(
                        net.kyori.adventure.title.Title.title(
                            net.kyori.adventure.text.Component.text(title),
                            net.kyori.adventure.text.Component.text(subtitle)
                        )
                    )
                }
                null
            }
            .method("setPlayerListName") { _, instance, args ->
                val player = instance as Player
                val name = args.getOrNull(0)?.toString() ?: ""
                GlobalFunctions.runOnMain(plugin) { player.setPlayerListName(name )}
                null
            }
            .method("setDisplayName") { _, instance, args ->
                val player = instance as Player
                val name = args.getOrNull(0)?.toString() ?: ""
                GlobalFunctions.runOnMain(plugin) { player.displayName(net.kyori.adventure.text.Component.text(name)) }
                null
            }
        r.registerType(type)
        r.registerTypeResolver { value -> if (value is Player) "player" else null }

        val locationType = TypeHandler("location")
            .property("x") { _, instance -> (instance as Location).x }
            .property("y") { _, instance -> (instance as Location).y }
            .property("z") { _, instance -> (instance as Location).z }
            .property("world") { _, instance -> WrappedObject("world", (instance as Location).world!!) }
        r.registerType(locationType)
    }

    // ---- WorldAPI ----

    private fun registerWorldType(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        val type = TypeHandler("world")
            .method("getName") { _, instance, _ -> (instance as World).name }
            .method("getTime") { _, instance, _ -> (instance as World).time }
            .method("setTime") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toLong() ?: throw RuntimeError("setTime() expects a number")
                GlobalFunctions.runOnMain(plugin) { (instance as World).time = value }
                null
            }
            .method("getWeather") { _, instance, _ ->
                val world = instance as World
                when {
                    world.isThundering -> "thunder"
                    world.hasStorm() -> "rain"
                    else -> "clear"
                }
            }
            .method("setWeather") { _, instance, args ->
                val world = instance as World
                val weather = args.getOrNull(0)?.toString()?.lowercase() ?: "clear"
                GlobalFunctions.runOnMain(plugin) {
                    when (weather) {
                        "rain", "storm" -> { world.setStorm(true); world.isThundering = false }
                        "thunder" -> { world.setStorm(true); world.isThundering = true }
                        else -> { world.setStorm(false); world.isThundering = false }
                    }
                }
                null
            }
            .method("getPlayers") { _, instance, _ -> LTArray((instance as World).players.toMutableList<Any?>()) }
            .method("getEntities") { _, instance, _ ->
                LTArray((instance as World).entities.map { WrappedObject("entity", it) as Any? }.toMutableList())
            }
            .method("getSpawnLocation") { _, instance, _ -> WrappedObject("location", (instance as World).spawnLocation) }
            .method("setSpawnLocation") { _, instance, args ->
                val world = instance as World
                val location = GlobalFunctions.locationOf(args.getOrNull(0)) ?: throw RuntimeError("setSpawnLocation() expects a location")
                GlobalFunctions.runOnMain(plugin) { world.spawnLocation = location }
                null
            }
            .method("getBlockAt") { _, instance, args ->
                val world = instance as World
                val x = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("getBlockAt() expects numbers")
                val y = (args.getOrNull(1) as? Number)?.toInt() ?: throw RuntimeError("getBlockAt() expects numbers")
                val z = (args.getOrNull(2) as? Number)?.toInt() ?: throw RuntimeError("getBlockAt() expects numbers")
                WrappedObject("block", world.getBlockAt(x, y, z))
            }
            .method("getHighestBlockAt") { _, instance, args ->
                val world = instance as World
                val x = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("getHighestBlockAt() expects numbers")
                val z = (args.getOrNull(1) as? Number)?.toInt() ?: throw RuntimeError("getHighestBlockAt() expects numbers")
                WrappedObject("block", world.getHighestBlockAt(x, z))
            }
            .method("createExplosion") { _, instance, args ->
                val world = instance as World
                val location = GlobalFunctions.locationOf(args.getOrNull(0)) ?: throw RuntimeError("createExplosion() expects a location")
                val power = (args.getOrNull(1) as? Number)?.toFloat() ?: 4f
                GlobalFunctions.runOnMain(plugin) { world.createExplosion(location, power) }
                null
            }
            .method("strikeLightning") { _, instance, args ->
                val world = instance as World
                val location = GlobalFunctions.locationOf(args.getOrNull(0)) ?: throw RuntimeError("strikeLightning() expects a location")
                GlobalFunctions.runOnMain(plugin) { world.strikeLightning(location) }
                null
            }
            .method("setGameRule") { _, instance, args ->
                val world = instance as World
                val ruleName = args.getOrNull(0)?.toString() ?: throw RuntimeError("setGameRule() expects a rule name")
                val valueText = args.getOrNull(1)?.toString() ?: throw RuntimeError("setGameRule() expects a value")
                val rule: org.bukkit.GameRule<Any> = org.bukkit.GameRule.getByName<Any>(ruleName) ?: throw RuntimeError("Unknown game rule '$ruleName'")
                GlobalFunctions.runOnMain(plugin) { setGameRuleValueFromString(world, rule, valueText) }
                null
            }
            .method("save") { _, instance, _ -> GlobalFunctions.runOnMain(plugin) { (instance as World).save() }; null }
            .method("setStorm") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: false
                GlobalFunctions.runOnMain(plugin) { (instance as World).setStorm(value) }
                null
            }
            .method("setThundering") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: false
                GlobalFunctions.runOnMain(plugin) { (instance as World).isThundering = value }
                null
            }
        r.registerType(type)
        r.registerTypeResolver { value -> if (value is World) "world" else null }
    }

    // ---- BlockAPI ----

    private fun registerBlockType(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        val type = TypeHandler("block")
            .method("getType") { _, instance, _ -> (instance as Block).type.name }
            .method("setType") { _, instance, args ->
                val block = instance as Block
                val name = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("setType() expects a material name")
                val material = runCatching { Material.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown material '$name'")
                GlobalFunctions.runOnMain(plugin) { block.type = material }
                null
            }
            .method("getLocation") { _, instance, _ -> WrappedObject("location", (instance as Block).location) }
            .method("getWorld") { _, instance, _ -> WrappedObject("world", (instance as Block).world) }
            .method("getX") { _, instance, _ -> (instance as Block).x.toLong() }
            .method("getY") { _, instance, _ -> (instance as Block).y.toLong() }
            .method("getZ") { _, instance, _ -> (instance as Block).z.toLong() }
            .method("getState") { _, instance, _ -> (instance as Block).state.toString() }
            .method("getLightLevel") { _, instance, _ -> (instance as Block).lightLevel.toLong() }
            .method("isSolid") { _, instance, _ -> (instance as Block).type.isSolid }
            .method("isLiquid") { _, instance, _ -> (instance as Block).isLiquid }
            .method("breakNaturally") { _, instance, _ ->
                val block = instance as Block
                var result = false
                GlobalFunctions.runOnMain(plugin) { result = block.breakNaturally() }
                result
            }
            .method("getDrops") { _, instance, _ ->
                LTArray((instance as Block).getDrops().map { WrappedObject("item", it) as Any? }.toMutableList())
            }
            .method("getRelative") { _, instance, args ->
                val block = instance as Block
                val direction = args.getOrNull(0)?.toString()?.uppercase() ?: "UP"
                val face = runCatching { org.bukkit.block.BlockFace.valueOf(direction) }.getOrDefault(org.bukkit.block.BlockFace.UP)
                WrappedObject("block", block.getRelative(face))
            }
        r.registerType(type)
    }

    // ---- InventoryAPI ----

    private fun registerInventoryType(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        val type = TypeHandler("inventory")
            .method("getSize") { _, instance, _ -> (instance as Inventory).size.toLong() }
            .method("getItem") { _, instance, args ->
                val slot = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("getItem() expects a slot number")
                val item = (instance as Inventory).getItem(slot)
                if (item == null || item.type == Material.AIR) null else WrappedObject("item", item)
            }
            .method("setItem") { _, instance, args ->
                val inventory = instance as Inventory
                val slot = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setItem() expects a slot number")
                val item = itemOf(args.getOrNull(1))
                GlobalFunctions.runOnMain(plugin) { inventory.setItem(slot, item) }
                null
            }
            .method("addItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemOf(args.getOrNull(0)) ?: throw RuntimeError("addItem() expects an item")
                GlobalFunctions.runOnMain(plugin) { inventory.addItem(item) }
                null
            }
            .method("removeItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = itemOf(args.getOrNull(0)) ?: throw RuntimeError("removeItem() expects an item")
                GlobalFunctions.runOnMain(plugin) { inventory.removeItem(item) }
                null
            }
            .method("clear") { _, instance, _ -> GlobalFunctions.runOnMain(plugin) { (instance as Inventory).clear() }; null }
            .method("contains") { _, instance, args ->
                val item = itemOf(args.getOrNull(0)) ?: return@method false
                (instance as Inventory).contains(item.type)
            }
            .method("firstEmpty") { _, instance, _ -> (instance as Inventory).firstEmpty().toLong() }
            .method("getContents") { _, instance, _ ->
                LTArray((instance as Inventory).contents.map { item ->
                    if (item == null || item.type == Material.AIR) null else WrappedObject("item", item) as Any?
                }.toMutableList())
            }
            .method("open") { _, instance, args ->
                val inventory = instance as Inventory
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("open() expects a player")
                GlobalFunctions.runOnMain(plugin) { player.openInventory(inventory) }
                null
            }
            .method("close") { _, instance, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("close() expects a player")
                GlobalFunctions.runOnMain(plugin) { player.closeInventory() }
                null
            }
        r.registerType(type)

        val itemType = TypeHandler("item")
            .property("type") { _, instance -> (instance as ItemStack).type.name }
            .property("amount") { _, instance -> (instance as ItemStack).amount.toLong() }
        r.registerType(itemType)
        r.registerTypeResolver { value -> if (value is ItemStack) "item" else null }
    }

    // ---- EntityAPI ----

    private fun registerEntityType(plugin: LTLangPlugin) {
        val r = LTLangRegistry
        val type = TypeHandler("entity")
            .method("getType") { _, instance, _ -> (instance as Entity).type.name }
            .method("getName") { _, instance, _ -> (instance as Entity).name }
            .method("getUUID") { _, instance, _ -> (instance as Entity).uniqueId.toString() }
            .method("getLocation") { _, instance, _ -> WrappedObject("location", (instance as Entity).location) }
            .method("getWorld") { _, instance, _ -> WrappedObject("world", (instance as Entity).world) }
            .method("getHealth") { _, instance, _ ->
                (instance as? org.bukkit.entity.LivingEntity)?.health
                    ?: throw RuntimeError("Entity is not a living entity")
            }
            .method("setHealth") { _, instance, args ->
                val living = instance as? org.bukkit.entity.LivingEntity ?: throw RuntimeError("Entity is not a living entity")
                val value = (args.getOrNull(0) as? Number)?.toDouble() ?: throw RuntimeError("setHealth() expects a number")
                GlobalFunctions.runOnMain(plugin) { living.health = value.coerceIn(0.0, living.maxHealth) }
                null
            }
            .method("getVelocity") { _, instance, _ ->
                val v = (instance as Entity).velocity
                val arr = LTArray(mutableListOf(v.x, v.y, v.z))
                arr
            }
            .method("setVelocity") { _, instance, args ->
                val entity = instance as Entity
                val vec = vectorOf(args.getOrNull(0)) ?: throw RuntimeError("setVelocity() expects a vector")
                GlobalFunctions.runOnMain(plugin) { entity.velocity = vec }
                null
            }
            .method("teleport") { _, instance, args ->
                val entity = instance as Entity
                val location = GlobalFunctions.locationOf(args.getOrNull(0)) ?: throw RuntimeError("teleport() expects a location")
                GlobalFunctions.runOnMain(plugin) { entity.teleport(location) }
                null
            }
            .method("remove") { _, instance, _ -> GlobalFunctions.runOnMain(plugin) { (instance as Entity).remove() }; null }
            .method("isDead") { _, instance, _ -> (instance as Entity).isDead }
            .method("isValid") { _, instance, _ -> (instance as Entity).isValid }
            .method("setCustomName") { _, instance, args ->
                val entity = instance as Entity
                val name = args.getOrNull(0)?.toString()
                GlobalFunctions.runOnMain(plugin) { entity.customName(if (name != null) net.kyori.adventure.text.Component.text(name) else null) }
                null
            }
            .method("setCustomNameVisible") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: false
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).isCustomNameVisible = value }
                null
            }
            .method("setGlowing") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: false
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).isGlowing = value }
                null
            }
            .method("setGravity") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: true
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).setGravity(value) }
                null
            }
        r.registerType(type)
        r.registerTypeResolver { value -> if (value is Entity && value !is Player) "entity" else null }
    }

    // ---- shared conversion helpers ----

    @Suppress("UNCHECKED_CAST")
    private fun setGameRuleValueFromString(world: World, rule: org.bukkit.GameRule<*>, valueText: String) {
        when (rule.type) {
            Boolean::class.javaObjectType -> world.setGameRule(rule as org.bukkit.GameRule<Boolean>, valueText.toBoolean())
            Integer::class.javaObjectType -> {
                val intValue = valueText.toIntOrNull() ?: throw RuntimeError("Game rule '${rule.name}' expects an integer value")
                world.setGameRule(rule as org.bukkit.GameRule<Integer>, intValue as Integer)
            }
            else -> throw RuntimeError("Unsupported game rule type for '${rule.name}'")
        }
    }

    private fun vectorOf(value: Any?): Vector? = when (value) {
        is Vector -> value
        is WrappedObject -> value.handle as? Vector
        is LTArray -> {
            val items = value.items
            if (items.size >= 3) {
                val x = (items[0] as? Number)?.toDouble() ?: return null
                val y = (items[1] as? Number)?.toDouble() ?: return null
                val z = (items[2] as? Number)?.toDouble() ?: return null
                Vector(x, y, z)
            } else null
        }
        else -> null
    }

    private fun itemOf(value: Any?): ItemStack? = when (value) {
        is ItemStack -> value
        is WrappedObject -> value.handle as? ItemStack
        is String -> runCatching { Material.valueOf(value.uppercase()) }.getOrNull()?.let { ItemStack(it) }
        else -> null
    }
}
