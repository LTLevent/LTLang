package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.RuntimeError
import org.bukkit.Material
import org.bukkit.attribute.Attribute
import org.bukkit.entity.AreaEffectCloud
import org.bukkit.entity.Creeper
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Mob
import org.bukkit.entity.TNTPrimed
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

object ControlApi {

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("setPersistent") { _, args ->
            val entity = entity(args.getOrNull(0), "setPersistent")
            val value = (args.getOrNull(1) as? Boolean) ?: true
            GlobalFunctions.runOnMain(plugin) { entity.isPersistent = value }
            null
        }

        r.registerGlobalFunction("setAI") { _, args ->
            val living = living(args.getOrNull(0), "setAI")
            val value = (args.getOrNull(1) as? Boolean) ?: true
            GlobalFunctions.runOnMain(plugin) { living.setAI(value) }
            null
        }

        r.registerGlobalFunction("setTarget") { _, args ->
            val mob = entity(args.getOrNull(0), "setTarget") as? Mob
                ?: throw RuntimeError("setTarget() expects a mob entity")
            val raw = args.getOrNull(1)
            val target: LivingEntity? = if (raw == null) null else living(raw, "setTarget")
            GlobalFunctions.runOnMain(plugin) { mob.setTarget(target) }
            null
        }

        r.registerGlobalFunction("setEntitySpeed") { _, args ->
            val living = living(args.getOrNull(0), "setEntitySpeed")
            val speed = (args.getOrNull(1) as? Number)?.toDouble()
                ?: throw RuntimeError("setEntitySpeed() expects a numeric speed")
            val attribute = living.getAttribute(Attribute.MOVEMENT_SPEED)
                ?: throw RuntimeError("This entity has no movement speed attribute")
            GlobalFunctions.runOnMain(plugin) { attribute.baseValue = speed }
            null
        }

        r.registerGlobalFunction("setEntityEquipment") { _, args ->
            val living = living(args.getOrNull(0), "setEntityEquipment")
            val slotName = args.getOrNull(1)?.toString()
                ?: throw RuntimeError("setEntityEquipment() expects a slot name")
            val slot = slot(slotName)
            val raw = args.getOrNull(2)
            val item: ItemStack? = if (raw == null) null else (item(raw)
                ?: throw RuntimeError("setEntityEquipment() expects an item or material name"))
            val equipment = living.equipment ?: throw RuntimeError("This entity has no equipment slots")
            GlobalFunctions.runOnMain(plugin) { equipment.setItem(slot, item) }
            null
        }

        r.registerGlobalFunction("setFuse") { _, args ->
            val entity = entity(args.getOrNull(0), "setFuse")
            val ticks = (args.getOrNull(1) as? Number)?.toInt()
                ?: throw RuntimeError("setFuse() expects a tick count")
            if (entity !is TNTPrimed && entity !is Creeper) {
                throw RuntimeError("setFuse() expects a TNT or creeper entity")
            }
            GlobalFunctions.runOnMain(plugin) {
                if (entity is TNTPrimed) {
                    entity.fuseTicks = ticks
                } else if (entity is Creeper) {
                    entity.maxFuseTicks = ticks
                }
            }
            null
        }

        r.registerGlobalFunction("createPoisonCloud") { _, args ->
            val location = GlobalFunctions.locationFromValue(args.getOrNull(0))
                ?: throw RuntimeError("createPoisonCloud() expects a location")
            val duration = (args.getOrNull(1) as? Number)?.toInt()
                ?: throw RuntimeError("createPoisonCloud() expects a duration in ticks")
            val radius = (args.getOrNull(2) as? Number)?.toFloat()
                ?: throw RuntimeError("createPoisonCloud() expects a radius")
            GlobalFunctions.runOnMain(plugin) {
                val world = location.world ?: return@runOnMain
                world.spawn(location, AreaEffectCloud::class.java) { cloud ->
                    cloud.addCustomEffect(PotionEffect(PotionEffectType.POISON, 100, 1), true)
                    cloud.duration = duration
                    cloud.radius = radius
                }
            }
            null
        }

        r.registerGlobalFunction("hidePlayer") { _, args ->
            val viewer = GlobalFunctions.resolvePlayer(args.getOrNull(0))
                ?: throw RuntimeError("hidePlayer() expects a player")
            val target = GlobalFunctions.resolvePlayer(args.getOrNull(1))
                ?: throw RuntimeError("hidePlayer() expects a target player")
            GlobalFunctions.runOnMain(plugin) {
                viewer.hidePlayer(plugin, target)
                ProgrammaticEvents.dispatch(
                    plugin, plugin.scriptManager, "on_player_hide",
                    mapOf("player" to viewer, "target" to target)
                )
            }
            null
        }

