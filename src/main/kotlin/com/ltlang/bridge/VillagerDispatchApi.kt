package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import com.ltlang.config.ConfigManager
import com.ltlang.runtime.RuntimeError
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.Particle
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.entity.Enemy
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.Villager
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.CreatureSpawnEvent
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.event.player.PlayerTeleportEvent
import org.bukkit.event.world.ChunkLoadEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.util.Vector
import org.bukkit.util.io.BukkitObjectInputStream
import org.bukkit.util.io.BukkitObjectOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.sqrt

object VillagerDispatchApi : Listener {

    private const val SCAN_INTERVAL = 5L
    private const val JUMP_VELOCITY = 0.42
    private const val ROLE_SELECTION = "selection"
    private const val ROLE_ACCEPT = "accept"
    private const val ROLE_CANCEL = "cancel"

    private val MESSAGES = mapOf(
        "selection-start" to "Hedef Oku ile bir bloğa sağ tıkla, sonra Kabul Et ile gönder. Vazgeçmek için İptal Et.",
        "target-set" to "Hedef seçildi. Göndermek için Kabul Et'e sağ tıkla.",
        "target-invalid" to "Bu konum geçersiz. Varlığın durabileceği bir yer seç.",
        "target-world" to "Hedef, varlığın bulunduğu dünyada olmalı.",
        "no-target" to "Önce Hedef Oku ile bir konum seç.",
        "accepted" to "Varlık gönderildi. Envanterin ve konumun geri verildi.",
        "cancelled" to "Gönderme iptal edildi. Envanterin ve konumun geri verildi.",
        "entity-gone" to "Varlık artık yok, seçim iptal edildi. Envanterin geri verildi."
    )
    private val ITEM_NAMES = mapOf("selection" to "Hedef Oku", "accept" to "Kabul Et", "cancel" to "İptal Et")

    private class Settings(config: ConfigManager) {
        val autoManageVillagers = config.getBoolean("villager.auto-manage", true)
        val vision = config.getDouble("villager.dispatch.vision-radius", 16.0)
        val arriveRadius = config.getDouble("villager.dispatch.arrive-radius", 1.5)
        val holdTicks = config.getLong("villager.dispatch.hold-ticks", 200L)
        val territory = config.getDouble("villager.territory-radius", 24.0)
        val moveSpeed = config.getDouble("villager.move-speed", 0.2)
        val damage = config.getDouble("villager.combat.attack-damage", 4.0)
        val reach = config.getDouble("villager.combat.reach", 2.5)
        val cooldown = config.getLong("villager.combat.attack-cooldown-ticks", 20L)
        val nightStart = config.getLong("villager.night.start", 13000L)
        val nightEnd = config.getLong("villager.night.end", 23000L)
        val defenseRadius = config.getDouble("villager.night.defense-radius", 8.0)
        val selectionTool = material(config, "villager.dispatch.tools.selection", Material.ARROW)
        val acceptTool = material(config, "villager.dispatch.tools.accept", Material.LIME_DYE)
        val cancelTool = material(config, "villager.dispatch.tools.cancel", Material.RED_DYE)

        private fun material(config: ConfigManager, path: String, default: Material): Material =
            Material.matchMaterial(config.getString(path, default.name)) ?: default
    }

    private class AgentState(val entity: LivingEntity, var frozen: Boolean) {
        var enemy: LivingEntity? = null
        var lastAttack = 0L
        var mission: Location? = null
        var arrivedAt = -1L
    }

    private class Selection(
        val playerId: UUID,
        val entityId: UUID,
        val location: Location,
        val contents: Array<ItemStack?>,
        val heldSlot: Int
    ) {
        var target: Location? = null
    }

    private class SavedState(
        val entityId: UUID,
        val location: Location,
        val heldSlot: Int,
        val contents: Array<ItemStack?>
    )

    private lateinit var plugin: LTLangPlugin
    private lateinit var cfg: Settings
    private lateinit var keyHome: NamespacedKey
    private lateinit var keyMission: NamespacedKey
    private lateinit var keyRole: NamespacedKey
    private var started = false
    private var tickCount = 0L
    private val agents = HashMap<UUID, AgentState>()
    private val selections = HashMap<UUID, Selection>()

