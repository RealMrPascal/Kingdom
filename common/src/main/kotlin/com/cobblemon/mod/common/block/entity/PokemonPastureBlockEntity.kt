/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.block.entity

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonBlockEntities
import com.cobblemon.mod.common.CobblemonBlocks
import com.cobblemon.mod.common.CobblemonNetwork.sendPacket
import com.cobblemon.mod.common.advancement.CobblemonCriteria
import com.cobblemon.mod.common.api.pasture.PastureLinkManager
import com.cobblemon.mod.common.api.pasture.PastureRange
import com.cobblemon.mod.common.api.scheduling.afterOnServer
import com.cobblemon.mod.common.api.text.italicise
import com.cobblemon.mod.common.api.text.red
import com.cobblemon.mod.common.block.PastureBlock
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonBehaviourFlag
import com.cobblemon.mod.common.net.messages.client.effect.SpawnSnowstormEntityParticlePacket
import com.cobblemon.mod.common.net.messages.client.pasture.ClosePasturePacket
import com.cobblemon.mod.common.net.messages.client.pasture.OpenPasturePacket
import com.cobblemon.mod.common.net.messages.client.pasture.PokemonPasturedPacket
import com.cobblemon.mod.common.net.messages.client.pasture.UpdatePastureRecoveryPacket
import com.cobblemon.mod.common.net.messages.client.pasture.UpdatePastureConflictFlagPacket
import com.cobblemon.mod.common.net.serverhandling.storage.SendOutPokemonHandler
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.DataKeys
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import com.cobblemon.mod.common.util.server
import com.cobblemon.mod.common.util.toVec3d
import java.util.*
import kotlin.math.ceil
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.Vec3i
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.FluidTags
import net.minecraft.world.entity.Pose
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.HorizontalDirectionalBlock
import net.minecraft.world.entity.ai.memory.MemoryModuleType
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.entity.EntityTypeTest
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

