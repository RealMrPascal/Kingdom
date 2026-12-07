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
    fun getLevelRange(state: BlockState): IntRange

    /**
     * A [String] representing the [PokemonProperties] of the spawned Pokémon.
     * Do not include level, scale, shiny, or alpha;
     * Those are defined using [getLevelRange], [scaleRange], [getShinyRate] and [getAlphaRate] respectively.
     */
    fun getPokemonArgs(state: BlockState): String

    /**
     * The chance of the spawned Pokémon being a shiny.
     * Leave null if impossible.
     * Defaults to [com.cobblemon.mod.common.config.CobblemonConfig.shinyRate]
     */
    fun getShinyRate(state: BlockState): Float? = Cobblemon.config.shinyRate

    /**
     * The chance of the spawned Pokémon being an Alpha.
     * Leave null if impossible.
     * Defaults to null
     */
    fun getAlphaRate(state: BlockState): Float? = null

    /**
     * The [BlockState] to replace the block with on interaction.
     * Defaults to [Blocks.AIR]
     * Leave null to leave the block unaltered.
     *
     * @param originalState The [BlockState] of the block being interacted with. Use to transfer properties to a new block.
     */
    fun getReplacementBlock(originalState: BlockState): BlockState? = Blocks.AIR.defaultBlockState()

    /**
     * Whether a battle should be initiated when the Pokémon spawns.
     * Defaults to true unless player is in creative mode.
     */
    fun shouldInitiateBattle(state: BlockState, player: ServerPlayer): Boolean = !player.isCreative

    /**
     * The [SoundEvent], if any, to play when the Pokémon spawns.
     * Defaults to null.
     */
    fun getSpawnSound(state: BlockState): SoundEvent? = null

    /**
     * A [FloatRange] representing the possible scale of the spawned Pokémon.
     * Defaults to config values.
     */
    fun getScaleRange(state: BlockState): FloatRange = FloatRange(Cobblemon.config.pokemonIntrinsicSizeMin, Cobblemon.config.pokemonIntrinsicSizeMax)

    /**
     * Returns a [Vec3] offset for where the Pokémon will spawn.
     * Defaults to 0, 0, 0
     */
    fun getOffset(state: BlockState): Vec3 = Vec3(0.0, 0.0, 0.0)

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
        val isShiny = getShinyRate(state)?.let { random.nextInt(it.toInt()) == 0 } ?: false
        val isAlpha = getAlphaRate(state)?.let { random.nextInt(it.toInt()) == 0 } ?: false
        val properties = "${getPokemonArgs(state)} lvl=${getLevelRange(state).random()} scale_modifier=${getScaleRange(state).random()} alpha=${isAlpha} shiny=${isShiny}"
        val pokemon = PokemonProperties.parse(properties)
        val entity = pokemon.createEntity(level)

        // The yaw based on the block's facing direction
        val yaw = facingToYaw[getPokemonFacing(state)] ?: 0.0F

        entity.entityData.set(PokemonEntity.SPAWN_DIRECTION, yaw)
        val offsetDir = state.getValue(HorizontalDirectionalBlock.FACING)
        val vec = pos.toVec3d()
            .add(offsetDir.stepX * 0.1 + 0.5, 0.0, offsetDir.stepZ * 0.1 + 0.5)
            .add(getOffset(state))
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
            if (shouldInitiateBattle(state, player)) {
                entity.forceBattle(player)
            }
            getSpawnSound(state)?.let { level.playSound(null, pos, it, SoundSource.NEUTRAL) }
        }
        return InteractionResult.SUCCESS
    }
}