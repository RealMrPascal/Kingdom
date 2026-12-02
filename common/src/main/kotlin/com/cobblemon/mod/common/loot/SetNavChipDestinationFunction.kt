/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.loot

import com.cobblemon.mod.common.CobblemonItemComponents
import com.cobblemon.mod.common.item.components.NavChipComponent
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.tags.StructureTags
import net.minecraft.tags.TagKey
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition

/**
 * The Nav Chip version of `minecraft:exploration_map`: finds the nearest [destination] structure and writes it
 * onto the chip. Use it on `cobblemon:nav_chip` or `cobblemon:encrypted_nav_chip`.
 *
 * ```json
 * {
 *   "function": "cobblemon:set_nav_chip_destination",
 *   "destination": "cobblemon:shipwreck_cove",
 *   "name": "Shipwreck Cove",
 *   "color": "red",
 *   "skip_existing_chunks": true,
 *   "scatter": 0
* }
 * ```
 * [scatter] > 0 stores a "close by" point up to that many blocks away instead of the exact location.
 */
class SetNavChipDestinationFunction(
	conditions: List<LootItemCondition>,
	val destination: TagKey<Structure>,
	val searchRadius: Int,
	val skipExistingChunks: Boolean,
	val name: String,
	val color: DyeColor,
	val scatter: Int
) : LootItemConditionalFunction(conditions) {

	override fun getType(): LootItemFunctionType<SetNavChipDestinationFunction> = TYPE

	override fun run(stack: ItemStack, context: LootContext): ItemStack {
		val origin = context.getParamOrNull(LootContextParams.ORIGIN)
			?: context.getParamOrNull(LootContextParams.THIS_ENTITY)?.position()
			?: return stack
		val level = context.level
		val found =
			level.findNearestMapStructure(destination, BlockPos.containing(origin), searchRadius, skipExistingChunks)
				?: return stack
		val random = context.random
		val x = found.x + if (scatter > 0) random.nextInt(scatter * 2 + 1) - scatter else 0
		val z = found.z + if (scatter > 0) random.nextInt(scatter * 2 + 1) - scatter else 0
		stack.set(
			CobblemonItemComponents.NAV_CHIP,
			NavChipComponent(name, x, z, color.id, level.dimension().location().toString())
		)
		return stack
	}

	companion object {
		val CODEC: MapCodec<SetNavChipDestinationFunction> = RecordCodecBuilder.mapCodec { instance ->
			commonFields(instance).and(
				instance.group(
					TagKey.codec(Registries.STRUCTURE).optionalFieldOf("destination", StructureTags.ON_TREASURE_MAPS)
						.forGetter { it.destination },
					Codec.INT.optionalFieldOf("search_radius", 50).forGetter { it.searchRadius },
					Codec.BOOL.optionalFieldOf("skip_existing_chunks", true).forGetter { it.skipExistingChunks },
					Codec.STRING.optionalFieldOf("name", "").forGetter { it.name },
					DyeColor.CODEC.optionalFieldOf("color", DyeColor.WHITE).forGetter { it.color },
					Codec.INT.optionalFieldOf("scatter", 0).forGetter { it.scatter }
				)
			).apply(instance, ::SetNavChipDestinationFunction)
		}

		val TYPE = LootItemFunctionType(CODEC)
	}
}