class PokemonPastureBlockEntity(pos: BlockPos, state: BlockState) :
    BlockEntity(CobblemonBlockEntities.PASTURE, pos, state) {
    open class Tethering(
        var minRoamPos: BlockPos,
        var maxRoamPos: BlockPos,
        val playerId: UUID,
        val playerName: String,
        val tetheringId: UUID,
        val pokemonId: UUID,
        val pcId: UUID,
        var entityId: Int,
        val pasturePos: BlockPos,
        var entityUuid: UUID? = null,
        var lastEntityPos: BlockPos? = null,
        var respawnAt: Long = 0L,
        var healingAfterFaint: Boolean = false,
        var conflictEnabled: Boolean? = null
    ) {
        fun getPokemon(): Pokemon? {
            val srv = server() ?: return null
            val pc = Cobblemon.storage.getPC(pcId, srv.registryAccess())
            return pc[pokemonId]
        }
        val box get() = AABB(minRoamPos.toVec3d(), maxRoamPos.toVec3d())
        fun canRoamTo(x: Double, z: Double) = x >= minRoamPos.x && x < maxRoamPos.x && z >= minRoamPos.z && z < maxRoamPos.z
        open fun canRoamTo(pos: BlockPos) = canRoamTo(pos.x + 0.5, pos.z + 0.5)

        internal fun beginRecovery(now: Long, fainted: Boolean) {
            if (fainted && !healingAfterFaint) {
                healingAfterFaint = true
                respawnAt = now + FAINT_COOLDOWN
            } else if (respawnAt == 0L) {
                respawnAt = now + MISSING_ENTITY_COOLDOWN
            }
        }

        fun toDTO(player: ServerPlayer): OpenPasturePacket.PasturePokemonDataDTO? {
            val pokemon = getPokemon() ?: return null
            val entity = pokemon.entity

            val behaviourFlags = (entity?.getActiveBehaviourFlags() ?: emptySet()).toMutableSet()
            when (conflictEnabled) {
                true -> behaviourFlags.add(PokemonBehaviourFlag.PASTURE_CONFLICT)
                false -> behaviourFlags.remove(PokemonBehaviourFlag.PASTURE_CONFLICT)
                null -> Unit
            }

            return OpenPasturePacket.PasturePokemonDataDTO(
                pokemonId = pokemonId,
                playerId = playerId,
                displayName = if (playerId == player.uuid) pokemon.getDisplayName() else pokemon.getDisplayName().italicise(),
                ownerName = if (playerId == player.uuid) null else playerName,
                species = pokemon.species.resourceIdentifier,
                aspects = pokemon.aspects,
                heldItem = pokemon.heldItem(),
                level = pokemon.level,
                entityKnown = (entity?.tethering?.tetheringId == tetheringId),
                behaviourFlags = behaviourFlags,
                healingAfterFaint = healingAfterFaint,
                respawnAt = respawnAt
            )
        }
    }

    companion object {
        private const val FAINT_COOLDOWN = 24000L
        private const val MISSING_ENTITY_COOLDOWN = 200L
        internal val TICKER = BlockEntityTicker<PokemonPastureBlockEntity> { world, _, _, blockEntity ->
            if (world.isClientSide) return@BlockEntityTicker
            blockEntity.ticksUntilCheck--
            if (blockEntity.ticksUntilCheck <= 0) {
                blockEntity.checkPokemon()
            }

            // for every tethered Pokémon, tick metabolism and interaction cooldown if fullness or cooldown is above 0
            val tetheredPokemonList = blockEntity.tetheredPokemon.filter { it.getPokemon() != null }
            for (tetheredPokemon in tetheredPokemonList) {
                val pokemon = tetheredPokemon.getPokemon()!!
                if (pokemon.currentFullness > 0) {
                    pokemon.tickMetabolism(1)
                }
                if (pokemon.interactionCooldowns.any()) {
                    pokemon.tickInteractionCooldown(1)
                }
            }
            blockEntity.togglePastureOn(blockEntity.getInRangeViewerCount(world, blockEntity.blockPos) > 0)
        }
    }

    var ticksUntilCheck = Cobblemon.config.pastureBlockUpdateTicks
    val tetheredPokemon = mutableListOf<Tethering>()
    var minRoamPos: BlockPos
    var maxRoamPos: BlockPos
    var ownerId: UUID? = null
    var ownerName: String = ""

    init {
        val radius = Cobblemon.config.pastureMaxWanderDistance
        minRoamPos = pos.subtract(Vec3i(radius, radius, radius))
        maxRoamPos = pos.offset(Vec3i(radius, radius, radius))
    }

    fun getMaxTethered() = Cobblemon.config.defaultPasturedPokemonLimit

    fun getRange() = PastureRange.fromBounds(blockPos, minRoamPos, maxRoamPos)

    fun setRange(range: PastureRange) {
        minRoamPos = range.minPos(blockPos).atY(minRoamPos.y)
        maxRoamPos = range.maxPos(blockPos).atY(maxRoamPos.y)
        tetheredPokemon.forEach { tethering ->
            tethering.minRoamPos = minRoamPos
            tethering.maxRoamPos = maxRoamPos
            tethering.getPokemon()?.entity?.let { entity ->
                if (entity.tethering?.tetheringId == tethering.tetheringId) {
                    entity.tethering = tethering
                    entity.navigation.stop()
                    entity.brain.eraseMemory(MemoryModuleType.WALK_TARGET)
                    entity.checkPastureTether()
                }
            }
        }
        setChanged()
    }

    fun canAddPokemon(player: ServerPlayer, pokemon: Pokemon, maxPerPlayer: Int): Boolean {
        val forThisPlayer = tetheredPokemon.count { it.playerId == player.uuid }
        // Shouldn't be possible, client should've prevented it
        if (forThisPlayer >= maxPerPlayer || tetheredPokemon.size >= getMaxTethered() || pokemon.isFainted()) {
            return false
        }
        val radius = Cobblemon.config.pastureMaxWanderDistance.toDouble()
        val bottom = blockPos.toVec3d().multiply(1.0, 0.0, 1.0)

        val pokemonWithinPastureWander = player.level()
            .getEntitiesOfClass(PokemonEntity::class.java, AABB.ofSize(bottom, radius, 99999.0, radius)) { true }
            .count()
        val chunkDiameter = (radius / 16) * 2 // Diameter
        if (pokemonWithinPastureWander >= Cobblemon.config.pastureMaxPerChunk * chunkDiameter * chunkDiameter) {
            player.sendPacket(ClosePasturePacket())
            player.sendSystemMessage(lang("pasture.too_many_nearby").red(), true)
            return false
        }

        return true
    }


    fun tether(player: ServerPlayer, pokemon: Pokemon, directionToBehind: Direction): Boolean {
        val tethering = Tethering(
            minRoamPos, maxRoamPos, player.uuid, player.gameProfile.name, UUID.randomUUID(),
            pokemon.uuid, Cobblemon.storage.getPC(player).uuid, -1, blockPos
        )
        if (!spawnPokemon(pokemon, tethering, directionToBehind)) return false
        pokemon.tetheringId = tethering.tetheringId
        pokemon.onChange()
        tetheredPokemon.add(tethering)
        tethering.toDTO(player)?.let { player.sendPacket(PokemonPasturedPacket(it)) }
        setChanged()
        CobblemonCriteria.PASTURE_USE.trigger(player, pokemon)
        return true
    }

    private fun spawnPokemon(pokemon: Pokemon, tethering: Tethering, directionToBehind: Direction): Boolean {
        val world = level ?: return false
        val entity = PokemonEntity(world, pokemon = pokemon)
        entity.refreshDimensions()
        val position = findSpawnPosition(entity, tethering.lastEntityPos, directionToBehind) ?: return false
        entity.setPos(position)
        entity.beamMode = 2
        entity.tethering = tethering
        entity.setBehaviourFlag(PokemonBehaviourFlag.PASTURE_CONFLICT, tethering.conflictEnabled == true)
        if (!world.addFreshEntity(entity)) return false
        if (tethering.conflictEnabled == true) entity.remakeBrain()
        tethering.entityId = entity.id
        tethering.entityUuid = entity.uuid
        tethering.lastEntityPos = entity.blockPosition()
        tethering.respawnAt = 0L
        syncRecovery(tethering)
        afterOnServer(seconds = 0.5F) {
            if (!entity.isRemoved && entity.pokemon.shiny) {
                SpawnSnowstormEntityParticlePacket(cobblemonResource("shiny_ring"), entity.id, listOf("shiny_particles", "middle"))
                    .sendToPlayersAround(entity.x, entity.y, entity.z, 64.0, entity.level().dimension())
            }
            entity.after(seconds = SendOutPokemonHandler.SEND_OUT_DURATION) {
                entity.beamMode = 0
            }
        }
        return true
    }

    fun findSpawnPosition(entity: PokemonEntity, preferred: BlockPos? = null, direction: Direction = blockState.getValue(HorizontalDirectionalBlock.FACING)): Vec3? {
        val world = level ?: return null
        val dimensions = entity.getDimensions(Pose.STANDING)
        val idealPlace = preferred ?: blockPos.offset(direction.normal.multiply(ceil(dimensions.width / 2.0).toInt() + 1))
        for (candidate in getRange().nearbyBlocks(blockPos, idealPlace, dimensions.width.toDouble())) {
            if (!world.hasChunkAt(candidate)) continue
            val box = dimensions.makeBoundingBox(candidate.center.subtract(0.0, 0.5, 0.0))
            val fixedPosition = makeSuitableY(world, candidate, entity, box) ?: continue
            val position = fixedPosition.center.subtract(0.0, 0.5, 0.0)
            val spawnBox = dimensions.makeBoundingBox(position)
            if (world.noCollision(entity, spawnBox) &&
                world.getEntitiesOfClass(PokemonEntity::class.java, spawnBox) { it != entity }.isEmpty()) {
                return position
            }
        }
        return null
    }

    private fun togglePastureOn(on: Boolean) {
        val pastureBlock = blockState.block as PastureBlock

        val level = level
        if (level != null && !level.isClientSide) {
            val world = level
            val posBottom = pastureBlock.getBasePosition(blockState, blockPos)
            val stateBottom = world.getBlockState(posBottom)

            val posTop = pastureBlock.getPositionOfOtherPart(stateBottom, posBottom)
            val stateTop = world.getBlockState(posTop)

            try {
                if (stateBottom.getValue(PastureBlock.ON) != on) {
                    world.setBlockAndUpdate(posTop, stateTop.setValue(PastureBlock.ON, on))
                    world.setBlockAndUpdate(posBottom, stateBottom.setValue(PastureBlock.ON, on))
                }
            } catch (exception: IllegalArgumentException) {
                if (world.getBlockState(blockPos.above()).block is PastureBlock) {
                    world.setBlockAndUpdate(blockPos.above(), Blocks.AIR.defaultBlockState())
                } else {
                    world.setBlockAndUpdate(blockPos.below(), Blocks.AIR.defaultBlockState())
                }
                world.setBlockAndUpdate(blockPos, Blocks.AIR.defaultBlockState())
                world.addFreshEntity(
                    ItemEntity(
                        world, blockPos.x + 0.5, blockPos.y + 1.0, blockPos.z + 0.5,
                        ItemStack(CobblemonBlocks.PASTURE)
                    )
                )
            }
        }
    }

    fun isSafeFloor(world: Level, pos: BlockPos, entity: PokemonEntity): Boolean {
        val state = world.getBlockState(pos)
        return if (state.isAir) {
            false
        } else if (state.entityCanStandOn(world, pos, entity) || state.entityCanStandOnFace(
                world,
                pos,
                entity,
                Direction.DOWN
            )
        ) {
            true
        } else if ((entity.behaviour.moving.swim.canWalkOnWater || entity.behaviour.moving.swim.canSwimInWater) && state.fluidState.`is`(FluidTags.WATER)) {
            true
        } else {
            (entity.behaviour.moving.swim.canWalkOnLava || entity.behaviour.moving.swim.canSwimInLava) && state.fluidState.`is`(FluidTags.LAVA)
        }
    }

    // Place the tether block like this: https://gyazo.com/7c163bccfde238688e9a2c600c27aace
    // You'll find you can't place Pokémon into the tether. It's because of this function somehow
    fun makeSuitableY(world: Level, pos: BlockPos, entity: PokemonEntity, box: AABB): BlockPos? {
        if (world.collidesWithSuffocatingBlock(entity, box)) {
            for (i in 1..15) {
                val newBox = box.move(0.5, i.toDouble(), 0.5)

                if (!world.collidesWithSuffocatingBlock(entity, newBox) && isSafeFloor(world, pos.offset(0, i - 1, 0), entity)) {
                    return pos.offset(0, i, 0)
                }
            }
        } else {
            for (i in 1..15) {
                val newBox = box.move(0.5, -i.toDouble(), 0.5)

                if (world.collidesWithSuffocatingBlock(entity, newBox) && isSafeFloor(world, pos.offset(0, -i, 0), entity)) {
                    return pos.offset(0, -i + 1, 0)
                }
            }
        }

        return null
    }

    fun checkPokemon() {
        val world = level as? ServerLevel ?: return
        val deadLinks = mutableListOf<UUID>()
        tetheredPokemon.forEach {
            val pokemon = it.getPokemon()
            if (pokemon == null) {
                deadLinks.add(it.pokemonId)
            } else if (pokemon.tetheringId == null || pokemon.tetheringId != it.tetheringId) {
                deadLinks.add(it.pokemonId)
            } else {
                checkDeployment(world, it, pokemon)
            }
        }
        deadLinks.forEach(::releasePokemon)
        ticksUntilCheck = Cobblemon.config.pastureBlockUpdateTicks
        setChanged()
    }

    private fun checkDeployment(world: ServerLevel, tethering: Tethering, pokemon: Pokemon) {
        val now = world.gameTime
        if (pokemon.isFainted() && !tethering.healingAfterFaint) {
            tethering.beginRecovery(now, fainted = true)
            syncRecovery(tethering)
        }
        val entity = (pokemon.entity ?: tethering.entityUuid?.let(world::getEntity) as? PokemonEntity)
            ?.takeIf { !it.isRemoved && it.tethering?.tetheringId == tethering.tetheringId }
        if (tethering.conflictEnabled == null && entity != null) {
            tethering.conflictEnabled = entity.getBehaviourFlag(PokemonBehaviourFlag.PASTURE_CONFLICT)
        }
        if (entity != null && pokemon.isFainted()) entity.discard()
        if (entity != null && !entity.isRemoved) {
            if (tethering.conflictEnabled != null && entity.getBehaviourFlag(PokemonBehaviourFlag.PASTURE_CONFLICT) != tethering.conflictEnabled) {
                entity.setBehaviourFlag(PokemonBehaviourFlag.PASTURE_CONFLICT, tethering.conflictEnabled == true)
                entity.remakeBrain()
            }
            tethering.entityUuid = entity.uuid
            tethering.lastEntityPos = entity.blockPosition()
            entity.tethering = tethering
            if (tethering.respawnAt != 0L || tethering.healingAfterFaint) {
                tethering.respawnAt = 0L
                tethering.healingAfterFaint = false
                syncRecovery(tethering)
            }
            return
        }
        // A Pokémon in an unloaded chunk is still deployed. Never create its replacement.
        val lastPosition = tethering.lastEntityPos
        if (lastPosition != null) {
            if (!world.hasChunkAt(lastPosition)) return
        }
        // The last saved position may predate a chunk crossing. Require the entire range
        // to be entity-ticking before deciding that its missing Pokémon has disappeared.
        for (chunkX in (minRoamPos.x shr 4)..(maxRoamPos.x shr 4)) {
            for (chunkZ in (minRoamPos.z shr 4)..(maxRoamPos.z shr 4)) {
                if (!world.isPositionEntityTicking(BlockPos(chunkX shl 4, blockPos.y, chunkZ shl 4))) return
            }
        }
        if (tethering.respawnAt == 0L) {
            tethering.beginRecovery(now, fainted = false)
            syncRecovery(tethering)
            return
        }
        if (now < tethering.respawnAt) return
        if (tethering.healingAfterFaint) {
            pokemon.heal()
            if (pokemon.isFainted()) return
            tethering.healingAfterFaint = false
            syncRecovery(tethering)
        }
        val radius = Cobblemon.config.pastureMaxWanderDistance.toDouble()
        val nearby = world.getEntitiesOfClass(PokemonEntity::class.java, AABB.ofSize(blockPos.toVec3d(), radius * 2, world.height.toDouble(), radius * 2)).size
        val chunkDiameter = (radius / 16) * 2
        if (nearby >= Cobblemon.config.pastureMaxPerChunk * chunkDiameter * chunkDiameter ||
            !spawnPokemon(pokemon, tethering, blockState.getValue(HorizontalDirectionalBlock.FACING))) {
            tethering.respawnAt = now + MISSING_ENTITY_COOLDOWN
            syncRecovery(tethering)
        }
    }

    private fun syncRecovery(tethering: Tethering) {
        val world = level as? ServerLevel ?: return
        val packet = UpdatePastureRecoveryPacket(tethering.pokemonId, tethering.healingAfterFaint, tethering.respawnAt)
        world.server.playerList.players.filter(::isPlayerViewing).forEach { it.sendPacket(packet) }
    }

    fun setConflict(tethering: Tethering, enabled: Boolean) {
        tethering.conflictEnabled = enabled
        tethering.getPokemon()?.entity?.takeIf { it.tethering?.tetheringId == tethering.tetheringId }?.let {
            it.setBehaviourFlag(PokemonBehaviourFlag.PASTURE_CONFLICT, enabled)
            it.remakeBrain()
        }
        setChanged()
        val world = level as? ServerLevel ?: return
        val packet = UpdatePastureConflictFlagPacket(tethering.pokemonId, enabled)
        world.server.playerList.players.filter(::isPlayerViewing).forEach { it.sendPacket(packet) }
    }

    fun onBroken() {
        if (level is ServerLevel) {
            tetheredPokemon.toList().forEach { releasePokemon(it.pokemonId) }
            PastureLinkManager.removeAt(level as ServerLevel, blockPos)
        }
    }

    fun releasePokemon(pokemonId: UUID) {
        val tethering = tetheredPokemon.find { it.pokemonId == pokemonId } ?: return
        tethering.getPokemon()?.let { pokemon ->
            pokemon.tetheringId = null
            pokemon.onChange()
        }
        tetheredPokemon.remove(tethering)
        setChanged()
    }

    fun releaseAllPokemon(playerId: UUID): List<UUID> {
        val unpastured = mutableListOf<UUID>()
        tetheredPokemon.filter { it.playerId == playerId }.forEach {
            it.getPokemon()?.let { pokemon ->
                pokemon.tetheringId = null
                pokemon.onChange()
            }
            tetheredPokemon.remove(it)
            unpastured.add(it.pokemonId)
        }
        setChanged()
        return unpastured
    }

    private fun getInRangeViewerCount(world: Level, pos: BlockPos, range: Double = 5.0): Int {
        val box = AABB(
            pos.x.toDouble() - range,
            pos.y.toDouble() - range,
            pos.z.toDouble() - range,
            (pos.x + 1).toDouble() + range,
            (pos.y + 1).toDouble() + range,
            (pos.z + 1).toDouble() + range
        )

        return world.getEntities(EntityTypeTest.forClass(ServerPlayer::class.java), box, this::isPlayerViewing).size
    }

    private fun isPlayerViewing(player: ServerPlayer): Boolean {
        val pastureLink = PastureLinkManager.getLinkByPlayer(player)
        return pastureLink != null && pastureLink.pos == blockPos && pastureLink.dimension == player.level().dimension().location()
    }

    override fun loadAdditional(nbt: CompoundTag, registryLookup: HolderLookup.Provider) {
        super.loadAdditional(nbt, registryLookup)
        val list = nbt.getList(DataKeys.TETHER_POKEMON, CompoundTag.TAG_COMPOUND.toInt())
        this.ownerId = if (nbt.hasUUID(DataKeys.TETHER_OWNER_ID)) nbt.getUUID(DataKeys.TETHER_OWNER_ID) else null
        this.ownerName = nbt.getString(DataKeys.TETHER_OWNER_NAME).takeIf { it.isNotEmpty() } ?: ""
        this.minRoamPos = NbtUtils.readBlockPos(nbt, DataKeys.TETHER_MIN_ROAM_POS).orElse(minRoamPos)
        this.maxRoamPos = NbtUtils.readBlockPos(nbt, DataKeys.TETHER_MAX_ROAM_POS).orElse(maxRoamPos)
        tetheredPokemon.clear()
        for (tetheringNBT in list) {
            tetheringNBT as CompoundTag
            val tetheringId = tetheringNBT.getUUID(DataKeys.TETHERING_ID)
            val pokemonId = tetheringNBT.getUUID(DataKeys.POKEMON_UUID)
            val pcId = tetheringNBT.getUUID(DataKeys.PC_ID)
            val playerId = tetheringNBT.getUUID(DataKeys.TETHERING_PLAYER_ID)
            val entityId = tetheringNBT.getInt(DataKeys.TETHERING_ENTITY_ID)
            tetheredPokemon.add(
                Tethering(
                    minRoamPos = minRoamPos,
                    maxRoamPos = maxRoamPos,
                    playerId = playerId,
                    playerName = tetheringNBT.getString("PlayerName").ifEmpty { ownerName },
                    tetheringId = tetheringId,
                    pokemonId = pokemonId,
                    pcId = pcId,
                    entityId = entityId,
                    pasturePos = blockPos,
                    entityUuid = if (tetheringNBT.hasUUID("EntityUUID")) tetheringNBT.getUUID("EntityUUID") else null,
                    lastEntityPos = NbtUtils.readBlockPos(tetheringNBT, "LastEntityPos").orElse(null),
                    respawnAt = tetheringNBT.getLong("RespawnAt"),
                    healingAfterFaint = tetheringNBT.getBoolean("HealingAfterFaint"),
                    conflictEnabled = if (tetheringNBT.contains("PastureConflict")) tetheringNBT.getBoolean("PastureConflict") else null
                )
            )
        }
    }

    override fun saveAdditional(nbt: CompoundTag, registryLookup: HolderLookup.Provider) {
        super.saveAdditional(nbt, registryLookup)
        val list = ListTag()
        for (tethering in tetheredPokemon) {
            val tetheringNBT = CompoundTag()
            tetheringNBT.putUUID(DataKeys.TETHERING_ID, tethering.tetheringId)
            tetheringNBT.putUUID(DataKeys.TETHERING_PLAYER_ID, tethering.playerId)
            tetheringNBT.putUUID(DataKeys.POKEMON_UUID, tethering.pokemonId)
            tetheringNBT.putUUID(DataKeys.PC_ID, tethering.pcId)
            tetheringNBT.putInt(DataKeys.TETHERING_ENTITY_ID, tethering.entityId)
            tetheringNBT.putString("PlayerName", tethering.playerName)
            tethering.entityUuid?.let { tetheringNBT.putUUID("EntityUUID", it) }
            tethering.lastEntityPos?.let { tetheringNBT.put("LastEntityPos", NbtUtils.writeBlockPos(it)) }
            tetheringNBT.putLong("RespawnAt", tethering.respawnAt)
            tetheringNBT.putBoolean("HealingAfterFaint", tethering.healingAfterFaint)
            tethering.conflictEnabled?.let { tetheringNBT.putBoolean("PastureConflict", it) }
            list.add(tetheringNBT)
        }
        nbt.put(DataKeys.TETHER_POKEMON, list)
        nbt.put(DataKeys.TETHER_MIN_ROAM_POS, NbtUtils.writeBlockPos(minRoamPos))
        nbt.put(DataKeys.TETHER_MAX_ROAM_POS, NbtUtils.writeBlockPos(maxRoamPos))
        ownerId?.let { nbt.putUUID(DataKeys.TETHER_OWNER_ID, it) }
        nbt.putString(DataKeys.TETHER_OWNER_NAME, this.ownerName)
    }
}
