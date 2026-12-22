package com.ltlang.bridge

import com.ltlang.LTLangPlugin
import com.ltlang.api.EventCancelHandler
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import com.ltlang.runtime.LTArray
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.block.*
import org.bukkit.event.entity.*
import org.bukkit.event.hanging.HangingBreakByEntityEvent
import org.bukkit.event.hanging.HangingBreakEvent
import org.bukkit.event.hanging.HangingPlaceEvent
import org.bukkit.event.player.*
import org.bukkit.event.server.*
import org.bukkit.event.vehicle.*
import org.bukkit.event.weather.WeatherChangeEvent
import org.bukkit.event.world.*

object GameEvents {

    private fun player(raw: Any): Any = (raw as? PlayerEvent)?.player ?: raw

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        fun param(name: String, type: String, wrap: (Any) -> Any?) = EventParamSpec(name, type, wrap)

        fun playerParam(name: String = "player") =
            EventParamSpec(name, "player") { raw -> (raw as PlayerEvent).player }

        fun playerEvent(
            eventName: String,
            eventClass: Class<*>,
            cancellable: Boolean = false,
            extra: List<EventParamSpec> = emptyList()
        ) {
            r.registerEvent(
                EventDefinition(eventName, listOf(playerParam()) + extra, cancellable, eventClass),
                if (cancellable) EventCancelHandler { raw -> (raw as org.bukkit.event.Cancellable).isCancelled = true } else null
            )
        }

