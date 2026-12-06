/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.example.mod.entity

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonEntities.REALTIME_MOVE_PROJECTILE_AOE
import com.cobblemon.mod.common.net.messages.client.debug.CollisionShapeDataPacket
import com.cobblemon.mod.common.pokemon.ai.moves.AreaOfEffectMoveInstance
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.TraceableEntity
import net.minecraft.world.level.Level
import kotlin.collections.forEach

class RealtimeMoveAreaEffect(
    type: EntityType<out RealtimeMoveAreaEffect>,
    level: Level,
) : Entity(type, level), TraceableEntity {

    var areaOfEffectMoveInstance: AreaOfEffectMoveInstance? = null // TODO make non-nullable
    private var delayTicks = 0
    private var durationTicks = 0

    // These only really matter for client syncing
    // TODO: I'm basically copying the move properties that the client needs, probably need a cleaner way of doing this
    var shape = areaOfEffectMoveInstance?.areaOfEffectMove?.shape

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
    }

    override fun onSyncedDataUpdated(data: EntityDataAccessor<*>) {

        super.onSyncedDataUpdated(data)
    }

    fun syncDebugShape() {
        val maxSyncDistance = 64.0 * 64.0
        if (shape == null) return
        var packet: CollisionShapeDataPacket? = null
        for (player in level().server?.playerList?.players ?: emptyList<ServerPlayer>()) {
            if (Cobblemon.serverPlayerDebuggingMoveCollisions.contains(player.uuid)) {
                if (player.distanceToSqr(this.position()) < maxSyncDistance) {
                    if (packet == null) {
                        packet = CollisionShapeDataPacket(id, shape!!)
                    }
                    packet.sendToPlayer(player)
                }
            }
        }
    }

    constructor(
        level: Level,
        entityType: EntityType<out RealtimeMoveAreaEffect?> = REALTIME_MOVE_PROJECTILE_AOE
    ) : this(entityType, level)

    constructor(
        level: Level,
        realTimeMoveInstance: AreaOfEffectMoveInstance
    ) : this(
        level, REALTIME_MOVE_PROJECTILE_AOE
    ) {
        this.areaOfEffectMoveInstance = realTimeMoveInstance
        this.shape = realTimeMoveInstance.areaOfEffectMove.shape
    }

    override fun tick() {
        super.tick()
        if (level().isClientSide) return
        if (areaOfEffectMoveInstance == null) {
            if (this.tickCount > 0) {
                discard()
            }
            return
        }
        val moveData = areaOfEffectMoveInstance!!.areaOfEffectMove

        if (delayTicks < moveData.delayTicks) {
            delayTicks++
            return
        }

        if (durationTicks < moveData.durationTicks) {
            if (moveData.durationTicks % moveData.damageTickRate == 0) {
                val entities = getEntities()
                entities.forEach { it ->
                    areaOfEffectMoveInstance!!.dealDamage(it)
                }
            }
            durationTicks++
            return
        }
        Cobblemon.LOGGER.error("Discarding: " + uuid)
        discard()
    }

    override fun readAdditionalSaveData(compound: CompoundTag) {
        //TODO("Not yet implemented")
    }

    override fun addAdditionalSaveData(compound: CompoundTag) {
        //TODO("Not yet implemented")
    }

    fun getEntities(): List<Entity> {

        if (areaOfEffectMoveInstance == null) return emptyList()

        val moveData = areaOfEffectMoveInstance!!.areaOfEffectMove

        val searchBox = moveData.shape.AABB(this.position(), this.xRot, this.yRot)

        val entities = level().getEntities(this, searchBox)
            .filter {
                it is LivingEntity
                        && it.uuid != areaOfEffectMoveInstance!!.pokemonEntity.uuid
                        && it.uuid != areaOfEffectMoveInstance!!.pokemonEntity.owner?.uuid
                        && moveData.shape.intersect(
                    this.position(),
                            this.xRot,
                            this.yRot,
                            it
                        )
            }

        return entities
    }

    // TODO: Move into dedicated CollisionCylinder class
    fun intersectsCylinder(entity: Entity): Boolean {
        val moveData = areaOfEffectMoveInstance!!.areaOfEffectMove

        val box = entity.boundingBox


        // Y overlap
        if (box.maxY < (y)
            || box.minY > (y + moveData.height)
        ) {
            return false
        }

        // Closest point in XZ plane

        val closestX = x.coerceIn(box.minX, box.maxX)
        val closestZ = z.coerceIn(box.minZ, box.maxZ)

        val dx = x - closestX
        val dz = z - closestZ

        return dx * dx + dz * dz <= moveData.radius * moveData.radius
    }

//    fun end() {
//        // TODO: add this as an "on hit" post event on the project
//        var attackTargetData = areaOfEffectMoveInstance!!.pokemonEntity.biggerBrain.getMemory(CobblemonMemories.ATTACK_TARGET_DATA)
//        if (attackTargetData != null) {
//            attackTargetData.hitsLanded += 1
//
//        } else {
//            attackTargetData = CobblemonAttackTargetData()
//            attackTargetData.hitsLanded = 1
//        }
//        areaOfEffectMoveInstance!!.pokemonEntity.biggerBrain.setMemory(CobblemonMemories.ATTACK_TARGET_DATA, attackTargetData)
//    }

    override fun getOwner(): Entity? {
        return areaOfEffectMoveInstance?.pokemonEntity
    }
}