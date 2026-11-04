package com.cobblemon.mod.common.block

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.scheduling.afterOnServer
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.util.party
import com.cobblemon.mod.common.util.toVec3d
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.state.BlockState

/**
 * A block that can transform into a [PokemonEntity]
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
     * An [IntRange] representing the possible level of the spawned Pokemon.
     */
    fun levelRange(): IntRange

    /**
     * A [String] representing the [PokemonProperties] of the spawned Pokemon.
     * Do not include level or scale; Those are defined using [levelRange] and [scaleRange] respectively.
     */
    fun pokemonArgs(): String

    /**
     * The [BlockState] to replace the block with on interaction.
     * Defaults to [Blocks.AIR]
     */
    fun replacementBlock(): BlockState = Blocks.AIR.defaultBlockState()

    /**
     * Whether or not a battle should be initiated when the Pokemon spawns.
     * Defaults to true.
     * Does not affect players in creative mode.
     */
    fun shouldInitiateBattle(): Boolean = true

    /**
     * The [SoundEvent], if any, to play when the Pokemon spawns.
     * Defaults to null.
     */
    fun spawnSound(): SoundEvent? = null

    /**
     * An [IntRange] representing the possible scale of the spawned Pokemon.
     * Defaults to 1, with no variation.
     */
    fun scaleRange(): IntRange = 1..1

    /**
     * Spawn a Pokemon from this block.
     *
     * @param level The [Level] to spawn this Pokemon in.
     * @param pos The [BlockPos] to spawn this Pokemon at.
     * @param state The [BlockState] of the block at time of spawning.
     * @param player The [ServerPlayer] to initiate the battle against.
     */
    fun spawnPokemon(level: Level, pos: BlockPos, state: BlockState, player: ServerPlayer): InteractionResult {
        val properties = "${pokemonArgs()} lvl=${levelRange().random()} scale_modifier=${scaleRange().random()}"
        val pokemon = PokemonProperties.parse(properties)
        val entity = pokemon.createEntity(level)

        // The yaw based on the block's facing direction
        val yaw = facingToYaw[state.getValue(HorizontalDirectionalBlock.FACING)] ?: 0.0F

        entity.entityData.set(PokemonEntity.SPAWN_DIRECTION, yaw)
        val offsetDir = state.getValue(HorizontalDirectionalBlock.FACING)
        val vec = pos.toVec3d().add(offsetDir.stepX * 0.1 + 0.5, 0.0, offsetDir.stepZ * 0.1 + 0.5)
        entity.moveTo(vec.x, vec.y, vec.z, yaw, entity.xRot)
        level.addFreshEntity(entity)

        if (replacementBlock() == Blocks.AIR) {
            level.removeBlock(pos, false)
        } else {
            level.setBlockAndUpdate(pos, replacementBlock())
        }
        afterOnServer(seconds = 0.1F) {
            if (player !in player.level().players()) {
                return@afterOnServer
            }
            val party = player.party()
            if (!player.isCreative && shouldInitiateBattle()) {
                entity.forceBattle(player)
            } else {
                spawnSound()?.let { level.playSound(null, pos, it, SoundSource.NEUTRAL) }
            }
        }
        return InteractionResult.SUCCESS
    }

}