/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.Cobblemon.config
import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.spawning.BestSpawner
import com.cobblemon.mod.common.api.spawning.SpawnCause
import com.cobblemon.mod.common.api.spawning.detail.PokemonHerdSpawnDetail
import com.cobblemon.mod.common.api.spawning.detail.PokemonSpawnDetail
import com.cobblemon.mod.common.api.spawning.detail.SpawnDetail
import com.cobblemon.mod.common.api.spawning.fishing.FishingSpawnCause
import com.cobblemon.mod.common.api.spawning.influence.SpawningInfluence
import com.cobblemon.mod.common.api.spawning.position.FishingSpawnablePosition
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition
import com.cobblemon.mod.common.api.spawning.position.calculators.SpawnablePositionCalculator.Companion.prioritizedAreaCalculators
import com.cobblemon.mod.common.api.spawning.spawner.FishingSpawnerFactory
import com.cobblemon.mod.common.api.spawning.spawner.Spawner
import com.cobblemon.mod.common.api.spawning.spawner.SpawningZoneInput
import com.cobblemon.mod.common.duck.ServerLevelDuck
import com.cobblemon.mod.common.item.interactive.PokerodItem
import com.cobblemon.mod.common.util.asIdentifierDefaultingNamespace
import com.cobblemon.mod.common.util.spawner
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Mth
import net.minecraft.world.item.ItemStack

object PokeRadarScanner {
	const val BOSS_BUCKET = "boss"

	fun scan(player: ServerPlayer, fishing: Boolean, lureLevel: Int): List<RadarEntry> {
		if (!config.enableSpawning ||
			(player.serverLevel() as ServerLevelDuck).`cobblemon$getLevelResourceLocation`() in config.worldSpawningBlocklist
		) {
			return emptyList()
		}

		val (spawner, positions, influences) = if (fishing) fishingPositions(player, lureLevel) else worldPositions(
			player
		)

		val bucketWeights = spawner.buckets.toMutableMap()
		influences.forEach { it.affectBucketWeights(bucketWeights) }
		bucketWeights.remove(BOSS_BUCKET)

		val perBucket = bucketWeights.keys.associateWith { spawner.selector.getProbabilities(spawner, it, positions) }
			.filterValues { it.isNotEmpty() }
		val totalBucketWeight = perBucket.keys.sumOf { bucketWeights[it]!!.toDouble() }.toFloat()
		if (totalBucketWeight <= 0F) return emptyList()

		val combined = mutableMapOf<String, Pair<SpawnDetail, Float>>()
		perBucket.forEach { (bucket, probabilities) ->
			val bucketShare = bucketWeights[bucket]!! / totalBucketWeight
			probabilities.forEach { (detail, percent) ->
				val previous = combined[detail.id]?.second ?: 0F
				combined[detail.id] = detail to previous + percent * bucketShare
			}
		}

		return combined.values.mapNotNull { (detail, percent) -> toEntry(detail, percent) }
	}

	private fun toEntry(detail: SpawnDetail, percent: Float): RadarEntry? {
		val members = when (detail) {
			is PokemonSpawnDetail -> listOfNotNull(member(detail.pokemon, 1F))
			is PokemonHerdSpawnDetail -> detail.herdablePokemon.mapNotNull { member(it.pokemon, it.weight) }
			else -> emptyList()
		}
		if (members.isEmpty()) return null
		return RadarEntry(detail.id, detail is PokemonHerdSpawnDetail, percent, members)
	}

	private fun member(properties: PokemonProperties, weight: Float): RadarEntry.Member? {
		val speciesId = properties.species?.takeUnless { it.equals("random", true) } ?: return null
		val species = PokemonSpecies.getByIdentifier(speciesId.asIdentifierDefaultingNamespace()) ?: return null
		return RadarEntry.Member(species.resourceIdentifier, properties.asString(), weight)
	}

	private fun worldPositions(player: ServerPlayer): Triple<Spawner, List<SpawnablePosition>, List<SpawningInfluence>> {
		val spawner = player.spawner
		val slice = Cobblemon.spawningZoneGenerator.generate(
			spawner = spawner,
			input = SpawningZoneInput(
				cause = SpawnCause(spawner, player),
				world = player.serverLevel(),
				baseX = Mth.ceil(player.x - config.spawningZoneDiameter / 2F),
				baseY = Mth.ceil(player.y - config.spawningZoneHeight / 2F),
				baseZ = Mth.ceil(player.z - config.spawningZoneDiameter / 2F),
				length = config.spawningZoneDiameter,
				height = config.spawningZoneHeight,
				width = config.spawningZoneDiameter
			)
		)
		val positions = Cobblemon.areaSpawnablePositionResolver.resolve(spawner, prioritizedAreaCalculators, slice)
		return Triple(spawner, positions, spawner.copyInfluences() + slice.unconditionalInfluences)
	}

	private fun fishingPositions(
		player: ServerPlayer,
		lureLevel: Int
	): Triple<Spawner, List<SpawnablePosition>, List<SpawningInfluence>> {
		val spawner = BestSpawner.fishingSpawner
		val rod = player.inventory.items.firstOrNull { it.item is PokerodItem } ?: ItemStack(CobblemonItems.POKE_ROD)
		val cause = FishingSpawnCause(spawner = spawner, entity = player, rodStack = rod, lureLevel = lureLevel)
		val ctx = FishingSpawnerFactory.Context(
			player = player,
			rodStack = rod,
			lureLevel = lureLevel,
			luckOfTheSeaLevel = 0,
			world = player.serverLevel(),
			pos = player.blockPosition(),
			spawner = spawner
		)
		val influences = FishingSpawnerFactory.buildPositionInfluences(ctx)
		val position = FishingSpawnablePosition(cause, ctx.world, ctx.pos, influences)
		return Triple(spawner, listOf(position), spawner.copyInfluences() + influences)
	}
}
