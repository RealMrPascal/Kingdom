/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.scheduling.afterOnServer
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.math.FloatRange
import com.cobblemon.mod.common.util.party
import com.cobblemon.mod.common.util.toVec3d
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3

/**
 * A block that can transform into a [PokemonEntity].
 * Call [spawnPokemon] to spawn.
 *
 * @author whatsy
 */
interface PokemonDisguiseBlock {

    private val facingToYaw: HashMap<Direction, Float>
        get() = hashMapOf(
            Direction.NORTH to -179.0F,
            Direction.WEST to 90.0F,
            Direction.SOUTH to 0.0F,
            Direction.EAST to -90.0F
        )

    /**
     * An [IntRange] representing the possible level of the spawned Pokémon.
     */
    val levelRange: IntRange

    /**
     * A [String] representing the [PokemonProperties] of the spawned Pokémon.
     * Do not include level, scale, shiny, or alpha;
     * Those are defined using [levelRange], [scaleRange], [shinyRate] and [alphaRate] respectively.
     */
    val pokemonArgs: String

    /**
     * The chance of the spawned Pokémon being a shiny.
     * Leave null if impossible.
     * Defaults to [Cobblemon.config.shinyRate]
     */
    val shinyRate: Float?
        get() = Cobblemon.config.shinyRate

    /**
     * The chance of the spawned Pokémon being an Alpha.
     * Leave null if impossible.
     * Defaults to null
     */
    val alphaRate: Float?
        get() = null

    /**
     * The [BlockState] to replace the block with on interaction.
     * Defaults to [Blocks.AIR]
     * Leave null to leave the block unaltered.
     *
     * @param originalState The [BlockState] of the block being interacted with. Use to transfer properties to a new block.
     */
    fun getReplacementBlock(originalState: BlockState): BlockState? = Blocks.AIR.defaultBlockState()

    /**
     * Whether or not a battle should be initiated when the Pokémon spawns.
     * Defaults to true.
     * Does not affect players in creative mode.
     */
    val shouldInitiateBattle: Boolean
        get() = true

    /**
     * The [SoundEvent], if any, to play when the Pokémon spawns.
     * Defaults to null.
     */
    val spawnSound: SoundEvent?
        get() = null

    /**
     * A [FloatRange] representing the possible scale of the spawned Pokémon.
     * Defaults to config values.
     */
    val scaleRange: FloatRange
        get() = FloatRange(Cobblemon.config.pokemonIntrinsicSizeMin, Cobblemon.config.pokemonIntrinsicSizeMax)

    /**
     * Defines a [Vec3] offset for where the Pokémon will spawn.
     * Defaults to 0, 0, 0
     */
    val offset: Vec3
        get() = Vec3(0.0, 0.0, 0.0)

    /**
     * Returns the direction the Pokémon should be facing upon spawning.
     * Defaults to the
     */
    fun getPokemonFacing(state: BlockState): Direction

    /**
     * Spawn a Pokémon from this block.
     *
     * @param level The [Level] to spawn this Pokémon in.
     * @param pos The [BlockPos] to spawn this Pokémon at.
     * @param state The [BlockState] of the block at time of spawning.
     * @param player The [ServerPlayer] to initiate the battle against.
     */
    fun spawnPokemon(level: Level, pos: BlockPos, state: BlockState, player: ServerPlayer): InteractionResult {
        val random = RandomSource.create()
        val isShiny = shinyRate?.let { random.nextInt(it.toInt()) == 0 } ?: false
        val isAlpha = alphaRate?.let { random.nextInt(it.toInt()) == 0 } ?: false
        val properties = "$pokemonArgs lvl=${levelRange.random()} scale_modifier=${scaleRange.random()} alpha=${isAlpha} shiny=${isShiny}"
        val pokemon = PokemonProperties.parse(properties)
        val entity = pokemon.createEntity(level)

        // The yaw based on the block's facing direction
        val yaw = facingToYaw[getPokemonFacing(state)] ?: 0.0F

        entity.entityData.set(PokemonEntity.SPAWN_DIRECTION, yaw)
        val offsetDir = state.getValue(HorizontalDirectionalBlock.FACING)
        val vec = pos.toVec3d()
            .add(offsetDir.stepX * 0.1 + 0.5, 0.0, offsetDir.stepZ * 0.1 + 0.5)
            .add(offset)
        entity.moveTo(vec.x, vec.y, vec.z, yaw, entity.xRot)
        entity.yBodyRot = yaw
        entity.yBodyRotO = yaw
        entity.yHeadRot = yaw
        entity.yHeadRotO = yaw
        level.addFreshEntity(entity)

        if (getReplacementBlock(state) == Blocks.AIR) {
            level.removeBlock(pos, false)
        } else {
            getReplacementBlock(state)?.let {
                level.setBlockAndUpdate(pos, it)
            }
        }
        afterOnServer(seconds = 0.1F) {
            if (player !in player.level().players()) {
                return@afterOnServer
            }
            if (!player.isCreative && shouldInitiateBattle) {
                entity.forceBattle(player)
            } else {
                spawnSound?.let { level.playSound(null, pos, it, SoundSource.NEUTRAL) }
            }
        }
        return InteractionResult.SUCCESS
    }
}