    fun register(p: LTLangPlugin) {
        if (started) return
        started = true
        plugin = p
        cfg = Settings(p.configManager)
        keyHome = NamespacedKey(p, "dispatch_home")
        keyMission = NamespacedKey(p, "dispatch_mission")
        keyRole = NamespacedKey(p, "dispatch_role")
        p.server.pluginManager.registerEvents(this, p)
        Bukkit.getScheduler().runTaskTimer(p, Runnable { tick() }, 1L, 1L)
        if (cfg.autoManageVillagers) {
            for (world in Bukkit.getWorlds()) {
                for (chunk in world.loadedChunks) registerChunk(chunk)
            }
        }
        registerFunctions()
    }

    fun shutdown() {
        if (!started) return
        selections.clear()
        agents.values.forEach { it.frozen = false }
        agents.clear()
        started = false
    }

    private fun registerChunk(chunk: Chunk) {
        for (entity in chunk.entities) {
            if (entity is Villager) agent(entity)
        }
    }

    private fun tick() {
        tickCount++
        val scan = tickCount % SCAN_INTERVAL == 0L

        for (sel in selections.values.toList()) {
            val entity = agents[sel.entityId]?.entity
            if (entity == null || !entity.isValid || entity.isDead) {
                restore(sel)
                Bukkit.getPlayer(sel.playerId)?.sendMessage(Component.text(MESSAGES.getValue("entity-gone")))
            }
        }

        for (agent in agents.values.toList()) updateAgent(agent, scan)
    }

    private fun updateAgent(a: AgentState, scan: Boolean) {
        val e = a.entity
        if (!e.isValid || e.isDead) {
            agents.remove(e.uniqueId)
            return
        }
        if (a.frozen) {
            stop(e)
            return
        }

        val mission = a.mission
        if (mission != null && mission.world != e.world) {
            completeMission(a)
            return
        }

        val radius = when {
            mission != null -> cfg.vision
            isNight(e) && e !is Enemy -> cfg.defenseRadius
            else -> 0.0
        }
        if (scan) a.enemy = if (radius > 0) nearestEnemy(e, radius) else null
        val enemy = a.enemy?.takeIf {
            radius > 0 && isValidTarget(e, it) && it.world == e.world &&
                it.location.distance(e.location) <= radius + 2
        }
        a.enemy = enemy

        if (enemy != null) {
            engage(a, enemy)
            return
        }
        if (mission != null) {
            goTo(a, mission)
            return
        }

        val home = home(e)
        if (home != null && home.world == e.world && horizontal(e.location, home) > cfg.territory) {
            move(e, home)
        } else {
            stop(e)
        }
    }

    private fun engage(a: AgentState, enemy: LivingEntity) {
        val e = a.entity
        if (enemy.location.distance(e.location) > cfg.reach) {
            move(e, enemy.location)
            return
        }
        stop(e)
        face(e, enemy.location)
        if (tickCount - a.lastAttack >= cfg.cooldown) {
            a.lastAttack = tickCount
            enemy.damage(cfg.damage, e)
        }
    }

    private fun goTo(a: AgentState, dest: Location) {
        val e = a.entity
        if (horizontal(e.location, dest) > cfg.arriveRadius) {
            move(e, dest)
            return
        }
        stop(e)
        if (a.arrivedAt < 0) {
            a.arrivedAt = tickCount
            fire("on_entity_arrive", mapOf("entity" to e, "location" to dest))
        }
        if (tickCount - a.arrivedAt >= cfg.holdTicks) completeMission(a)
    }

    private fun completeMission(a: AgentState) {
        val location = a.mission ?: return
        a.mission = null
        a.arrivedAt = -1L
        writeLoc(a.entity, keyMission, null)
        fire("on_entity_dispatch_complete", mapOf("entity" to a.entity, "location" to location))
    }

    private fun move(e: LivingEntity, dest: Location) {
        val dx = dest.x - e.location.x
        val dz = dest.z - e.location.z
        val d = sqrt(dx * dx + dz * dz)
        if (d < 0.1) {
            stop(e)
            return
        }
        val nx = dx / d
        val nz = dz / d
        val jump = e.isOnGround && blockedAhead(e, nx, nz)
        val vy = if (jump) JUMP_VELOCITY else e.velocity.y
        e.velocity = Vector(nx * cfg.moveSpeed, vy, nz * cfg.moveSpeed)
        e.setRotation(yaw(dx, dz), 0f)
    }

    private fun blockedAhead(e: Entity, nx: Double, nz: Double): Boolean {
        val ahead = e.location.clone().add(nx * 0.6, 0.0, nz * 0.6)
        val feet = ahead.block
        val head = ahead.clone().add(0.0, 1.0, 0.0).block
        return feet.type.isSolid && !head.type.isSolid
    }

