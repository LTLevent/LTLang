package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.RuntimeError
import com.sk89q.worldedit.bukkit.BukkitAdapter
import com.sk89q.worldguard.WorldGuard
import org.bukkit.Location

object WorldGuardApi {

    private var available: Boolean? = null

    private fun isAvailable(plugin: LTLangPlugin): Boolean {
        available?.let { return it }
        val found = plugin.server.pluginManager.getPlugin("WorldGuard") != null
        available = found
        return found
    }

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        r.registerGlobalFunction("isRegionProtected") { _, args ->
            if (!isAvailable(plugin)) throw RuntimeError("isRegionProtected() requires the WorldGuard plugin to be installed")
            val location = GlobalFunctions.locationFromValue(args.getOrNull(0)) ?: throw RuntimeError("isRegionProtected() expects a location")
            queryHasRegions(location)
        }
        r.registerGlobalFunction("getRegionIds") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionIds")
            val manager = manager(location) ?: return@registerGlobalFunction com.ltlang.runtime.LTArray(mutableListOf())
            com.ltlang.runtime.LTArray(manager.getApplicableRegions(BukkitAdapter.asBlockVector(location)).regions.map { it.id as Any? }.toMutableList())
        }
        r.registerGlobalFunction("getRegionCount") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionCount")
            manager(location)?.getApplicableRegions(BukkitAdapter.asBlockVector(location))?.size()?.toLong() ?: 0L
        }
        r.registerGlobalFunction("isInRegion") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "isInRegion")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("isInRegion() expects a region id")
            manager(location)?.getApplicableRegions(BukkitAdapter.asBlockVector(location))?.regions?.any { it.id.equals(id, true) } ?: false
        }
        r.registerGlobalFunction("hasAnyRegion") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "hasAnyRegion")
            (manager(location)?.getApplicableRegions(BukkitAdapter.asBlockVector(location))?.size() ?: 0) > 0
        }
        r.registerGlobalFunction("getRegionPriority") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionPriority")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionPriority() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction null
            manager.getRegion(id)?.priority
        }
        r.registerGlobalFunction("isWorldGuardAvailable") { _, _ ->
            isAvailable(plugin)
        }
        r.registerGlobalFunction("getRegionOwners") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionOwners")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionOwners() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction com.ltlang.runtime.LTArray(mutableListOf())
            val region = manager.getRegion(id) ?: return@registerGlobalFunction com.ltlang.runtime.LTArray(mutableListOf())
            com.ltlang.runtime.LTArray(region.owners.playerDomain.uniqueIds.map { it.toString() as Any? }.toMutableList())
        }
        r.registerGlobalFunction("isRegionMember") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "isRegionMember")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("isRegionMember() expects a region id")
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(2)) ?: throw RuntimeError("isRegionMember() expects a player")
            val manager = manager(location) ?: return@registerGlobalFunction false
            val region = manager.getRegion(id) ?: return@registerGlobalFunction false
            val uuid = player.uniqueId
            region.members.playerDomain.uniqueIds.contains(uuid) || region.owners.playerDomain.uniqueIds.contains(uuid)
        }
        r.registerGlobalFunction("getAllRegionIds") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getAllRegionIds")
            val world = location.world ?: return@registerGlobalFunction com.ltlang.runtime.LTArray(mutableListOf())
            val manager = WorldGuard.getInstance().platform.regionContainer.get(BukkitAdapter.adapt(world))
                ?: return@registerGlobalFunction com.ltlang.runtime.LTArray(mutableListOf())
            com.ltlang.runtime.LTArray(manager.regions.keys.map { it as Any? }.toMutableList())
        }
        r.registerGlobalFunction("getRegionFlag") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionFlag")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionFlag() expects a region id")
            val flagName = args.getOrNull(2)?.toString() ?: throw RuntimeError("getRegionFlag() expects a flag name")
            val manager = manager(location) ?: return@registerGlobalFunction null
            val region = manager.getRegion(id) ?: return@registerGlobalFunction null
            val flag = WorldGuard.getInstance().flagRegistry.get(flagName.lowercase()) ?: return@registerGlobalFunction null
            region.flags[flag]?.toString()
        }
        r.registerGlobalFunction("getRegionBounds") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionBounds")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionBounds() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction null
            val region = manager.getRegion(id) ?: return@registerGlobalFunction null
            val min = region.minimumPoint
            val max = region.maximumPoint
            val map = com.ltlang.runtime.LTMap()
            map.entries["minX"] = min.x().toDouble(); map.entries["minY"] = min.y().toDouble(); map.entries["minZ"] = min.z().toDouble()
            map.entries["maxX"] = max.x().toDouble(); map.entries["maxY"] = max.y().toDouble(); map.entries["maxZ"] = max.z().toDouble()
            map
        }
        r.registerGlobalFunction("isLocationInAnyRegionOwnedBy") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "isLocationInAnyRegionOwnedBy")
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(1)) ?: throw RuntimeError("isLocationInAnyRegionOwnedBy() expects a player")
            val manager = manager(location) ?: return@registerGlobalFunction false
            val uuid = player.uniqueId
            manager.getApplicableRegions(BukkitAdapter.asBlockVector(location)).regions.any { it.owners.playerDomain.uniqueIds.contains(uuid) }
        }

        r.registerGlobalFunction("getRegionMembers") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionMembers")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionMembers() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction com.ltlang.runtime.LTArray(mutableListOf())
            val region = manager.getRegion(id) ?: return@registerGlobalFunction com.ltlang.runtime.LTArray(mutableListOf())
            com.ltlang.runtime.LTArray(region.members.playerDomain.uniqueIds.map { it.toString() as Any? }.toMutableList())
        }

        r.registerGlobalFunction("getRegionParent") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionParent")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionParent() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction null
            manager.getRegion(id)?.parent?.id
        }

        r.registerGlobalFunction("isRegionOwner") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "isRegionOwner")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("isRegionOwner() expects a region id")
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(2)) ?: throw RuntimeError("isRegionOwner() expects a player")
            val manager = manager(location) ?: return@registerGlobalFunction false
            val region = manager.getRegion(id) ?: return@registerGlobalFunction false
            region.owners.playerDomain.uniqueIds.contains(player.uniqueId)
        }

        r.registerGlobalFunction("getRegionType") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionType")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionType() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction null
            manager.getRegion(id)?.type?.name
        }

        r.registerGlobalFunction("getRegionFlags") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionFlags")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionFlags() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction com.ltlang.runtime.LTMap()
            val region = manager.getRegion(id) ?: return@registerGlobalFunction com.ltlang.runtime.LTMap()
            val map = com.ltlang.runtime.LTMap()
            for ((flag, value) in region.flags) map.entries[flag.name] = value?.toString()
            map
        }

        r.registerGlobalFunction("regionExists") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "regionExists")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("regionExists() expects a region id")
            manager(location)?.getRegion(id) != null
        }

        r.registerGlobalFunction("getHighestPriorityRegion") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getHighestPriorityRegion")
            val manager = manager(location) ?: return@registerGlobalFunction null
            manager.getApplicableRegions(BukkitAdapter.asBlockVector(location)).regions.maxByOrNull { it.priority }?.id
        }

        r.registerGlobalFunction("canPlayerBuild") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "canPlayerBuild")
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(1)) ?: throw RuntimeError("canPlayerBuild() expects a player")
            val manager = manager(location) ?: return@registerGlobalFunction true
            val regions = manager.getApplicableRegions(BukkitAdapter.asBlockVector(location))
            if (regions.size() == 0) return@registerGlobalFunction true
            val uuid = player.uniqueId
            regions.regions.any {
                it.owners.playerDomain.uniqueIds.contains(uuid) || it.members.playerDomain.uniqueIds.contains(uuid)
            }
        }

        r.registerGlobalFunction("getRegionArea") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionArea")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionArea() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction 0.0
            val region = manager.getRegion(id) ?: return@registerGlobalFunction 0.0
            val min = region.minimumPoint
            val max = region.maximumPoint
            (max.x() - min.x() + 1).toDouble() * (max.y() - min.y() + 1).toDouble() * (max.z() - min.z() + 1).toDouble()
        }

        r.registerGlobalFunction("getRegionCenter") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionCenter")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionCenter() expects a region id")
            val manager = manager(location) ?: return@registerGlobalFunction null
            val region = manager.getRegion(id) ?: return@registerGlobalFunction null
            val min = region.minimumPoint
            val max = region.maximumPoint
            val world = location.world ?: return@registerGlobalFunction null
            Location(
                world,
                (min.x() + max.x()) / 2.0,
                (min.y() + max.y()) / 2.0,
                (min.z() + max.z()) / 2.0
            )
        }
    }

    private fun requireLocation(plugin: LTLangPlugin, value: Any?, function: String): Location {
        if (!isAvailable(plugin)) throw RuntimeError("$function() requires the WorldGuard plugin to be installed")
        return GlobalFunctions.locationFromValue(value) ?: throw RuntimeError("$function() expects a location")
    }

    private fun manager(location: Location) = location.world?.let { WorldGuard.getInstance().platform.regionContainer.get(BukkitAdapter.adapt(it)) }

    private fun queryHasRegions(location: Location): Boolean =
        manager(location)?.getApplicableRegions(BukkitAdapter.asBlockVector(location))?.size()?.let { it > 0 } ?: false
}
