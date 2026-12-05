/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.sound.situational

import com.cobblemon.mod.common.Cobblemon.LOGGER
import com.cobblemon.mod.common.api.audio.BuiltinConditions
import com.cobblemon.mod.common.api.audio.SituationalSounds
import com.cobblemon.mod.common.api.data.DataRegistry
import com.cobblemon.mod.common.api.reactive.SimpleObservable
import com.cobblemon.mod.common.util.cobblemonResource
import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import net.minecraft.client.Minecraft
import net.minecraft.client.sounds.SoundManager
import net.minecraft.resources.FileToIdConverter
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager

/**
 * Client-only registry of `assets/<ns>/situational_sounds/` files. On reload it also adds a [ConditionalSound] per
 * entry to each target sound event.
 *
 * Not registered with CobblemonDataProvider on purpose: its client reloader has no ordering against SoundManager,
 * and the entries must be added to the sound registry SoundManager just rebuilt. So SoundManagerMixin reloads this
 * at the end of SoundManager#apply (client thread).
 */
object SituationalSoundsRegistry : DataRegistry {
    override val id = cobblemonResource("situational_sounds")
    override val type = PackType.CLIENT_RESOURCES
    override val observable = SimpleObservable<SituationalSoundsRegistry>()

    private val files = FileToIdConverter.json("situational_sounds")
    private var definitions: Map<ResourceLocation, SituationalSounds> = emptyMap()

    /** All loaded definitions by file id. */
    fun all(): Map<ResourceLocation, SituationalSounds> = definitions

    /** The definition loaded from file [id], or null. */
    fun get(id: ResourceLocation): SituationalSounds? = definitions[id]

    override fun sync(player: ServerPlayer) {}

    override fun reload(manager: ResourceManager) {
        BuiltinConditions.bootstrap()
        val loaded = sortedMapOf<ResourceLocation, SituationalSounds>()
        for ((path, resource) in files.listMatchingResources(manager)) {
            val id = files.fileToId(path)
            try {
                val json = resource.openAsReader().use(JsonParser::parseReader)
                val result = SituationalSounds.CODEC.parse(JsonOps.INSTANCE, json)
                result.result().ifPresentOrElse({ loaded[id] = it }) {
                    LOGGER.error("Skipping situational sounds {}: {}", id, result.error().get().message())
                }
            } catch (e: Exception) {
                LOGGER.error("Skipping situational sounds {}", id, e)
            }
        }
        definitions = loaded
        addToSoundEvents(Minecraft.getInstance().soundManager)
        observable.emit(this)
    }

    private fun addToSoundEvents(soundManager: SoundManager) {
        val targetsByFile = definitions.mapValues { (id, def) -> resolveTargets(id, def.targets, soundManager) }
        val allTargets = targetsByFile.values.flatten().toSet()
        var added = 0
        for ((id, def) in definitions) {
            val targets = targetsByFile.getValue(id)
            for (entry in def.sounds) {
                if (entry.sound in allTargets) {
                    LOGGER.error("Situational sounds {}: {} is also a target, which would loop; skipped", id, entry.sound)
                    continue
                }
                val delegate = soundManager.getSoundEvent(entry.sound)
                if (delegate == null) {
                    LOGGER.warn("Situational sounds {}: sound event {} is not defined in any sounds.json; skipped", id, entry.sound)
                    continue
                }
                val sound = ConditionalSound(def.conditions, entry.conditions, entry.weight, delegate)
                targets.forEach { soundManager.getSoundEvent(it)!!.addSound(sound) }
                added += targets.size
            }
        }
        LOGGER.info("Loaded {} situational sounds files, added {} entries", definitions.size, added)
    }

    private fun resolveTargets(file: ResourceLocation, targets: List<String>, soundManager: SoundManager): List<ResourceLocation> {
        val out = LinkedHashSet<ResourceLocation>()
        for (target in targets) {
            if (target.endsWith("*")) {
                val prefix = target.dropLast(1)
                val matches = soundManager.availableSounds.filter { it.toString().startsWith(prefix) }
                if (matches.isEmpty()) LOGGER.warn("Situational sounds {}: target {} matches no sound events", file, target)
                out += matches
                continue
            }
            val id = ResourceLocation.tryParse(target)
            if (id == null || soundManager.getSoundEvent(id) == null) {
                LOGGER.warn("Situational sounds {}: target {} is not a defined sound event", file, target)
            } else {
                out += id
            }
        }
        return out.toList()
    }
}
