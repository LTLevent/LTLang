package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import com.ltlang.runtime.LTMap
import com.ltlang.runtime.RuntimeError
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.boss.BarColor
import org.bukkit.boss.BarStyle
import org.bukkit.boss.BossBar
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.scoreboard.DisplaySlot
import org.bukkit.scoreboard.Scoreboard
import org.bukkit.scoreboard.Team

object MinecraftModulesApi {

    private val bossBars = HashMap<String, BossBar>()
    private val teams = HashMap<String, Team>()
    private var mainScoreboard: Scoreboard? = null

    fun register(plugin: LTLangPlugin) {
        registerPotionApi(plugin)
        registerParticleApi(plugin)
        registerSoundApi(plugin)
        registerBossBarApi(plugin)
        registerScoreboardApi(plugin)
        registerTabListApi(plugin)
        registerRecipeApi(plugin)
        registerDisplayApi(plugin)
        registerTeamApi(plugin)
        registerWorldBorderApi(plugin)
    }

    private fun r() = LTLangRegistry

    private fun player(value: Any?): Player =
        GlobalFunctions.resolvePlayer(value) ?: throw RuntimeError("Expected a player")

    private fun location(value: Any?): Location =
        GlobalFunctions.locationFromValue(value) ?: throw RuntimeError("Expected a location")

    private fun itemStack(value: Any?): ItemStack? = when (value) {
        is ItemStack -> value
        is WrappedObject -> value.handle as? ItemStack
        is String -> runCatching { org.bukkit.Material.valueOf(value.uppercase()) }.getOrNull()?.let { ItemStack(it) }
        else -> null
    }

