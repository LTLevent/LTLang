package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.util.Vector
import com.ltlang.runtime.LTMap

object EffectsApi {

    fun register(plugin: LTLangPlugin) {
        registerPotionApi(plugin)
        registerParticleApi(plugin)
        registerSoundApi(plugin)
        registerExplosionApi(plugin)
    }

    private fun registerPotionApi(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("createPotion") { _, args ->
            val type = potionType(args.getOrNull(0)?.toString()) ?: throw RuntimeError("Unknown potion effect type '${args.getOrNull(0)}'")
            val duration = (args.getOrNull(1) as? Number)?.toInt() ?: 200
            val amplifier = (args.getOrNull(2) as? Number)?.toInt() ?: 0
            WrappedObject("potioneffect", PotionEffect(type, duration, amplifier))
        }

        val type = TypeHandler("potionapi")
            .method("apply") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Potion.apply() expects a player")
                val effectType = potionType(args.getOrNull(1)?.toString()) ?: throw RuntimeError("Unknown potion effect type '${args.getOrNull(1)}'")
                val duration = (args.getOrNull(2) as? Number)?.toInt() ?: 200
                val amplifier = (args.getOrNull(3) as? Number)?.toInt() ?: 0
                GlobalFunctions.runOnMain(plugin) { player.addPotionEffect(PotionEffect(effectType, duration, amplifier)) }
                null
            }
            .method("remove") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Potion.remove() expects a player")
                val effectType = potionType(args.getOrNull(1)?.toString()) ?: return@method null
                GlobalFunctions.runOnMain(plugin) { player.removePotionEffect(effectType) }
                null
            }
            .method("removeAll") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Potion.removeAll() expects a player")
                GlobalFunctions.runOnMain(plugin) { for (effect in player.activePotionEffects.toList()) player.removePotionEffect(effect.type) }
                null
            }
            .method("has") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: return@method false
                val effectType = potionType(args.getOrNull(1)?.toString()) ?: return@method false
                player.hasPotionEffect(effectType)
            }
            .method("get") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: return@method null
                val effectType = potionType(args.getOrNull(1)?.toString()) ?: return@method null
                player.getPotionEffect(effectType)?.let { WrappedObject("potioneffect", it) }
            }
            .method("clear") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Potion.clear() expects a player")
                GlobalFunctions.runOnMain(plugin) { for (effect in player.activePotionEffects.toList()) player.removePotionEffect(effect.type) }
                null
            }
        r.registerType(type)

        val effectType = TypeHandler("potioneffect")
            .property("duration") { _, instance -> (instance as PotionEffect).duration.toLong() }
            .property("amplifier") { _, instance -> (instance as PotionEffect).amplifier.toLong() }
            .property("type") { _, instance -> (instance as PotionEffect).type.name }
        r.registerType(effectType)
    }

    private fun potionType(name: String?): PotionEffectType? {
        if (name == null) return null
        @Suppress("DEPRECATION")
        return PotionEffectType.getByName(name.uppercase())
    }

    private fun registerParticleApi(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("particleapi")
            .method("spawn") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Particle.spawn() expects a location")
                val particle = particle(args.getOrNull(1)?.toString()) ?: throw RuntimeError("Unknown particle '${args.getOrNull(1)}'")
                val count = (args.getOrNull(2) as? Number)?.toInt() ?: 10
                GlobalFunctions.runOnMain(plugin) { location.world?.spawnParticle(particle, location, count) }
                null
            }
            .method("spawnForPlayer") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Particle.spawnForPlayer() expects a player")
                val location = GlobalFunctions.locationFromValue(args.getOrNull(1)) ?: throw RuntimeError("Particle.spawnForPlayer() expects a location")
                val particle = particle(args.getOrNull(2)?.toString()) ?: throw RuntimeError("Unknown particle '${args.getOrNull(2)}'")
                val count = (args.getOrNull(3) as? Number)?.toInt() ?: 10
                GlobalFunctions.runOnMain(plugin) { player.spawnParticle(particle, location, count) }
                null
            }
            .method("spawnForAll") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Particle.spawnForAll() expects a location")
                val particle = particle(args.getOrNull(1)?.toString()) ?: throw RuntimeError("Unknown particle '${args.getOrNull(1)}'")
                val count = (args.getOrNull(2) as? Number)?.toInt() ?: 10
                GlobalFunctions.runOnMain(plugin) {
                    for (player in Bukkit.getOnlinePlayers()) player.spawnParticle(particle, location, count)
                }
                null
            }
            .method("circle") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Particle.circle() expects a location")
                val particle = particle(args.getOrNull(1)?.toString()) ?: throw RuntimeError("Unknown particle '${args.getOrNull(1)}'")
                val radius = (args.getOrNull(2) as? Number)?.toDouble() ?: 1.0
                GlobalFunctions.runOnMain(plugin) { drawCircle(location, particle, radius) }
                null
            }
            .method("line") { _, _, args ->
                val start = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Particle.line() expects a start location")
                val end = GlobalFunctions.locationFromValue(args.getOrNull(1)) ?: throw RuntimeError("Particle.line() expects an end location")
                val particle = particle(args.getOrNull(2)?.toString()) ?: throw RuntimeError("Unknown particle '${args.getOrNull(2)}'")
                GlobalFunctions.runOnMain(plugin) { drawLine(start, end, particle) }
                null
            }
            .method("sphere") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Particle.sphere() expects a location")
                val particle = particle(args.getOrNull(1)?.toString()) ?: throw RuntimeError("Unknown particle '${args.getOrNull(1)}'")
                val radius = (args.getOrNull(2) as? Number)?.toDouble() ?: 1.0
                GlobalFunctions.runOnMain(plugin) { drawSphere(location, particle, radius) }
                null
            }
            .method("colored") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Particle.colored() expects a location")
                val red = (args.getOrNull(1) as? Number)?.toInt() ?: 255
                val green = (args.getOrNull(2) as? Number)?.toInt() ?: 255
                val blue = (args.getOrNull(3) as? Number)?.toInt() ?: 255
                GlobalFunctions.runOnMain(plugin) { spawnDustParticle(location, red, green, blue, 1.0f) }
                null
            }
            .method("dust") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Particle.dust() expects a location")
                val red = (args.getOrNull(1) as? Number)?.toInt() ?: 255
                val green = (args.getOrNull(2) as? Number)?.toInt() ?: 255
                val blue = (args.getOrNull(3) as? Number)?.toInt() ?: 255
                val size = (args.getOrNull(4) as? Number)?.toFloat() ?: 1.0f
                GlobalFunctions.runOnMain(plugin) { spawnDustParticle(location, red, green, blue, size) }
                null
            }
            .method("isValidParticle") { _, _, args ->
                particle(args.getOrNull(0)?.toString()) != null
            }
            .method("getAvailableParticles") { _, _, _ ->
                LTArray(Particle.values().map { it.name as Any? }.toMutableList())
            }
            .method("helix") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Particle.helix() expects a location")
                val particle = particle(args.getOrNull(1)?.toString()) ?: throw RuntimeError("Unknown particle '${args.getOrNull(1)}'")
                val radius = (args.getOrNull(2) as? Number)?.toDouble() ?: 1.0
                val height = (args.getOrNull(3) as? Number)?.toDouble() ?: 2.0
                GlobalFunctions.runOnMain(plugin) { drawHelix(location, particle, radius, height) }
                null
            }
        r.registerType(type)
    }

    private fun drawHelix(base: Location, particle: Particle, radius: Double, height: Double) {
        val world = base.world ?: return
        val points = 40
        for (i in 0 until points) {
            val t = i.toDouble() / points
            val angle = 4 * Math.PI * t
            val x = base.x + radius * Math.cos(angle)
            val y = base.y + height * t
            val z = base.z + radius * Math.sin(angle)
            world.spawnParticle(particle, x, y, z, 1)
        }
    }

    private fun particle(name: String?): Particle? {
        if (name == null) return null
        return runCatching { Particle.valueOf(name.uppercase()) }.getOrNull()
    }

    private fun spawnDustParticle(location: Location, red: Int, green: Int, blue: Int, size: Float) {
        val color = org.bukkit.Color.fromRGB(red.coerceIn(0, 255), green.coerceIn(0, 255), blue.coerceIn(0, 255))
        val dustOptions = Particle.DustOptions(color, size)
        location.world?.spawnParticle(Particle.DUST, location, 1, 0.0, 0.0, 0.0, 0.0, dustOptions)
    }

    private fun drawCircle(center: Location, particle: Particle, radius: Double) {
        val world = center.world ?: return
        val points = 36
        for (i in 0 until points) {
            val angle = 2 * Math.PI * i / points
            val x = center.x + radius * Math.cos(angle)
            val z = center.z + radius * Math.sin(angle)
            world.spawnParticle(particle, x, center.y, z, 1)
        }
    }

    private fun drawLine(start: Location, end: Location, particle: Particle) {
        val world = start.world ?: return
        val distance = start.distance(end)
        val steps = Math.max(1, (distance * 4).toInt())
        val dx = (end.x - start.x) / steps
        val dy = (end.y - start.y) / steps
        val dz = (end.z - start.z) / steps
        for (i in 0..steps) {
            world.spawnParticle(particle, start.x + dx * i, start.y + dy * i, start.z + dz * i, 1)
        }
    }

    private fun drawSphere(center: Location, particle: Particle, radius: Double) {
        val world = center.world ?: return
        val steps = 16
        for (i in 0 until steps) {
            val lat = Math.PI * i / (steps - 1) - Math.PI / 2
            for (j in 0 until steps) {
                val lon = 2 * Math.PI * j / steps
                val x = center.x + radius * Math.cos(lat) * Math.cos(lon)
                val y = center.y + radius * Math.sin(lat)
                val z = center.z + radius * Math.cos(lat) * Math.sin(lon)
                world.spawnParticle(particle, x, y, z, 1)
            }
        }
    }

    private fun registerSoundApi(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("soundapi")
            .method("play") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Sound.play() expects a location")
                val soundName = args.getOrNull(1)?.toString() ?: throw RuntimeError("Sound.play() expects a sound name")
                val volume = (args.getOrNull(2) as? Number)?.toFloat() ?: 1f
                val pitch = (args.getOrNull(3) as? Number)?.toFloat() ?: 1f
                val sound = sound(soundName)
                GlobalFunctions.runOnMain(plugin) {
                    if (sound != null) location.world?.playSound(location, sound, volume, pitch)
                    else location.world?.playSound(location, soundName.lowercase(), volume, pitch)
                }
                null
            }
            .method("playAt") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Sound.playAt() expects a player")
                val soundName = args.getOrNull(1)?.toString() ?: throw RuntimeError("Sound.playAt() expects a sound name")
                val volume = (args.getOrNull(2) as? Number)?.toFloat() ?: 1f
                val pitch = (args.getOrNull(3) as? Number)?.toFloat() ?: 1f
                val sound = sound(soundName)
                GlobalFunctions.runOnMain(plugin) {
                    if (sound != null) player.playSound(player.location, sound, volume, pitch)
                    else player.playSound(player.location, soundName.lowercase(), volume, pitch)
                }
                null
            }
            .method("playForAll") { _, _, args ->
                val soundName = args.getOrNull(0)?.toString() ?: throw RuntimeError("Sound.playForAll() expects a sound name")
                val volume = (args.getOrNull(1) as? Number)?.toFloat() ?: 1f
                val pitch = (args.getOrNull(2) as? Number)?.toFloat() ?: 1f
                val sound = sound(soundName)
                GlobalFunctions.runOnMain(plugin) {
                    for (player in Bukkit.getOnlinePlayers()) {
                        if (sound != null) player.playSound(player.location, sound, volume, pitch)
                        else player.playSound(player.location, soundName.lowercase(), volume, pitch)
                    }
                }
                null
            }
            .method("stop") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Sound.stop() expects a player")
                val soundName = args.getOrNull(1)?.toString()
                val sound = soundName?.let { sound(it) }
                GlobalFunctions.runOnMain(plugin) { if (sound != null) player.stopSound(sound) else player.stopAllSounds() }
                null
            }
            .method("stopAll") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Sound.stopAll() expects a player")
                GlobalFunctions.runOnMain(plugin) { player.stopAllSounds() }
                null
            }
            .method("getAvailableSounds") { _, _, _ ->
                LTArray(Sound.values().map { it.name() as Any? }.toMutableList())
            }
        r.registerType(type)
    }

    private fun sound(name: String): Sound? = runCatching { Sound.valueOf(name.uppercase()) }.getOrNull()

    private fun registerExplosionApi(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("explosionapi")
            .method("create") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Explosion.create() expects a location")
                val power = (args.getOrNull(1) as? Number)?.toFloat() ?: 4.0f
                val options = args.getOrNull(2) as? LTMap

                val breakBlocks = boolOption(options, "breakBlocks", default = false)
                val setFire = boolOption(options, "setFire", default = false)
                val damage = boolOption(options, "damage", default = false)
                val flingPower = numberOption(options, "flingPower", default = 0.0)
                val flingRadius = numberOption(options, "flingRadius", default = power.toDouble() * 2.0)

                GlobalFunctions.runOnMain(plugin) {
                    if (damage) {
                        location.world?.createExplosion(location, power, setFire, breakBlocks)
                    } else {
                        location.world?.createExplosion(location, 0.0f, setFire, breakBlocks)
                        location.world?.spawnParticle(Particle.EXPLOSION, location, 1)
                        location.world?.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 1.0f)
                    }
                    if (flingPower > 0.0) flingNearby(location, flingRadius, flingPower)
                }
                null
            }
            .method("fling") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Explosion.fling() expects a location")
                val radius = (args.getOrNull(1) as? Number)?.toDouble() ?: 5.0
                val power = (args.getOrNull(2) as? Number)?.toDouble() ?: 1.5
                GlobalFunctions.runOnMain(plugin) { flingNearby(location, radius, power) }
                null
            }
            .method("createVisual") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Explosion.createVisual() expects a location")
                GlobalFunctions.runOnMain(plugin) {
                    location.world?.spawnParticle(Particle.EXPLOSION, location, 1)
                    location.world?.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 1.0f)
                }
                null
            }
            .method("createForPlayer") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Explosion.createForPlayer() expects a player")
                val location = GlobalFunctions.locationFromValue(args.getOrNull(1)) ?: throw RuntimeError("Explosion.createForPlayer() expects a location")
                GlobalFunctions.runOnMain(plugin) {
                    player.spawnParticle(Particle.EXPLOSION, location, 1)
                    player.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 1.0f)
                }
                null
            }
            .method("flingPlayer") { _, _, args ->
                val player = GlobalFunctions.resolvePlayer(args.getOrNull(0)) ?: throw RuntimeError("Explosion.flingPlayer() expects a player")
                val center = GlobalFunctions.locationFromValue(args.getOrNull(1)) ?: throw RuntimeError("Explosion.flingPlayer() expects a location")
                val power = (args.getOrNull(2) as? Number)?.toDouble() ?: 1.5
                GlobalFunctions.runOnMain(plugin) {
                    val loc = player.location
                    val dx = loc.x - center.x
                    val dy = loc.y - center.y
                    val dz = loc.z - center.z
                    val distance = Math.sqrt(dx * dx + dy * dy + dz * dz).let { if (it == 0.0) 1.0 else it }
                    val vertical = Math.max(0.35, power * 0.6)
                    player.velocity = Vector(dx / distance * power, vertical, dz / distance * power)
                }
                null
            }
            .method("createSmokeless") { _, _, args ->
                val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("Explosion.createSmokeless() expects a location")
                GlobalFunctions.runOnMain(plugin) {
                    location.world?.playSound(location, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 1.0f)
                }
                null
            }
        r.registerType(type)
    }

    private fun boolOption(options: LTMap?, key: String, default: Boolean): Boolean =
        (options?.entries?.get(key) as? Boolean) ?: default

    private fun numberOption(options: LTMap?, key: String, default: Double): Double =
        (options?.entries?.get(key) as? Number)?.toDouble() ?: default

    private fun flingNearby(center: Location, radius: Double, power: Double) {
        val world = center.world ?: return
        for (entity in world.getNearbyEntities(center, radius, radius, radius)) {
            if (entity !is LivingEntity) continue
            val dx = entity.location.x - center.x
            val dy = entity.location.y - center.y
            val dz = entity.location.z - center.z
            val distance = Math.sqrt(dx * dx + dy * dy + dz * dz).let { if (it == 0.0) 1.0 else it }
            val falloff = (1.0 - (distance / radius)).coerceIn(0.1, 1.0)
            val strength = power * falloff
            val vertical = Math.max(0.35, strength * 0.6)
            entity.velocity = Vector(dx / distance * strength, vertical, dz / distance * strength)
        }
    }

    fun potionNamespace(): WrappedObject = WrappedObject("potionapi", Unit)
    fun particleNamespace(): WrappedObject = WrappedObject("particleapi", Unit)
    fun soundNamespace(): WrappedObject = WrappedObject("soundapi", Unit)
    fun explosionNamespace(): WrappedObject = WrappedObject("explosionapi", Unit)
}
