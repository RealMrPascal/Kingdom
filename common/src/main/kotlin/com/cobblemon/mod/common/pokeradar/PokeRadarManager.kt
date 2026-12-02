/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.storage.player.PlayerDataExtensionRegistry
import com.cobblemon.mod.common.item.NavChipItem
import com.cobblemon.mod.common.item.PokeRadarItem
import com.cobblemon.mod.common.item.components.NavChipComponent
import com.cobblemon.mod.common.net.messages.client.pokeradar.PokeRadarScanResultPacket
import com.cobblemon.mod.common.net.messages.client.pokeradar.PokeRadarSyncPacket
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.asIdentifierDefaultingNamespace
import com.cobblemon.mod.common.util.lang
import com.cobblemon.mod.common.util.pokedex
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import kotlin.math.abs

object PokeRadarManager {
	const val REVEAL_CHECK_INTERVAL = 20
	const val MAX_COORDINATE = Level.MAX_LEVEL_SIZE

	fun register() {
		PlayerDataExtensionRegistry.register(PokeRadarPlayerData.NAME, PokeRadarPlayerData::class.java)
	}

	fun shinyChainMultiplier(player: ServerPlayer, pokemon: Pokemon): Float {
		val state = data(player)
		return if (state.chainSpecies == pokemon.species.resourceIdentifier.toString()) {
			PokeRadarConstants.chainMultiplier(state.chainCount)
		} else 1F
	}

	fun data(player: ServerPlayer): PokeRadarState {
		val extraData = Cobblemon.playerDataManager.getGenericData(player).extraData
		val existing = extraData[PokeRadarPlayerData.NAME] as? PokeRadarPlayerData
		return (existing ?: PokeRadarPlayerData().also { extraData[PokeRadarPlayerData.NAME] = it }).state
	}

	fun sync(player: ServerPlayer) {
		val state = data(player)
		val clientView = state.copy(
			navpoints = state.navpoints.map {
				if (it.locked) it.copy(title = Navpoint.HIDDEN_TITLE, x = 0, z = 0) else it.copy()
			}.toMutableList(),
			tracking = PokeRadarTracker.isTracking(player),
			cooldown = (state.cooldown - System.currentTimeMillis()).coerceAtLeast(0)
		)
		PokeRadarSyncPacket(clientView.toJson()).sendToPlayer(player)
	}

	fun play(player: ServerPlayer, sound: SoundEvent) = player.playNotifySound(sound, SoundSource.PLAYERS, 1F, 1F)

	fun notify(player: ServerPlayer, key: String, vararg args: Any) {
		player.sendSystemMessage(lang(key, *args), true)
		play(player, CobblemonSounds.POKE_RADAR_NOTIFICATION)
	}

	fun scan(player: ServerPlayer, fishing: Boolean, lureLevel: Int) {
		if (PokeRadarItem.heldRadar(player) == null) return sync(player)
		val state = data(player)
		val now = System.currentTimeMillis()
		if (now < state.cooldown) {
			sync(player)
			return
		}
		state.cooldown = now + (Cobblemon.config.pokeRadarCooldown * 1000).toLong()
		play(player, CobblemonSounds.POKE_RADAR_SCAN)
		PokeRadarScanResultPacket(
			fishing,
			PokeRadarScanner.scan(player, fishing, lureLevel.coerceIn(0, 3))
		).sendToPlayer(player)
		sync(player)
	}

	fun updateSettings(player: ServerPlayer, page: PokeRadarPage, muted: Boolean) {
		data(player).apply { lastPage = page; this.muted = muted }
	}

	fun setTracking(player: ServerPlayer, requested: TrackingQuery?) {
		if (requested == null) {
			PokeRadarTracker.stop(player)
			return
		}
		if (PokeRadarItem.heldRadar(player) == null) return
		val query = sanitize(player, requested) ?: run {
			PokeRadarTracker.stop(player)
			return
		}
		data(player).query = query
		PokeRadarTracker.start(player, query)
		sync(player)
	}

	private fun sanitize(player: ServerPlayer, requested: TrackingQuery): TrackingQuery? {
		val query = requested.copyDeep()
		when (query.mode) {
			TrackingMode.GENERAL -> {
				query.general.removeIf { false }
				if (query.general.isEmpty()) return null
			}

			TrackingMode.POKEMON -> {
				val dex = player.pokedex()
				query.species = query.species.distinct()
					.mapNotNull { id -> PokemonSpecies.getByIdentifier(id.asIdentifierDefaultingNamespace()) }
					.filter { dex.getHighestKnowledgeForSpecies(it.resourceIdentifier) != PokedexEntryProgress.UNREGISTERED }
					.map { it.resourceIdentifier.toString() }
					.take(PokeRadarConstants.MAX_TRACKED_SPECIES)
					.toMutableList()
				if (query.species.isEmpty()) return null
				if (query.species.size > 1) {
					return TrackingQuery(mode = TrackingMode.POKEMON, species = query.species)
				}
			}

			TrackingMode.NAVPOINT -> {
				val navpoint =
					data(player).navpoints.find { it.id == query.navpointId }?.takeUnless { it.locked } ?: return null
				if (navpoint.dimension != player.level().dimension().location().toString()) {
					player.sendSystemMessage(lang("poke_radar.navpoint.wrong_dimension"), true)
					return null
				}
				return TrackingQuery(mode = TrackingMode.NAVPOINT, navpointId = navpoint.id)
			}
		}
		return query
	}

