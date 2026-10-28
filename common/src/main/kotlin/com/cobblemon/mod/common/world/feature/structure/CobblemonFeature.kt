/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.world.feature.structure

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.Vec3i
import net.minecraft.resources.Identifier
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager

class CobblemonFeature(val cobblemonStructures: List<Identifier>, val cobblemonProcessors: Holder<StructureProcessorList>) : Feature {
    override fun codec(): MapCodec<out Feature> = CODEC

    override fun place(
        level: WorldGenLevel,
        chunkGenerator: ChunkGenerator,
        random: RandomSource,
        origin: BlockPos
    ): Boolean {
        val randomSource: RandomSource = random
        val worldGenLevel: WorldGenLevel = level
        val blockPos: BlockPos = origin
        val rotation: Rotation = Rotation.getRandom(randomSource)

        val i = randomSource.nextInt(cobblemonStructures.size)
        val structureTemplateManager: StructureTemplateManager = worldGenLevel.level.server.structureTemplateManager
        val structureTemplate: StructureTemplate =
            structureTemplateManager.getOrCreate(cobblemonStructures[i])

        val structurePlaceSettings = StructurePlaceSettings()
            .setRotation(rotation)
            .setRandom(randomSource)

        val vec3i: Vec3i = structureTemplate.getSize(rotation)

        if (vec3i.x == 0 && vec3i.y == 0 && vec3i.z == 0) {
            return false
        }

        val blockPos2: BlockPos = blockPos.offset(-vec3i.x / 2, 0, -vec3i.z / 2)
        val blockPos3 = structureTemplate.getZeroPositionWithTransform(blockPos2, Mirror.NONE, rotation)

        structurePlaceSettings.clearProcessors()
        val processors = (cobblemonProcessors.value()).list()
        processors.forEach { structurePlaceSettings.addProcessor(it) }

        return structureTemplate.placeInWorld(
            worldGenLevel,
            blockPos3,
            blockPos3,
            structurePlaceSettings,
            randomSource,
            2
        )
    }

    companion object {
        val CODEC: MapCodec<CobblemonFeature> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Identifier.CODEC.listOf().fieldOf("cobblemon_structures").forGetter { it.cobblemonStructures },
                StructureProcessorType.LIST_CODEC.fieldOf("cobblemon_processors").forGetter { it.cobblemonProcessors },
            ).apply(instance, ::CobblemonFeature)
        }
    }
}