    private fun stop(e: Entity) {
        e.velocity = Vector(0.0, e.velocity.y, 0.0)
    }

    private fun face(e: Entity, loc: Location) {
        e.setRotation(yaw(loc.x - e.location.x, loc.z - e.location.z), 0f)
    }

    private fun yaw(dx: Double, dz: Double): Float = Math.toDegrees(atan2(-dx, dz)).toFloat()

    private fun isValidTarget(self: Entity, other: Entity): Boolean {
        if (other == self || other !is LivingEntity || !other.isValid || other.isDead) return false
        if (other is Player && other.gameMode != GameMode.SURVIVAL && other.gameMode != GameMode.ADVENTURE) return false
        return if (self is Enemy) other !is Enemy else other is Enemy
    }

    private fun nearestEnemy(self: Entity, radius: Double): LivingEntity? =
        self.getNearbyEntities(radius, radius, radius)
            .filter { isValidTarget(self, it) }
            .minByOrNull { it.location.distanceSquared(self.location) } as? LivingEntity

    private fun horizontal(a: Location, b: Location): Double {
        val dx = a.x - b.x
        val dz = a.z - b.z
        return sqrt(dx * dx + dz * dz)
    }

    private fun isNight(e: Entity): Boolean {
        val time = e.world.time % 24000L
        return time >= cfg.nightStart && time < cfg.nightEnd
    }

    private fun agent(e: LivingEntity): AgentState {
        val old = agents[e.uniqueId]
        if (old != null && old.entity == e) return old
        if (home(e) == null) writeLoc(e, keyHome, e.location)
        e.setAI(false)
        val agent = AgentState(e, old?.frozen ?: false)
        agent.mission = readLoc(e, keyMission)
        agents[e.uniqueId] = agent
        return agent
    }

    private fun home(e: Entity): Location? = readLoc(e, keyHome)

    private fun writeLoc(entity: Entity, key: NamespacedKey, loc: Location?) {
        if (loc == null) {
            entity.persistentDataContainer.remove(key)
            return
        }
        val world = loc.world ?: return
        entity.persistentDataContainer.set(
            key,
            PersistentDataType.STRING,
            "${world.name};${loc.x};${loc.y};${loc.z}"
        )
    }

    private fun readLoc(entity: Entity, key: NamespacedKey): Location? {
        val raw = entity.persistentDataContainer.get(key, PersistentDataType.STRING) ?: return null
        val parts = raw.split(";")
        if (parts.size != 4) return null
        val world = Bukkit.getWorld(parts[0]) ?: return null
        val x = parts[1].toDoubleOrNull() ?: return null
        val y = parts[2].toDoubleOrNull() ?: return null
        val z = parts[3].toDoubleOrNull() ?: return null
        return Location(world, x, y, z)
    }

    private fun stateFile(playerId: UUID): File =
        File(File(plugin.dataFolder, "dispatch-selections").apply { mkdirs() }, "$playerId.state")

    private fun saveState(sel: Selection) {
        val bytes = ByteArrayOutputStream()
        BukkitObjectOutputStream(bytes).use { out ->
            out.writeUTF(sel.entityId.toString())
            out.writeUTF(sel.location.world?.name ?: "")
            out.writeDouble(sel.location.x)
            out.writeDouble(sel.location.y)
            out.writeDouble(sel.location.z)
            out.writeFloat(sel.location.yaw)
            out.writeFloat(sel.location.pitch)
            out.writeInt(sel.heldSlot)
            out.writeInt(sel.contents.size)
            for (item in sel.contents) out.writeObject(item)
        }
        stateFile(sel.playerId).writeText(Base64.getEncoder().encodeToString(bytes.toByteArray()))
    }

    private fun readState(playerId: UUID): SavedState? {
        val file = stateFile(playerId)
        if (!file.exists()) return null
        return try {
            BukkitObjectInputStream(ByteArrayInputStream(Base64.getDecoder().decode(file.readText()))).use { inp ->
                val entityId = UUID.fromString(inp.readUTF())
                val world = Bukkit.getWorld(inp.readUTF())
                val x = inp.readDouble()
                val y = inp.readDouble()
                val z = inp.readDouble()
                val yaw = inp.readFloat()
                val pitch = inp.readFloat()
                val heldSlot = inp.readInt()
                val size = inp.readInt()
                val contents = Array<ItemStack?>(size) { inp.readObject() as ItemStack? }
                if (world == null) null
                else SavedState(entityId, Location(world, x, y, z, yaw, pitch), heldSlot, contents)
            }
        } catch (e: Exception) {
            plugin.ltLogger.error("Could not read dispatch state for $playerId: ${e.message}", e)
            null
        }
    }