	fun saveNavpoint(player: ServerPlayer, requested: Navpoint) {
		if (PokeRadarItem.heldRadar(player) == null) return
		val navpoints = data(player).navpoints
		val title = requested.title.trim().take(Navpoint.MAX_TITLE_LENGTH).ifEmpty { Navpoint.DEFAULT_TITLE }
		if (abs(requested.x) > MAX_COORDINATE || abs(requested.z) > MAX_COORDINATE) return
		val color = requested.color.coerceIn(0, 15)

		val existing = navpoints.find { it.id == requested.id }
		if (existing != null) {
			if (existing.locked) return
			existing.title = title
			existing.x = requested.x
			existing.z = requested.z
			existing.color = color
		} else {
			if (navpoints.size >= PokeRadarConstants.MAX_NAVPOINTS) {
				player.sendSystemMessage(lang("poke_radar.navpoint.full"), true)
				return
			}
			navpoints.add(
				Navpoint(
					title = title,
					x = requested.x,
					z = requested.z,
					color = color,
					dimension = player.level().dimension().location().toString(),
					created = System.currentTimeMillis()
				)
			)
		}
		sync(player)
	}

	fun deleteNavpoint(player: ServerPlayer, id: String) {
		if (PokeRadarTracker.isTrackingNavpoint(player, id)) PokeRadarTracker.stop(player)
		if (data(player).navpoints.removeIf { it.id == id }) sync(player)
	}

	fun uploadNavpoint(player: ServerPlayer, id: String) {
		val radar = PokeRadarItem.heldRadar(player) ?: return
		val chip = PokeRadarItem.getChip(radar)
		when {
			chip.isEmpty -> player.sendSystemMessage(lang("poke_radar.chip.none"), true)
			chip.`is`(CobblemonItems.BLANK_NAV_CHIP) -> {
				val navpoint = data(player).navpoints.find { it.id == id } ?: return
				if (navpoint.encrypted) {
					player.sendSystemMessage(lang("poke_radar.chip.encrypted_upload"), true)
					return
				}
				val written = ItemStack(CobblemonItems.NAV_CHIP)
				written.set(
					CobblemonItemComponents.NAV_CHIP,
					NavChipComponent(navpoint.title, navpoint.x, navpoint.z, navpoint.color, navpoint.dimension)
				)
				PokeRadarItem.setChip(radar, written)
				notify(player, "poke_radar.chip.uploaded", navpoint.title)
			}

			else -> importChip(player, chip)
		}
	}

	fun importChip(player: ServerPlayer, chip: ItemStack) {
		val data = chip.get(CobblemonItemComponents.NAV_CHIP) ?: return
		val encrypted = (chip.item as? NavChipItem)?.encrypted == true
		val navpoints = data(player).navpoints
		if (navpoints.any { it.x == data.x && it.z == data.z && it.dimension == data.dimension }) return
		if (navpoints.size >= PokeRadarConstants.MAX_NAVPOINTS) {
			player.sendSystemMessage(lang("poke_radar.navpoint.full"), true)
			return
		}
		navpoints.add(
			Navpoint(
				title = data.title.take(Navpoint.MAX_TITLE_LENGTH).ifEmpty { Navpoint.DEFAULT_TITLE },
				x = data.x.coerceIn(-MAX_COORDINATE, MAX_COORDINATE),
				z = data.z.coerceIn(-MAX_COORDINATE, MAX_COORDINATE),
				color = data.color.coerceIn(0, 15),
				dimension = data.dimension,
				encrypted = encrypted,
				created = System.currentTimeMillis()
			)
		)
		notify(player, "poke_radar.chip.imported", if (encrypted) Navpoint.HIDDEN_TITLE else data.title)
		sync(player)
	}

	fun revealEncryptedNavpoints(player: ServerPlayer) {
		val dimension = player.level().dimension().location().toString()
		val range = PokeRadarConstants.ENCRYPTED_REVEAL_RANGE
		val revealed = data(player).navpoints.filter {
			it.locked && it.dimension == dimension &&
					(it.x + 0.5 - player.x).let { dx -> (it.z + 0.5 - player.z).let { dz -> dx * dx + dz * dz } } <= range * range
		}
		if (revealed.isEmpty()) return
		revealed.forEach {
			it.discovered = true
			notify(player, "poke_radar.navpoint.decrypted", it.title)
		}
		sync(player)
	}

	fun addToChain(player: ServerPlayer, species: String) {
		val state = data(player)
		if (state.chainSpecies == species) {
			state.chainCount++
		} else {
			state.chainSpecies = species
			state.chainCount = 1
		}
		sync(player)
	}
}
