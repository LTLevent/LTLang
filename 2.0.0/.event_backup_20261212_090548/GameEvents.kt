package com.ltlang.bridge

import org.bukkit.event.weather.WeatherChangeEvent
import org.bukkit.event.hanging.HangingBreakEvent
import org.bukkit.event.hanging.HangingPlaceEvent
import com.ltlang.LTLangPlugin
import com.ltlang.api.EventCancelHandler
import com.ltlang.api.EventDefinition
import com.ltlang.api.EventParamSpec
import com.ltlang.api.LTLangRegistry
import com.ltlang.api.WrappedObject
import org.bukkit.event.block.*
import org.bukkit.event.entity.*
import org.bukkit.event.player.*
import org.bukkit.event.world.*
import org.bukkit.event.server.*
import org.bukkit.event.vehicle.*
import org.bukkit.entity.Player
import org.bukkit.entity.Entity

object GameEvents {

    private fun player(raw: Any): Any = (raw as? PlayerEvent)?.player ?: raw

    fun register(plugin: LTLangPlugin) {
        val r = LTLangRegistry

        fun playerParam(name: String = "player") =
            EventParamSpec(name, "player") { raw -> (raw as PlayerEvent).player }

        fun simplePlayerEvent(eventName: String, eventClass: Class<*>, cancellable: Boolean = false) {
            r.registerEvent(
                EventDefinition(eventName, listOf(playerParam()), cancellable, eventClass),
                if (cancellable) EventCancelHandler { raw -> (raw as org.bukkit.event.Cancellable).isCancelled = true } else null
            )
        }

        simplePlayerEvent("on_join", PlayerJoinEvent::class.java)
        simplePlayerEvent("on_quit", PlayerQuitEvent::class.java)
        simplePlayerEvent("on_kick", PlayerKickEvent::class.java, cancellable = true)
        simplePlayerEvent("on_respawn", PlayerRespawnEvent::class.java)
        simplePlayerEvent("on_teleport", PlayerTeleportEvent::class.java, cancellable = true)
        simplePlayerEvent("on_move", PlayerMoveEvent::class.java, cancellable = true)

        simplePlayerEvent("on_interact", PlayerInteractEvent::class.java, cancellable = true)
        simplePlayerEvent("on_sneak", PlayerToggleSneakEvent::class.java, cancellable = true)
        simplePlayerEvent("on_sprint", PlayerToggleSprintEvent::class.java, cancellable = true)
        simplePlayerEvent("on_fly", PlayerToggleFlightEvent::class.java, cancellable = true)
        simplePlayerEvent("on_drop_item", PlayerDropItemEvent::class.java, cancellable = true)
        r.registerEvent(
            EventDefinition(
                "on_pickup_item",
                listOf(EventParamSpec("player", "player") { raw ->
                    (raw as EntityPickupItemEvent).entity as? Player ?: WrappedObject("entity", raw.entity)
                }),
                true,
                EntityPickupItemEvent::class.java
            )
        ) { raw -> (raw as EntityPickupItemEvent).isCancelled = true }
        simplePlayerEvent("on_consume", PlayerItemConsumeEvent::class.java, cancellable = true)
        simplePlayerEvent("on_level_change", PlayerLevelChangeEvent::class.java)
        simplePlayerEvent("on_exp_change", PlayerExpChangeEvent::class.java)
        simplePlayerEvent("on_game_mode_change", PlayerGameModeChangeEvent::class.java, cancellable = true)
        r.registerEvent(
            EventDefinition(
                "on_food_level_change",
                listOf(EventParamSpec("player", "player") { raw ->
                    (raw as FoodLevelChangeEvent).entity as? Player ?: WrappedObject("entity", raw.entity)
                }),
                true,
                FoodLevelChangeEvent::class.java
            )
        ) { raw -> (raw as FoodLevelChangeEvent).isCancelled = true }
        simplePlayerEvent("on_player_bed_enter", PlayerBedEnterEvent::class.java, cancellable = true)
        simplePlayerEvent("on_player_bed_leave", PlayerBedLeaveEvent::class.java)
        simplePlayerEvent("on_player_swap_hand", PlayerSwapHandItemsEvent::class.java, cancellable = true)
        simplePlayerEvent("on_player_item_break", PlayerItemBreakEvent::class.java)
        simplePlayerEvent("on_player_item_damage", PlayerItemDamageEvent::class.java, cancellable = true)
        simplePlayerEvent("on_player_item_held", PlayerItemHeldEvent::class.java)
        simplePlayerEvent("on_player_advancement", PlayerAdvancementDoneEvent::class.java)
        simplePlayerEvent("on_player_recipe_discover", PlayerRecipeDiscoverEvent::class.java)

        r.registerEvent(
            EventDefinition(
                "on_death",
                listOf(
                    EventParamSpec("player", "player") { raw -> (raw as PlayerDeathEvent).entity },
                    EventParamSpec("reason", "string") { raw -> (raw as PlayerDeathEvent).entity.lastDamageCause?.cause?.name ?: "CUSTOM" }
                ),
                false,
                PlayerDeathEvent::class.java
            )
        )
        r.registerEvent(
            EventDefinition(
                "on_damage",
                listOf(
                    EventParamSpec("attacker", "entity") { raw ->
                        val event = raw as EntityDamageEvent
                        (event as? EntityDamageByEntityEvent)?.damager
                    },
                    EventParamSpec("victim", "entity") { raw -> (raw as EntityDamageEvent).entity },
                    EventParamSpec("damage", "number") { raw -> (raw as EntityDamageEvent).damage }
                ),
                true,
                EntityDamageEvent::class.java
            )
        ) { raw -> (raw as EntityDamageEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_heal",
                listOf(EventParamSpec("player", "player") { raw -> (raw as EntityRegainHealthEvent).entity }),
                true,
                EntityRegainHealthEvent::class.java
            )
        ) { raw -> (raw as EntityRegainHealthEvent).isCancelled = true }

        fun blockParam() = EventParamSpec("block", "block") { raw -> (raw as BlockEvent).block }

        r.registerEvent(
            EventDefinition(
                "on_block_break",
                listOf(blockParam(), EventParamSpec("player", "player") { raw -> (raw as BlockBreakEvent).player }),
                true,
                BlockBreakEvent::class.java
            )
        ) { raw -> (raw as BlockBreakEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_place",
                listOf(blockParam(), EventParamSpec("player", "player") { raw -> (raw as BlockPlaceEvent).player }),
                true,
                BlockPlaceEvent::class.java
            )
        ) { raw -> (raw as BlockPlaceEvent).isCancelled = true }
        r.registerEvent(
            EventDefinition(
                "on_block_interact",
                listOf(EventParamSpec("player", "player") { raw -> (raw as PlayerInteractEvent).player }),
                true,
                PlayerInteractEvent::class.java
            )
        ) { raw -> (raw as PlayerInteractEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_burn", listOf(blockParam()), true, BlockBurnEvent::class.java)) { raw -> (raw as BlockBurnEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_fade", listOf(blockParam()), true, BlockFadeEvent::class.java)) { raw -> (raw as BlockFadeEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_form", listOf(blockParam()), true, BlockFormEvent::class.java)) { raw -> (raw as BlockFormEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_grow", listOf(blockParam()), true, BlockGrowEvent::class.java)) { raw -> (raw as BlockGrowEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_physics", listOf(blockParam()), true, BlockPhysicsEvent::class.java)) { raw -> (raw as BlockPhysicsEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_piston", listOf(blockParam()), true, BlockPistonExtendEvent::class.java)) { raw -> (raw as BlockPistonExtendEvent).isCancelled = true }

        r.registerEvent(EventDefinition("on_explosion", listOf(EventParamSpec("location", "location") { raw -> (raw as org.bukkit.event.entity.EntityExplodeEvent).location }), true, EntityExplodeEvent::class.java)) { raw -> (raw as EntityExplodeEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_weather_change", listOf(EventParamSpec("world", "world") { raw -> (raw as WeatherChangeEvent).world }), true, WeatherChangeEvent::class.java)) { raw -> (raw as WeatherChangeEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_time_change", listOf(EventParamSpec("world", "world") { raw -> (raw as TimeSkipEvent).world }), true, TimeSkipEvent::class.java)) { raw -> (raw as TimeSkipEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_chunk_load", emptyList(), false, ChunkLoadEvent::class.java))
        r.registerEvent(EventDefinition("on_chunk_unload", emptyList(), false, ChunkUnloadEvent::class.java))
        r.registerEvent(EventDefinition("on_world_load", listOf(EventParamSpec("world", "world") { raw -> (raw as WorldLoadEvent).world }), false, WorldLoadEvent::class.java))
        r.registerEvent(EventDefinition("on_world_unload", listOf(EventParamSpec("world", "world") { raw -> (raw as WorldUnloadEvent).world }), false, WorldUnloadEvent::class.java))
        r.registerEvent(EventDefinition("on_world_save", listOf(EventParamSpec("world", "world") { raw -> (raw as WorldSaveEvent).world }), false, WorldSaveEvent::class.java))

        r.registerEvent(EventDefinition("on_entity_spawn", listOf(EventParamSpec("entity", "entity") { raw -> (raw as EntitySpawnEvent).entity }), true, EntitySpawnEvent::class.java)) { raw -> (raw as EntitySpawnEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_death", listOf(EventParamSpec("entity", "entity") { raw -> (raw as EntityDeathEvent).entity }), false, EntityDeathEvent::class.java))
        r.registerEvent(EventDefinition("on_entity_target", listOf(EventParamSpec("entity", "entity") { raw -> (raw as EntityTargetEvent).entity }), true, EntityTargetEvent::class.java)) { raw -> (raw as EntityTargetEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_explode", listOf(EventParamSpec("entity", "entity") { raw -> (raw as EntityExplodeEvent).entity }), true, EntityExplodeEvent::class.java)) { raw -> (raw as EntityExplodeEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_interact", listOf(EventParamSpec("player", "player") { raw -> (raw as PlayerInteractEntityEvent).player }), true, PlayerInteractEntityEvent::class.java)) { raw -> (raw as PlayerInteractEntityEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_mount", listOf(EventParamSpec("entity", "entity") { raw -> (raw as EntityMountEvent).entity }), true, EntityMountEvent::class.java)) { raw -> (raw as EntityMountEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_dismount", listOf(EventParamSpec("entity", "entity") { raw -> (raw as EntityDismountEvent).entity }), true, EntityDismountEvent::class.java)) { raw -> (raw as EntityDismountEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_vehicle_enter", listOf(EventParamSpec("entity", "entity") { raw -> (raw as VehicleEnterEvent).entered }), false, VehicleEnterEvent::class.java))
        r.registerEvent(EventDefinition("on_vehicle_exit", listOf(EventParamSpec("entity", "entity") { raw -> (raw as VehicleExitEvent).exited }), false, VehicleExitEvent::class.java))

        r.registerEvent(EventDefinition("on_plugin_enable", listOf(EventParamSpec("plugin", "plugin") { raw -> WrappedObject("plugin", (raw as PluginEnableEvent).plugin) }), false, PluginEnableEvent::class.java))
        r.registerEvent(EventDefinition("on_plugin_disable", listOf(EventParamSpec("plugin", "plugin") { raw -> WrappedObject("plugin", (raw as PluginDisableEvent).plugin) }), false, PluginDisableEvent::class.java))

        r.registerEvent(EventDefinition("on_chat", listOf(
            EventParamSpec("player", "player") { raw -> (raw as org.bukkit.event.player.AsyncPlayerChatEvent).player },
            EventParamSpec("message", "string") { raw -> (raw as org.bukkit.event.player.AsyncPlayerChatEvent).message }
        ), true, org.bukkit.event.player.AsyncPlayerChatEvent::class.java)) { raw -> (raw as org.bukkit.event.player.AsyncPlayerChatEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_command_preprocess", listOf(
            EventParamSpec("player", "player") { raw -> (raw as PlayerCommandPreprocessEvent).player },
            EventParamSpec("message", "string") { raw -> (raw as PlayerCommandPreprocessEvent).message }
        ), true, PlayerCommandPreprocessEvent::class.java)) { raw -> (raw as PlayerCommandPreprocessEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_player_held_item_change", listOf(
            EventParamSpec("player", "player") { raw -> (raw as PlayerItemHeldEvent).player },
            EventParamSpec("previous_slot", "number") { raw -> (raw as PlayerItemHeldEvent).previousSlot },
            EventParamSpec("new_slot", "number") { raw -> (raw as PlayerItemHeldEvent).newSlot }
        ), false, PlayerItemHeldEvent::class.java))
        r.registerEvent(EventDefinition("on_projectile_hit", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as ProjectileHitEvent).entity },
            EventParamSpec("hit_entity", "entity") { raw -> (raw as ProjectileHitEvent).hitEntity },
            EventParamSpec("hit_block", "block") { raw -> (raw as ProjectileHitEvent).hitBlock }
        ), false, ProjectileHitEvent::class.java))
        r.registerEvent(EventDefinition("on_entity_combust", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as EntityCombustEvent).entity },
            EventParamSpec("duration", "number") { raw -> (raw as EntityCombustEvent).duration }
        ), true, EntityCombustEvent::class.java)) { raw -> (raw as EntityCombustEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_regain_health", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as EntityRegainHealthEvent).entity },
            EventParamSpec("amount", "number") { raw -> (raw as EntityRegainHealthEvent).amount }
        ), true, EntityRegainHealthEvent::class.java)) { raw -> (raw as EntityRegainHealthEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_pickup_item", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as EntityPickupItemEvent).entity },
            EventParamSpec("item", "item") { raw -> (raw as EntityPickupItemEvent).getItem().itemStack }
        ), true, EntityPickupItemEvent::class.java)) { raw -> (raw as EntityPickupItemEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_drop_item", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as EntityDropItemEvent).entity },
            EventParamSpec("item", "item") { raw -> (raw as EntityDropItemEvent).getItemDrop().itemStack }
        ), true, EntityDropItemEvent::class.java)) { raw -> (raw as EntityDropItemEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_regain_air", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as org.bukkit.event.entity.EntityAirChangeEvent).entity },
            EventParamSpec("amount", "number") { raw -> (raw as org.bukkit.event.entity.EntityAirChangeEvent).amount }
        ), true, org.bukkit.event.entity.EntityAirChangeEvent::class.java)) { raw -> (raw as org.bukkit.event.entity.EntityAirChangeEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_fertilize", listOf(
            EventParamSpec("block", "block") { raw -> (raw as BlockFertilizeEvent).block },
            EventParamSpec("player", "player") { raw -> (raw as BlockFertilizeEvent).player }
        ), true, BlockFertilizeEvent::class.java)) { raw -> (raw as BlockFertilizeEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_spread", listOf(
            EventParamSpec("block", "block") { raw -> (raw as BlockSpreadEvent).block },
            EventParamSpec("source", "block") { raw -> (raw as BlockSpreadEvent).source }
        ), true, BlockSpreadEvent::class.java)) { raw -> (raw as BlockSpreadEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_block_from_to", listOf(
            EventParamSpec("block", "block") { raw -> (raw as BlockFromToEvent).block },
            EventParamSpec("destination", "block") { raw -> (raw as BlockFromToEvent).toBlock }
        ), true, BlockFromToEvent::class.java)) { raw -> (raw as BlockFromToEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_hanging_break", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as HangingBreakEvent).entity }
        ), true, HangingBreakEvent::class.java)) { raw -> (raw as HangingBreakEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_hanging_place", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as HangingPlaceEvent).entity },
            EventParamSpec("player", "player") { raw -> (raw as HangingPlaceEvent).player }
        ), true, HangingPlaceEvent::class.java)) { raw -> (raw as HangingPlaceEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_server_command", listOf(
            EventParamSpec("sender", "sender") { raw -> (raw as ServerCommandEvent).sender },
            EventParamSpec("command", "string") { raw -> (raw as ServerCommandEvent).command }
        ), true, ServerCommandEvent::class.java)) { raw -> (raw as ServerCommandEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_server_list_ping", listOf(
            EventParamSpec("address", "string") { raw -> (raw as org.bukkit.event.server.ServerListPingEvent).address.hostAddress }
        ), false, org.bukkit.event.server.ServerListPingEvent::class.java))
        r.registerEvent(EventDefinition("on_vehicle_damage", listOf(
            EventParamSpec("vehicle", "entity") { raw -> (raw as VehicleDamageEvent).vehicle },
            EventParamSpec("attacker", "entity") { raw -> (raw as VehicleDamageEvent).attacker },
            EventParamSpec("damage", "number") { raw -> (raw as VehicleDamageEvent).damage }
        ), true, VehicleDamageEvent::class.java)) { raw -> (raw as VehicleDamageEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_vehicle_destroy", listOf(
            EventParamSpec("vehicle", "entity") { raw -> (raw as VehicleDestroyEvent).vehicle },
            EventParamSpec("attacker", "entity") { raw -> (raw as VehicleDestroyEvent).attacker }
        ), true, VehicleDestroyEvent::class.java)) { raw -> (raw as VehicleDestroyEvent).isCancelled = true }
        r.registerEvent(EventDefinition("on_entity_enter_portal", listOf(
            EventParamSpec("entity", "entity") { raw -> (raw as EntityPortalEnterEvent).entity },
            EventParamSpec("location", "location") { raw -> (raw as EntityPortalEnterEvent).location }
        ), false, EntityPortalEnterEvent::class.java))
        r.registerEvent(EventDefinition("on_player_changed_world", listOf(
            EventParamSpec("player", "player") { raw -> (raw as PlayerChangedWorldEvent).player },
            EventParamSpec("from_world", "world") { raw -> (raw as PlayerChangedWorldEvent).from }
        ), false, PlayerChangedWorldEvent::class.java))
        r.registerEvent(EventDefinition("on_player_locale_change", listOf(
            EventParamSpec("player", "player") { raw -> (raw as PlayerLocaleChangeEvent).player }
        ), false, PlayerLocaleChangeEvent::class.java))
        r.registerEvent(EventDefinition("on_player_resource_pack_status", listOf(
            EventParamSpec("player", "player") { raw -> (raw as PlayerResourcePackStatusEvent).player },
            EventParamSpec("status", "string") { raw -> (raw as PlayerResourcePackStatusEvent).status.name }
        ), false, PlayerResourcePackStatusEvent::class.java))

    }
}
