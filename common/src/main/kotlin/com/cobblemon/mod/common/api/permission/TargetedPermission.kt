/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.permission

import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.util.commandLang
import com.mojang.brigadier.exceptions.CommandSyntaxException
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import net.minecraft.commands.CommandSourceStack
import net.minecraft.world.entity.Entity

class TargetedPermission(val self: Permission, val other: Permission) {

    fun hasAny(source: CommandSourceStack): Boolean = source.has(self) || source.has(other)

    fun requiredFor(source: CommandSourceStack, targets: Collection<Entity>): Permission =
        if (targets.all { it == source.entity }) self else other

    @Throws(CommandSyntaxException::class)
    fun check(source: CommandSourceStack, targets: Collection<Entity>) {
        val required = requiredFor(source, targets)
        if (!source.has(required)) {
            throw (if (required == self) NO_PERMISSION_SELF else NO_PERMISSION_OTHER).create()
        }
    }

    private fun CommandSourceStack.has(permission: Permission) = Cobblemon.permissionValidator.hasPermission(this, permission)

    companion object {
        private val NO_PERMISSION_SELF = SimpleCommandExceptionType(commandLang("nopermission.self"))
        private val NO_PERMISSION_OTHER = SimpleCommandExceptionType(commandLang("nopermission.other"))
    }
}
