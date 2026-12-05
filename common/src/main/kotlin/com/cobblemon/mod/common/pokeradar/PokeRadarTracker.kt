/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress
import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.net.messages.client.pokeradar.PokeRadarTrackingStatePacket
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.pokedex
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3
import java.util.*

object PokeRadarTracker {
	private const val UPDATE_INTERVAL = 10
	private const val SEARCH_INTERVAL = 20
	private const val VERTICAL_SEARCH = 64.0

	private class Session(val query: TrackingQuery) {
		var target: UUID? = null
	}

	private val sessions = mutableMapOf<UUID, Session>()

	fun isTracking(player: ServerPlayer) = player.uuid in sessions

	fun isTrackingNavpoint(player: ServerPlayer, navpointId: String) =
		sessions[player.uuid]?.query?.let { it.mode == TrackingMode.NAVPOINT && it.navpointId == navpointId } == true

	fun start(player: ServerPlayer, query: TrackingQuery) {
		sessions[player.uuid] = Session(query)
		PokeRadarTrackingStatePacket(active = true, found = false).sendToPlayer(player)
		update(player, sessions[player.uuid]!!, search = true)
	}

	fun stop(player: ServerPlayer, notify: Boolean = true) {
		if (sessions.remove(player.uuid) != null && notify) {
			PokeRadarTrackingStatePacket(active = false, found = false).sendToPlayer(player)
			PokeRadarManager.sync(player)
		}
	}

	fun forget(playerId: UUID) {
		sessions.remove(playerId)
	}

	fun tick(server: MinecraftServer) {
		val tick = server.tickCount
		if (tick % UPDATE_INTERVAL != 0 || sessions.isEmpty()) return
		sessions.entries.toList().forEach { (uuid, session) ->
			val player = server.playerList.getPlayer(uuid) ?: return@forEach run { sessions.remove(uuid) }
			update(player, session, search = tick % SEARCH_INTERVAL == 0)
		}
	}

	private fun update(player: ServerPlayer, session: Session, search: Boolean) {
		if (session.query.mode == TrackingMode.NAVPOINT) {
			updateNavpoint(player, session.query)
			return
		}

		val current = session.target?.let { player.serverLevel().getEntity(it) as? PokemonEntity }
		if (session.target != null && (current == null || !isValidTarget(player, current))) {
			session.target = null
			PokeRadarTrackingStatePacket(active = true, found = false).sendToPlayer(player)
		}

		val target = current?.takeIf { session.target != null }
			?: if (search) findTarget(player, session.query)?.also { session.target = it.uuid } else null

		if (target != null) {
			PokeRadarTrackingStatePacket(
				active = true,
				found = true,
				navpoint = false,
				pos = target.position()
			).sendToPlayer(player)
		}
	}

	private fun updateNavpoint(player: ServerPlayer, query: TrackingQuery) {
		val navpoint = PokeRadarManager.data(player).navpoints.find { it.id == query.navpointId }
		if (navpoint == null || navpoint.dimension != player.level().dimension().location().toString()) {
			stop(player)
			return
		}
		val pos = Vec3(navpoint.x + 0.5, player.y, navpoint.z + 0.5)
		if (pos.distanceTo(player.position()) <= PokeRadarConstants.NAVPOINT_REACHED_RANGE) {
			PokeRadarManager.notify(player, "poke_radar.navpoint.reached", navpoint.title)
			stop(player)
			return
		}
		PokeRadarTrackingStatePacket(active = true, found = true, navpoint = true, pos = pos).sendToPlayer(player)
	}

	private fun isValidTarget(player: ServerPlayer, entity: PokemonEntity) =
		entity.isAlive && !entity.isRemoved && entity.pokemon.isWild() &&
				entity.level() == player.level() &&
				entity.distanceToSqr(player) <= PokeRadarConstants.TRACK_RANGE * PokeRadarConstants.TRACK_RANGE

	private fun findTarget(player: ServerPlayer, query: TrackingQuery): PokemonEntity? {
		val range = PokeRadarConstants.TRACK_RANGE
		val box = player.boundingBox.inflate(range, VERTICAL_SEARCH, range)
		return player.serverLevel()
			.getEntitiesOfClass(PokemonEntity::class.java, box) {
				isValidTarget(player, it) && matches(
					player,
					query,
					it.pokemon
				)
			}
			.minByOrNull { it.distanceToSqr(player) }
	}

	private val EV_ATTRIBUTES: Map<GeneralAttribute, Stat> = mapOf(
		GeneralAttribute.HP_EV to Stats.HP,
		GeneralAttribute.ATTACK_EV to Stats.ATTACK,
		GeneralAttribute.DEFENCE_EV to Stats.DEFENCE,
		GeneralAttribute.SPECIAL_ATTACK_EV to Stats.SPECIAL_ATTACK,
		GeneralAttribute.SPECIAL_DEFENCE_EV to Stats.SPECIAL_DEFENCE,
		GeneralAttribute.SPEED_EV to Stats.SPEED
	)

	fun matches(player: ServerPlayer, query: TrackingQuery, pokemon: Pokemon): Boolean = when (query.mode) {
		TrackingMode.GENERAL -> query.general.toList().all { attribute ->
			when (attribute) {
				GeneralAttribute.SHINY -> pokemon.shiny
				GeneralAttribute.ALPHA -> pokemon.isAlpha
				GeneralAttribute.UNREGISTERED -> knowledge(player, pokemon) == PokedexEntryProgress.UNREGISTERED
				GeneralAttribute.UNCAUGHT -> knowledge(player, pokemon) != PokedexEntryProgress.OWNED
				else -> (pokemon.form.evYield[EV_ATTRIBUTES[attribute]] ?: 0) > 0
			}
		}

		TrackingMode.POKEMON -> pokemon.species.resourceIdentifier.toString() in query.species && (query.species.size > 1 || matchesSpeciesAttributes(
			query,
			pokemon
		))

		TrackingMode.NAVPOINT -> false
	}

	private fun matchesSpeciesAttributes(query: TrackingQuery, pokemon: Pokemon): Boolean {
		val size = if (pokemon.isAlpha) "XL" else pokemon.getSizeCategory().name
		return (!query.shiny || pokemon.shiny) &&
				(!query.alpha || pokemon.isAlpha) &&
				(!query.maxIv || Stats.PERMANENT.any { pokemon.ivs[it] == 31 }) &&
				(query.ability == null || pokemon.ability.name == query.ability) &&
				(query.nature == null || pokemon.nature.name.toString() == query.nature) &&
				(query.genders.isEmpty() || pokemon.gender.name in query.genders) &&
				(query.sizes.isEmpty() || size in query.sizes)
	}

	private fun knowledge(player: ServerPlayer, pokemon: Pokemon) =
		player.pokedex().getHighestKnowledgeForSpecies(pokemon.species.resourceIdentifier)
}
