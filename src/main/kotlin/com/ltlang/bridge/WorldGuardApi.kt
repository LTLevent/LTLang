package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.runtime.RuntimeError
import com.sk89q.worldedit.bukkit.BukkitAdapter
import com.sk89q.worldguard.WorldGuard
import org.bukkit.Location

/**
 * Implements the WorldGuardAPI entry of the API list with a single,
 * conservative query: isRegionProtected(location), which reports whether a
 * location falls inside any WorldGuard region at all. WorldGuard's full
 * region/flag API (creating regions, checking specific flags, membership)
 * is deliberately not wrapped here, since its classes vary across
 * WorldGuard versions and getting them wrong without a real compiler to
 * check against risks a broken build; this one query uses only
 * WorldGuard's most stable entry points (WorldGuard.getInstance(),
 * RegionContainer.get(world).getApplicableRegions(location)).
 *
 * WorldGuard is a soft dependency (see plugin.yml / build.gradle.kts). If
 * it is not installed, isRegionProtected() throws instead of silently
 * returning false.
 */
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
    }

    private fun queryHasRegions(location: Location): Boolean {
        val world = location.world ?: return false
        val container = WorldGuard.getInstance().platform.regionContainer
        val manager = container.get(BukkitAdapter.adapt(world)) ?: return false
        val point = BukkitAdapter.asBlockVector(location)
        return manager.getApplicableRegions(point).size() > 0
    }
}
