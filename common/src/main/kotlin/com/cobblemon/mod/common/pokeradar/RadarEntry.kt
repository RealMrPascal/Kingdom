/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.pokeradar

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.resources.ResourceLocation

data class RadarEntry(
	val id: String,
	val isHerd: Boolean,
	val percentage: Float,
	val members: List<Member>
) {
	data class Member(val species: ResourceLocation, val properties: String, val weight: Float)

	fun encode(buffer: RegistryFriendlyByteBuf) {
		buffer.writeUtf(id)
		buffer.writeBoolean(isHerd)
		buffer.writeFloat(percentage)
		buffer.writeCollection(members) { buf, member ->
			buf.writeResourceLocation(member.species)
			buf.writeUtf(member.properties)
			buf.writeFloat(member.weight)
		}
	}

	companion object {
		fun decode(buffer: RegistryFriendlyByteBuf) = RadarEntry(
			id = buffer.readUtf(),
			isHerd = buffer.readBoolean(),
			percentage = buffer.readFloat(),
			members = buffer.readList { Member(it.readResourceLocation(), it.readUtf(), it.readFloat()) }
		)
	}
}
