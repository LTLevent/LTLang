package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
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

object GameTypeHandlers {

    fun register(plugin: LTLangPlugin) {
        registerPlayerType(plugin)
        registerWorldType(plugin)
        registerBlockType(plugin)
        registerInventoryType(plugin)
        registerEntityType(plugin)
    }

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
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("teleport() expects a location")
                GlobalFunctions.runOnMain(plugin) { player.teleport(location) }
                null
            }
            .method("getInventory") { _, instance, _ -> WrappedObject("inventory", (instance as Player).inventory) }
            .method("openInventory") { _, instance, args ->
                val player = instance as Player
                val rawTarget = args.getOrNull(0)
                val inventory = (rawTarget as? WrappedObject)?.handle as? Inventory
                    ?: rawTarget as? Inventory
                    ?: throw RuntimeError("openInventory() expects an inventory")
                GlobalFunctions.runOnMain(plugin) { player.openInventory(inventory) }
                null
            }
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
                val vec = vector(args.getOrNull(0)) ?: throw RuntimeError("setVelocity() expects a vector")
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
            .method("getAllowFlight") { _, instance, _ -> (instance as Player).allowFlight }
            .method("setAllowFlight") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: false
                GlobalFunctions.runOnMain(plugin) { (instance as Player).allowFlight = value }
                null
            }
            .method("getExhaustion") { _, instance, _ -> (instance as Player).exhaustion.toDouble() }
            .method("setExhaustion") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toFloat() ?: 0f
                GlobalFunctions.runOnMain(plugin) { (instance as Player).exhaustion = value }
                null
            }
            .method("getSaturation") { _, instance, _ -> (instance as Player).saturation.toDouble() }
            .method("setSaturation") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toFloat() ?: 0f
                GlobalFunctions.runOnMain(plugin) { (instance as Player).saturation = value }
                null
            }
            .method("getRemainingAir") { _, instance, _ -> (instance as Player).remainingAir.toLong() }
            .method("setRemainingAir") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                GlobalFunctions.runOnMain(plugin) { (instance as Player).remainingAir = value }
                null
            }
            .method("addPotionEffect") { _, instance, args ->
                val player = instance as Player
                val typeName = args.getOrNull(0)?.toString()?.lowercase() ?: throw RuntimeError("addPotionEffect() expects a potion type name")
                val duration = (args.getOrNull(1) as? Number)?.toInt() ?: 200
                val amplifier = (args.getOrNull(2) as? Number)?.toInt() ?: 0
                val key = org.bukkit.NamespacedKey.minecraft(typeName)
                val potionType = org.bukkit.Registry.EFFECT.get(key) ?: throw RuntimeError("Unknown potion effect '$typeName'")
                GlobalFunctions.runOnMain(plugin) { player.addPotionEffect(org.bukkit.potion.PotionEffect(potionType, duration, amplifier)) }
                null
            }
            .method("removePotionEffect") { _, instance, args ->
                val player = instance as Player
                val typeName = args.getOrNull(0)?.toString()?.lowercase() ?: throw RuntimeError("removePotionEffect() expects a potion type name")
                val key = org.bukkit.NamespacedKey.minecraft(typeName)
                val potionType = org.bukkit.Registry.EFFECT.get(key) ?: throw RuntimeError("Unknown potion effect '$typeName'")
                GlobalFunctions.runOnMain(plugin) { player.removePotionEffect(potionType) }
                null
            }
            .method("hasPotionEffect") { _, instance, args ->
                val player = instance as Player
                val typeName = args.getOrNull(0)?.toString()?.lowercase() ?: return@method false
                val key = org.bukkit.NamespacedKey.minecraft(typeName)
                val potionType = org.bukkit.Registry.EFFECT.get(key) ?: return@method false
                player.hasPotionEffect(potionType)
            }
            .method("getTargetBlock") { _, instance, args ->
                val player = instance as Player
                val maxDistance = (args.getOrNull(0) as? Number)?.toInt() ?: 100
                WrappedObject("block", player.getTargetBlockExact(maxDistance) ?: player.getTargetBlock(null, maxDistance))
            }
            .method("closeInventory") { _, instance, _ -> GlobalFunctions.runOnMain(plugin) { (instance as Player).closeInventory() }; null }
            .method("isBlocking") { _, instance, _ -> (instance as Player).isBlocking }
            .method("getFireTicks") { _, instance, _ -> (instance as Player).fireTicks.toLong() }
            .method("setFireTicks") { _, instance, args ->
                val value = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                GlobalFunctions.runOnMain(plugin) { (instance as Player).fireTicks = value }
                null
            }
        r.registerType(type, Player::class.java)

        val locationType = TypeHandler("location")
            .property("x") { _, instance -> (instance as Location).x }
            .property("y") { _, instance -> (instance as Location).y }
            .property("z") { _, instance -> (instance as Location).z }
            .property("world") { _, instance -> WrappedObject("world", (instance as Location).world!!) }
            .property("yaw") { _, instance -> (instance as Location).yaw.toDouble() }
            .property("pitch") { _, instance -> (instance as Location).pitch.toDouble() }
            .property("blockX") { _, instance -> (instance as Location).blockX.toLong() }
            .property("blockY") { _, instance -> (instance as Location).blockY.toLong() }
            .property("blockZ") { _, instance -> (instance as Location).blockZ.toLong() }
            .method("getX") { _, instance, _ -> (instance as Location).x }
            .method("getY") { _, instance, _ -> (instance as Location).y }
            .method("getZ") { _, instance, _ -> (instance as Location).z }
            .method("getYaw") { _, instance, _ -> (instance as Location).yaw.toDouble() }
            .method("getPitch") { _, instance, _ -> (instance as Location).pitch.toDouble() }
            .method("getWorld") { _, instance, _ -> WrappedObject("world", (instance as Location).world!!) }
            .method("getBlock") { _, instance, _ -> WrappedObject("block", (instance as Location).block) }
            .method("setX") { _, instance, args -> (instance as Location).x = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0; null }
            .method("setY") { _, instance, args -> (instance as Location).y = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0; null }
            .method("setZ") { _, instance, args -> (instance as Location).z = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0; null }
            .method("setYaw") { _, instance, args -> (instance as Location).yaw = (args.getOrNull(0) as? Number)?.toFloat() ?: 0f; null }
            .method("setPitch") { _, instance, args -> (instance as Location).pitch = (args.getOrNull(0) as? Number)?.toFloat() ?: 0f; null }
            .method("add") { _, instance, args ->
                val loc = instance as Location
                val other = locationOrVector(args.getOrNull(0))
                WrappedObject("location", loc.clone().add(other.first, other.second, other.third))
            }
            .method("subtract") { _, instance, args ->
                val loc = instance as Location
                val other = locationOrVector(args.getOrNull(0))
                WrappedObject("location", loc.clone().subtract(other.first, other.second, other.third))
            }
            .method("multiply") { _, instance, args ->
                val loc = (instance as Location).clone()
                val factor = (args.getOrNull(0) as? Number)?.toDouble() ?: 1.0
                WrappedObject("location", Location(loc.world, loc.x * factor, loc.y * factor, loc.z * factor, loc.yaw, loc.pitch))
            }
            .method("distance") { _, instance, args ->
                val loc = instance as Location
                val other = (args.getOrNull(0) as? WrappedObject)?.handle as? Location
                    ?: throw RuntimeError("distance() expects a location")
                loc.distance(other)
            }
            .method("distanceSquared") { _, instance, args ->
                val loc = instance as Location
                val other = (args.getOrNull(0) as? WrappedObject)?.handle as? Location
                    ?: throw RuntimeError("distanceSquared() expects a location")
                loc.distanceSquared(other)
            }
            .method("clone") { _, instance, _ -> WrappedObject("location", (instance as Location).clone()) }
            .method("toVector") { _, instance, _ ->
                val v = (instance as Location).toVector()
                WrappedObject("vector", v)
            }
            .method("getDirection") { _, instance, _ -> WrappedObject("vector", (instance as Location).direction) }
            .method("setDirection") { _, instance, args ->
                val loc = instance as Location
                val vec = vector(args.getOrNull(0)) ?: throw RuntimeError("setDirection() expects a vector")
                loc.direction = vec
                null
            }
            .method("toString") { _, instance, _ ->
                val loc = instance as Location
                "Location(${loc.world?.name}, ${loc.x}, ${loc.y}, ${loc.z})"
            }
        r.registerType(locationType, Location::class.java)

        val vectorType = TypeHandler("vector")
            .property("x") { _, instance -> (instance as Vector).x }
            .property("y") { _, instance -> (instance as Vector).y }
            .property("z") { _, instance -> (instance as Vector).z }
            .method("getX") { _, instance, _ -> (instance as Vector).x }
            .method("getY") { _, instance, _ -> (instance as Vector).y }
            .method("getZ") { _, instance, _ -> (instance as Vector).z }
            .method("setX") { _, instance, args -> (instance as Vector).setX((args.getOrNull(0) as? Number)?.toDouble() ?: 0.0); null }
            .method("setY") { _, instance, args -> (instance as Vector).setY((args.getOrNull(0) as? Number)?.toDouble() ?: 0.0); null }
            .method("setZ") { _, instance, args -> (instance as Vector).setZ((args.getOrNull(0) as? Number)?.toDouble() ?: 0.0); null }
            .method("add") { _, instance, args ->
                val vec = (instance as Vector).clone()
                val other = vector(args.getOrNull(0)) ?: throw RuntimeError("add() expects a vector")
                WrappedObject("vector", vec.add(other))
            }
            .method("subtract") { _, instance, args ->
                val vec = (instance as Vector).clone()
                val other = vector(args.getOrNull(0)) ?: throw RuntimeError("subtract() expects a vector")
                WrappedObject("vector", vec.subtract(other))
            }
            .method("multiply") { _, instance, args ->
                val vec = (instance as Vector).clone()
                val factor = (args.getOrNull(0) as? Number)?.toDouble() ?: 1.0
                WrappedObject("vector", vec.multiply(factor))
            }
            .method("dot") { _, instance, args ->
                val vec = instance as Vector
                val other = vector(args.getOrNull(0)) ?: throw RuntimeError("dot() expects a vector")
                vec.dot(other)
            }
            .method("crossProduct") { _, instance, args ->
                val vec = (instance as Vector).clone()
                val other = vector(args.getOrNull(0)) ?: throw RuntimeError("crossProduct() expects a vector")
                WrappedObject("vector", vec.crossProduct(other))
            }
            .method("length") { _, instance, _ -> (instance as Vector).length() }
            .method("lengthSquared") { _, instance, _ -> (instance as Vector).lengthSquared() }
            .method("distance") { _, instance, args ->
                val vec = instance as Vector
                val other = vector(args.getOrNull(0)) ?: throw RuntimeError("distance() expects a vector")
                vec.distance(other)
            }
            .method("normalize") { _, instance, _ -> WrappedObject("vector", (instance as Vector).clone().normalize()) }
            .method("toArray") { _, instance, _ ->
                val vec = instance as Vector
                LTArray(mutableListOf(vec.x, vec.y, vec.z))
            }
            .method("toLocation") { _, instance, args ->
                val vec = instance as Vector
                val world = (args.getOrNull(0) as? WrappedObject)?.handle as? World
                WrappedObject("location", Location(world, vec.x, vec.y, vec.z))
            }
            .method("clone") { _, instance, _ -> WrappedObject("vector", (instance as Vector).clone()) }
            .method("toString") { _, instance, _ ->
                val vec = instance as Vector
                "Vector(${vec.x}, ${vec.y}, ${vec.z})"
            }
        r.registerType(vectorType, Vector::class.java)
    }

    private fun locationOrVector(value: Any?): Triple<Double, Double, Double> = when (val resolved = (value as? WrappedObject)?.handle ?: value) {
        is Location -> Triple(resolved.x, resolved.y, resolved.z)
        is Vector -> Triple(resolved.x, resolved.y, resolved.z)
        is LTArray -> {
            val items = resolved.items
            Triple(
                (items.getOrNull(0) as? Number)?.toDouble() ?: 0.0,
                (items.getOrNull(1) as? Number)?.toDouble() ?: 0.0,
                (items.getOrNull(2) as? Number)?.toDouble() ?: 0.0
            )
        }
        else -> throw RuntimeError("Expected a location or vector")
    }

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
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("setSpawnLocation() expects a location")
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
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("createExplosion() expects a location")
                val power = (args.getOrNull(1) as? Number)?.toFloat() ?: 4f
                GlobalFunctions.runOnMain(plugin) { world.createExplosion(location, power) }
                null
            }
            .method("strikeLightning") { _, instance, args ->
                val world = instance as World
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("strikeLightning() expects a location")
                GlobalFunctions.runOnMain(plugin) { world.strikeLightning(location) }
                null
            }
            .method("setGameRule") { _, instance, args ->
                val world = instance as World
                val ruleName = args.getOrNull(0)?.toString() ?: throw RuntimeError("setGameRule() expects a rule name")
                val valueText = args.getOrNull(1)?.toString() ?: throw RuntimeError("setGameRule() expects a value")
                val rule = org.bukkit.GameRule.getByName(ruleName) ?: throw RuntimeError("Unknown game rule '$ruleName'")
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
            .method("getDifficulty") { _, instance, _ -> (instance as World).difficulty.name }
            .method("setDifficulty") { _, instance, args ->
                val value = args.getOrNull(0)?.toString()?.uppercase() ?: "NORMAL"
                val difficulty = runCatching { org.bukkit.Difficulty.valueOf(value) }.getOrDefault(org.bukkit.Difficulty.NORMAL)
                GlobalFunctions.runOnMain(plugin) { (instance as World).difficulty = difficulty }
                null
            }
            .method("dropItem") { _, instance, args ->
                val world = instance as World
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("dropItem() expects a location")
                val item = item(args.getOrNull(1)) ?: throw RuntimeError("dropItem() expects an item")
                var dropped: org.bukkit.entity.Item? = null
                GlobalFunctions.runOnMain(plugin) { dropped = world.dropItem(location, item) }
                dropped?.let { WrappedObject("entity", it) }
            }
            .method("spawnEntity") { _, instance, args ->
                val world = instance as World
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("spawnEntity() expects a location")
                val typeName = args.getOrNull(1)?.toString()?.uppercase() ?: throw RuntimeError("spawnEntity() expects an entity type")
                val entityType = runCatching { org.bukkit.entity.EntityType.valueOf(typeName) }.getOrNull()
                    ?: throw RuntimeError("Unknown entity type '$typeName'")
                var spawned: Entity? = null
                GlobalFunctions.runOnMain(plugin) { spawned = world.spawnEntity(location, entityType) }
                spawned?.let { WrappedObject("entity", it) }
            }
            .method("isChunkLoaded") { _, instance, args ->
                val world = instance as World
                val x = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("isChunkLoaded() expects chunk coordinates")
                val z = (args.getOrNull(1) as? Number)?.toInt() ?: throw RuntimeError("isChunkLoaded() expects chunk coordinates")
                world.isChunkLoaded(x, z)
            }
            .method("loadChunk") { _, instance, args ->
                val world = instance as World
                val x = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("loadChunk() expects chunk coordinates")
                val z = (args.getOrNull(1) as? Number)?.toInt() ?: throw RuntimeError("loadChunk() expects chunk coordinates")
                GlobalFunctions.runOnMain(plugin) { world.loadChunk(x, z) }
                null
            }
            .method("getEnvironment") { _, instance, _ -> (instance as World).environment.name }
            .method("getSeed") { _, instance, _ -> (instance as World).seed }
        r.registerType(type, World::class.java)
    }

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
            .method("getBiome") { _, instance, _ -> (instance as Block).biome.key.toString() }
            .method("isPassable") { _, instance, _ -> (instance as Block).isPassable }
            .method("isEmpty") { _, instance, _ -> (instance as Block).isEmpty }
            .method("getTemperature") { _, instance, _ -> (instance as Block).temperature }
            .method("getHumidity") { _, instance, _ -> (instance as Block).humidity }
            .method("getBlockPower") { _, instance, _ -> (instance as Block).getBlockPower().toLong() }
            .method("isBlockPowered") { _, instance, _ -> (instance as Block).isBlockPowered }
            .method("isBlockIndirectlyPowered") { _, instance, _ -> (instance as Block).isBlockIndirectlyPowered }
            .method("setData") { _, instance, args ->
                val block = instance as Block
                val dataString = args.getOrNull(0)?.toString() ?: throw RuntimeError("setData() expects block-data text")
                GlobalFunctions.runOnMain(plugin) {
                    block.blockData = Bukkit.createBlockData("${block.type.key}${if (dataString.startsWith("[")) dataString else "[$dataString]"}")
                }
                null
            }
            .method("getData") { _, instance, _ -> (instance as Block).blockData.asString }
        r.registerType(type, Block::class.java)
    }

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
                val item = item(args.getOrNull(1))
                GlobalFunctions.runOnMain(plugin) { inventory.setItem(slot, item) }
                null
            }
            .method("addItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = item(args.getOrNull(0)) ?: throw RuntimeError("addItem() expects an item")
                GlobalFunctions.runOnMain(plugin) { inventory.addItem(item) }
                null
            }
            .method("removeItem") { _, instance, args ->
                val inventory = instance as Inventory
                val item = item(args.getOrNull(0)) ?: throw RuntimeError("removeItem() expects an item")
                GlobalFunctions.runOnMain(plugin) { inventory.removeItem(item) }
                null
            }
            .method("clear") { _, instance, _ -> GlobalFunctions.runOnMain(plugin) { (instance as Inventory).clear() }; null }
            .method("contains") { _, instance, args ->
                val item = item(args.getOrNull(0)) ?: return@method false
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
            .method("isEmpty") { _, instance, _ -> (instance as Inventory).isEmpty }
            .method("getViewers") { _, instance, _ ->
                LTArray((instance as Inventory).viewers.map { it as Any? }.toMutableList())
            }
            .method("getMaxStackSize") { _, instance, _ -> (instance as Inventory).maxStackSize.toLong() }
            .method("remove") { _, instance, args ->
                val inventory = instance as Inventory
                val slot = (args.getOrNull(0) as? Number)?.toInt()
                if (slot != null) {
                    GlobalFunctions.runOnMain(plugin) { inventory.clear(slot) }
                } else {
                    val item = item(args.getOrNull(0)) ?: throw RuntimeError("remove() expects a slot number or an item")
                    GlobalFunctions.runOnMain(plugin) { inventory.remove(item) }
                }
                null
            }
            .method("all") { _, instance, args ->
                val item = item(args.getOrNull(0)) ?: throw RuntimeError("all() expects an item")
                val matches = (instance as Inventory).all(item.type)
                LTMap(LinkedHashMap(matches.mapKeys { it.key.toLong() as Any }.mapValues { WrappedObject("item", it.value) as Any? }))
            }
        r.registerType(type, Inventory::class.java)

        val itemType = TypeHandler("item")
            .property("type") { _, instance -> (instance as ItemStack).type.name }
            .property("amount") { _, instance -> (instance as ItemStack).amount.toLong() }
            .method("getType") { _, instance, _ -> (instance as ItemStack).type.name }
            .method("setType") { _, instance, args ->
                val item = instance as ItemStack
                val name = args.getOrNull(0)?.toString()?.uppercase() ?: throw RuntimeError("setType() expects a material name")
                item.type = runCatching { Material.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown material '$name'")
                null
            }
            .method("getAmount") { _, instance, _ -> (instance as ItemStack).amount.toLong() }
            .method("setAmount") { _, instance, args ->
                val item = instance as ItemStack
                item.amount = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setAmount() expects a number")
                null
            }
            .method("getMaxStackSize") { _, instance, _ -> (instance as ItemStack).maxStackSize.toLong() }
            .method("getDisplayName") { _, instance, _ ->
                val meta = (instance as ItemStack).itemMeta
                if (meta != null && meta.hasDisplayName()) net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(meta.displayName()!!) else null
            }
            .method("setDisplayName") { _, instance, args ->
                val item = instance as ItemStack
                val meta = item.itemMeta ?: throw RuntimeError("This item has no metadata")
                val name = args.getOrNull(0)?.toString()
                meta.displayName(if (name != null) net.kyori.adventure.text.Component.text(name) else null)
                item.itemMeta = meta
                null
            }
            .method("getLore") { _, instance, _ ->
                val meta = (instance as ItemStack).itemMeta
                val lore = meta?.lore()
                if (lore == null) LTArray(mutableListOf())
                else LTArray(lore.map { net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(it) as Any? }.toMutableList())
            }
            .method("setLore") { _, instance, args ->
                val item = instance as ItemStack
                val meta = item.itemMeta ?: throw RuntimeError("This item has no metadata")
                val lines = (args.getOrNull(0) as? LTArray)?.items?.map { net.kyori.adventure.text.Component.text(it.toString()) }
                meta.lore(lines)
                item.itemMeta = meta
                null
            }
            .method("addEnchant") { _, instance, args ->
                val item = instance as ItemStack
                val enchantName = args.getOrNull(0)?.toString()?.lowercase() ?: throw RuntimeError("addEnchant() expects an enchantment name")
                val level = (args.getOrNull(1) as? Number)?.toInt() ?: 1
                val key = org.bukkit.NamespacedKey.minecraft(enchantName)
                val enchant = org.bukkit.Registry.ENCHANTMENT.get(key) ?: throw RuntimeError("Unknown enchantment '$enchantName'")
                item.addUnsafeEnchantment(enchant, level)
                null
            }
            .method("removeEnchant") { _, instance, args ->
                val item = instance as ItemStack
                val enchantName = args.getOrNull(0)?.toString()?.lowercase() ?: throw RuntimeError("removeEnchant() expects an enchantment name")
                val key = org.bukkit.NamespacedKey.minecraft(enchantName)
                val enchant = org.bukkit.Registry.ENCHANTMENT.get(key) ?: throw RuntimeError("Unknown enchantment '$enchantName'")
                item.removeEnchantment(enchant)
                null
            }
            .method("hasEnchant") { _, instance, args ->
                val item = instance as ItemStack
                val enchantName = args.getOrNull(0)?.toString()?.lowercase() ?: throw RuntimeError("hasEnchant() expects an enchantment name")
                val key = org.bukkit.NamespacedKey.minecraft(enchantName)
                val enchant = org.bukkit.Registry.ENCHANTMENT.get(key) ?: return@method false
                item.containsEnchantment(enchant)
            }
            .method("getDurability") { _, instance, _ ->
                val meta = (instance as ItemStack).itemMeta
                (meta as? org.bukkit.inventory.meta.Damageable)?.damage?.toLong() ?: 0L
            }
            .method("setDurability") { _, instance, args ->
                val item = instance as ItemStack
                val meta = item.itemMeta as? org.bukkit.inventory.meta.Damageable ?: throw RuntimeError("This item has no durability")
                meta.damage = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                item.itemMeta = meta as org.bukkit.inventory.meta.ItemMeta
                null
            }
            .method("isSimilar") { _, instance, args ->
                val item = instance as ItemStack
                val other = item(args.getOrNull(0)) ?: return@method false
                item.isSimilar(other)
            }
            .method("clone") { _, instance, _ -> WrappedObject("item", (instance as ItemStack).clone()) }
            .method("addUnbreakable") { _, instance, args ->
                val item = instance as ItemStack
                val meta = item.itemMeta ?: throw RuntimeError("This item has no metadata")
                meta.isUnbreakable = (args.getOrNull(0) as? Boolean) ?: true
                item.itemMeta = meta
                null
            }
            .method("toString") { _, instance, _ ->
                val item = instance as ItemStack
                "ItemStack(${item.type.name} x${item.amount})"
            }
        r.registerType(itemType, ItemStack::class.java)
    }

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
                val vec = vector(args.getOrNull(0)) ?: throw RuntimeError("setVelocity() expects a vector")
                GlobalFunctions.runOnMain(plugin) { entity.velocity = vec }
                null
            }
            .method("teleport") { _, instance, args ->
                val entity = instance as Entity
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("teleport() expects a location")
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
            .method("getFireTicks") { _, instance, _ -> (instance as Entity).fireTicks.toLong() }
            .method("setFireTicks") { _, instance, args ->
                val ticks = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).fireTicks = ticks }
                null
            }
            .method("isOnGround") { _, instance, _ -> (instance as Entity).isOnGround }
            .method("isInWater") { _, instance, _ -> (instance as Entity).location.block.isLiquid }
            .method("getPassengers") { _, instance, _ ->
                LTArray((instance as Entity).passengers.map { WrappedObject("entity", it) as Any? }.toMutableList())
            }
            .method("addPassenger") { _, instance, args ->
                val entity = instance as Entity
                val passenger = (args.getOrNull(0) as? WrappedObject)?.handle as? Entity ?: throw RuntimeError("addPassenger() expects an entity")
                var result = false
                GlobalFunctions.runOnMain(plugin) { result = entity.addPassenger(passenger) }
                result
            }
            .method("removePassenger") { _, instance, args ->
                val entity = instance as Entity
                val passenger = (args.getOrNull(0) as? WrappedObject)?.handle as? Entity ?: throw RuntimeError("removePassenger() expects an entity")
                var result = false
                GlobalFunctions.runOnMain(plugin) { result = entity.removePassenger(passenger) }
                result
            }
            .method("getVehicle") { _, instance, _ ->
                val vehicle = (instance as Entity).vehicle
                if (vehicle == null) null else WrappedObject("entity", vehicle)
            }
            .method("leaveVehicle") { _, instance, _ ->
                var result = false
                GlobalFunctions.runOnMain(plugin) { result = (instance as Entity).leaveVehicle() }
                result
            }
            .method("isSneaking") { _, instance, _ -> (instance as? org.bukkit.entity.LivingEntity)?.isSneaking ?: false }
            .method("setSneaking") { _, instance, args ->
                val living = instance as? org.bukkit.entity.LivingEntity ?: throw RuntimeError("Entity is not a living entity")
                GlobalFunctions.runOnMain(plugin) { living.isSneaking = (args.getOrNull(0) as? Boolean) ?: false }
                null
            }
            .method("getEquipment") { _, instance, args ->
                val living = instance as? org.bukkit.entity.LivingEntity ?: throw RuntimeError("Entity is not a living entity")
                val slot = args.getOrNull(0)?.toString()?.uppercase() ?: "HAND"
                val equipment = living.equipment ?: return@method null
                val item = when (slot) {
                    "HAND", "MAINHAND" -> equipment.itemInMainHand
                    "OFFHAND" -> equipment.itemInOffHand
                    "HELMET" -> equipment.helmet
                    "CHESTPLATE" -> equipment.chestplate
                    "LEGGINGS" -> equipment.leggings
                    "BOOTS" -> equipment.boots
                    else -> null
                }
                if (item == null || item.type == Material.AIR) null else WrappedObject("item", item)
            }
            .method("setEquipment") { _, instance, args ->
                val living = instance as? org.bukkit.entity.LivingEntity ?: throw RuntimeError("Entity is not a living entity")
                val slot = args.getOrNull(0)?.toString()?.uppercase() ?: "HAND"
                val item = item(args.getOrNull(1))
                val equipment = living.equipment ?: throw RuntimeError("This entity has no equipment slots")
                GlobalFunctions.runOnMain(plugin) {
                    when (slot) {
                        "HAND", "MAINHAND" -> equipment.setItemInMainHand(item)
                        "OFFHAND" -> equipment.setItemInOffHand(item)
                        "HELMET" -> equipment.helmet = item
                        "CHESTPLATE" -> equipment.chestplate = item
                        "LEGGINGS" -> equipment.leggings = item
                        "BOOTS" -> equipment.boots = item
                    }
                }
                null
            }
        r.registerType(type, Entity::class.java)
    }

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

    private fun vector(value: Any?): Vector? = when (value) {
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

    private fun item(value: Any?): ItemStack? = when (value) {
        is ItemStack -> value
        is WrappedObject -> value.handle as? ItemStack
        is String -> runCatching { Material.valueOf(value.uppercase()) }.getOrNull()?.let { ItemStack(it) }
        else -> null
    }
}
