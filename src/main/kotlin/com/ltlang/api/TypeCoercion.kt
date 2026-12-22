package com.ltlang.api

import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.OfflinePlayer
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.command.CommandSender
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Entity
import org.bukkit.entity.EntityType
import org.bukkit.entity.HumanEntity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffectType

object TypeCoercion {

    private val fallbackChains: Map<String, List<String>> = mapOf(
        "entity" to listOf("player", "livingentity", "humanentity", "commandsender", "offlineplayer"),
        "player" to listOf("entity", "livingentity", "humanentity", "commandsender", "offlineplayer"),
        "livingentity" to listOf("entity", "player", "humanentity"),
        "humanentity" to listOf("player", "entity", "livingentity", "commandsender"),
        "commandsender" to listOf("player", "entity"),
        "offlineplayer" to listOf("player"),
        "block" to listOf("location"),
        "location" to listOf("world"),
        "world" to listOf("location")
    )

    fun fallbackTypeNames(typeName: String): List<String> = fallbackChains[typeName] ?: emptyList()

    fun coerce(raw: Any?, targetTypeName: String): Any? {
        val handle = rawHandle(raw) ?: return null
        return when (targetTypeName) {
            "player" -> toPlayer(handle)
            "entity" -> toEntity(handle)
            "livingentity" -> toLivingEntity(handle)
            "humanentity" -> toHumanEntity(handle)
            "commandsender" -> toCommandSender(handle)
            "offlineplayer" -> toOfflinePlayer(handle)
            "location" -> toLocation(handle)
            "world" -> toWorld(handle)
            else -> null
        }
    }

    private fun rawHandle(value: Any?): Any? = when (value) {
        null -> null
        is WrappedObject -> value.handle
        else -> value
    }

    private fun toPlayer(raw: Any): Player? = when (raw) {
        is Player -> raw
        is CommandSender -> raw as? Player
        is String -> Bukkit.getPlayerExact(raw) ?: Bukkit.getPlayer(raw)
        else -> null
    }

    private fun toEntity(raw: Any): Entity? = raw as? Entity

    private fun toLivingEntity(raw: Any): LivingEntity? = raw as? LivingEntity

    private fun toHumanEntity(raw: Any): HumanEntity? = raw as? HumanEntity

    private fun toCommandSender(raw: Any): CommandSender? = when (raw) {
        is CommandSender -> raw
        else -> null
    }

    private fun toOfflinePlayer(raw: Any): OfflinePlayer? = when (raw) {
        is OfflinePlayer -> raw
        is String -> Bukkit.getOfflinePlayer(raw)
        else -> null
    }

    private fun toLocation(raw: Any): Location? = when (raw) {
        is Location -> raw
        is Entity -> raw.location
        is Block -> raw.location
        else -> null
    }

    private fun toWorld(raw: Any): World? = when (raw) {
        is World -> raw
        is Location -> raw.world
        is Entity -> raw.world
        is String -> Bukkit.getWorld(raw)
        else -> null
    }

    fun coerceToPlayer(value: Any?): Player? = when (value) {
        is Player -> value
        is WrappedObject -> toPlayer(value.handle)
        is String -> toPlayer(value)
        is CommandSender -> value as? Player
        else -> null
    }

    fun coerceToOfflinePlayer(value: Any?): OfflinePlayer? = when (value) {
        is OfflinePlayer -> value
        is WrappedObject -> toOfflinePlayer(value.handle) ?: (value.handle as? Player)
        is String -> toOfflinePlayer(value)
        else -> null
    }

    fun coerceToCommandSender(value: Any?): CommandSender? = when (value) {
        is CommandSender -> value
        is WrappedObject -> toCommandSender(value.handle)
        else -> null
    }

    fun coerceToLocation(value: Any?): Location? = when (value) {
        is Location -> value
        is WrappedObject -> toLocation(value.handle)
        is Entity -> value.location
        is Block -> value.location
        else -> null
    }

    fun coerceToWorld(value: Any?): World? = when (value) {
        is World -> value
        is WrappedObject -> toWorld(value.handle)
        is Location -> value.world
        is Entity -> value.world
        is String -> Bukkit.getWorld(value)
        else -> null
    }

    fun coerceToMaterial(value: Any?): Material? = when (value) {
        is Material -> value
        is String -> Material.matchMaterial(value) ?: runCatching { Material.valueOf(value.uppercase()) }.getOrNull()
        else -> null
    }

    fun coerceToSound(value: Any?): Sound? = when (value) {
        is Sound -> value
        is String -> runCatching { Sound.valueOf(value.uppercase()) }.getOrNull()
        else -> null
    }

    fun coerceToParticle(value: Any?): Particle? = when (value) {
        is Particle -> value
        is String -> runCatching { Particle.valueOf(value.uppercase()) }.getOrNull()
        else -> null
    }

    fun coerceToEntityType(value: Any?): EntityType? = when (value) {
        is EntityType -> value
        is String -> runCatching { EntityType.valueOf(value.uppercase()) }.getOrNull()
        else -> null
    }

    fun coerceToPotionEffectType(value: Any?): PotionEffectType? = when (value) {
        is PotionEffectType -> value
        is String -> {
            val key = org.bukkit.NamespacedKey.minecraft(value.lowercase())
            org.bukkit.Registry.EFFECT.get(key)
                ?: runCatching { PotionEffectType::class.java.getField(value.uppercase()).get(null) as? PotionEffectType }.getOrNull()
        }
        else -> null
    }

    fun coerceToGameMode(value: Any?): GameMode? = when (value) {
        is GameMode -> value
        is String -> runCatching { GameMode.valueOf(value.uppercase()) }.getOrNull()
        else -> null
    }

    fun coerceToEnchantment(value: Any?): Enchantment? = when (value) {
        is Enchantment -> value
        is String -> {
            val key = org.bukkit.NamespacedKey.minecraft(value.lowercase())
            org.bukkit.Registry.ENCHANTMENT.get(key)
        }
        else -> null
    }

    fun coerceToDouble(value: Any?): Double? = when (value) {
        is Number -> value.toDouble()
        is String -> value.toDoubleOrNull()
        else -> null
    }

    fun coerceToLong(value: Any?): Long? = when (value) {
        is Number -> value.toLong()
        is String -> value.toLongOrNull() ?: value.toDoubleOrNull()?.toLong()
        else -> null
    }

    fun coerceToStringValue(value: Any?): String? = when (value) {
        null -> null
        is String -> value
        is Number, is Boolean -> value.toString()
        else -> null
    }
}
