/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.util

import com.mojang.renderpearl.api.vertex.VertexFormat
import net.minecraft.resources.Identifier
import net.minecraft.server.packs.resources.ResourceProvider

data class ShaderRegistryData(val resourceFactory: ResourceProvider, val shaderName: Identifier, val vertexFormat: VertexFormat)
