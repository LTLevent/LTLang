package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.TypeHandler
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.util.Vector

object LocationVectorApi {

    fun register(plugin: LTLangPlugin) {
        registerConstructors(plugin)
        registerLocationType(plugin)
        registerVectorType(plugin)
    }

    private fun registerConstructors(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("location") { _, args ->
            val world = world(args.getOrNull(0)) ?: throw RuntimeError("location() expects a world as its first argument")
            val x = (args.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("location() expects numeric x/y/z")
            val y = (args.getOrNull(2) as? Number)?.toDouble() ?: throw RuntimeError("location() expects numeric x/y/z")
            val z = (args.getOrNull(3) as? Number)?.toDouble() ?: throw RuntimeError("location() expects numeric x/y/z")
            val yaw = (args.getOrNull(4) as? Number)?.toFloat() ?: 0f
            val pitch = (args.getOrNull(5) as? Number)?.toFloat() ?: 0f
            WrappedObject("location", Location(world, x, y, z, yaw, pitch))
        }

        r.registerGlobalFunction("vector") { _, args ->
            val x = (args.getOrNull(0) as? Number)?.toDouble() ?: 0.0
            val y = (args.getOrNull(1) as? Number)?.toDouble() ?: 0.0
            val z = (args.getOrNull(2) as? Number)?.toDouble() ?: 0.0
            WrappedObject("vector", Vector(x, y, z))
        }

        r.registerGlobalFunction("locationFromString") { _, args ->
            val text = args.getOrNull(0)?.toString() ?: throw RuntimeError("locationFromString() expects a string")
            val parts = text.split(",")
            if (parts.size < 4) throw RuntimeError("locationFromString() expects 'world,x,y,z[,yaw,pitch]'")
            val world = Bukkit.getWorld(parts[0]) ?: throw RuntimeError("Unknown world '${parts[0]}'")
            val x = parts[1].trim().toDoubleOrNull() ?: throw RuntimeError("locationFromString() expects numeric x")
            val y = parts[2].trim().toDoubleOrNull() ?: throw RuntimeError("locationFromString() expects numeric y")
            val z = parts[3].trim().toDoubleOrNull() ?: throw RuntimeError("locationFromString() expects numeric z")
            val yaw = parts.getOrNull(4)?.trim()?.toFloatOrNull() ?: 0f
            val pitch = parts.getOrNull(5)?.trim()?.toFloatOrNull() ?: 0f
            WrappedObject("location", Location(world, x, y, z, yaw, pitch))
        }

        r.registerGlobalFunction("vectorBetween") { _, args ->
            val from = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("vectorBetween() expects a location")
            val to = GlobalFunctions.locationFromValue(args.getOrNull(1)) ?: throw RuntimeError("vectorBetween() expects a location")
            WrappedObject("vector", to.toVector().subtract(from.toVector()))
        }
    }

    private fun registerLocationType(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("location")

            .method("getX") { _, instance, _ -> (instance as Location).x }
            .method("getY") { _, instance, _ -> (instance as Location).y }
            .method("getZ") { _, instance, _ -> (instance as Location).z }
            .method("getWorld") { _, instance, _ -> WrappedObject("world", (instance as Location).world!!) }
            .method("getYaw") { _, instance, _ -> (instance as Location).yaw.toDouble() }
            .method("getPitch") { _, instance, _ -> (instance as Location).pitch.toDouble() }
            .method("setX") { _, instance, args -> (instance as Location).x = numArg(args, 0, "setX"); null }
            .method("setY") { _, instance, args -> (instance as Location).y = numArg(args, 0, "setY"); null }
            .method("setZ") { _, instance, args -> (instance as Location).z = numArg(args, 0, "setZ"); null }
            .method("setYaw") { _, instance, args -> (instance as Location).yaw = numArg(args, 0, "setYaw").toFloat(); null }
            .method("setPitch") { _, instance, args -> (instance as Location).pitch = numArg(args, 0, "setPitch").toFloat(); null }
            .method("distance") { _, instance, args ->
                val other = locationArg(args, 0, "distance")
                (instance as Location).distance(other)
            }
            .method("distanceSquared") { _, instance, args ->
                val other = locationArg(args, 0, "distanceSquared")
                (instance as Location).distanceSquared(other)
            }
            .method("add") { _, instance, args ->
                val location = instance as Location
                if (args.size == 1 && args[0] is WrappedObject) {
                    WrappedObject("location", location.clone().add(vectorArg(args, 0, "add")))
                } else {
                    val x = numArg(args, 0, "add"); val y = numArg(args, 1, "add"); val z = numArg(args, 2, "add")
                    WrappedObject("location", location.clone().add(x, y, z))
                }
            }
            .method("subtract") { _, instance, args ->
                val location = instance as Location
                if (args.size == 1 && args[0] is WrappedObject) {
                    WrappedObject("location", location.clone().subtract(vectorArg(args, 0, "subtract")))
                } else {
                    val x = numArg(args, 0, "subtract"); val y = numArg(args, 1, "subtract"); val z = numArg(args, 2, "subtract")
                    WrappedObject("location", location.clone().subtract(x, y, z))
                }
            }
            .method("clone") { _, instance, _ -> WrappedObject("location", (instance as Location).clone()) }
            .method("toVector") { _, instance, _ -> WrappedObject("vector", (instance as Location).toVector()) }
            .method("getBlock") { _, instance, _ -> WrappedObject("block", (instance as Location).block) }
            .method("getChunk") { _, instance, _ -> (instance as Location).chunk.let { "${it.x},${it.z}" } }
            .method("isChunkLoaded") { _, instance, _ -> (instance as Location).chunk.isLoaded }
            .method("getDirection") { _, instance, _ -> WrappedObject("vector", (instance as Location).direction) }
            .method("setDirection") { _, instance, args -> (instance as Location).direction = vectorArg(args, 0, "setDirection"); null }
            .method("midpoint") { _, instance, args ->
                val location = instance as Location
                val other = locationArg(args, 0, "midpoint")
                WrappedObject("location", location.clone().add(other).multiply(0.5))
            }
            .method("getBlockX") { _, instance, _ -> (instance as Location).blockX.toLong() }
            .method("getBlockY") { _, instance, _ -> (instance as Location).blockY.toLong() }
            .method("getBlockZ") { _, instance, _ -> (instance as Location).blockZ.toLong() }
            .method("getWorldName") { _, instance, _ -> (instance as Location).world?.name }
            .method("toCenterLocation") { _, instance, _ ->
                val location = instance as Location
                WrappedObject("location", location.clone().add(0.5, 0.0, 0.5))
            }
            .method("isInWorld") { _, instance, args ->
                val location = instance as Location
                val world = world(args.getOrNull(0)) ?: throw RuntimeError("isInWorld() expects a world")
                location.world?.uid == world.uid
            }
            .method("isWithinDistance") { _, instance, args ->
                val location = instance as Location
                val other = locationArg(args, 0, "isWithinDistance")
                val range = numArg(args, 1, "isWithinDistance")
                location.world?.uid == other.world?.uid && location.distanceSquared(other) <= range * range
            }
            .method("addXYZ") { _, instance, args ->
                val location = instance as Location
                val x = numArg(args, 0, "addXYZ")
                val y = numArg(args, 1, "addXYZ")
                val z = numArg(args, 2, "addXYZ")
                WrappedObject("location", location.clone().add(x, y, z))
            }
            .method("toString") { _, instance, _ ->
                val location = instance as Location
                "${location.world?.name},${location.x},${location.y},${location.z},${location.yaw},${location.pitch}"
            }
        r.registerType(type)
    }

    private fun registerVectorType(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        val type = TypeHandler("vector")
            .property("x") { _, instance -> (instance as Vector).x }
            .property("y") { _, instance -> (instance as Vector).y }
            .property("z") { _, instance -> (instance as Vector).z }
            .method("getX") { _, instance, _ -> (instance as Vector).x }
            .method("getY") { _, instance, _ -> (instance as Vector).y }
            .method("getZ") { _, instance, _ -> (instance as Vector).z }
            .method("setX") { _, instance, args -> (instance as Vector).x = numArg(args, 0, "setX"); null }
            .method("setY") { _, instance, args -> (instance as Vector).y = numArg(args, 0, "setY"); null }
            .method("setZ") { _, instance, args -> (instance as Vector).z = numArg(args, 0, "setZ"); null }
            .method("add") { _, instance, args -> WrappedObject("vector", (instance as Vector).clone().add(vectorArg(args, 0, "add"))) }
            .method("subtract") { _, instance, args -> WrappedObject("vector", (instance as Vector).clone().subtract(vectorArg(args, 0, "subtract"))) }
            .method("multiply") { _, instance, args -> WrappedObject("vector", (instance as Vector).clone().multiply(numArg(args, 0, "multiply"))) }
            .method("divide") { _, instance, args ->
                val divisor = numArg(args, 0, "divide")
                if (divisor == 0.0) throw RuntimeError("Cannot divide a vector by zero")
                val v = instance as Vector
                WrappedObject("vector", Vector(v.x / divisor, v.y / divisor, v.z / divisor))
            }
            .method("normalize") { _, instance, _ -> WrappedObject("vector", (instance as Vector).clone().normalize()) }
            .method("length") { _, instance, _ -> (instance as Vector).length() }
            .method("lengthSquared") { _, instance, _ -> (instance as Vector).lengthSquared() }
            .method("dot") { _, instance, args -> (instance as Vector).dot(vectorArg(args, 0, "dot")) }
            .method("cross") { _, instance, args -> WrappedObject("vector", (instance as Vector).clone().crossProduct(vectorArg(args, 0, "cross"))) }
            .method("angle") { _, instance, args -> (instance as Vector).angle(vectorArg(args, 0, "angle")).toDouble() }
            .method("rotateAroundX") { _, instance, args -> WrappedObject("vector", (instance as Vector).clone().rotateAroundX(numArg(args, 0, "rotateAroundX"))) }
            .method("rotateAroundY") { _, instance, args -> WrappedObject("vector", (instance as Vector).clone().rotateAroundY(numArg(args, 0, "rotateAroundY"))) }
            .method("rotateAroundZ") { _, instance, args -> WrappedObject("vector", (instance as Vector).clone().rotateAroundZ(numArg(args, 0, "rotateAroundZ"))) }
            .method("clone") { _, instance, _ -> WrappedObject("vector", (instance as Vector).clone()) }
            .method("midpoint") { _, instance, args -> WrappedObject("vector", (instance as Vector).clone().midpoint(vectorArg(args, 0, "midpoint"))) }
            .method("isZero") { _, instance, _ -> (instance as Vector).lengthSquared() == 0.0 }
            .method("toLocation") { _, instance, args ->
                val world = world(args.getOrNull(0)) ?: throw RuntimeError("toLocation() expects a world")
                val v = instance as Vector
                WrappedObject("location", Location(world, v.x, v.y, v.z))
            }
            .method("distance") { _, instance, args -> (instance as Vector).distance(vectorArg(args, 0, "distance")) }
            .method("distanceSquared") { _, instance, args -> (instance as Vector).distanceSquared(vectorArg(args, 0, "distanceSquared")) }
            .method("isNormalized") { _, instance, _ -> (instance as Vector).isNormalized }
            .method("toArray") { _, instance, _ ->
                val v = instance as Vector
                com.ltlang.runtime.LTArray(mutableListOf(v.x as Any?, v.y as Any?, v.z as Any?))
            }
        r.registerType(type)
    }

    private fun world(value: Any?): org.bukkit.World? = when (value) {
        is org.bukkit.World -> value
        is WrappedObject -> value.handle as? org.bukkit.World
        is String -> Bukkit.getWorld(value)
        else -> null
    }

    private fun numArg(args: List<Any?>, index: Int, methodName: String): Double =
        (args.getOrNull(index) as? Number)?.toDouble() ?: throw RuntimeError("$methodName() expects a number")

    private fun locationArg(args: List<Any?>, index: Int, methodName: String): Location =
        GlobalFunctions.locationFromValue(args.getOrNull(index)) ?: throw RuntimeError("$methodName() expects a location")

    private fun vectorArg(args: List<Any?>, index: Int, methodName: String): Vector = when (val value = args.getOrNull(index)) {
        is Vector -> value
        is WrappedObject -> value.handle as? Vector ?: throw RuntimeError("$methodName() expects a vector")
        else -> throw RuntimeError("$methodName() expects a vector")
    }
}
