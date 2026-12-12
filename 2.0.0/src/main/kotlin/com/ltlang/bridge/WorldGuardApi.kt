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
            val location = GlobalFunctions.locationOf(args.getOrNull(0)) ?: throw RuntimeError("isRegionProtected() expects a location")
            queryHasRegions(location)
        }
        r.registerGlobalFunction("getRegionIds") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionIds")
            val manager = managerAt(location) ?: return@registerGlobalFunction com.ltlang.runtime.LTArray(mutableListOf())
            com.ltlang.runtime.LTArray(manager.getApplicableRegions(BukkitAdapter.asBlockVector(location)).regions.map { it.id as Any? }.toMutableList())
        }
        r.registerGlobalFunction("getRegionCount") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionCount")
            managerAt(location)?.getApplicableRegions(BukkitAdapter.asBlockVector(location))?.size()?.toLong() ?: 0L
        }
        r.registerGlobalFunction("isInRegion") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "isInRegion")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("isInRegion() expects a region id")
            managerAt(location)?.getApplicableRegions(BukkitAdapter.asBlockVector(location))?.regions?.any { it.id.equals(id, true) } ?: false
        }
        r.registerGlobalFunction("hasAnyRegion") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "hasAnyRegion")
            (managerAt(location)?.getApplicableRegions(BukkitAdapter.asBlockVector(location))?.size() ?: 0) > 0
        }
        r.registerGlobalFunction("getRegionPriority") { _, args ->
            val location = requireLocation(plugin, args.getOrNull(0), "getRegionPriority")
            val id = args.getOrNull(1)?.toString() ?: throw RuntimeError("getRegionPriority() expects a region id")
            val manager = managerAt(location) ?: return@registerGlobalFunction null
            manager.getRegion(id)?.priority
        }
    }

    private fun requireLocation(plugin: LTLangPlugin, value: Any?, function: String): Location {
        if (!isAvailable(plugin)) throw RuntimeError("$function() requires the WorldGuard plugin to be installed")
        return GlobalFunctions.locationOf(value) ?: throw RuntimeError("$function() expects a location")
    }

    private fun managerAt(location: Location) = location.world?.let { WorldGuard.getInstance().platform.regionContainer.get(BukkitAdapter.adapt(it)) }

    private fun queryHasRegions(location: Location): Boolean =
        managerAt(location)?.getApplicableRegions(BukkitAdapter.asBlockVector(location))?.size()?.let { it > 0 } ?: false
}
