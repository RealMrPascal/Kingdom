/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBlocks
import com.cobblemon.mod.common.api.tags.CobblemonBlockTags
import com.cobblemon.mod.common.block.TypeGemClusterBlock.Companion.FACING
import com.cobblemon.mod.common.block.TypeGemClusterBlock.Companion.GROWTH_TYPE
import com.cobblemon.mod.common.block.TypeGemClusterBlock.Companion.STAGE
import com.cobblemon.mod.common.block.TypeGemClusterBlock.GrowthType
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.DirectionalBlock
import net.minecraft.world.level.block.state.BlockState
import java.util.*

class TypeGemCoreBlock(properties: Properties) : Block(properties) {

    companion object {
        val BLOCK_TO_CLUSTER: Map<ResourceLocation, Block> by lazy {
            mapOf(
                ResourceLocation.parse("cobblemon:normal_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_NORMAL,
                ResourceLocation.parse("cobblemon:fire_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_FIRE,
                ResourceLocation.parse("cobblemon:water_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_WATER,
                ResourceLocation.parse("cobblemon:electric_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_ELECTRIC,
                ResourceLocation.parse("cobblemon:grass_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_GRASS,
                ResourceLocation.parse("cobblemon:ice_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_ICE,
                ResourceLocation.parse("cobblemon:fighting_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_FIGHTING,
                ResourceLocation.parse("cobblemon:poison_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_POISON,
                ResourceLocation.parse("cobblemon:ground_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_GROUND,
                ResourceLocation.parse("cobblemon:flying_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_FLYING,
                ResourceLocation.parse("cobblemon:psychic_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_PSYCHIC,
                ResourceLocation.parse("cobblemon:bug_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_BUG,
                ResourceLocation.parse("cobblemon:rock_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_ROCK,
                ResourceLocation.parse("cobblemon:ghost_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_GHOST,
                ResourceLocation.parse("cobblemon:dragon_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_DRAGON,
                ResourceLocation.parse("cobblemon:dark_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_DARK,
                ResourceLocation.parse("cobblemon:steel_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_STEEL,
                ResourceLocation.parse("cobblemon:fairy_gem_block") to CobblemonBlocks.TYPE_GEM_CLUSTER_FAIRY,
                ResourceLocation.parse("minecraft:amethyst_block") to Blocks.SMALL_AMETHYST_BUD
            )
        }

        val AMETHYST_STAGES = listOf(
            Blocks.SMALL_AMETHYST_BUD,
            Blocks.MEDIUM_AMETHYST_BUD,
            Blocks.LARGE_AMETHYST_BUD,
            Blocks.AMETHYST_CLUSTER
        )

        private fun isAmethystStage(block: Block) = block in AMETHYST_STAGES

        fun getConnectedGemBlocks(level: BlockGetter, pos: BlockPos): List<Pair<BlockState, BlockPos>> {
            val connectedGems = mutableListOf<Pair<BlockState, BlockPos>>()
            val visited = mutableSetOf<BlockPos>()
            val queue: Queue<BlockPos> = LinkedList()

            visited.add(pos)
            queue.add(pos)
            connectedGems.add(level.getBlockState(pos) to pos)

            while (queue.isNotEmpty()) {
                val current = queue.poll()

                for (direction in Direction.entries) {
                    val neighbor = current.relative(direction)
                    if (visited.add(neighbor)) {
                        val state = level.getBlockState(neighbor)
                        if (state.`is`(CobblemonBlockTags.TYPE_GEM_BLOCKS)) {
                            connectedGems.add(state to neighbor)
                            queue.add(neighbor)
                        }
                    }
                }
            }
            return connectedGems
        }

        fun addClustersToBlock(state: BlockState, pos: BlockPos, level: LevelAccessor, random: RandomSource) {
            Direction.entries.forEach {
                if (random.nextFloat() < Cobblemon.config.typeGemGrowthChance) {
                    val faceState = level.getBlockState(pos.relative(it))
                    var newState = BLOCK_TO_CLUSTER[BuiltInRegistries.BLOCK.getKey(state.block)]?.defaultBlockState()
                        ?.setValue(DirectionalBlock.FACING, it)
                        ?: return

                    if (newState.hasProperty(GROWTH_TYPE)) {
                        newState = newState.setValue(GROWTH_TYPE, decideClusterGrowthType(level, pos))
                    } else if (getConnectedGemBlocks(level, pos).size > Cobblemon.config.typeGemMaxConnected) {
                        return@forEach
                    }

                    if (faceState.`is`(Blocks.AIR)) {
                        level.setBlock(pos.relative(it), newState, 3)
                    }
                }

            }
        }

        private fun decideClusterGrowthType(level: LevelAccessor, pos: BlockPos, random: RandomSource = RandomSource.create()): GrowthType {
            val growthTypes = if (getConnectedGemBlocks(level, pos).size > Cobblemon.config.typeGemMaxConnected) {
                listOf(GrowthType.DECORATION, GrowthType.STUNTED)
            } else {
                GrowthType.entries
            }
            val totalChance = growthTypes.sumOf { it.chance.toDouble() }
            var roll = random.nextDouble() * totalChance

            for (type in growthTypes) {
                roll -= type.chance.toDouble()
                if (roll <= 0.0) {
                    return type
                }
            }

            return GrowthType.DECORATION
        }
    }

    private fun getConnectedClusters(level: LevelAccessor, pos: BlockPos): List<Pair<BlockState, BlockPos>> {
        val gemBlocks = getConnectedGemBlocks(level, pos)
        val clusters = mutableListOf<Pair<BlockState, BlockPos>>()
        val visited = mutableSetOf<BlockPos>()

        for ((gemState, gemPos) in gemBlocks) {
            val expectedCluster = BLOCK_TO_CLUSTER[BuiltInRegistries.BLOCK.getKey(gemState.block)] ?: continue

            for (direction in Direction.entries) {
                val clusterPos = gemPos.relative(direction)
                if (!visited.add(clusterPos)) continue

                val clusterState = level.getBlockState(clusterPos)
                if (clusterState.block == expectedCluster && clusterState.hasProperty(GROWTH_TYPE)) {
                    clusters += clusterState to clusterPos
                }
            }
        }
        return clusters
    }

    override fun onRemove(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        newState: BlockState,
        movedByPiston: Boolean
    ) {
        getConnectedClusters(level, pos).forEach { // Stop growth of connected gems when core is removed
            level.setBlockAndUpdate(it.second, it.first.setValue(GROWTH_TYPE, GrowthType.DECORATION))
        }
        super.onRemove(state, level, pos, newState, movedByPiston)
    }

    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        // should we tick at all?
        if (random.nextFloat() >= Cobblemon.config.typeGemTickChance) {
            return
        }
        val gemCount = getConnectedGemBlocks(level, pos).size

        // if growth has stopped fully but min growth hasn't been reached, randomly set a stopped bud to GROWTH_TYPE full
        val clusters = getConnectedClusters(level, pos)
        val fullClusterCount = clusters.count { (clusterState, _) ->
            clusterState.getValue(GROWTH_TYPE) == GrowthType.FULL
        }

        if (fullClusterCount == 0) {
            if (gemCount < Cobblemon.config.typeGemMinGrowth && clusters.isNotEmpty()) {
                val randomCluster = clusters.random()
                level.setBlockAndUpdate(randomCluster.second, randomCluster.first.setValue(GROWTH_TYPE, GrowthType.FULL))
            }
        }


        expand(level, pos, random)
    }

    fun expand(level: LevelAccessor, pos: BlockPos, random: RandomSource, forceGrow: Boolean = false) {
        getConnectedGemBlocks(level, pos).forEach {
            val state = it.first
            val pos = it.second
            addClustersToBlock(state, pos, level, random)
            growClusters(pos, level, random, forceGrow)
        }
    }

    private fun growClusters(pos: BlockPos, level: LevelAccessor, random: RandomSource, forceGrow: Boolean) {
        Direction.entries.forEach { direction ->
            val relativePos = pos.relative(direction)
            val relativeState = level.getBlockState(relativePos)
            val matchesFace = relativeState.hasProperty(DirectionalBlock.FACING)
                    && relativeState.getValue(DirectionalBlock.FACING) == direction
            if (!(forceGrow || (matchesFace && random.nextFloat() < Cobblemon.config.typeGemGrowthChance))) {
                return@forEach
            }

            val block = relativeState.block
            if (block is TypeGemClusterBlock) {
                block.advanceGrowth(relativeState, level, relativePos, random)
            } else if (isAmethystStage(block)) {
                advanceAmethyst(relativeState, level, relativePos)
            }
        }
    }

    private fun advanceAmethyst(state: BlockState, level: LevelAccessor, pos: BlockPos) {
        val facing = state.getValue(DirectionalBlock.FACING)
        val supportState = level.getBlockState(pos.relative(facing.opposite))
        if (!supportState.`is`(CobblemonBlockTags.TYPE_GEM_BLOCKS) && supportState.block != CobblemonBlocks.TYPE_GEM_CORE) {
            return
        }

        if (state.block != Blocks.AMETHYST_CLUSTER) {
            val nextStage = AMETHYST_STAGES[AMETHYST_STAGES.indexOf(state.block) + 1]
            level.setBlock(pos, nextStage.defaultBlockState().setValue(DirectionalBlock.FACING, facing), 3)
            return
        }

        // Fully grown clusters mature into amethyst blocks unless boxed in, mirroring stunted type gems
        val boxedIn = Direction.entries.any { direction ->
            direction != facing.opposite
                    && level.getBlockState(pos.relative(direction)).`is`(CobblemonBlockTags.TYPE_GEM_BLOCKS)
        }
        if (!boxedIn) {
            level.setBlock(pos, Blocks.AMETHYST_BLOCK.defaultBlockState(), 3)
        }
    }

    private fun addInitialClusters(pos: BlockPos, level: ServerLevel, clusterType: TypeGemClusterBlock) {
        Direction.entries.forEach {
            val faceState = level.getBlockState(pos.relative(it))

            if (faceState.`is`(Blocks.AIR)) {
                level.setBlockAndUpdate(pos.relative(it), clusterType.defaultBlockState().setValue(
                    DirectionalBlock.FACING, it)
                    .setValue(GROWTH_TYPE, GrowthType.FULL)
                )
            }
        }
    }

    override fun isRandomlyTicking(state: BlockState): Boolean = true

    private fun attachDecorativeClusters(level: LevelAccessor, gemPos: BlockPos, random: RandomSource) {
        val openDirections = Direction.entries.filter { direction ->
            level.getBlockState(gemPos.relative(direction)).isAir
        }.toMutableList()

        if (openDirections.isEmpty()) {
            return
        }

        val gemState = level.getBlockState(gemPos)
        val clusterBlock = BLOCK_TO_CLUSTER[BuiltInRegistries.BLOCK.getKey(gemState.block)] ?: return

        val minClusters = maxOf(1, (openDirections.size * 0.75f).toInt())
        val clusterCount = random.nextInt(minClusters, openDirections.size + 1)

        repeat(clusterCount) {
            if (openDirections.isEmpty()) return@repeat

            val index = random.nextInt(openDirections.size)
            val direction = openDirections.removeAt(index)
            val clusterPos = gemPos.relative(direction)
            val stage = random.nextInt(0, 4)

            val clusterState = clusterBlock.defaultBlockState()
                .setValue(FACING, direction)
                .setValue(STAGE, stage)
                .setValue(GROWTH_TYPE, GrowthType.DECORATION)

            level.setBlock(clusterPos, clusterState, UPDATE_ALL)
        }
    }
}

