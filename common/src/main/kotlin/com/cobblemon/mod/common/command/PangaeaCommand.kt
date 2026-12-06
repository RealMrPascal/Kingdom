/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.command

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBiomes
import com.cobblemon.mod.common.api.pangaea.Pangaea
import com.cobblemon.mod.common.api.pangaea.biome.placement.HeightRange
import com.cobblemon.mod.common.api.pangaea.biome.placement.PlacementVocabulary
import com.cobblemon.mod.common.world.pangaea.BiomeSelector
import com.cobblemon.mod.common.world.pangaea.placement.BiomeSampler
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.ResourceLocationArgument
import net.minecraft.core.BlockPos
import net.minecraft.core.QuartPos
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.levelgen.GenerationStep
import kotlin.math.sqrt

/**
 * The `/pangaea` debug commands that show data pack developers what their biome placement does: the climate and
 * the words that describe it where they stand and which placement picked the biome (`here`), a biome's compiled
 * climate boxes in words (`describe`), how common each biome is around them (`coverage`), the placed features each
 * biome ends up with after worldgen modifiers (`features`) and a biome map image (`map`).
 * They only exist for operators while the debug keys are enabled in the Cobblemon config.
 *
 * @author MeAlam
 * @since December 4th, 2026
 */
object PangaeaCommand {
	private const val MAX_CHAT_LINES = 40

	fun register(dispatcher: CommandDispatcher<CommandSourceStack>) {
		dispatcher.register(
			Commands.literal("pangaea")
				.requires { Cobblemon.config.enableDebugKeys && it.hasPermission(2) }
				.then(Commands.literal("here").executes { here(it.source) })
				.then(
					Commands.literal("describe").then(
						Commands.argument("biome", ResourceLocationArgument.id())
							.suggests { _, builder ->
								SharedSuggestionProvider.suggestResource(
									CobblemonBiomes.biomes.keys,
									builder
								)
							}
							.executes { describe(it.source, ResourceLocationArgument.getId(it, "biome")) }
					)
				)
				.then(sampled("coverage", 2048, 64) { source, radius, spacing -> coverage(source, radius, spacing) })
				.then(
					Commands.literal("features").executes { features(it.source, null) }.then(
						Commands.argument("biome", ResourceLocationArgument.id())
							.suggests { context, builder ->
								SharedSuggestionProvider.suggestResource(
									context.source.registryAccess().registryOrThrow(Registries.BIOME).keySet(),
									builder
								)
							}
							.executes { features(it.source, ResourceLocationArgument.getId(it, "biome")) }
					)
				)
		)
	}

	private fun sampled(
		name: String,
		radius: Int,
		spacing: Int,
		run: (CommandSourceStack, Int, Int) -> Int
	): ArgumentBuilder<CommandSourceStack, *> {
		fun arg(context: CommandContext<CommandSourceStack>, key: String, default: Int) =
			if (context.nodes.any { it.node.name == key }) IntegerArgumentType.getInteger(context, key) else default
		return Commands.literal(name).executes { run(it.source, radius, spacing) }.then(
			Commands.argument("radius", IntegerArgumentType.integer(16, 16384))
				.executes { run(it.source, arg(it, "radius", radius), spacing) }
				.then(
					Commands.argument("spacing", IntegerArgumentType.integer(4, 1024))
						.executes { run(it.source, arg(it, "radius", radius), arg(it, "spacing", spacing)) }
				)
		)
	}

	private fun send(source: CommandSourceStack, lines: List<String>) {
		lines.take(MAX_CHAT_LINES).forEach { source.sendSystemMessage(Component.literal(it)) }
		if (lines.size > MAX_CHAT_LINES) source.sendSystemMessage(Component.literal("… ${lines.size - MAX_CHAT_LINES} more lines in the server log"))
		lines.forEach { Cobblemon.LOGGER.info("[{}] {}", Pangaea.PLACEMENT, it) }
	}

