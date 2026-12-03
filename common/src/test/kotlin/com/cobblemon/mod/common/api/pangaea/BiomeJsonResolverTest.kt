/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pangaea

import com.cobblemon.mod.common.world.pangaea.preset.BiomeJsonResolver
import com.cobblemon.mod.common.CobblemonBiomePresets
import com.google.gson.JsonParser
import net.minecraft.resources.ResourceLocation
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.PackLocationInfo
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.PathPackResources
import net.minecraft.server.packs.repository.PackSource
import net.minecraft.server.packs.resources.MultiPackResourceManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path
import java.util.Optional

class BiomeJsonResolverTest {
	private fun pack(path: String) = MultiPackResourceManager(
		PackType.SERVER_DATA,
		listOf(PathPackResources(PackLocationInfo(path, Component.literal(path), PackSource.BUILT_IN, Optional.empty()), Path.of(path)))
	)

	private val manager = pack("src/main/resources")
	private val showcase = pack("../docs/pangaea/examples/pangaea_showcase")

	private fun read(manager: MultiPackResourceManager, id: ResourceLocation) =
		manager.getResourceOrThrow(id).openAsReader().use(JsonParser::parseReader)

	private fun resolve(name: String, manager: MultiPackResourceManager = this.manager, namespace: String = "cobblemon") =
		BiomeJsonResolver(manager).resolve(read(manager, ResourceLocation.fromNamespaceAndPath(namespace, "pangaea/biome/$name.json")))

	@Test
	fun `template and presets merge into a vanilla shaped biome`() {
		val biome = resolve("example_island")
		listOf("template", "colors", "climate").forEach { assertFalse(biome.has(it), it) }
		assertEquals(0.9, biome["temperature"].asDouble) // own field beats climate preset
		assertEquals(0.4, biome["downfall"].asDouble)
		assertEquals(4445678, biome["effects"].asJsonObject["water_color"].asInt) // color preset merged into effects
		assertEquals(7907327, biome["effects"].asJsonObject["sky_color"].asInt)
		val features = biome["features"].asJsonArray
		assertEquals(11, features.size())
		assertTrue(features[9].asJsonArray.any { it.asString == "minecraft:trees_plains" })
		assertTrue(features[6].asJsonArray.any { it.asString == "minecraft:ore_coal_upper" })
		val spawners = biome["spawners"].asJsonObject
		assertTrue(listOf("creature", "monster", "ambient").all { spawners.has(it) })
		val parameters = biome["parameters"].asJsonArray
		assertEquals(1, parameters.size()) // template's temperature and the biome's other axes form one box
		assertEquals(setOf("temperature", "continentalness", "humidity", "weirdness"), parameters[0].asJsonObject.keySet())
		assertEquals("raise", biome["terrain"].asJsonArray[0].asJsonObject["mode"].asString) // terrain preset expanded
	}

	@Test
	fun `every showcase biome resolves to a complete vanilla shaped biome`() {
		val biomes = showcase.listResources("pangaea/biome") { it.path.endsWith(".json") }.keys
		assertEquals(3, biomes.size)
		val required = setOf("temperature", "downfall", "has_precipitation", "effects", "features", "carvers", "spawners", "spawn_costs", "parameters")
		biomes.forEach { id ->
			val biome = BiomeJsonResolver(showcase).resolve(read(showcase, id))
			assertTrue(biome.keySet().containsAll(required), "$id misses ${required - biome.keySet()}")
			assertEquals(11, biome["features"].asJsonArray.size(), "$id")
		}
	}

	@Test
	fun `showcase everything biome merges as documented`() {
		val biome = resolve("everything", showcase, "showcase")
		assertEquals(-0.2, biome["temperature"].asDouble)
		assertEquals(0.6, biome["downfall"].asDouble)
		assertEquals("frozen", biome["temperature_modifier"].asString)
		assertEquals(3750089, biome["effects"].asJsonObject["water_color"].asInt)
		assertEquals("none", biome["effects"].asJsonObject["grass_color_modifier"].asString) // biome effects override the template's autumn colors
		val vegetal = biome["features"].asJsonArray[9].asJsonArray.map { it.asString }
		assertEquals(listOf("minecraft:trees_plains", "minecraft:flower_plains", "minecraft:patch_grass_plain"), vegetal)
		val parameters = biome["parameters"].asJsonArray
		assertEquals(3, parameters.size())
		assertEquals(setOf("temperature", "humidity", "continentalness"), parameters[0].asJsonObject.keySet())
		assertEquals(6, biome["terrain"].asJsonArray.size())
		assertEquals(listOf("minecraft:canyon"), biome["carvers"].asJsonObject["liquid"].asJsonArray.map { it.asString })
	}

	@Test
	fun `standalone modifier files expand terrain presets`() {
		val file = read(showcase, ResourceLocation.fromNamespaceAndPath("showcase", "pangaea/worldgen_modifier/minimal_lake.json")).asJsonObject
		val modifiers = BiomeJsonResolver(showcase).expand(CobblemonBiomePresets.TERRAIN, file["modifiers"])!!.asJsonArray
		assertEquals(listOf("raise", "lower", null), modifiers.map { it.asJsonObject["mode"]?.asString })
	}
}