    private fun start(player: Player, entity: LivingEntity): Boolean {
        if (selections.containsKey(player.uniqueId)) {
            throw RuntimeError("This player is already selecting a dispatch target")
        }
        val state = agent(entity)
        if (state.mission != null) throw RuntimeError("This entity is already on a dispatch mission")
        if (state.frozen) throw RuntimeError("This entity is already being selected by another player")

        val inv = player.inventory
        val sel = Selection(
            player.uniqueId,
            entity.uniqueId,
            player.location.clone(),
            inv.contents.map { it?.clone() }.toTypedArray(),
            inv.heldItemSlot
        )
        saveState(sel)
        selections[player.uniqueId] = sel
        state.frozen = true

        inv.clear()
        inv.setItem(0, tool(ROLE_SELECTION, cfg.selectionTool, ITEM_NAMES.getValue("selection")))
        inv.setItem(7, tool(ROLE_ACCEPT, cfg.acceptTool, ITEM_NAMES.getValue("accept")))
        inv.setItem(8, tool(ROLE_CANCEL, cfg.cancelTool, ITEM_NAMES.getValue("cancel")))
        inv.heldItemSlot = 0

        say(player, "selection-start")
        fire("on_entity_dispatch_start", mapOf("player" to player, "entity" to entity))
        return true
    }

    private fun pickTarget(p: Player, sel: Selection, block: Block, face: BlockFace) {
        val target = block.getRelative(face).location.add(0.5, 0.0, 0.5)
        val entityWorld = agents[sel.entityId]?.entity?.world
        if (entityWorld != null && entityWorld != target.world) {
            say(p, "target-world")
            return
        }
        if (!isStandable(target)) {
            say(p, "target-invalid")
            return
        }
        sel.target = target
        target.world?.spawnParticle(Particle.HAPPY_VILLAGER, target.clone().add(0.0, 1.0, 0.0), 12)
        p.sendActionBar(Component.text("Hedef: ${target.blockX}, ${target.blockY}, ${target.blockZ}"))
        say(p, "target-set")
    }

    private fun accept(p: Player, sel: Selection) {
        val target = sel.target
        if (target == null) {
            say(p, "no-target")
            return
        }
        val state = agents[sel.entityId]
        restore(sel)
        if (state == null) return

        val e = state.entity
        state.mission = target
        state.arrivedAt = -1L
        state.enemy = null
        writeLoc(e, keyMission, target)

        say(p, "accepted")
        fire("on_entity_dispatch_accept", mapOf("player" to p, "entity" to e, "location" to target))
    }

    private fun abort(p: Player, sel: Selection) {
        restore(sel)
        say(p, "cancelled")
        fire("on_entity_dispatch_cancel", mapOf("player" to p, "entity" to agents[sel.entityId]?.entity))
    }

    private fun restore(sel: Selection) {
        selections.remove(sel.playerId)
        agents[sel.entityId]?.frozen = false
        val p = Bukkit.getPlayer(sel.playerId) ?: return
        stateFile(sel.playerId).delete()
        p.inventory.contents = sel.contents
        p.inventory.heldItemSlot = sel.heldSlot
        p.teleport(sel.location)
    }

    private fun isStandable(loc: Location): Boolean {
        val feet = loc.block
        val head = loc.clone().add(0.0, 1.0, 0.0).block
        val ground = loc.clone().add(0.0, -1.0, 0.0).block
        return !feet.type.isSolid && !head.type.isSolid && ground.type.isSolid
    }

    private fun tool(role: String, material: Material, name: String): ItemStack {
        val item = ItemStack(material)
        item.editMeta { meta ->
            meta.displayName(Component.text(name))
            meta.persistentDataContainer.set(keyRole, PersistentDataType.STRING, role)
        }
        return item
    }

    private fun role(item: ItemStack?): String? =
        item?.itemMeta?.persistentDataContainer?.get(keyRole, PersistentDataType.STRING)

    private fun isSelecting(playerId: UUID): Boolean = selections.containsKey(playerId)