	/** Lists the placed features of one biome, or of every biome (sorted, for diffing logs), per step in order. */
	private fun features(source: CommandSourceStack, biome: ResourceLocation?): Int {
		val registry = source.registryAccess().registryOrThrow(Registries.BIOME)
		val ids = biome?.let(::listOf) ?: registry.keySet().sorted()
		val lines = ids.flatMap { id ->
			val settings = registry.get(id)?.generationSettings ?: return@flatMap listOf("Unknown biome $id")
			listOf("$id:") + settings.features().mapIndexedNotNull { step, features ->
				features.map { it.unwrapKey().map { key -> key.location().toString() }.orElse("<inline>") }.takeIf { it.isNotEmpty() }
					?.let { "  ${GenerationStep.Decoration.entries[step].serializedName}: ${it.joinToString(", ")}" }
			}
		}
		send(source, lines)
		return ids.size
	}

	private fun here(source: CommandSourceStack): Int {
		val level = source.level
		val pos = BlockPos.containing(source.position)
		val target = level.chunkSource.randomState().sampler()
			.sample(QuartPos.fromBlock(pos.x), QuartPos.fromBlock(pos.y), QuartPos.fromBlock(pos.z))
		val values = listOf(
			target.temperature(),
			target.humidity(),
			target.continentalness(),
			target.erosion(),
			target.depth(),
			target.weirdness()
		)
		val lines = mutableListOf("Climate at ${pos.toShortString()}:")
		lines += PlacementVocabulary.AXIS_NAMES.zip(values) { name, v -> "$name %.3f".format(Climate.unquantizeCoord(v)) }
			.joinToString(", ")
		PlacementVocabulary.fields().forEach { field ->
			lines += "  $field: ${
				PlacementVocabulary.termsAt(field, target).ifEmpty { listOf("-") }.joinToString(", ")
			}"
		}

		val biome = level.getBiome(pos).unwrapKey().map(ResourceKey<*>::location).orElse(null)
		val pangaea = biome?.let { CobblemonBiomes.biomes[it] }
		if (pangaea != null) {
			val best = pangaea.placements.withIndex().filter { pos.y in it.value.y }.ifEmpty { pangaea.placements.withIndex().toList() }
				.minBy { BiomeSelector.fitness(it.value.point, target) }
			lines += "Biome: $biome, a Pangaea biome, picked by its climate box #${best.index + 1}: ${
				PlacementVocabulary.describe(
					best.value.point
				)
			}"
		} else {
			lines += "Biome: $biome, not a Pangaea biome"
			CobblemonBiomes.biomes.flatMap { (id, b) ->
				b.placements.filter { pos.y in it.y }.map {
					id to BiomeSelector.fitness(
						it.point,
						target
					)
				}
			}
				.minByOrNull { it.second }
				?.let { (id, fitness) ->
					lines += "  closest Pangaea biome: $id (distance %.3f)".format(
						sqrt(
							fitness.toDouble()
						) / 10000
					)
				}
		}
		send(source, lines)
		return 1
	}

	private fun describe(source: CommandSourceStack, id: ResourceLocation): Int {
		val biome = CobblemonBiomes.biomes[id] ?: run {
			source.sendFailure(Component.literal("$id is not a Pangaea biome"))
			return 0
		}
		val lines =
			mutableListOf("$id: ${biome.rules.size} placement rule(s), ${biome.placements.size} climate box(es)")
		biome.placements.forEachIndexed { i, placement ->
			lines += "  #${i + 1} [${placement.preset}] ${PlacementVocabulary.describe(placement.point)}" +
					if (placement.y == HeightRange.ANY) "" else ", y ${placement.y.min}..${placement.y.max}"
		}
		send(source, lines)
		return 1
	}

	private fun coverage(source: CommandSourceStack, radius: Int, spacing: Int): Int {
		val pos = BlockPos.containing(source.position)
		source.sendSystemMessage(Component.literal("Sampling biomes, this can take a moment…"))
		BiomeSampler.sample(source.level, pos.x, pos.z, radius, spacing).whenComplete { grid, error ->
			source.server.execute {
				if (error != null) source.sendFailure(Component.literal("Sampling failed: ${error.message}"))
				else send(source, BiomeSampler.report(grid, radius, spacing))
			}
		}
		return 1
	}
}