        r.registerGlobalFunction("showPlayer") { _, args ->
            val viewer = GlobalFunctions.resolvePlayer(args.getOrNull(0))
                ?: throw RuntimeError("showPlayer() expects a player")
            val target = GlobalFunctions.resolvePlayer(args.getOrNull(1))
                ?: throw RuntimeError("showPlayer() expects a target player")
            GlobalFunctions.runOnMain(plugin) {
                viewer.showPlayer(plugin, target)
                ProgrammaticEvents.dispatch(
                    plugin, plugin.scriptManager, "on_player_show",
                    mapOf("player" to viewer, "target" to target)
                )
            }
            null
        }

        r.registerGlobalFunction("getAI") { _, args ->
            living(args.getOrNull(0), "getAI").hasAI()
        }

        r.registerGlobalFunction("isPersistent") { _, args ->
            entity(args.getOrNull(0), "isPersistent").isPersistent
        }

        r.registerGlobalFunction("getEntitySpeed") { _, args ->
            val living = living(args.getOrNull(0), "getEntitySpeed")
            living.getAttribute(Attribute.MOVEMENT_SPEED)?.baseValue
                ?: throw RuntimeError("This entity has no movement speed attribute")
        }

        r.registerGlobalFunction("getEntityEquipment") { _, args ->
            val living = living(args.getOrNull(0), "getEntityEquipment")
            val slotName = args.getOrNull(1)?.toString()
                ?: throw RuntimeError("getEntityEquipment() expects a slot name")
            val slot = slot(slotName)
            living.equipment?.getItem(slot)
        }

        r.registerGlobalFunction("getFuse") { _, args ->
            val entity = entity(args.getOrNull(0), "getFuse")
            when (entity) {
                is TNTPrimed -> entity.fuseTicks.toLong()
                is Creeper -> entity.maxFuseTicks.toLong()
                else -> throw RuntimeError("getFuse() expects a TNT or creeper entity")
            }
        }

        r.registerGlobalFunction("setEntityGravity") { _, args ->
            val entity = entity(args.getOrNull(0), "setEntityGravity")
            val value = (args.getOrNull(1) as? Boolean) ?: true
            GlobalFunctions.runOnMain(plugin) { entity.setGravity(value) }
            null
        }

        r.registerGlobalFunction("hasEntityGravity") { _, args ->
            entity(args.getOrNull(0), "hasEntityGravity").hasGravity()
        }

        r.registerGlobalFunction("setEntitySilent") { _, args ->
            val entity = entity(args.getOrNull(0), "setEntitySilent")
            val value = (args.getOrNull(1) as? Boolean) ?: true
            GlobalFunctions.runOnMain(plugin) { entity.isSilent = value }
            null
        }

        r.registerGlobalFunction("setEntityInvulnerable") { _, args ->
            val entity = entity(args.getOrNull(0), "setEntityInvulnerable")
            val value = (args.getOrNull(1) as? Boolean) ?: true
            GlobalFunctions.runOnMain(plugin) { entity.isInvulnerable = value }
            null
        }

        r.registerGlobalFunction("isEntityInvulnerable") { _, args ->
            entity(args.getOrNull(0), "isEntityInvulnerable").isInvulnerable
        }

        r.registerGlobalFunction("setEntityGlowing") { _, args ->
            val entity = entity(args.getOrNull(0), "setEntityGlowing")
            val value = (args.getOrNull(1) as? Boolean) ?: true
            GlobalFunctions.runOnMain(plugin) { entity.isGlowing = value }
            null
        }
    }

    private fun entity(value: Any?, fn: String): Entity = when (value) {
        is Entity -> value
        is WrappedObject -> value.handle as? Entity ?: throw RuntimeError("$fn() expects an entity")
        else -> throw RuntimeError("$fn() expects an entity")
    }

    private fun living(value: Any?, fn: String): LivingEntity =
        entity(value, fn) as? LivingEntity ?: throw RuntimeError("$fn() expects a living entity")

    private fun slot(name: String): EquipmentSlot = when (name.uppercase().replace("_", "")) {
        "HAND", "MAINHAND" -> EquipmentSlot.HAND
        "OFFHAND" -> EquipmentSlot.OFF_HAND
        "HEAD", "HELMET" -> EquipmentSlot.HEAD
        "CHEST", "CHESTPLATE" -> EquipmentSlot.CHEST
        "LEGS", "LEGGINGS" -> EquipmentSlot.LEGS
        "FEET", "BOOTS" -> EquipmentSlot.FEET
        else -> throw RuntimeError("Unknown equipment slot '$name'")
    }

    private fun item(value: Any?): ItemStack? = when (value) {
        is ItemStack -> value
        is WrappedObject -> value.handle as? ItemStack
        is String -> runCatching { Material.valueOf(value.uppercase()) }.getOrNull()?.let { ItemStack(it) }
        else -> null
    }
}