    private fun registerPotionApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("apply") { _, a ->
            val p = player(a.getOrNull(0))
            val typeName = a.getOrNull(1)?.toString()?.lowercase() ?: throw RuntimeError("potion_apply() expects a potion type")
            val duration = (a.getOrNull(2) as? Number)?.toInt() ?: 200
            val amplifier = (a.getOrNull(3) as? Number)?.toInt() ?: 0
            val key = org.bukkit.NamespacedKey.minecraft(typeName)
            val effectType = org.bukkit.Registry.EFFECT.get(key) ?: throw RuntimeError("Unknown potion effect '$typeName'")
            GlobalFunctions.runOnMain(plugin) { p.addPotionEffect(org.bukkit.potion.PotionEffect(effectType, duration, amplifier)) }
            null
        }
        r().registerGlobalFunction("clear") { _, a ->
            val p = player(a.getOrNull(0))
            GlobalFunctions.runOnMain(plugin) { p.activePotionEffects.forEach { eff -> p.removePotionEffect(eff.type) } }
            null
        }
        r().registerGlobalFunction("listPotionEffects") { _, a ->
            val p = player(a.getOrNull(0))
            LTArray(p.activePotionEffects.map { it.type.key.key as Any? }.toMutableList())
        }
        r().registerGlobalFunction("createPotionItem") { _, a ->
            val typeName = a.getOrNull(0)?.toString()?.lowercase() ?: throw RuntimeError("potion_createItem() expects a potion type")
            val item = ItemStack(org.bukkit.Material.POTION)
            val meta = item.itemMeta as? org.bukkit.inventory.meta.PotionMeta
            if (meta != null) {
                val potionType = org.bukkit.Registry.POTION.get(org.bukkit.NamespacedKey.minecraft(typeName))
                if (potionType != null) meta.basePotionType = potionType
                item.itemMeta = meta
            }
            WrappedObject("item", item)
        }
    }

    private fun registerParticleApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("spawn") { _, a ->
            val loc = location(a.getOrNull(0))
            val name = a.getOrNull(1)?.toString()?.uppercase() ?: throw RuntimeError("particle_spawn() expects a particle name")
            val count = (a.getOrNull(2) as? Number)?.toInt() ?: 1
            val offsetX = (a.getOrNull(3) as? Number)?.toDouble() ?: 0.0
            val offsetY = (a.getOrNull(4) as? Number)?.toDouble() ?: 0.0
            val offsetZ = (a.getOrNull(5) as? Number)?.toDouble() ?: 0.0
            val speed = (a.getOrNull(6) as? Number)?.toDouble() ?: 0.0
            val particle = runCatching { Particle.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown particle '$name'")
            GlobalFunctions.runOnMain(plugin) {
                loc.world?.spawnParticle(particle, loc, count, offsetX, offsetY, offsetZ, speed)
            }
            null
        }
        r().registerGlobalFunction("line") { _, a ->
            val from = location(a.getOrNull(0))
            val to = location(a.getOrNull(1))
            val name = a.getOrNull(2)?.toString()?.uppercase() ?: "FLAME"
            val step = (a.getOrNull(3) as? Number)?.toDouble() ?: 0.25
            val particle = runCatching { Particle.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown particle '$name'")
            GlobalFunctions.runOnMain(plugin) {
                val direction = to.toVector().subtract(from.toVector())
                val distance = direction.length()
                if (distance > 0) {
                    direction.normalize()
                    var travelled = 0.0
                    while (travelled <= distance) {
                        val point = from.clone().add(direction.clone().multiply(travelled))
                        point.world?.spawnParticle(particle, point, 1, 0.0, 0.0, 0.0, 0.0)
                        travelled += step
                    }
                }
            }
            null
        }
    }

    private fun registerSoundApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("play") { _, a ->
            val loc = location(a.getOrNull(0))
            val name = a.getOrNull(1)?.toString()?.uppercase() ?: throw RuntimeError("sound_play() expects a sound name")
            val volume = (a.getOrNull(2) as? Number)?.toFloat() ?: 1f
            val pitch = (a.getOrNull(3) as? Number)?.toFloat() ?: 1f
            val sound = runCatching { Sound.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown sound '$name'")
            GlobalFunctions.runOnMain(plugin) { loc.world?.playSound(loc, sound, volume, pitch) }
            null
        }
        r().registerGlobalFunction("playToPlayer") { _, a ->
            val p = player(a.getOrNull(0))
            val name = a.getOrNull(1)?.toString()?.uppercase() ?: throw RuntimeError("sound_playToPlayer() expects a sound name")
            val volume = (a.getOrNull(2) as? Number)?.toFloat() ?: 1f
            val pitch = (a.getOrNull(3) as? Number)?.toFloat() ?: 1f
            val sound = runCatching { Sound.valueOf(name) }.getOrNull() ?: throw RuntimeError("Unknown sound '$name'")
            GlobalFunctions.runOnMain(plugin) { p.playSound(p.location, sound, volume, pitch) }
            null
        }
        r().registerGlobalFunction("stop") { _, a ->
            val p = player(a.getOrNull(0))
            val name = a.getOrNull(1)?.toString()?.uppercase()
            GlobalFunctions.runOnMain(plugin) {
                if (name != null) runCatching { Sound.valueOf(name) }.getOrNull()?.let { p.stopSound(it) } else p.stopAllSounds()
            }
            null
        }
    }

    private fun registerBossBarApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("createBossbar") { _, a ->
            val id = a.getOrNull(0)?.toString() ?: throw RuntimeError("bossbar_create() expects an id")
            val title = a.getOrNull(1)?.toString() ?: ""
            val colorName = a.getOrNull(2)?.toString()?.uppercase() ?: "WHITE"
            val styleName = a.getOrNull(3)?.toString()?.uppercase() ?: "SOLID"
            val color = runCatching { BarColor.valueOf(colorName) }.getOrDefault(BarColor.WHITE)
            val style = runCatching { BarStyle.valueOf(styleName) }.getOrDefault(BarStyle.SOLID)
            val bar = Bukkit.createBossBar(title, color, style)
            bossBars[id] = bar
            null
        }
        r().registerGlobalFunction("setProgress") { _, a ->
            val id = a.getOrNull(0)?.toString() ?: ""
            val progress = (a.getOrNull(1) as? Number)?.toDouble() ?: 1.0
            bossBars[id]?.progress = progress.coerceIn(0.0, 1.0)
            null
        }
        r().registerGlobalFunction("setTitle") { _, a ->
            val id = a.getOrNull(0)?.toString() ?: ""
            bossBars[id]?.setTitle(a.getOrNull(1)?.toString() ?: "")
            null
        }
        r().registerGlobalFunction("bossbarAddPlayer") { _, a ->
            val id = a.getOrNull(0)?.toString() ?: ""
            val p = player(a.getOrNull(1))
            bossBars[id]?.addPlayer(p)
            null
        }
        r().registerGlobalFunction("bossbarRemovePlayer") { _, a ->
            val id = a.getOrNull(0)?.toString() ?: ""
            val p = player(a.getOrNull(1))
            bossBars[id]?.removePlayer(p)
            null
        }
        r().registerGlobalFunction("removeBossbar") { _, a ->
            val id = a.getOrNull(0)?.toString() ?: ""
            bossBars.remove(id)?.removeAll()
            null
        }
        r().registerGlobalFunction("setVisible") { _, a ->
            val id = a.getOrNull(0)?.toString() ?: ""
            bossBars[id]?.isVisible = (a.getOrNull(1) as? Boolean) ?: true
            null
        }
    }

    private fun registerScoreboardApi(plugin: LTLangPlugin) {
        fun board(): Scoreboard {
            var board = mainScoreboard
            if (board == null) {
                board = Bukkit.getScoreboardManager()?.newScoreboard ?: throw RuntimeError("Scoreboard manager is unavailable")
                mainScoreboard = board
            }
            return board
        }
        r().registerGlobalFunction("createSharedScoreboard") { _, a ->
            val displayName = a.getOrNull(0)?.toString() ?: "LTLang"
            val b = board()
            if (b.getObjective("ltlang_main") == null) {
                b.registerNewObjective("ltlang_main", "dummy", net.kyori.adventure.text.Component.text(displayName))
            }
            b.getObjective("ltlang_main")?.displaySlot = DisplaySlot.SIDEBAR
            null
        }
        r().registerGlobalFunction("setLine") { _, a ->
            val text = a.getOrNull(0)?.toString() ?: ""
            val score = (a.getOrNull(1) as? Number)?.toInt() ?: 0
            val objective = board().getObjective("ltlang_main") ?: throw RuntimeError("Call scoreboard_create() first")
            GlobalFunctions.runOnMain(plugin) { objective.getScore(text).score = score }
            null
        }
        r().registerGlobalFunction("removeLine") { _, a ->
            val text = a.getOrNull(0)?.toString() ?: ""
            GlobalFunctions.runOnMain(plugin) { board().resetScores(text) }
            null
        }
        r().registerGlobalFunction("show") { _, a ->
            val p = player(a.getOrNull(0))
            GlobalFunctions.runOnMain(plugin) { p.scoreboard = board() }
            null
        }
        r().registerGlobalFunction("hide") { _, a ->
            val p = player(a.getOrNull(0))
            GlobalFunctions.runOnMain(plugin) { Bukkit.getScoreboardManager()?.mainScoreboard?.let { p.scoreboard = it } }
            null
        }
    }

    private fun registerTabListApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("setHeader") { _, a ->
            val p = player(a.getOrNull(0))
            val header = a.getOrNull(1)?.toString() ?: ""
            val footer = a.getOrNull(2)?.toString() ?: ""
            GlobalFunctions.runOnMain(plugin) {
                p.sendPlayerListHeaderAndFooter(
                    net.kyori.adventure.text.Component.text(header),
                    net.kyori.adventure.text.Component.text(footer)
                )
            }
            null
        }
        r().registerGlobalFunction("setPlayerListName") { _, a ->
            val p = player(a.getOrNull(0))
            val name = a.getOrNull(1)?.toString() ?: p.name
            GlobalFunctions.runOnMain(plugin) { p.playerListName(net.kyori.adventure.text.Component.text(name)) }
            null
        }
    }

    private fun registerRecipeApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("addShaped") { _, a ->
            val key = a.getOrNull(0)?.toString() ?: throw RuntimeError("recipe_addShaped() expects a recipe key")
            val result = itemStack(a.getOrNull(1)) ?: throw RuntimeError("recipe_addShaped() expects a result item")
            val shape = (a.getOrNull(2) as? LTArray)?.items?.map { it.toString() } ?: throw RuntimeError("recipe_addShaped() expects a shape array")
            val ingredients = a.getOrNull(3) as? LTMap ?: throw RuntimeError("recipe_addShaped() expects an ingredient map")
            val namespacedKey = org.bukkit.NamespacedKey(plugin, key)
            val recipe = org.bukkit.inventory.ShapedRecipe(namespacedKey, result)
            recipe.shape(*shape.toTypedArray())
            for ((symbol, materialName) in ingredients.entries) {
                val material = runCatching { org.bukkit.Material.valueOf(materialName.toString().uppercase()) }.getOrNull()
                    ?: throw RuntimeError("Unknown material '$materialName' in recipe ingredients")
                recipe.setIngredient((symbol.toString())[0], material)
            }
            GlobalFunctions.runOnMain(plugin) { Bukkit.addRecipe(recipe) }
            null
        }
        r().registerGlobalFunction("addShapeless") { _, a ->
            val key = a.getOrNull(0)?.toString() ?: throw RuntimeError("recipe_addShapeless() expects a recipe key")
            val result = itemStack(a.getOrNull(1)) ?: throw RuntimeError("recipe_addShapeless() expects a result item")
            val ingredients = (a.getOrNull(2) as? LTArray)?.items ?: throw RuntimeError("recipe_addShapeless() expects an ingredient array")
            val namespacedKey = org.bukkit.NamespacedKey(plugin, key)
            val recipe = org.bukkit.inventory.ShapelessRecipe(namespacedKey, result)
            for (ingredient in ingredients) {
                val material = runCatching { org.bukkit.Material.valueOf(ingredient.toString().uppercase()) }.getOrNull()
                    ?: throw RuntimeError("Unknown material '$ingredient' in recipe ingredients")
                recipe.addIngredient(material)
            }
            GlobalFunctions.runOnMain(plugin) { Bukkit.addRecipe(recipe) }
            null
        }
        r().registerGlobalFunction("removeRecipe") { _, a ->
            val key = a.getOrNull(0)?.toString() ?: throw RuntimeError("recipe_remove() expects a recipe key")
            GlobalFunctions.runOnMain(plugin) { Bukkit.removeRecipe(org.bukkit.NamespacedKey(plugin, key)) }
            null
        }
    }

    private fun registerDisplayApi(plugin: LTLangPlugin) {
        r().registerGlobalFunction("spawnText") { _, a ->
            val loc = location(a.getOrNull(0))
            val text = a.getOrNull(1)?.toString() ?: ""
            var entity: org.bukkit.entity.TextDisplay? = null
            GlobalFunctions.runOnMain(plugin) {
                entity = loc.world?.spawn(loc, org.bukkit.entity.TextDisplay::class.java) { td ->
                    td.text(net.kyori.adventure.text.Component.text(text))
                }
            }
            entity?.let { WrappedObject("entity", it) }
        }
        r().registerGlobalFunction("setText") { _, a ->
            val wrapped = a.getOrNull(0) as? WrappedObject
            val display = wrapped?.handle as? org.bukkit.entity.TextDisplay ?: throw RuntimeError("display_setText() expects a text display entity")
            val text = a.getOrNull(1)?.toString() ?: ""
            GlobalFunctions.runOnMain(plugin) { display.text(net.kyori.adventure.text.Component.text(text)) }
            null
        }
        r().registerGlobalFunction("spawnItem") { _, a ->
            val loc = location(a.getOrNull(0))
            val item = itemStack(a.getOrNull(1)) ?: throw RuntimeError("display_spawnItem() expects an item")
            var entity: org.bukkit.entity.ItemDisplay? = null
            GlobalFunctions.runOnMain(plugin) {
                entity = loc.world?.spawn(loc, org.bukkit.entity.ItemDisplay::class.java) { id -> id.setItemStack(item) }
            }
            entity?.let { WrappedObject("entity", it) }
        }
    }

    private fun registerTeamApi(plugin: LTLangPlugin) {
        fun board(): Scoreboard = mainScoreboard ?: Bukkit.getScoreboardManager()?.mainScoreboard?.also { mainScoreboard = it }
            ?: throw RuntimeError("Scoreboard manager is unavailable")

        r().registerGlobalFunction("createTeam") { _, a ->
            val name = a.getOrNull(0)?.toString() ?: throw RuntimeError("team_create() expects a team name")
            val b = board()
            val team = b.getTeam(name) ?: b.registerNewTeam(name)
            teams[name] = team
            null
        }
        r().registerGlobalFunction("teamAddPlayer") { _, a ->
            val name = a.getOrNull(0)?.toString() ?: ""
            val p = player(a.getOrNull(1))
            teams[name]?.addEntry(p.name)
            null
        }
        r().registerGlobalFunction("teamRemovePlayer") { _, a ->
            val name = a.getOrNull(0)?.toString() ?: ""
            val p = player(a.getOrNull(1))
            teams[name]?.removeEntry(p.name)
            null
        }
        r().registerGlobalFunction("setColor") { _, a ->
            val name = a.getOrNull(0)?.toString() ?: ""
            val colorName = a.getOrNull(1)?.toString()?.lowercase()?.replace("_", "") ?: "white"
            val color = net.kyori.adventure.text.format.NamedTextColor.NAMES.value(colorName)
                ?: net.kyori.adventure.text.format.NamedTextColor.WHITE
            teams[name]?.color(color)
            null
        }
        r().registerGlobalFunction("setPrefix") { _, a ->
            val name = a.getOrNull(0)?.toString() ?: ""
            val prefix = a.getOrNull(1)?.toString() ?: ""
            teams[name]?.prefix(net.kyori.adventure.text.Component.text(prefix))
            null
        }
        r().registerGlobalFunction("setSuffix") { _, a ->
            val name = a.getOrNull(0)?.toString() ?: ""
            val suffix = a.getOrNull(1)?.toString() ?: ""
            teams[name]?.suffix(net.kyori.adventure.text.Component.text(suffix))
            null
        }
        r().registerGlobalFunction("setFriendlyFire") { _, a ->
            val name = a.getOrNull(0)?.toString() ?: ""
            teams[name]?.setAllowFriendlyFire((a.getOrNull(1) as? Boolean) ?: false)
            null
        }
        r().registerGlobalFunction("removeTeam") { _, a ->
            val name = a.getOrNull(0)?.toString() ?: ""
            teams.remove(name)?.unregister()
            null
        }
    }

    private fun registerWorldBorderApi(plugin: LTLangPlugin) {
        fun world(value: Any?): org.bukkit.World = when (value) {
            is org.bukkit.World -> value
            is WrappedObject -> value.handle as? org.bukkit.World ?: throw RuntimeError("Expected a world")
            is String -> Bukkit.getWorld(value) ?: throw RuntimeError("Unknown world '$value'")
            else -> throw RuntimeError("Expected a world")
        }

        r().registerGlobalFunction("setSize") { _, a ->
            val world = world(a.getOrNull(0))
            val size = (a.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("worldborder_setSize() expects a size")
            GlobalFunctions.runOnMain(plugin) { world.worldBorder.size = size }
            null
        }
        r().registerGlobalFunction("setSizeGradual") { _, a ->
            val world = world(a.getOrNull(0))
            val size = (a.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("worldborder_setSizeGradual() expects a size")
            val seconds = (a.getOrNull(2) as? Number)?.toLong() ?: 0L
            GlobalFunctions.runOnMain(plugin) { world.worldBorder.setSize(size, seconds) }
            null
        }
        r().registerGlobalFunction("setCenter") { _, a ->
            val world = world(a.getOrNull(0))
            val x = (a.getOrNull(1) as? Number)?.toDouble() ?: throw RuntimeError("worldborder_setCenter() expects x,z")
            val z = (a.getOrNull(2) as? Number)?.toDouble() ?: throw RuntimeError("worldborder_setCenter() expects x,z")
            GlobalFunctions.runOnMain(plugin) { world.worldBorder.setCenter(x, z) }
            null
        }
        r().registerGlobalFunction("getSize") { _, a -> world(a.getOrNull(0)).worldBorder.size }
        r().registerGlobalFunction("setWarningDistance") { _, a ->
            val world = world(a.getOrNull(0))
            val distance = (a.getOrNull(1) as? Number)?.toInt() ?: 5
            GlobalFunctions.runOnMain(plugin) { world.worldBorder.warningDistance = distance }
            null
        }
        r().registerGlobalFunction("setDamageAmount") { _, a ->
            val world = world(a.getOrNull(0))
            val amount = (a.getOrNull(1) as? Number)?.toDouble() ?: 0.2
            GlobalFunctions.runOnMain(plugin) { world.worldBorder.damageAmount = amount }
            null
        }
        r().registerGlobalFunction("getCenter") { _, a ->
            val center = world(a.getOrNull(0)).worldBorder.center
            val map = LTMap()
            map.entries["x"] = center.x
            map.entries["z"] = center.z
            map
        }
        r().registerGlobalFunction("isInside") { _, a ->
            val world = world(a.getOrNull(0))
            val loc = location(a.getOrNull(1))
            world.worldBorder.isInside(loc)
        }
        r().registerGlobalFunction("reset") { _, a ->
            val world = world(a.getOrNull(0))
            GlobalFunctions.runOnMain(plugin) { world.worldBorder.reset() }
            null
        }
        r().registerGlobalFunction("getWarningDistance") { _, a -> world(a.getOrNull(0)).worldBorder.warningDistance.toLong() }
        r().registerGlobalFunction("getDamageAmount") { _, a -> world(a.getOrNull(0)).worldBorder.damageAmount }
        r().registerGlobalFunction("setWarningTime") { _, a ->
            val world = world(a.getOrNull(0))
            val seconds = (a.getOrNull(1) as? Number)?.toInt() ?: 15
            GlobalFunctions.runOnMain(plugin) { world.worldBorder.warningTime = seconds }
            null
        }
        r().registerGlobalFunction("getWarningTime") { _, a -> world(a.getOrNull(0)).worldBorder.warningTime.toLong() }
        r().registerGlobalFunction("getMaxSize") { _, a -> world(a.getOrNull(0)).worldBorder.maxSize }
    }
}
