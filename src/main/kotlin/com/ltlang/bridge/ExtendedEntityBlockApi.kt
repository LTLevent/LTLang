package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.block.Block
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.persistence.PersistentDataType
import org.bukkit.util.Vector

object ExtendedEntityBlockApi {

    fun register(plugin: LTLangPlugin) {
        registerEntityExtensions(plugin)
        registerBlockExtensions(plugin)
    }

    private fun registerEntityExtensions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("entity")
            .method("setAI") { _, instance, args ->
                val living = instance as? LivingEntity ?: throw RuntimeError("Entity is not a living entity")
                val value = (args.getOrNull(0) as? Boolean) ?: true
                GlobalFunctions.runOnMain(plugin) { living.setAI(value) }
                null
            }
            .method("hasAI") { _, instance, _ -> (instance as? LivingEntity)?.hasAI() ?: false }
            .method("setSilent") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: false
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).isSilent = value }
                null
            }
            .method("isSilent") { _, instance, _ -> (instance as Entity).isSilent }
            .method("setInvulnerable") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: false
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).isInvulnerable = value }
                null
            }
            .method("isInvulnerable") { _, instance, _ -> (instance as Entity).isInvulnerable }
            .method("setFireTicks") { _, instance, args ->
                val ticks = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).fireTicks = ticks }
                null
            }
            .method("getFireTicks") { _, instance, _ -> (instance as Entity).fireTicks.toLong() }
            .method("setPersistent") { _, instance, args ->
                val value = (args.getOrNull(0) as? Boolean) ?: true
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).isPersistent = value }
                null
            }
            .method("isPersistent") { _, instance, _ -> (instance as Entity).isPersistent }
            .method("getNearbyEntities") { _, instance, args ->
                val entity = instance as Entity
                val x = (args.getOrNull(0) as? Number)?.toDouble() ?: 5.0
                val y = (args.getOrNull(1) as? Number)?.toDouble() ?: 5.0
                val z = (args.getOrNull(2) as? Number)?.toDouble() ?: 5.0
                LTArray(entity.getNearbyEntities(x, y, z).map { WrappedObject("entity", it) as Any? }.toMutableList())
            }
            .method("getPassengers") { _, instance, _ ->
                LTArray((instance as Entity).passengers.map { WrappedObject("entity", it) as Any? }.toMutableList())
            }
            .method("addPassenger") { _, instance, args ->
                val entity = instance as Entity
                val passenger = entityArg(args, 0, "addPassenger")
                var result = false
                GlobalFunctions.runOnMain(plugin) { result = entity.addPassenger(passenger) }
                result
            }
            .method("removePassenger") { _, instance, args ->
                val entity = instance as Entity
                val passenger = entityArg(args, 0, "removePassenger")
                var result = false
                GlobalFunctions.runOnMain(plugin) { result = entity.removePassenger(passenger) }
                result
            }
            .method("eject") { _, instance, _ ->
                var result = false
                GlobalFunctions.runOnMain(plugin) { result = (instance as Entity).eject() }
                result
            }
            .method("setCustomTag") { _, instance, args ->
                val entity = instance as Entity
                val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("setCustomTag() expects a key")
                val value = args.getOrNull(1)?.toString() ?: ""
                GlobalFunctions.runOnMain(plugin) {
                    entity.persistentDataContainer.set(namespacedKey(plugin, key), PersistentDataType.STRING, value)
                }
                null
            }
            .method("getCustomTag") { _, instance, args ->
                val key = args.getOrNull(0)?.toString() ?: return@method null
                (instance as Entity).persistentDataContainer.get(namespacedKey(plugin, key), PersistentDataType.STRING)
            }
            .method("hasCustomTag") { _, instance, args ->
                val key = args.getOrNull(0)?.toString() ?: return@method false
                (instance as Entity).persistentDataContainer.has(namespacedKey(plugin, key), PersistentDataType.STRING)
            }
            .method("removeCustomTag") { _, instance, args ->
                val entity = instance as Entity
                val key = args.getOrNull(0)?.toString() ?: return@method null
                GlobalFunctions.runOnMain(plugin) { entity.persistentDataContainer.remove(namespacedKey(plugin, key)) }
                null
            }
            .method("addVelocity") { _, instance, args ->
                val entity = instance as Entity
                val add = velocityArgs(args, 0, "addVelocity")
                GlobalFunctions.runOnMain(plugin) { entity.velocity = entity.velocity.clone().add(add) }
                null
            }
            .method("launch") { _, instance, args ->
                val entity = instance as Entity
                val usesVector = args.getOrNull(0).let { it is WrappedObject && it.handle is Vector } || args.getOrNull(0) is Vector
                val direction: Vector
                val power: Double
                if (usesVector) {
                    direction = velocityArgs(args, 0, "launch")
                    power = (args.getOrNull(1) as? Number)?.toDouble() ?: 1.0
                } else {
                    direction = velocityArgs(args, 0, "launch")
                    power = (args.getOrNull(3) as? Number)?.toDouble() ?: 1.0
                }
                val normalized = if (direction.lengthSquared() == 0.0) Vector(0.0, 1.0, 0.0) else direction.clone().normalize()
                GlobalFunctions.runOnMain(plugin) { entity.velocity = normalized.multiply(power) }
                null
            }
            .method("knockback") { _, instance, args ->
                val entity = instance as Entity
                val source = GlobalFunctions.locationFromValue(args.getOrNull(0))
                    ?: throw RuntimeError("knockback() expects a location or entity as the source")
                val horizontal = (args.getOrNull(1) as? Number)?.toDouble() ?: 0.5
                val vertical = (args.getOrNull(2) as? Number)?.toDouble() ?: 0.5
                GlobalFunctions.runOnMain(plugin) {
                    val loc = entity.location
                    val dx = loc.x - source.x
                    val dz = loc.z - source.z
                    val horizDist = Math.sqrt(dx * dx + dz * dz).let { if (it == 0.0) 1.0 else it }
                    entity.velocity = Vector(dx / horizDist * horizontal, vertical, dz / horizDist * horizontal)
                }
                null
            }
            .method("stop") { _, instance, _ ->
                GlobalFunctions.runOnMain(plugin) { (instance as Entity).velocity = Vector(0.0, 0.0, 0.0) }
                null
            }
            .method("pullTowards") { _, instance, args ->
                val entity = instance as Entity
                val target = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("pullTowards() expects a location or entity")
                val strength = (args.getOrNull(1) as? Number)?.toDouble() ?: 0.5
                GlobalFunctions.runOnMain(plugin) {
                    val loc = entity.location
                    val dx = target.x - loc.x
                    val dy = target.y - loc.y
                    val dz = target.z - loc.z
                    val distance = Math.sqrt(dx * dx + dy * dy + dz * dz).let { if (it == 0.0) 1.0 else it }
                    entity.velocity = Vector(dx / distance * strength, dy / distance * strength, dz / distance * strength)
                }
                null
            }
            .method("getVelocityLength") { _, instance, _ -> (instance as Entity).velocity.length() }
            .method("getTicksLived") { _, instance, _ -> (instance as Entity).ticksLived.toLong() }
            .method("setTicksLived") { _, instance, args ->
                val entity = instance as Entity
                val ticks = (args.getOrNull(0) as? Number)?.toInt() ?: throw RuntimeError("setTicksLived() expects a tick count")
                GlobalFunctions.runOnMain(plugin) { entity.ticksLived = ticks }
                null
            }
            .method("getVehicle") { _, instance, _ ->
                (instance as Entity).vehicle?.let { WrappedObject("entity", it) }
            }
        r.registerType(type)
    }

    private fun registerBlockExtensions(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("block")
            .method("getBlockData") { _, instance, _ -> (instance as Block).blockData.asString }
            .method("setBlockData") { _, instance, args ->
                val block = instance as Block
                val data = args.getOrNull(0)?.toString() ?: throw RuntimeError("setBlockData() expects a block data string")
                GlobalFunctions.runOnMain(plugin) {
                    block.blockData = Bukkit.createBlockData(data)
                }
                null
            }
            .method("getBiome") { _, instance, _ -> (instance as Block).biome.name() }
            .method("getTemperature") { _, instance, _ -> (instance as Block).temperature }
            .method("isPassable") { _, instance, _ -> (instance as Block).isPassable }
            .method("getDrops") { _, instance, args ->
                val block = instance as Block
                val tool = (args.getOrNull(0) as? WrappedObject)?.handle as? org.bukkit.inventory.ItemStack
                val drops = if (tool != null) block.getDrops(tool) else block.getDrops()
                LTArray(drops.map { WrappedObject("item", it) as Any? }.toMutableList())
            }
            .method("getRelative") { _, instance, args ->
                val block = instance as Block
                if (args.size >= 3 && args[0] is Number) {
                    val dx = (args[0] as Number).toInt()
                    val dy = (args[1] as Number).toInt()
                    val dz = (args[2] as Number).toInt()
                    WrappedObject("block", block.getRelative(dx, dy, dz))
                } else {
                    val direction = args.getOrNull(0)?.toString()?.uppercase() ?: "UP"
                    val face = runCatching { org.bukkit.block.BlockFace.valueOf(direction) }.getOrDefault(org.bukkit.block.BlockFace.UP)
                    WrappedObject("block", block.getRelative(face))
                }
            }
            .method("getMetadata") { _, instance, args ->
                val block = instance as Block
                val key = args.getOrNull(0)?.toString() ?: return@method null
                val values = block.getMetadata(key)
                if (values.isEmpty()) null else values.first().value()
            }
            .method("setMetadata") { _, instance, args ->
                val block = instance as Block
                val key = args.getOrNull(0)?.toString() ?: throw RuntimeError("setMetadata() expects a key")
                val value = args.getOrNull(1)
                GlobalFunctions.runOnMain(plugin) {
                    block.setMetadata(key, org.bukkit.metadata.FixedMetadataValue(plugin, value))
                }
                null
            }
            .method("removeMetadata") { _, instance, args ->
                val block = instance as Block
                val key = args.getOrNull(0)?.toString() ?: return@method null
                GlobalFunctions.runOnMain(plugin) { block.removeMetadata(key, plugin) }
                null
            }
        r.registerType(type)
    }

    private fun namespacedKey(plugin: LTLangPlugin, key: String): NamespacedKey =
        NamespacedKey(plugin, key.lowercase().replace(Regex("[^a-z0-9._-]"), "_"))

    private fun entityArg(args: List<Any?>, index: Int, methodName: String): Entity = when (val value = args.getOrNull(index)) {
        is Entity -> value
        is WrappedObject -> value.handle as? Entity ?: throw RuntimeError("$methodName() expects an entity")
        else -> throw RuntimeError("$methodName() expects an entity")
    }

    private fun velocityArgs(args: List<Any?>, index: Int, methodName: String): Vector {
        val first = args.getOrNull(index)
        if (first is WrappedObject && first.handle is Vector) return first.handle as Vector
        if (first is Vector) return first
        val x = (args.getOrNull(index) as? Number)?.toDouble() ?: throw RuntimeError("$methodName() expects a vector or numeric x/y/z")
        val y = (args.getOrNull(index + 1) as? Number)?.toDouble() ?: throw RuntimeError("$methodName() expects a vector or numeric x/y/z")
        val z = (args.getOrNull(index + 2) as? Number)?.toDouble() ?: throw RuntimeError("$methodName() expects a vector or numeric x/y/z")
        return Vector(x, y, z)
    }
}
