/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.pangaea.placement

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBiomes
import com.cobblemon.mod.common.api.pangaea.Pangaea
import com.cobblemon.mod.common.api.pangaea.biome.placement.HeightRange
import net.minecraft.Util
import net.minecraft.core.QuartPos
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.biome.MultiNoiseBiomeSource
import java.util.concurrent.CompletableFuture

/**
 * Samples which surface biome the real biome source of a level picks on a grid of positions, using the world's
 * seed, so data pack developers can check what their placement descriptions actually produce: how common each
 * biome is, which Pangaea biomes never show up, and a map image. It reads the climate at sea level with the depth
 * set to the surface, which is what the biome on top of the terrain is decided by. Sampling runs off the main
 * thread.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object BiomeSampler {
	class Grid(val size: Int, val biomes: Array<ResourceLocation>) {
		val counts: Map<ResourceLocation, Int> get() = biomes.groupingBy { it }.eachCount()
	}

	fun surfaceBiome(level: ServerLevel, x: Int, z: Int): ResourceLocation {
		val source = level.chunkSource.generator.biomeSource
		val sampler = level.chunkSource.randomState().sampler()
		val qx = QuartPos.fromBlock(x)
		val qy = QuartPos.fromBlock(level.seaLevel)
		val qz = QuartPos.fromBlock(z)
		val biome = if (source is MultiNoiseBiomeSource) {
			val t = sampler.sample(qx, qy, qz)
			source.getNoiseBiome(
				Climate.TargetPoint(
					t.temperature(),
					t.humidity(),
					t.continentalness(),
					t.erosion(),
					0L,
					t.weirdness()
				)
			)
		} else source.getNoiseBiome(qx, qy, qz, sampler)
		return biome.unwrapKey().map(ResourceKey<*>::location).orElse(ResourceLocation.withDefaultNamespace("unknown"))
	}

	fun sample(level: ServerLevel, centerX: Int, centerZ: Int, radius: Int, spacing: Int): CompletableFuture<Grid> =
		CompletableFuture.supplyAsync({
			val size = 2 * (radius / spacing) + 1
			val half = size / 2
			Grid(size, Array(size * size) { i ->
				surfaceBiome(level, centerX + (i % size - half) * spacing, centerZ + (i / size - half) * spacing)
			})
		}, Util.backgroundExecutor())

	fun report(grid: Grid, radius: Int, spacing: Int): List<String> {
		val total = grid.biomes.size.toDouble()
		val counts = grid.counts
		val pangaea = CobblemonBiomes.biomes.keys
		val lines =
			mutableListOf("Surface biomes in ${grid.biomes.size} samples ($spacing blocks apart, radius $radius):")
		counts.entries.sortedWith(compareByDescending<Map.Entry<ResourceLocation, Int>> { it.value }.thenBy { it.key })
			.forEach { (id, n) ->
				lines += "  %6.2f%%  %s%s".format(
					100 * n / total,
					id,
					if (id in pangaea) "  [Pangaea]" else ""
				)
			}
		pangaea.sorted().forEach { id ->
			val share = (counts[id] ?: 0) / total
			val placements = CobblemonBiomes.biomes[id]?.placements.orEmpty()
			when {
				placements.none { 0L in it.point.depth().min()..it.point.depth().max() && it.y == HeightRange.ANY } -> Unit
				share == 0.0 -> lines += "  WARNING: $id never generated in the sample area"
				share < RARE -> lines += "  WARNING: $id is very rare here (%.3f%%)".format(100 * share)
			}
		}
		return lines
	}

	fun logStartupReport(server: MinecraftServer) {
		val level = server.getLevel(Level.OVERWORLD) ?: return
		if (CobblemonBiomes.biomes.isEmpty()) return
		val spawn = level.sharedSpawnPos
		sample(level, spawn.x, spawn.z, STARTUP_RADIUS, STARTUP_SPACING).thenAccept { grid ->
			report(grid, STARTUP_RADIUS, STARTUP_SPACING).forEach {
				Cobblemon.LOGGER.info(
					"[{}] {}",
					Pangaea.PLACEMENT,
					it
				)
			}
		}.exceptionally { Cobblemon.LOGGER.error("[{}] Could not sample biomes", Pangaea.PLACEMENT, it); null }
	}

	private const val RARE = 0.0005
	private const val STARTUP_RADIUS = 4096
	private const val STARTUP_SPACING = 64
}