        playerEvent(
            "on_join",
            PlayerJoinEvent::class.java,
            extra = listOf(
                param("joinMessage", "string") { raw -> (raw as PlayerJoinEvent).joinMessage()?.let { PlainTextComponentSerializer.plainText().serialize(it) } }
            )
        )
        playerEvent(
            "on_quit",
            PlayerQuitEvent::class.java,
            extra = listOf(
                param("quitMessage", "string") { raw -> (raw as PlayerQuitEvent).quitMessage()?.let { PlainTextComponentSerializer.plainText().serialize(it) } },
                param("reason", "string") { raw -> (raw as PlayerQuitEvent).reason.name }
            )
        )
        playerEvent(
            "on_kick",
            PlayerKickEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("reason", "string") { raw -> PlainTextComponentSerializer.plainText().serialize((raw as PlayerKickEvent).reason()) },
                param("leaveMessage", "string") { raw -> PlainTextComponentSerializer.plainText().serialize((raw as PlayerKickEvent).leaveMessage()) },
                param("cause", "string") { raw -> (raw as PlayerKickEvent).cause.name }
            )
        )
        playerEvent(
            "on_respawn",
            PlayerRespawnEvent::class.java,
            extra = listOf(
                param("respawnLocation", "location") { raw -> (raw as PlayerRespawnEvent).respawnLocation },
                param("isBedSpawn", "boolean") { raw -> (raw as PlayerRespawnEvent).isBedSpawn },
                param("isAnchorSpawn", "boolean") { raw -> (raw as PlayerRespawnEvent).isAnchorSpawn },
                param("respawnReason", "string") { raw -> (raw as PlayerRespawnEvent).respawnReason.name }
            )
        )
        playerEvent(
            "on_teleport",
            PlayerTeleportEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("from", "location") { raw -> (raw as PlayerTeleportEvent).from },
                param("to", "location") { raw -> (raw as PlayerTeleportEvent).to },
                param("cause", "string") { raw -> (raw as PlayerTeleportEvent).cause.name }
            )
        )
        playerEvent(
            "on_move",
            PlayerMoveEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("from", "location") { raw -> (raw as PlayerMoveEvent).from },
                param("to", "location") { raw -> (raw as PlayerMoveEvent).to },
                param("hasChangedPosition", "boolean") { raw -> (raw as PlayerMoveEvent).hasChangedPosition() },
                param("hasChangedBlock", "boolean") { raw -> (raw as PlayerMoveEvent).hasChangedBlock() },
                param("hasChangedOrientation", "boolean") { raw -> (raw as PlayerMoveEvent).hasChangedOrientation() },
                param("hasExplicitlyChangedPosition", "boolean") { raw -> (raw as PlayerMoveEvent).hasExplicitlyChangedPosition() }
            )
        )

        playerEvent(
            "on_interact",
            PlayerInteractEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("action", "string") { raw -> (raw as PlayerInteractEvent).action.name },
                param("item", "item") { raw -> (raw as PlayerInteractEvent).item },
                param("block", "block") { raw -> (raw as PlayerInteractEvent).clickedBlock },
                param("blockFace", "string") { raw -> (raw as PlayerInteractEvent).blockFace.name },
                param("hand", "string") { raw -> (raw as PlayerInteractEvent).hand?.name },
                param("hasBlock", "boolean") { raw -> (raw as PlayerInteractEvent).hasBlock() },
                param("hasItem", "boolean") { raw -> (raw as PlayerInteractEvent).hasItem() },
                param("isBlockInHand", "boolean") { raw -> (raw as PlayerInteractEvent).isBlockInHand },
                param("interactionPoint", "location") { raw -> (raw as PlayerInteractEvent).interactionPoint },
                param("material", "string") { raw -> (raw as PlayerInteractEvent).material.name }
            )
        )
        playerEvent(
            "on_sneak",
            PlayerToggleSneakEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("isSneaking", "boolean") { raw -> (raw as PlayerToggleSneakEvent).isSneaking }
            )
        )
        playerEvent(
            "on_sprint",
            PlayerToggleSprintEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("isSprinting", "boolean") { raw -> (raw as PlayerToggleSprintEvent).isSprinting }
            )
        )
        playerEvent(
            "on_fly",
            PlayerToggleFlightEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("isFlying", "boolean") { raw -> (raw as PlayerToggleFlightEvent).isFlying }
            )
        )
        playerEvent(
            "on_drop_item",
            PlayerDropItemEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("item", "item") { raw -> (raw as PlayerDropItemEvent).itemDrop.itemStack },
                param("itemDrop", "entity") { raw -> (raw as PlayerDropItemEvent).itemDrop }
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_pickup_item",
                listOf(
                    param("player", "player") { raw ->
                        (raw as EntityPickupItemEvent).entity as? Player ?: WrappedObject("entity", raw.entity)
                    },
                    param("entity", "entity") { raw -> (raw as EntityPickupItemEvent).entity },
                    param("item", "item") { raw -> (raw as EntityPickupItemEvent).item.itemStack },
                    param("itemEntity", "entity") { raw -> (raw as EntityPickupItemEvent).item },
                    param("remaining", "int") { raw -> (raw as EntityPickupItemEvent).remaining.toLong() }
                ),
                true,
                EntityPickupItemEvent::class.java
            )
        ) { raw -> (raw as EntityPickupItemEvent).isCancelled = true }
        playerEvent(
            "on_consume",
            PlayerItemConsumeEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("item", "item") { raw -> (raw as PlayerItemConsumeEvent).item },
                param("hand", "string") { raw -> (raw as PlayerItemConsumeEvent).hand.name },
                param("replacement", "item") { raw -> (raw as PlayerItemConsumeEvent).replacement }
            )
        )
        playerEvent(
            "on_level_change",
            PlayerLevelChangeEvent::class.java,
            extra = listOf(
                param("oldLevel", "int") { raw -> (raw as PlayerLevelChangeEvent).oldLevel.toLong() },
                param("newLevel", "int") { raw -> (raw as PlayerLevelChangeEvent).newLevel.toLong() }
            )
        )
        playerEvent(
            "on_exp_change",
            PlayerExpChangeEvent::class.java,
            extra = listOf(
                param("amount", "int") { raw -> (raw as PlayerExpChangeEvent).amount.toLong() }
            )
        )
        playerEvent(
            "on_game_mode_change",
            PlayerGameModeChangeEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("newGameMode", "string") { raw -> (raw as PlayerGameModeChangeEvent).newGameMode.name },
                param("cause", "string") { raw -> (raw as PlayerGameModeChangeEvent).cause.name }
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_food_level_change",
                listOf(
                    param("player", "player") { raw ->
                        (raw as FoodLevelChangeEvent).entity as? Player ?: WrappedObject("entity", raw.entity)
                    },
                    param("entity", "entity") { raw -> (raw as FoodLevelChangeEvent).entity },
                    param("foodLevel", "int") { raw -> (raw as FoodLevelChangeEvent).foodLevel.toLong() },
                    param("item", "item") { raw -> (raw as FoodLevelChangeEvent).item }
                ),
                true,
                FoodLevelChangeEvent::class.java
            )
        ) { raw -> (raw as FoodLevelChangeEvent).isCancelled = true }
        playerEvent(
            "on_player_bed_enter",
            PlayerBedEnterEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("bed", "block") { raw -> (raw as PlayerBedEnterEvent).bed },
                param("bedEnterResult", "string") { raw -> (raw as PlayerBedEnterEvent).bedEnterResult.name }
            )
        )
        playerEvent(
            "on_player_bed_leave",
            PlayerBedLeaveEvent::class.java,
            extra = listOf(
                param("bed", "block") { raw -> (raw as PlayerBedLeaveEvent).bed },
                param("shouldSetSpawnLocation", "boolean") { raw -> (raw as PlayerBedLeaveEvent).shouldSetSpawnLocation() }
            )
        )
        playerEvent(
            "on_player_swap_hand",
            PlayerSwapHandItemsEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("mainHandItem", "item") { raw -> (raw as PlayerSwapHandItemsEvent).mainHandItem },
                param("offHandItem", "item") { raw -> (raw as PlayerSwapHandItemsEvent).offHandItem }
            )
        )
        playerEvent(
            "on_player_item_break",
            PlayerItemBreakEvent::class.java,
            extra = listOf(
                param("brokenItem", "item") { raw -> (raw as PlayerItemBreakEvent).brokenItem }
            )
        )
        playerEvent(
            "on_player_item_damage",
            PlayerItemDamageEvent::class.java,
            cancellable = true,
            extra = listOf(
                param("item", "item") { raw -> (raw as PlayerItemDamageEvent).item },
                param("damage", "int") { raw -> (raw as PlayerItemDamageEvent).damage.toLong() },
                param("originalDamage", "int") { raw -> (raw as PlayerItemDamageEvent).originalDamage.toLong() }
            )
        )
        playerEvent(
            "on_player_item_held",
            PlayerItemHeldEvent::class.java,
            extra = listOf(
                param("previousSlot", "int") { raw -> (raw as PlayerItemHeldEvent).previousSlot.toLong() },
                param("newSlot", "int") { raw -> (raw as PlayerItemHeldEvent).newSlot.toLong() },
                param("previousItem", "item") { raw -> (raw as PlayerItemHeldEvent).player.inventory.getItem((raw as PlayerItemHeldEvent).previousSlot) },
                param("newItem", "item") { raw -> (raw as PlayerItemHeldEvent).player.inventory.getItem((raw as PlayerItemHeldEvent).newSlot) }
            )
        )
        playerEvent(
            "on_player_advancement",
            PlayerAdvancementDoneEvent::class.java,
            extra = listOf(
                param("advancement", "string") { raw -> (raw as PlayerAdvancementDoneEvent).advancement.key.toString() },
                param("message", "string") { raw -> (raw as PlayerAdvancementDoneEvent).message()?.let { PlainTextComponentSerializer.plainText().serialize(it) } }
            )
        )
        playerEvent(
            "on_player_recipe_discover",
            PlayerRecipeDiscoverEvent::class.java,
            extra = listOf(
                param("recipe", "string") { raw -> (raw as PlayerRecipeDiscoverEvent).recipe.toString() }
            )
        )

        r.registerEvent(
            EventDefinition(
                "on_death",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerDeathEvent).entity },
                    param("reason", "string") { raw -> (raw as PlayerDeathEvent).entity.lastDamageCause?.cause?.name ?: "CUSTOM" },
                    param("killer", "player") { raw -> (raw as PlayerDeathEvent).entity.killer },
                    param("drops", "array") { raw -> LTArray((raw as PlayerDeathEvent).drops.toMutableList<Any?>()) },
                    param("droppedExp", "int") { raw -> (raw as PlayerDeathEvent).droppedExp.toLong() },
                    param("newExp", "int") { raw -> (raw as PlayerDeathEvent).newExp.toLong() },
                    param("newLevel", "int") { raw -> (raw as PlayerDeathEvent).newLevel.toLong() },
                    param("newTotalExp", "int") { raw -> (raw as PlayerDeathEvent).newTotalExp.toLong() },
                    param("keepInventory", "boolean") { raw -> (raw as PlayerDeathEvent).keepInventory },
                    param("keepLevel", "boolean") { raw -> (raw as PlayerDeathEvent).keepLevel },
                    param("deathMessage", "string") { raw -> (raw as PlayerDeathEvent).deathMessage()?.let { PlainTextComponentSerializer.plainText().serialize(it) } },
                    param("location", "location") { raw -> (raw as PlayerDeathEvent).entity.location }
                ),
                false,
                PlayerDeathEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_damage",
                listOf(
                    param("attacker", "entity") { raw ->
                        val event = raw as EntityDamageEvent
                        (event as? EntityDamageByEntityEvent)?.damager
                    },
                    param("victim", "entity") { raw -> (raw as EntityDamageEvent).entity },
                    param("damage", "number") { raw -> (raw as EntityDamageEvent).damage },
                    param("finalDamage", "number") { raw -> (raw as EntityDamageEvent).finalDamage },
                    param("cause", "string") { raw -> (raw as EntityDamageEvent).cause.name },
                    param("damager", "entity") { raw -> (raw as? EntityDamageByEntityEvent)?.damager },
                    param("blockDamager", "block") { raw -> (raw as? EntityDamageByBlockEvent)?.damager },
                    param("isCritical", "boolean") { raw -> (raw as? EntityDamageByEntityEvent)?.isCritical ?: false }
                ),
                true,
                EntityDamageEvent::class.java
            )
        ) { raw -> (raw as EntityDamageEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_damage",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityDamageEvent).entity },
                    param("attacker", "entity") { raw -> (raw as? EntityDamageByEntityEvent)?.damager },
                    param("damage", "number") { raw -> (raw as EntityDamageEvent).damage }
                ),
                true,
                EntityDamageEvent::class.java
            )
        ) { raw -> (raw as EntityDamageEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_heal",
                listOf(
                    param("player", "player") { raw -> (raw as EntityRegainHealthEvent).entity },
                    param("entity", "entity") { raw -> (raw as EntityRegainHealthEvent).entity },
                    param("amount", "number") { raw -> (raw as EntityRegainHealthEvent).amount },
                    param("regainReason", "string") { raw -> (raw as EntityRegainHealthEvent).regainReason.name },
                    param("isFastRegen", "boolean") { raw -> (raw as EntityRegainHealthEvent).isFastRegen }
                ),
                true,
                EntityRegainHealthEvent::class.java
            )
        ) { raw -> (raw as EntityRegainHealthEvent).isCancelled = true }

        fun blockParam() = EventParamSpec("block", "block") { raw -> (raw as BlockEvent).block }

        r.registerEvent(
            EventDefinition(
                "on_block_break",
                listOf(
                    blockParam(),
                    param("player", "player") { raw -> (raw as BlockBreakEvent).player },
                    param("expToDrop", "int") { raw -> (raw as BlockBreakEvent).expToDrop.toLong() },
                    param("isDropItems", "boolean") { raw -> (raw as BlockBreakEvent).isDropItems },
                    param("location", "location") { raw -> (raw as BlockBreakEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockBreakEvent).block.world }
                ),
                true,
                BlockBreakEvent::class.java
            )
        ) { raw -> (raw as BlockBreakEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_place",
                listOf(
                    blockParam(),
                    param("player", "player") { raw -> (raw as BlockPlaceEvent).player },
                    param("blockAgainst", "block") { raw -> (raw as BlockPlaceEvent).blockAgainst },
                    param("blockPlaced", "block") { raw -> (raw as BlockPlaceEvent).blockPlaced },
                    param("itemInHand", "item") { raw -> (raw as BlockPlaceEvent).itemInHand },
                    param("hand", "string") { raw -> (raw as BlockPlaceEvent).hand.name },
                    param("canBuild", "boolean") { raw -> (raw as BlockPlaceEvent).canBuild() },
                    param("location", "location") { raw -> (raw as BlockPlaceEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockPlaceEvent).block.world }
                ),
                true,
                BlockPlaceEvent::class.java
            )
        ) { raw -> (raw as BlockPlaceEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_interact",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerInteractEvent).player },
                    param("block", "block") { raw -> (raw as PlayerInteractEvent).clickedBlock },
                    param("action", "string") { raw -> (raw as PlayerInteractEvent).action.name },
                    param("item", "item") { raw -> (raw as PlayerInteractEvent).item },
                    param("blockFace", "string") { raw -> (raw as PlayerInteractEvent).blockFace.name },
                    param("hand", "string") { raw -> (raw as PlayerInteractEvent).hand?.name },
                    param("hasBlock", "boolean") { raw -> (raw as PlayerInteractEvent).hasBlock() },
                    param("hasItem", "boolean") { raw -> (raw as PlayerInteractEvent).hasItem() },
                    param("isBlockInHand", "boolean") { raw -> (raw as PlayerInteractEvent).isBlockInHand },
                    param("interactionPoint", "location") { raw -> (raw as PlayerInteractEvent).interactionPoint },
                    param("material", "string") { raw -> (raw as PlayerInteractEvent).material.name }
                ),
                true,
                PlayerInteractEvent::class.java
            )
        ) { raw -> (raw as PlayerInteractEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_burn",
                listOf(
                    blockParam(),
                    param("ignitingBlock", "block") { raw -> (raw as BlockBurnEvent).ignitingBlock },
                    param("location", "location") { raw -> (raw as BlockBurnEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockBurnEvent).block.world }
                ),
                true,
                BlockBurnEvent::class.java
            )
        ) { raw -> (raw as BlockBurnEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_fade",
                listOf(
                    blockParam(),
                    param("newState", "string") { raw -> (raw as BlockFadeEvent).newState.type.name },
                    param("location", "location") { raw -> (raw as BlockFadeEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockFadeEvent).block.world }
                ),
                true,
                BlockFadeEvent::class.java
            )
        ) { raw -> (raw as BlockFadeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_form",
                listOf(
                    blockParam(),
                    param("newState", "string") { raw -> (raw as BlockFormEvent).newState.type.name },
                    param("location", "location") { raw -> (raw as BlockFormEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockFormEvent).block.world }
                ),
                true,
                BlockFormEvent::class.java
            )
        ) { raw -> (raw as BlockFormEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_grow",
                listOf(
                    blockParam(),
                    param("newState", "string") { raw -> (raw as BlockGrowEvent).newState.type.name },
                    param("location", "location") { raw -> (raw as BlockGrowEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockGrowEvent).block.world }
                ),
                true,
                BlockGrowEvent::class.java
            )
        ) { raw -> (raw as BlockGrowEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_physics",
                listOf(
                    blockParam(),
                    param("changedType", "string") { raw -> (raw as BlockPhysicsEvent).changedType.name },
                    param("sourceBlock", "block") { raw -> (raw as BlockPhysicsEvent).sourceBlock },
                    param("location", "location") { raw -> (raw as BlockPhysicsEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockPhysicsEvent).block.world }
                ),
                true,
                BlockPhysicsEvent::class.java
            )
        ) { raw -> (raw as BlockPhysicsEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_piston",
                listOf(
                    blockParam(),
                    param("direction", "string") { raw -> (raw as BlockPistonExtendEvent).direction.name },
                    param("blocks", "array") { raw -> LTArray((raw as BlockPistonExtendEvent).blocks.toMutableList<Any?>()) },
                    param("isSticky", "boolean") { raw -> (raw as BlockPistonExtendEvent).isSticky },
                    param("location", "location") { raw -> (raw as BlockPistonExtendEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockPistonExtendEvent).block.world }
                ),
                true,
                BlockPistonExtendEvent::class.java
            )
        ) { raw -> (raw as BlockPistonExtendEvent).isCancelled = true }

        r.registerEvent(
            EventDefinition(
                "on_explosion",
                listOf(
                    param("location", "location") { raw -> (raw as EntityExplodeEvent).location },
                    param("entity", "entity") { raw -> (raw as EntityExplodeEvent).entity },
                    param("blocks", "array") { raw -> LTArray((raw as EntityExplodeEvent).blockList().toMutableList<Any?>()) },
                    param("yield", "number") { raw -> (raw as EntityExplodeEvent).yield.toDouble() },
                    param("world", "world") { raw -> (raw as EntityExplodeEvent).location.world }
                ),
                true,
                EntityExplodeEvent::class.java
            )
        ) { raw -> (raw as EntityExplodeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_weather_change",
                listOf(
                    param("world", "world") { raw -> (raw as WeatherChangeEvent).world },
                    param("toWeatherState", "boolean") { raw -> (raw as WeatherChangeEvent).toWeatherState() },
                    param("cause", "string") { raw -> (raw as WeatherChangeEvent).cause.name }
                ),
                true,
                WeatherChangeEvent::class.java
            )
        ) { raw -> (raw as WeatherChangeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_time_change",
                listOf(
                    param("world", "world") { raw -> (raw as TimeSkipEvent).world },
                    param("skipAmount", "int") { raw -> (raw as TimeSkipEvent).skipAmount },
                    param("skipReason", "string") { raw -> (raw as TimeSkipEvent).skipReason.name }
                ),
                true,
                TimeSkipEvent::class.java
            )
        ) { raw -> (raw as TimeSkipEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_chunk_load",
                listOf(
                    param("world", "world") { raw -> (raw as ChunkLoadEvent).world },
                    param("x", "int") { raw -> (raw as ChunkLoadEvent).chunk.x.toLong() },
                    param("z", "int") { raw -> (raw as ChunkLoadEvent).chunk.z.toLong() },
                    param("isNewChunk", "boolean") { raw -> (raw as ChunkLoadEvent).isNewChunk }
                ),
                false,
                ChunkLoadEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_chunk_unload",
                listOf(
                    param("world", "world") { raw -> (raw as ChunkUnloadEvent).world },
                    param("x", "int") { raw -> (raw as ChunkUnloadEvent).chunk.x.toLong() },
                    param("z", "int") { raw -> (raw as ChunkUnloadEvent).chunk.z.toLong() },
                    param("isSaveChunk", "boolean") { raw -> (raw as ChunkUnloadEvent).isSaveChunk }
                ),
                false,
                ChunkUnloadEvent::class.java
            )
        )
        r.registerEvent(EventDefinition("on_world_load", listOf(param("world", "world") { raw -> (raw as WorldLoadEvent).world }), false, WorldLoadEvent::class.java))
        r.registerEvent(EventDefinition("on_world_unload", listOf(param("world", "world") { raw -> (raw as WorldUnloadEvent).world }), false, WorldUnloadEvent::class.java))
        r.registerEvent(EventDefinition("on_world_save", listOf(param("world", "world") { raw -> (raw as WorldSaveEvent).world }), false, WorldSaveEvent::class.java))

        r.registerEvent(
            EventDefinition(
                "on_entity_spawn",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntitySpawnEvent).entity },
                    param("location", "location") { raw -> (raw as EntitySpawnEvent).location },
                    param("entityType", "string") { raw -> (raw as EntitySpawnEvent).entityType.name },
                    param("world", "world") { raw -> (raw as EntitySpawnEvent).location.world }
                ),
                true,
                EntitySpawnEvent::class.java
            )
        ) { raw -> (raw as EntitySpawnEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_death",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityDeathEvent).entity },
                    param("killer", "player") { raw -> (raw as EntityDeathEvent).entity.killer },
                    param("drops", "array") { raw -> LTArray((raw as EntityDeathEvent).drops.toMutableList<Any?>()) },
                    param("droppedExp", "int") { raw -> (raw as EntityDeathEvent).droppedExp.toLong() },
                    param("location", "location") { raw -> (raw as EntityDeathEvent).entity.location },
                    param("cause", "string") { raw -> (raw as EntityDeathEvent).entity.lastDamageCause?.cause?.name ?: "CUSTOM" }
                ),
                false,
                EntityDeathEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_entity_target",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityTargetEvent).entity },
                    param("target", "entity") { raw -> (raw as EntityTargetEvent).target },
                    param("reason", "string") { raw -> (raw as EntityTargetEvent).reason.name }
                ),
                true,
                EntityTargetEvent::class.java
            )
        ) { raw -> (raw as EntityTargetEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_explode",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityExplodeEvent).entity },
                    param("location", "location") { raw -> (raw as EntityExplodeEvent).location },
                    param("blocks", "array") { raw -> LTArray((raw as EntityExplodeEvent).blockList().toMutableList<Any?>()) },
                    param("yield", "number") { raw -> (raw as EntityExplodeEvent).yield.toDouble() },
                    param("world", "world") { raw -> (raw as EntityExplodeEvent).location.world }
                ),
                true,
                EntityExplodeEvent::class.java
            )
        ) { raw -> (raw as EntityExplodeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_interact",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerInteractEntityEvent).player },
                    param("entity", "entity") { raw -> (raw as PlayerInteractEntityEvent).rightClicked },
                    param("rightClicked", "entity") { raw -> (raw as PlayerInteractEntityEvent).rightClicked },
                    param("hand", "string") { raw -> (raw as PlayerInteractEntityEvent).hand.name }
                ),
                true,
                PlayerInteractEntityEvent::class.java
            )
        ) { raw -> (raw as PlayerInteractEntityEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_mount",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityMountEvent).entity },
                    param("mount", "entity") { raw -> (raw as EntityMountEvent).mount }
                ),
                true,
                EntityMountEvent::class.java
            )
        ) { raw -> (raw as EntityMountEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_dismount",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityDismountEvent).entity },
                    param("dismounted", "entity") { raw -> (raw as EntityDismountEvent).dismounted }
                ),
                true,
                EntityDismountEvent::class.java
            )
        ) { raw -> (raw as EntityDismountEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_vehicle_enter",
                listOf(
                    param("entity", "entity") { raw -> (raw as VehicleEnterEvent).entered },
                    param("vehicle", "entity") { raw -> (raw as VehicleEnterEvent).vehicle },
                    param("entered", "entity") { raw -> (raw as VehicleEnterEvent).entered }
                ),
                false,
                VehicleEnterEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_vehicle_exit",
                listOf(
                    param("entity", "entity") { raw -> (raw as VehicleExitEvent).exited },
                    param("vehicle", "entity") { raw -> (raw as VehicleExitEvent).vehicle },
                    param("exited", "entity") { raw -> (raw as VehicleExitEvent).exited }
                ),
                false,
                VehicleExitEvent::class.java
            )
        )

        r.registerEvent(
            EventDefinition(
                "on_plugin_enable",
                listOf(
                    param("plugin", "plugin") { raw -> WrappedObject("plugin", (raw as PluginEnableEvent).plugin) },
                    param("pluginName", "string") { raw -> (raw as PluginEnableEvent).plugin.name }
                ),
                false,
                PluginEnableEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_plugin_disable",
                listOf(
                    param("plugin", "plugin") { raw -> WrappedObject("plugin", (raw as PluginDisableEvent).plugin) },
                    param("pluginName", "string") { raw -> (raw as PluginDisableEvent).plugin.name }
                ),
                false,
                PluginDisableEvent::class.java
            )
        )

        r.registerEvent(
            EventDefinition(
                "on_chat",
                listOf(
                    param("player", "player") { raw -> (raw as AsyncPlayerChatEvent).player },
                    param("message", "string") { raw -> (raw as AsyncPlayerChatEvent).message },
                    param("format", "string") { raw -> (raw as AsyncPlayerChatEvent).format },
                    param("recipients", "array") { raw -> LTArray((raw as AsyncPlayerChatEvent).recipients.toMutableList<Any?>()) },
                    param("isAsynchronous", "boolean") { raw -> (raw as AsyncPlayerChatEvent).isAsynchronous }
                ),
                true,
                AsyncPlayerChatEvent::class.java
            )
        ) { raw -> (raw as AsyncPlayerChatEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_command_preprocess",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerCommandPreprocessEvent).player },
                    param("message", "string") { raw -> (raw as PlayerCommandPreprocessEvent).message },
                    param("label", "string") { raw -> (raw as PlayerCommandPreprocessEvent).message.removePrefix("/").substringBefore(" ") },
                    param("arguments", "array") { raw -> LTArray((raw as PlayerCommandPreprocessEvent).message.removePrefix("/").split(" ").drop(1).toMutableList<Any?>()) },
                    param("recipients", "array") { raw -> LTArray((raw as PlayerCommandPreprocessEvent).recipients.toMutableList<Any?>()) }
                ),
                true,
                PlayerCommandPreprocessEvent::class.java
            )
        ) { raw -> (raw as PlayerCommandPreprocessEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_player_held_item_change",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerItemHeldEvent).player },
                    param("previous_slot", "number") { raw -> (raw as PlayerItemHeldEvent).previousSlot },
                    param("new_slot", "number") { raw -> (raw as PlayerItemHeldEvent).newSlot },
                    param("previousItem", "item") { raw -> (raw as PlayerItemHeldEvent).player.inventory.getItem((raw as PlayerItemHeldEvent).previousSlot) },
                    param("newItem", "item") { raw -> (raw as PlayerItemHeldEvent).player.inventory.getItem((raw as PlayerItemHeldEvent).newSlot) }
                ),
                false,
                PlayerItemHeldEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_projectile_hit",
                listOf(
                    param("entity", "entity") { raw -> (raw as ProjectileHitEvent).entity },
                    param("hit_entity", "entity") { raw -> (raw as ProjectileHitEvent).hitEntity },
                    param("hit_block", "block") { raw -> (raw as ProjectileHitEvent).hitBlock },
                    param("hitBlockFace", "string") { raw -> (raw as ProjectileHitEvent).hitBlockFace?.name },
                    param("shooter", "entity") { raw -> (raw as ProjectileHitEvent).entity.shooter as? Entity },
                    param("location", "location") { raw -> (raw as ProjectileHitEvent).entity.location }
                ),
                false,
                ProjectileHitEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_entity_combust",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityCombustEvent).entity },
                    param("duration", "number") { raw -> (raw as EntityCombustEvent).duration },
                    param("combusterEntity", "entity") { raw -> (raw as? EntityCombustByEntityEvent)?.combuster },
                    param("combusterBlock", "block") { raw -> (raw as? EntityCombustByBlockEvent)?.combuster }
                ),
                true,
                EntityCombustEvent::class.java
            )
        ) { raw -> (raw as EntityCombustEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_regain_health",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityRegainHealthEvent).entity },
                    param("amount", "number") { raw -> (raw as EntityRegainHealthEvent).amount },
                    param("regainReason", "string") { raw -> (raw as EntityRegainHealthEvent).regainReason.name },
                    param("isFastRegen", "boolean") { raw -> (raw as EntityRegainHealthEvent).isFastRegen }
                ),
                true,
                EntityRegainHealthEvent::class.java
            )
        ) { raw -> (raw as EntityRegainHealthEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_pickup_item",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityPickupItemEvent).entity },
                    param("item", "item") { raw -> (raw as EntityPickupItemEvent).item.itemStack },
                    param("itemEntity", "entity") { raw -> (raw as EntityPickupItemEvent).item },
                    param("remaining", "int") { raw -> (raw as EntityPickupItemEvent).remaining.toLong() }
                ),
                true,
                EntityPickupItemEvent::class.java
            )
        ) { raw -> (raw as EntityPickupItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_drop_item",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityDropItemEvent).entity },
                    param("item", "item") { raw -> (raw as EntityDropItemEvent).itemDrop.itemStack },
                    param("itemDrop", "entity") { raw -> (raw as EntityDropItemEvent).itemDrop }
                ),
                true,
                EntityDropItemEvent::class.java
            )
        ) { raw -> (raw as EntityDropItemEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_regain_air",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityAirChangeEvent).entity },
                    param("amount", "number") { raw -> (raw as EntityAirChangeEvent).amount }
                ),
                true,
                EntityAirChangeEvent::class.java
            )
        ) { raw -> (raw as EntityAirChangeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_fertilize",
                listOf(
                    param("block", "block") { raw -> (raw as BlockFertilizeEvent).block },
                    param("player", "player") { raw -> (raw as BlockFertilizeEvent).player },
                    param("blocks", "array") { raw -> LTArray((raw as BlockFertilizeEvent).blocks.map { it.block as Any? }.toMutableList()) },
                    param("location", "location") { raw -> (raw as BlockFertilizeEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockFertilizeEvent).block.world }
                ),
                true,
                BlockFertilizeEvent::class.java
            )
        ) { raw -> (raw as BlockFertilizeEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_spread",
                listOf(
                    param("block", "block") { raw -> (raw as BlockSpreadEvent).block },
                    param("source", "block") { raw -> (raw as BlockSpreadEvent).source },
                    param("newState", "string") { raw -> (raw as BlockSpreadEvent).newState.type.name },
                    param("location", "location") { raw -> (raw as BlockSpreadEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockSpreadEvent).block.world }
                ),
                true,
                BlockSpreadEvent::class.java
            )
        ) { raw -> (raw as BlockSpreadEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_from_to",
                listOf(
                    param("block", "block") { raw -> (raw as BlockFromToEvent).block },
                    param("destination", "block") { raw -> (raw as BlockFromToEvent).toBlock },
                    param("face", "string") { raw -> (raw as BlockFromToEvent).face.name },
                    param("location", "location") { raw -> (raw as BlockFromToEvent).block.location },
                    param("world", "world") { raw -> (raw as BlockFromToEvent).block.world }
                ),
                true,
                BlockFromToEvent::class.java
            )
        ) { raw -> (raw as BlockFromToEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_hanging_break",
                listOf(
                    param("entity", "entity") { raw -> (raw as HangingBreakEvent).entity },
                    param("cause", "string") { raw -> (raw as HangingBreakEvent).cause.name },
                    param("remover", "entity") { raw -> (raw as? HangingBreakByEntityEvent)?.remover },
                    param("location", "location") { raw -> (raw as HangingBreakEvent).entity.location }
                ),
                true,
                HangingBreakEvent::class.java
            )
        ) { raw -> (raw as HangingBreakEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_hanging_place",
                listOf(
                    param("entity", "entity") { raw -> (raw as HangingPlaceEvent).entity },
                    param("player", "player") { raw -> (raw as HangingPlaceEvent).player },
                    param("block", "block") { raw -> (raw as HangingPlaceEvent).block },
                    param("blockFace", "string") { raw -> (raw as HangingPlaceEvent).blockFace.name },
                    param("itemStack", "item") { raw -> (raw as HangingPlaceEvent).itemStack },
                    param("hand", "string") { raw -> (raw as HangingPlaceEvent).hand?.name }
                ),
                true,
                HangingPlaceEvent::class.java
            )
        ) { raw -> (raw as HangingPlaceEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_server_command",
                listOf(
                    param("sender", "sender") { raw -> (raw as ServerCommandEvent).sender },
                    param("command", "string") { raw -> (raw as ServerCommandEvent).command },
                    param("label", "string") { raw -> (raw as ServerCommandEvent).command.removePrefix("/").substringBefore(" ") },
                    param("arguments", "array") { raw -> LTArray((raw as ServerCommandEvent).command.removePrefix("/").split(" ").drop(1).toMutableList<Any?>()) }
                ),
                true,
                ServerCommandEvent::class.java
            )
        ) { raw -> (raw as ServerCommandEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_server_list_ping",
                listOf(
                    param("address", "string") { raw -> (raw as ServerListPingEvent).address.hostAddress },
                    param("motd", "string") { raw -> PlainTextComponentSerializer.plainText().serialize((raw as ServerListPingEvent).motd()) },
                    param("numPlayers", "int") { raw -> (raw as ServerListPingEvent).numPlayers.toLong() },
                    param("maxPlayers", "int") { raw -> (raw as ServerListPingEvent).maxPlayers.toLong() },
                    param("hostname", "string") { raw -> (raw as ServerListPingEvent).hostname }
                ),
                false,
                ServerListPingEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_vehicle_damage",
                listOf(
                    param("vehicle", "entity") { raw -> (raw as VehicleDamageEvent).vehicle },
                    param("attacker", "entity") { raw -> (raw as VehicleDamageEvent).attacker },
                    param("damage", "number") { raw -> (raw as VehicleDamageEvent).damage },
                    param("location", "location") { raw -> (raw as VehicleDamageEvent).vehicle.location }
                ),
                true,
                VehicleDamageEvent::class.java
            )
        ) { raw -> (raw as VehicleDamageEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_vehicle_destroy",
                listOf(
                    param("vehicle", "entity") { raw -> (raw as VehicleDestroyEvent).vehicle },
                    param("attacker", "entity") { raw -> (raw as VehicleDestroyEvent).attacker },
                    param("location", "location") { raw -> (raw as VehicleDestroyEvent).vehicle.location }
                ),
                true,
                VehicleDestroyEvent::class.java
            )
        ) { raw -> (raw as VehicleDestroyEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_entity_enter_portal",
                listOf(
                    param("entity", "entity") { raw -> (raw as EntityPortalEnterEvent).entity },
                    param("location", "location") { raw -> (raw as EntityPortalEnterEvent).location },
                    param("portalType", "string") { raw -> (raw as EntityPortalEnterEvent).portalType.name },
                    param("world", "world") { raw -> (raw as EntityPortalEnterEvent).location.world }
                ),
                false,
                EntityPortalEnterEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_player_changed_world",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerChangedWorldEvent).player },
                    param("from_world", "world") { raw -> (raw as PlayerChangedWorldEvent).from },
                    param("to_world", "world") { raw -> (raw as PlayerChangedWorldEvent).player.world }
                ),
                false,
                PlayerChangedWorldEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_player_locale_change",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerLocaleChangeEvent).player },
                    param("locale", "string") { raw -> (raw as PlayerLocaleChangeEvent).locale().toLanguageTag() }
                ),
                false,
                PlayerLocaleChangeEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_player_resource_pack_status",
                listOf(
                    param("player", "player") { raw -> (raw as PlayerResourcePackStatusEvent).player },
                    param("status", "string") { raw -> (raw as PlayerResourcePackStatusEvent).status.name },
                    param("id", "string") { raw -> (raw as PlayerResourcePackStatusEvent).id.toString() }
                ),
                false,
                PlayerResourcePackStatusEvent::class.java
            )
        )
    }
}