    private fun say(p: Player, key: String) {
        p.sendMessage(Component.text(MESSAGES[key] ?: key))
    }

    private fun fire(event: String, values: Map<String, Any?>) {
        ProgrammaticEvents.dispatch(plugin, plugin.scriptManager, event, values)
    }

    private fun entity(value: Any?): Entity? = when (value) {
        is Entity -> value
        is WrappedObject -> value.handle as? Entity
        else -> null
    }

    private fun living(value: Any?, fn: String): LivingEntity {
        val entity = entity(value) ?: throw RuntimeError("$fn() expects an entity")
        if (entity is Player) throw RuntimeError("$fn() cannot be used on players")
        return entity as? LivingEntity ?: throw RuntimeError("$fn() expects a living entity (mobs, animals, villagers, etc.)")
    }

    private fun mainThreadOnly(name: String) {
        if (!Bukkit.isPrimaryThread()) throw RuntimeError("$name() must be called on the main server thread")
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onMove(e: PlayerMoveEvent) {
        if (!isSelecting(e.player.uniqueId) || !e.hasChangedPosition()) return
        val locked = e.from.clone()
        locked.yaw = e.to.yaw
        locked.pitch = e.to.pitch
        e.setTo(locked)
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onTeleport(e: PlayerTeleportEvent) {
        if (isSelecting(e.player.uniqueId)) e.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    fun onInteract(e: PlayerInteractEvent) {
        val p = e.player
        val sel = selections[p.uniqueId] ?: return
        e.isCancelled = true
        if (e.hand != EquipmentSlot.HAND) return

        val rightClick = e.action == Action.RIGHT_CLICK_AIR || e.action == Action.RIGHT_CLICK_BLOCK
        when (role(e.item)) {
            ROLE_SELECTION -> {
                val block = e.clickedBlock ?: return
                if (e.action == Action.RIGHT_CLICK_BLOCK) pickTarget(p, sel, block, e.blockFace)
            }
            ROLE_ACCEPT -> if (rightClick) accept(p, sel)
            ROLE_CANCEL -> if (rightClick) abort(p, sel)
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onDrop(e: PlayerDropItemEvent) {
        if (isSelecting(e.player.uniqueId)) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onSwapHands(e: PlayerSwapHandItemsEvent) {
        if (isSelecting(e.player.uniqueId)) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onInventoryClick(e: InventoryClickEvent) {
        val p = e.whoClicked as? Player ?: return
        if (isSelecting(p.uniqueId)) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onBlockBreak(e: BlockBreakEvent) {
        if (isSelecting(e.player.uniqueId)) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onBlockPlace(e: BlockPlaceEvent) {
        if (isSelecting(e.player.uniqueId)) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onShootBow(e: EntityShootBowEvent) {
        val p = e.entity as? Player ?: return
        if (isSelecting(p.uniqueId)) e.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onProjectileLaunch(e: ProjectileLaunchEvent) {
        val p = e.entity.shooter as? Player ?: return
        if (isSelecting(p.uniqueId)) e.isCancelled = true
    }

    @EventHandler
    fun onJoin(e: PlayerJoinEvent) {
        val p = e.player
        val state = readState(p.uniqueId) ?: return
        stateFile(p.uniqueId).delete()
        agents[state.entityId]?.frozen = false
        p.inventory.contents = state.contents
        p.inventory.heldItemSlot = state.heldSlot
        Bukkit.getScheduler().runTask(plugin, Runnable { p.teleport(state.location) })
        p.sendMessage(Component.text(MESSAGES.getValue("cancelled")))
    }

    @EventHandler
    fun onQuit(e: PlayerQuitEvent) {
        val sel = selections.remove(e.player.uniqueId) ?: return
        agents[sel.entityId]?.frozen = false
    }

    @EventHandler
    fun onChunkLoad(e: ChunkLoadEvent) {
        if (cfg.autoManageVillagers) registerChunk(e.chunk)
    }

    @EventHandler
    fun onSpawn(e: CreatureSpawnEvent) {
        val villager = e.entity as? Villager ?: return
        if (cfg.autoManageVillagers) agent(villager)
    }

    @EventHandler
    fun onDeath(e: EntityDeathEvent) {
        agents.remove(e.entity.uniqueId)
    }

    private fun registerFunctions() {
        val r = LTLangRegistry

        r.registerGlobalFunction("startEntityDispatch") { _, args ->
            mainThreadOnly("startEntityDispatch")
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0))
                ?: throw RuntimeError("startEntityDispatch() expects a player")
            start(player, living(args.getOrNull(1), "startEntityDispatch"))
        }

        r.registerGlobalFunction("cancelEntityDispatch") { _, args ->
            mainThreadOnly("cancelEntityDispatch")
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0))
                ?: throw RuntimeError("cancelEntityDispatch() expects a player")
            val sel = selections[player.uniqueId] ?: return@registerGlobalFunction false
            abort(player, sel)
            true
        }

        r.registerGlobalFunction("isEntityDispatchSelecting") { _, args ->
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0))
                ?: throw RuntimeError("isEntityDispatchSelecting() expects a player")
            isSelecting(player.uniqueId)
        }

        r.registerGlobalFunction("isEntityDispatched") { _, args ->
            val entity = entity(args.getOrNull(0)) ?: throw RuntimeError("isEntityDispatched() expects an entity")
            agents[entity.uniqueId]?.mission != null
        }

        r.registerGlobalFunction("recallEntity") { _, args ->
            mainThreadOnly("recallEntity")
            val entity = entity(args.getOrNull(0)) ?: throw RuntimeError("recallEntity() expects an entity")
            val state = agents[entity.uniqueId] ?: return@registerGlobalFunction false
            if (state.mission == null) return@registerGlobalFunction false
            completeMission(state)
            true
        }

        r.registerGlobalFunction("setEntityHome") { _, args ->
            mainThreadOnly("setEntityHome")
            val entity = living(args.getOrNull(0), "setEntityHome")
            val location = GlobalFunctions.locationFromValue(args.getOrNull(1))
                ?: throw RuntimeError("setEntityHome() expects a location")
            agent(entity)
            writeLoc(entity, keyHome, location.clone())
            true
        }

        r.registerGlobalFunction("getEntityHome") { _, args ->
            val entity = entity(args.getOrNull(0)) ?: throw RuntimeError("getEntityHome() expects an entity")
            home(entity)
        }

        r.registerGlobalFunction("clearEntityHome") { _, args ->
            mainThreadOnly("clearEntityHome")
            val entity = living(args.getOrNull(0), "clearEntityHome")
            writeLoc(entity, keyHome, null)
            true
        }

        r.registerGlobalFunction("getEntityMission") { _, args ->
            val entity = entity(args.getOrNull(0)) ?: throw RuntimeError("getEntityMission() expects an entity")
            agents[entity.uniqueId]?.mission
        }

        r.registerGlobalFunction("getEntityDispatchTarget") { _, args ->
            val player = GlobalFunctions.resolvePlayer(args.getOrNull(0))
                ?: throw RuntimeError("getEntityDispatchTarget() expects a player")
            selections[player.uniqueId]?.target
        }

        r.registerGlobalFunction("isEntityManaged") { _, args ->
            val entity = entity(args.getOrNull(0)) ?: throw RuntimeError("isEntityManaged() expects an entity")
            agents.containsKey(entity.uniqueId)
        }

        r.registerGlobalFunction("getManagedEntityCount") { _, _ ->
            agents.size.toLong()
        }

        r.registerGlobalFunction("getEntityEnemy") { _, args ->
            val entity = entity(args.getOrNull(0)) ?: throw RuntimeError("getEntityEnemy() expects an entity")
            agents[entity.uniqueId]?.enemy
        }

        r.registerGlobalFunction("forceCompleteDispatch") { _, args ->
            mainThreadOnly("forceCompleteDispatch")
            val entity = entity(args.getOrNull(0)) ?: throw RuntimeError("forceCompleteDispatch() expects an entity")
            val state = agents[entity.uniqueId] ?: return@registerGlobalFunction false
            if (state.mission == null) return@registerGlobalFunction false
            completeMission(state)
            true
        }

        r.registerGlobalFunction("getActiveDispatchSelections") { _, _ ->
            com.ltlang.runtime.LTArray(selections.keys.map { it.toString() as Any? }.toMutableList())
        }

        r.registerGlobalFunction("getDispatchedEntities") { _, _ ->
            com.ltlang.runtime.LTArray(
                agents.values.filter { it.mission != null }.map { it.entity as Any? }.toMutableList()
            )
        }

        r.registerGlobalFunction("isEntityFrozen") { _, args ->
            val entity = entity(args.getOrNull(0)) ?: throw RuntimeError("isEntityFrozen() expects an entity")
            agents[entity.uniqueId]?.frozen ?: false
        }
    }
}
