/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.movement

import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.pathfinder.Path
import net.minecraft.world.phys.AABB

object PathValidation {
    fun isTraversable(level: LevelReader, entity: PathfinderMob, path: Path): Boolean {
        val dims = entity.getDimensions(entity.pose)
        var previous: AABB? = null
        for (i in 0 until path.nodeCount) {
            val node = path.getNode(i)
            val box = dims.makeBoundingBox(node.x + 0.5, node.y.toDouble(), node.z + 0.5).deflate(1.0E-3)
            val swept = previous?.minmax(box) ?: box
            if (!level.noCollision(entity, swept)) return false
            previous = box
        }
        return true
    }
}