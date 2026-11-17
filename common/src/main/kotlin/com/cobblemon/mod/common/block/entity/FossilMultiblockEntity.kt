/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.entity

import com.cobblemon.mod.common.*
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.multiblock.MultiblockEntity
import com.cobblemon.mod.common.api.multiblock.MultiblockStructure
import com.cobblemon.mod.common.api.multiblock.builder.MultiblockStructureBuilder
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.cobblemon.mod.common.block.MonitorBlock
import com.cobblemon.mod.common.block.multiblock.FossilMultiblockStructure
import com.cobblemon.mod.common.client.sound.BlockEntitySoundTracker
import com.cobblemon.mod.common.client.sound.instances.CancellableSoundInstance
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.item.components.TMMoveComponent
import com.cobblemon.mod.common.item.interactive.TechnicalMachineItem
import com.cobblemon.mod.common.util.DataKeys
import com.cobblemon.mod.common.util.tmList
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.NbtUtils
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.Containers
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.LightningBolt
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Pose
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Explosion
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.level.block.MultifaceBlock
import net.minecraft.world.level.block.SculkVeinBlock
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.gameevent.GameEvent
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.*

open class FossilMultiblockEntity(
    pos: BlockPos,
    state: BlockState,
    multiblockBuilder: MultiblockStructureBuilder,
    type: BlockEntityType<*> = CobblemonBlockEntities.FOSSIL_MULTIBLOCK
) : MultiblockEntity(type, pos, state, multiblockBuilder) {
    private val musicDiscs = setOf(
        Items.MUSIC_DISC_13,
        Items.MUSIC_DISC_CAT,
        Items.MUSIC_DISC_BLOCKS,
        Items.MUSIC_DISC_CHIRP,
        Items.MUSIC_DISC_FAR,
        Items.MUSIC_DISC_MALL,
        Items.MUSIC_DISC_MELLOHI,
        Items.MUSIC_DISC_STAL,
        Items.MUSIC_DISC_STRAD,
        Items.MUSIC_DISC_WARD,
        Items.MUSIC_DISC_11,
        Items.MUSIC_DISC_WAIT,
        Items.MUSIC_DISC_OTHERSIDE,
        Items.MUSIC_DISC_5,
        Items.MUSIC_DISC_RELIC,
        Items.MUSIC_DISC_PRECIPICE,
        Items.MUSIC_DISC_CREATOR,
        Items.MUSIC_DISC_CREATOR_MUSIC_BOX,
        Items.MUSIC_DISC_PIGSTEP
    )

    override var masterBlockPos: BlockPos? = null
    private var diskStack: ItemStack = ItemStack.EMPTY
    var random = RandomSource.create()

    override var multiblockStructure: MultiblockStructure? = null
        set(structure) {
            field = structure
            if (structure != null) {
                masterBlockPos = structure.controllerBlockPos
            }
        }
        get() {
            if(masterBlockPos != null && masterBlockPos != blockPos) {
                val chunkPos = ChunkPos(masterBlockPos)
                if (level?.chunkSource?.hasChunk(chunkPos.x, chunkPos.z) == true) {
                    val entity: FossilMultiblockEntity? = level?.getBlockEntity(masterBlockPos) as? FossilMultiblockEntity?
                    field = entity?.multiblockStructure
                }
            }
            return field
        }

    override fun setRemoved() {
        super.setRemoved()
        if (this.multiblockStructure != null && level != null) {
            this.multiblockStructure!!.setRemoved(level!!)
        }

        if (level?.isClientSide == true) {
            BlockEntitySoundTracker.stop(blockPos, CobblemonSounds.MONITOR_LOADING.location)
            BlockEntitySoundTracker.stop(blockPos, CobblemonSounds.MONITOR_GLITCHING.location)
        }

        if (this.porygonProcess != PorygonProcessType.INACTIVE) {
            val itemToDrop = when (this.porygonProcess) {
                PorygonProcessType.UPGRADE -> CobblemonItems.UPGRADE
                PorygonProcessType.DUBIOUS -> CobblemonItems.DUBIOUS_DISC
                else -> null
            }

            if (itemToDrop != null) {
                Containers.dropItemStack(level, worldPosition.x.toDouble(), worldPosition.y.toDouble(), worldPosition.z.toDouble(), ItemStack(itemToDrop))
            }
        }
    }

    override fun loadAdditional(nbt: CompoundTag, registryLookup: HolderLookup.Provider) {
        val oldMultiblockStructure = this.multiblockStructure as? FossilMultiblockStructure
        multiblockStructure = if (nbt.contains(DataKeys.MULTIBLOCK_STORAGE)) {
            if (oldMultiblockStructure?.fossilState != null) {
                // Copy the fossilState's previous animation time to the new instance
                // Otherwise the fetus animation gets interrupted on every block update
                val animAge = oldMultiblockStructure.fossilState.peekAge() // If someone knows a better way to fetch the age, please do.
                val partialTicks = oldMultiblockStructure.fossilState.getPartialTicks()
                FossilMultiblockStructure.fromNbt(nbt.getCompound(DataKeys.MULTIBLOCK_STORAGE), registryLookup, animAge, partialTicks)
            } else {
                FossilMultiblockStructure.fromNbt(nbt.getCompound(DataKeys.MULTIBLOCK_STORAGE), registryLookup)
            }
        } else {
            null
        }
        masterBlockPos = if (nbt.contains(DataKeys.CONTROLLER_BLOCK)) {
            NbtUtils.readBlockPos(nbt, DataKeys.CONTROLLER_BLOCK).get()
        } else {
            null
        }
        diskStack = if (nbt.contains(DataKeys.MONITOR_DISK)) {
            ItemStack.parse(registryLookup, nbt.get(DataKeys.MONITOR_DISK)).orElse(ItemStack.EMPTY)
        } else {
            ItemStack.EMPTY
        }
        updateMonitorScreen()
    }

    override fun saveAdditional(nbt: CompoundTag, registryLookup: HolderLookup.Provider) {
        super.saveAdditional(nbt, registryLookup)
        if (!diskStack.isEmpty) {
            nbt.put(DataKeys.MONITOR_DISK, ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, diskStack).orThrow)
        }
    }

    fun handleUseItem(
        stack: ItemStack,
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hand: InteractionHand
    ): ItemInteractionResult {
        val handStack = player.getItemInHand(hand)
        if (porygonProcess != PorygonProcessType.INACTIVE) return ItemInteractionResult.FAIL
        if (!isValidDisk(handStack) && !isPorygonItem(handStack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        if (multiblockStructure != null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION

        if (level.isClientSide) {
            //Start Porygon process on Client Side for sounds
            if (isPorygonItem(handStack)) {
                startPorygonProcess(handStack.copyWithCount(1), level)
            }
            return ItemInteractionResult.SUCCESS
        }

        //Porygon Item interaction
        if (isPorygonItem(handStack)){
            val newItem = handStack.copyWithCount(1)

            val oldStack = diskStack
            if (!oldStack.isEmpty) {
                if (player is ServerPlayer) {
                    unlockTmForPlayer(player, oldStack)
                }
                ejectDiskStack(level, pos, state, oldStack)
            }

            diskStack = ItemStack.EMPTY

            level.playSound(
                null,
                blockPos,
                CobblemonSounds.MONITOR_INSERT,
                SoundSource.BLOCKS,
                1.0f,
                1.0f
            )

            if (!player.isCreative) {
                stack.shrink(1)
            }

            startPorygonProcess(newItem, level)

            return ItemInteractionResult.sidedSuccess(level.isClientSide)
        }

        val newDisk = handStack.copyWithCount(1)
        // In creative, prevent duplicate ejection spam when repeatedly inserting the same disk.
        if (player.isCreative && !diskStack.isEmpty && ItemStack.isSameItemSameComponents(diskStack, newDisk)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide)
        }

        val oldStack = diskStack
        if (!oldStack.isEmpty) {
            if (player is ServerPlayer) {
                unlockTmForPlayer(player, oldStack)
            }
            ejectDiskStack(level, pos, state, oldStack)
        }

        diskStack = newDisk
        if (!player.isCreative) {
            handStack.shrink(1)
        }

        if (player is ServerPlayer) {
            unlockTmForPlayer(player, diskStack)
        }

        updateMonitorScreen()
        markUpdated(level, pos, state)

        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }

    fun handleUseWithoutItem(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player
    ): InteractionResult {
        if (diskStack.isEmpty) return InteractionResult.PASS
        if (multiblockStructure != null) return InteractionResult.PASS

        if (player is ServerPlayer) {
            unlockTmForPlayer(player, diskStack)
        }
        ejectDiskStack(level, pos, state, diskStack)
        diskStack = ItemStack.EMPTY
        updateMonitorScreen()
        markUpdated(level, pos, state)

        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    fun dropDisk(level: Level, pos: BlockPos, state: BlockState) {
        if (diskStack.isEmpty) return
        ejectDiskStack(level, pos, state, diskStack)
        diskStack = ItemStack.EMPTY
    }

    private fun ejectDiskStack(level: Level, pos: BlockPos, state: BlockState, stack: ItemStack) {
        val facing = if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            state.getValue(HorizontalDirectionalBlock.FACING)
        } else {
            null
        }
        if (facing == null) {
            Containers.dropItemStack(level, pos.x + 0.5, pos.y + 0.5, pos.z + 0.5, stack)
            return
        }

        val ejectFacing = facing.opposite
        val x = pos.x + 0.5 + ejectFacing.stepX * 0.6
        val y = pos.y + 0.5
        val z = pos.z + 0.5 + ejectFacing.stepZ * 0.6
        val itemEntity = ItemEntity(level, x, y, z, stack)
        itemEntity.setDeltaMovement(ejectFacing.stepX * 0.15, 0.05, ejectFacing.stepZ * 0.15)
        level.addFreshEntity(itemEntity)
    }

    private fun isValidDisk(stack: ItemStack): Boolean {
        return stack.item is TechnicalMachineItem || musicDiscs.contains(stack.item)
    }

    private fun unlockTmForPlayer(player: ServerPlayer, stack: ItemStack) {
        if (stack.item !is TechnicalMachineItem) return
        val move = TMMoveComponent.getTMMove(stack) ?: return
        player.tmList().syncTMFromMove(move)
    }

    private fun updateMonitorScreen() {
        val level = level ?: return
        if (level.isClientSide) return
        if (multiblockStructure != null) return

        val state = blockState
        if (!state.hasProperty(MonitorBlock.SCREEN)) return
        val targetScreen = getDiskScreen()
        if (state.getValue(MonitorBlock.SCREEN) != targetScreen) {
            level.setBlockAndUpdate(blockPos, state.setValue(MonitorBlock.SCREEN, targetScreen))
        }
    }

    private fun getDiskScreen(): MonitorBlock.MonitorScreen {
        if (diskStack.isEmpty) return MonitorBlock.MonitorScreen.OFF
        if (musicDiscs.contains(diskStack.item)) return MonitorBlock.MonitorScreen.MUSIC
        val move = TMMoveComponent.getTMMove(diskStack) ?: return MonitorBlock.MonitorScreen.TM_NORMAL
        return when (move.elementalType) {
            ElementalTypes.FIRE -> MonitorBlock.MonitorScreen.TM_FIRE
            ElementalTypes.WATER -> MonitorBlock.MonitorScreen.TM_WATER
            ElementalTypes.GRASS -> MonitorBlock.MonitorScreen.TM_GRASS
            ElementalTypes.ELECTRIC -> MonitorBlock.MonitorScreen.TM_ELECTRIC
            ElementalTypes.ICE -> MonitorBlock.MonitorScreen.TM_ICE
            ElementalTypes.FIGHTING -> MonitorBlock.MonitorScreen.TM_FIGHTING
            ElementalTypes.POISON -> MonitorBlock.MonitorScreen.TM_POISON
            ElementalTypes.GROUND -> MonitorBlock.MonitorScreen.TM_GROUND
            ElementalTypes.FLYING -> MonitorBlock.MonitorScreen.TM_FLYING
            ElementalTypes.PSYCHIC -> MonitorBlock.MonitorScreen.TM_PSYCHIC
            ElementalTypes.BUG -> MonitorBlock.MonitorScreen.TM_BUG
            ElementalTypes.ROCK -> MonitorBlock.MonitorScreen.TM_ROCK
            ElementalTypes.GHOST -> MonitorBlock.MonitorScreen.TM_GHOST
            ElementalTypes.DRAGON -> MonitorBlock.MonitorScreen.TM_DRAGON
            ElementalTypes.DARK -> MonitorBlock.MonitorScreen.TM_DARK
            ElementalTypes.STEEL -> MonitorBlock.MonitorScreen.TM_STEEL
            ElementalTypes.FAIRY -> MonitorBlock.MonitorScreen.TM_FAIRY
            else -> MonitorBlock.MonitorScreen.TM_NORMAL
        }
    }

    private fun markUpdated(level: Level, pos: BlockPos, state: BlockState) {
        level.sendBlockUpdated(pos, state, state, 3)
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(state))
        setChanged()
    }

    private var porygonProcess: PorygonProcessType = PorygonProcessType.INACTIVE
    var porygonTicks = 0
    private var PORYGON_TIME = 90

    enum class PorygonProcessType {
        UPGRADE,
        DUBIOUS,
        INACTIVE
    }

    private fun isPorygonItem(stack: ItemStack): Boolean {
        return stack.item == CobblemonItems.UPGRADE || stack.item == CobblemonItems.DUBIOUS_DISC
    }

    fun startPorygonProcess(stack: ItemStack, world: Level) {
        porygonTicks = 0

        porygonProcess = when (stack.item) {
            CobblemonItems.DUBIOUS_DISC -> PorygonProcessType.DUBIOUS
            CobblemonItems.UPGRADE -> PorygonProcessType.UPGRADE
            else -> PorygonProcessType.INACTIVE
        }

        if (world.isClientSide) {

            val soundEvent = when (porygonProcess) {
                PorygonProcessType.DUBIOUS -> CobblemonSounds.MONITOR_GLITCHING
                PorygonProcessType.UPGRADE -> CobblemonSounds.MONITOR_LOADING
                else -> null
            }

            if (soundEvent != null) {
                val sound = CancellableSoundInstance(
                    soundEvent,
                    blockPos,
                    repeat = true,
                    volume = 0.6f,
                    pitch = 1.0f
                )

                BlockEntitySoundTracker.play(blockPos, sound)
            }
        }

        setChanged()
    }

    fun updatePorygonScreen(world: Level) {
        val state = blockState
        if (!state.hasProperty(MonitorBlock.SCREEN)) return

        val screenID = when {
            porygonTicks >= PORYGON_TIME -> MonitorBlock.MonitorScreen.OFF
            porygonProcess == PorygonProcessType.DUBIOUS -> MonitorBlock.MonitorScreen.PORYGON_GLITCHING
            else -> MonitorBlock.MonitorScreen.PORYGON_GRID
        }

        world.setBlockAndUpdate(blockPos, state.setValue(MonitorBlock.SCREEN, screenID))
    }

    fun completePorygonProcess (world: Level) {
        //Store value and set process to Inactive to prevent odd block states
        var oldProcess = porygonProcess
        porygonProcess = PorygonProcessType.INACTIVE

        porygonTicks = 0

        if (level?.isClientSide == true) {
            BlockEntitySoundTracker.stop(blockPos, CobblemonSounds.MONITOR_LOADING.location)
            BlockEntitySoundTracker.stop(blockPos, CobblemonSounds.MONITOR_GLITCHING.location)
        }

        if (world is ServerLevel) {
            if (oldProcess == PorygonProcessType.UPGRADE){
                val facing = blockState.getValue(HorizontalDirectionalBlock.FACING).opposite
                val offset = facing.normal

                val particleX = blockPos.x + 0.5 + offset.x * 0.6
                val particleY = blockPos.y + 0.7
                val particleZ = blockPos.z + 0.5 + offset.z * 0.6

                world.sendParticles(
                    ParticleTypes.LARGE_SMOKE,
                    particleX, particleY, particleZ,
                    10,
                    0.2, 0.2, 0.2,
                    0.05
                )

                world.playSound(
                    null,
                    blockPos,
                    CobblemonSounds.MONITOR_BREAK,
                    SoundSource.BLOCKS,
                    1.0F,
                    1.0F
                )

                world.setBlockAndUpdate(
                    blockPos,
                    CobblemonBlocks.DAMAGED_MONITOR
                        .defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, blockState.getValue(HorizontalDirectionalBlock.FACING))
                )
            }

            else if (oldProcess == PorygonProcessType.DUBIOUS) {
                world.removeBlock(blockPos, false)

                world.sendParticles(
                    ParticleTypes.EXPLOSION,
                    blockPos.x + 0.5, blockPos.y + 0.5, blockPos.z + 0.5,
                    3,
                    0.0, 0.0, 0.0,
                    0.00
                )
                world.sendParticles(
                    ParticleTypes.SMOKE,
                    blockPos.x + 0.5, blockPos.y + 0.5, blockPos.z + 0.5,
                    25,
                    0.5, 0.5, 0.5,
                    0.02
                )

                world.playSound(null, blockPos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0F, 1.0F)

                //Drop Iron
                val count = random.nextInt(3) + 1
                val stack = ItemStack(Items.IRON_INGOT, count)
                Containers.dropItemStack(world, blockPos.x.toDouble() + 0.5, blockPos.y.toDouble() + 0.5, blockPos.z.toDouble() + 0.5, stack)

                val radius = 3

                // Sculk spread
                val visited = mutableSetOf<BlockPos>()
                val queue: Queue<Pair<BlockPos, Int>> = LinkedList<Pair<BlockPos, Int>>()

                queue.add(blockPos to 0)
                visited.add(blockPos)

                while (queue.isNotEmpty()) {
                    val (currentPos, distance) = queue.poll()
                    if (distance >= radius) continue

                    for (direction in Direction.Plane.HORIZONTAL) {
                        val horizontalNeighbor = currentPos.relative(direction)

                        val possiblePositions = listOf(
                            horizontalNeighbor.above(),
                            horizontalNeighbor,
                            horizontalNeighbor.below()
                        )

                        for (targetPos in possiblePositions) {
                            if (visited.contains(targetPos)) continue

                            val targetState = world.getBlockState(targetPos)


                            if (targetState.canBeReplaced() || targetState.`is`(Blocks.SCULK_VEIN)) {

                                var currentState = world.getBlockState(targetPos)
                                var placedAnyFace = false

                                // Check for surfaces to place on (include walls)
                                for (surfaceDir in Direction.entries) {
                                    val supportPos = targetPos.relative(surfaceDir)
                                    val supportState = world.getBlockState(supportPos)

                                    if (supportState.isFaceSturdy(world, supportPos, surfaceDir.getOpposite())) {
                                        val prop = MultifaceBlock.getFaceProperty(surfaceDir)

                                        if (!currentState.`is`(Blocks.SCULK_VEIN)) {
                                            currentState = Blocks.SCULK_VEIN.defaultBlockState()
                                        }

                                        currentState = currentState.setValue(prop, true)
                                        placedAnyFace = true
                                    }
                                }

                                if (placedAnyFace) {
                                    world.setBlock(targetPos, currentState, 3)
                                    visited.add(targetPos)
                                    queue.add(targetPos to distance + 1)
                                    break
                                }
                            }
                        }
                    }
                }

                // Nearby Entity Damage
                val entities = world.getEntities(
                    null,
                    AABB(
                        blockPos.x.toDouble() - radius, blockPos.y.toDouble() - radius, blockPos.z.toDouble() - radius,
                        blockPos.x.toDouble() + radius, blockPos.y.toDouble() + radius, blockPos.z.toDouble() + radius
                    )
                )

                for (entity in entities) {
                    if (entity is LivingEntity) {
                        val damage = if (random.nextBoolean()) 2.0f else 4.0f // 1–2 hearts
                        entity.hurt(world.damageSources().generic(), damage)
                    }
                }
            }

            spawnPorygon(world, oldProcess)
        }

        setChanged()
    }

    fun spawnPorygon(world: Level, porygonType: PorygonProcessType){
        var pkmnLevel = 20
        val species = when (porygonType){
            PorygonProcessType.UPGRADE -> {
                if (random.nextFloat() < 0.2f) {
                    pkmnLevel = 25
                    "porygon2"
                }
                else {
                    "porygon"
                }
            }

            PorygonProcessType.DUBIOUS -> {
                if (random.nextFloat() < 0.5f) {
                    pkmnLevel = 35
                    "porygon-z"
                }
                else {
                    null
                }
            }

            else -> null
        }

        if (species == null) {return}

        val config = Cobblemon.config
        val isAlpha = random.nextInt(config.monitorAlphaRate) == 0
        val isShiny = random.nextInt(config.monitorShinyRate) == 0

        spawnPokemon(world, species, isAlpha, isShiny, pkmnLevel)
    }

    fun tickPorygon(world: Level) {
        if (porygonProcess == PorygonProcessType.INACTIVE) return

        porygonTicks++

        updatePorygonScreen(world)

        if (porygonTicks >= PORYGON_TIME) {
            completePorygonProcess(world)
        }
    }

    companion object {
        val TICKER = BlockEntityTicker<FossilMultiblockEntity> { level, _, _, blockEntity ->
            val serverLevel = level as? ServerLevel ?: return@BlockEntityTicker

            if (blockEntity.checkLightning(serverLevel)) return@BlockEntityTicker
            if (blockEntity.multiblockStructure != null) return@BlockEntityTicker
            if (blockEntity.porygonProcess == PorygonProcessType.INACTIVE) return@BlockEntityTicker

            blockEntity.tickPorygon(serverLevel)
        }
    }

    private fun spawnPokemon(world: Level, species: String, isAlpha: Boolean, isShiny: Boolean, pkmnLevel: Int) {
        if (world !is ServerLevel) return

        val properties = "${species} lvl=${pkmnLevel} alpha=${isAlpha} shiny=${isShiny}"
        val pokemon = PokemonProperties.parse(properties)
        val entity = pokemon.createEntity(world)

        val facing = blockState.getValue(HorizontalDirectionalBlock.FACING)
        val spawnDirection = facing.opposite

        val spawnPos = findSafeSpawnPos(world, entity, blockPos, spawnDirection) ?: return

        entity.moveTo(
            spawnPos.x + 0.5,
            spawnPos.y.toDouble(),
            spawnPos.z +0.5
        )

        world.addFreshEntity(entity)
    }

    fun findSafeSpawnPos(world: ServerLevel, entity: PokemonEntity, origin: BlockPos, facing: Direction): BlockPos? {

        val candidates = mutableListOf<BlockPos>()

        val forward = facing.normal
        val right = facing.clockWise.normal

        for (forwardDist in 1..2) {
            for (sideOffset in -forwardDist..forwardDist) {

                val pos = origin
                    .offset(forward.x * forwardDist, 0, forward.z * forwardDist)
                    .offset(right.x * sideOffset, 0, right.z * sideOffset)

                candidates.add(pos)
            }
        }

        val sortedCandidates = candidates.sortedBy {
            val dx = (it.x - origin.x).toDouble()
            val dy = (it.y - origin.y).toDouble()
            val dz = (it.z - origin.z).toDouble()
            dx * dx + dy * dy + dz * dz
        }

        // Small vertical flexibility, but centered around same Y
        val yOffsets = listOf(0, 1, -1, 2, -2)

        for (pos in sortedCandidates) {
            for (yOffset in yOffsets) {

                val checkPos = pos.offset(0, yOffset, 0)

                val box = entity.getDimensions(Pose.STANDING)
                    .makeBoundingBox(
                        Vec3(
                            checkPos.x + 0.5,
                            checkPos.y.toDouble(),
                            checkPos.z + 0.5
                        )
                    )

                if (!world.collidesWithSuffocatingBlock(entity, box)) {
                    return checkPos
                }
            }
        }

        //Fallback: If no safe location is found, just spawn it directly in front of the monitor
        return origin.relative(facing)
    }

    private var lastLightningBolt: UUID? = null

    fun checkLightning(level: ServerLevel): Boolean {
        if (this.multiblockStructure != null) return false
        val bolt = level.getEntitiesOfClass(
            LightningBolt::class.java,
            AABB.ofSize(blockPos.center, 1.0, 4.0, 1.0)
        ).firstOrNull {
            (it.blockPosition() == blockPos || it.blockPosition().below() == blockPos) &&
                    it.uuid != lastLightningBolt
        } ?: return false

        lastLightningBolt = bolt.uuid

        level.setBlockAndUpdate(
            blockPos,
            CobblemonBlocks.ROTOM_MONITOR.defaultBlockState()
                .setValue(
                    HorizontalDirectionalBlock.FACING,
                    level.getBlockState(blockPos).getValue(HorizontalDirectionalBlock.FACING)
                )
        )
        return true
    }

}
