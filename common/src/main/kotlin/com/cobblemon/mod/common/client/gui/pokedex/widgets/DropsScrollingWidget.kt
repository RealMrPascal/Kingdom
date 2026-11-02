/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pokedex.widgets

import com.cobblemon.mod.common.api.drop.DropTable
import com.cobblemon.mod.common.api.drop.ItemDropEntry
import com.cobblemon.mod.common.api.drop.LootTableDropEntry
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.pokemon.feature.AbstractChoiceSpeciesFeatureProvider
import com.cobblemon.mod.common.api.pokemon.feature.SpeciesFeatures
import com.cobblemon.mod.common.api.pokemon.requirement.Requirement
import com.cobblemon.mod.common.api.text.bold
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.gui.ScrollingWidget
import com.cobblemon.mod.common.client.gui.pokedex.PokedexGUIConstants
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.client.render.drawScaledTextJustifiedRight
import com.cobblemon.mod.common.client.render.renderScaledGuiItemIcon
import com.cobblemon.mod.common.pokemon.FormData
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.requirements.AspectRequirement
import com.cobblemon.mod.common.util.itemRegistry
import com.cobblemon.mod.common.util.lang
import com.cobblemon.mod.common.util.server
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.ChatFormatting
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.util.FastColor
import net.minecraft.util.Mth
import net.minecraft.world.item.ItemStack
import java.text.DecimalFormat

class DropsScrollingWidget(val pX: Int, val pY: Int): ScrollingWidget<DropsScrollingWidget.DropWidgetEntry>(
    width = PokedexGUIConstants.HALF_OVERLAY_WIDTH - 2,
    height = 42,
    left = pX,
    top = pY + 10,
    slotHeight = 10
) {

    var dropTable: DropTable = DropTable()
    var aspects: Set<String> = emptySet()
    var form: FormData = FormData()

    companion object {
        val df = DecimalFormat("#.##")
    }

    init {
        setEntries()
    }

    override fun getX() = pX
    override fun getY() = pY

    private fun getFormAspects(): Set<String> {
        val formAspects = form.species.forms
            .flatMapTo(mutableSetOf()) { it.aspects }
            .apply { addAll(form.species.standardForm.aspects) }

        // Dex variation buttons can expose the standard form's aspect even when it is not declared on FormData.
        val selectedFormAspectPrefixes = form.aspects
            .mapNotNull { it.substringBeforeLast('-', "").takeIf(String::isNotEmpty) }
            .toSet()

        return formAspects + aspects.filter { aspect ->
            val prefix = aspect.substringBeforeLast('-', "")
            prefix.isNotEmpty() && prefix in selectedFormAspectPrefixes
        }
    }

    private fun hasSelectedFormAspect(aspect: String): Boolean {
        return if (aspect in getFormAspects()) {
            aspect in form.aspects
        } else {
            aspect in aspects
        }
    }

    private fun checkPokemonProperty(propertiesString: String): Boolean {
        val split = propertiesString.split("=", limit = 2)
        if (split.size != 2) return true
        val key = split[0]
        val value = split[1]
        val provider = SpeciesFeatures.getFeatures()
            .filterIsInstance<AbstractChoiceSpeciesFeatureProvider<*>>()
            .firstOrNull { key in it.keys }
            ?: return true

        val feature = provider.fromString(value) ?: return false
        if (!provider.isAspect) return true
        val requiredAspect = provider.getAspect(feature)

        return requiredAspect in aspects
    }

    private fun checkPokemonConditions(condition: JsonObject): Boolean {
        val conditionType = condition["condition"].asString
        if (conditionType == "cobblemon:requirement") {
            val requirementJson = condition["requirement"].asJsonObject
            val selectedAspects = (aspects - getFormAspects()) + form.aspects
            if (requirementJson["variant"]?.asString == AspectRequirement.ADAPTER_VARIANT) {
                return hasSelectedFormAspect(requirementJson["target"].asString)
            }

            val requirement = PokemonSpecies.gson.fromJson(requirementJson, Requirement::class.java)
            val tempPokemon = Pokemon().apply { species = form.species }
            tempPokemon.form = form

            SpeciesFeatures.getFeaturesFor(form.species)
                .filterIsInstance<AbstractChoiceSpeciesFeatureProvider<*>>()
                .filter { it.isAspect }
                .forEach { provider ->
                    val choices = when (val options = provider.choices) {
                        is Iterable<*> -> options.filterIsInstance<String>()
                        is Map<*, *> -> options.keys.filterIsInstance<String>()
                        else -> emptyList()
                    }

                    val selectedFeature = choices.mapNotNull(provider::fromString)
                        .firstOrNull { provider.getAspect(it) in selectedAspects }
                    tempPokemon.features.removeAll { it.name in provider.keys }
                    selectedFeature?.let(tempPokemon.features::add)
                }

            tempPokemon.forcedAspects = selectedAspects
            tempPokemon.shiny = "shiny" in selectedAspects
            tempPokemon.updateAspects()
            return requirement.check(tempPokemon)
        }
        if (conditionType == "minecraft:all_of") {
            val terms = condition["terms"]?.asJsonArray ?: return true
            return terms.all {
                checkPokemonConditions(it.asJsonObject)
            }
        }
        if (conditionType == "minecraft:any_of") {
            val terms = condition["terms"]?.asJsonArray ?: return true
            return terms.any {
                checkPokemonConditions(it.asJsonObject)
            }
        }
        if (conditionType == "minecraft:inverted") {
            val term = condition["term"]?.asJsonObject ?: return true
            return !checkPokemonConditions(term)
        }

        return true
    }

    fun setEntries() {
        clearEntries()
        dropTable.entries.forEach { it ->
            if (it is ItemDropEntry) {
                addEntry(DropWidgetEntry(it, mutableSetOf(it.item)))
            } else if (it is LootTableDropEntry) { // LootTable doesn't expose pools, so we gotta do all this bullshit
                val server = server() ?: return

                val lootTableResource = ResourceLocation.fromNamespaceAndPath(
                    it.id.namespace,
                    "loot_table/${it.id.path}.json"
                )

                val resource = server.resourceManager
                    .getResource(lootTableResource)
                    .orElse(null)
                    ?: return@forEach

                val json = resource.openAsReader().use { reader ->
                    JsonParser.parseReader(reader).asJsonObject
                }

                json.getAsJsonArray("pools")?.forEach { poolElement ->
                    val pool = poolElement.asJsonObject
                    val entries = pool.getAsJsonArray("entries") ?: return@forEach

                    val validEntries = entries
                        .map { entryElement -> entryElement.asJsonObject }
                        .filter { entry ->
                            val conditions = entry["conditions"]?.asJsonArray ?: JsonArray()

                            conditions.all { condition ->
                                val conditionJson = condition.asJsonObject
                                checkPokemonConditions(conditionJson)
                            }
                        }

                    val totalWeight = validEntries.sumOf { entry ->
                        entry["weight"]?.asInt ?: 1
                    }

                    for (entry in validEntries) {
                        val dropEntry = ItemDropEntry()
                        val conditions = entry["conditions"]?.asJsonArray ?: JsonArray()
                        val functions = entry["functions"]?.asJsonArray ?: JsonArray()
                        val items = mutableSetOf<ResourceLocation>()
                        var tag: ResourceLocation? = null

                        if (validEntries.size > 1 && totalWeight > 0) {
                            val weight = entry["weight"]?.asInt ?: 1
                            dropEntry.percentage = weight.toFloat() / totalWeight.toFloat() * 100F
                        }

                        conditions.forEach { condition ->
                            val conditionJson = condition.asJsonObject
                            val conditionType = conditionJson["condition"].asString

                            if (conditionType == "minecraft:random_chance") {
                                val chance = conditionJson["chance"].asFloat * 100F

                                if (validEntries.size > 1) {
                                    dropEntry.percentage *= chance / 100F
                                } else {
                                    dropEntry.percentage = chance
                                }
                            }
                        }

                        functions.forEach { function ->
                            val functionObj = function.asJsonObject
                            if (functionObj["function"].asString == "set_count") {
                                val count = functionObj["count"].asJsonObject
                                val min = count["min"].asInt
                                val max = count["max"].asInt
                                dropEntry.quantityRange = IntRange(min, max)
                            }
                        }

                        if (entry["type"].asString == "minecraft:tag") {
                            val itemRegistry = Minecraft.getInstance()
                                .level!!
                                .registryAccess()
                                .lookupOrThrow(Registries.ITEM)
                            val tagKey = TagKey.create(Registries.ITEM, ResourceLocation.parse(entry["name"].asString))
                            tag = tagKey.location

                            val tagItems = itemRegistry.getOrThrow(tagKey)
                                .stream()
                                .map { holder ->
                                    holder.unwrapKey().map {
                                        it.location()
                                    }.orElse(null)
                                }.toList().filterNotNull()

                            items.addAll(tagItems)
                        } else if (entry["type"].asString == "minecraft:item") {
                            items.add(ResourceLocation.parse(entry["name"].asString))
                        }

                        addEntry(DropWidgetEntry(dropEntry, items, tag))
                    }
                }
            }
        }
    }

    override fun getScrollbarPosition(): Int {
        return left + width - scrollBarWidth - 7
    }

    override fun getBottom(): Int {
        return this.y + this.height - 1
    }

    override fun renderScrollbar(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        val xLeft = this.scrollbarPosition
        val xRight = xLeft + 3
        val yStart = y + 1

        val barHeight = this.bottom - yStart

        var yBottom = ((barHeight * barHeight).toFloat() / this.maxPosition.toFloat()).toInt()
        yBottom = Mth.clamp(yBottom, 32, barHeight - 8)
        var yTop = scrollAmount.toInt() * (barHeight - yBottom) / this.maxScroll + yStart
        if (yTop < yStart) yTop = yStart

        context.fill(xLeft + 1, yStart, xRight - 1, this.bottom, FastColor.ARGB32.color(255, 126, 231, 229)) // track
        context.fill(xLeft, yTop, xRight, yTop + yBottom, FastColor.ARGB32.color(255, 58, 150, 182)) // bar
    }

    override fun renderWidget(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        drawScaledText(
            context = context,
            font = CobblemonResources.DEFAULT_LARGE,
            text = lang("ui.pokedex.info.drops").bold(),
            x = pX,
            y = pY - 10,
            shadow = true
        )

        if (dropTable.entries.isEmpty()) {
            drawScaledText(
                context = context,
                text = lang("ui.pokedex.info.drops_empty"),
                x = pX + (width / 2) - 7,
                y = pY + (height / 2) - 3,
                shadow = false,
                colour = 0x606B6E,
                scale = PokedexGUIConstants.SCALE,
                centered = true
            )
        } else {
            super.renderWidget(context, mouseX, mouseY, delta)
        }
    }

    override fun renderItem(
        context: GuiGraphics,
        mouseX: Int,
        mouseY: Int,
        delta: Float,
        index: Int,
        x: Int,
        y: Int,
        entryWidth: Int,
        entryHeight: Int
    ) {
        val entry =  this.getEntry(index)
        entry.render(
            context, index, y + 2, x, entryWidth, entryHeight, mouseX, mouseY,
            hovered == entry, delta
        )
    }

    override fun getEntry(index: Int): DropWidgetEntry {
        return children()[index] as DropWidgetEntry
    }

    class DropWidgetEntry(val entry: ItemDropEntry, val items: MutableSet<ResourceLocation>, val tag: ResourceLocation? = null): Slot<DropWidgetEntry>() {
        override fun render(
            context: GuiGraphics,
            index: Int,
            y: Int,
            x: Int,
            entryWidth: Int,
            entryHeight: Int,
            mouseX: Int,
            mouseY: Int,
            hovered: Boolean,
            tickDelta: Float
        ) {
            if (items.isEmpty()) return
            context.pose().pushPose()
            context.pose().translate(0f, 0f, 100f)

            val index = ((Util.getMillis() / 1000L) % items.size).toInt()
            val itemLocation = items.elementAt(index)
            val itemStack = Minecraft.getInstance().player?.level()?.itemRegistry?.get(itemLocation)?.defaultInstance ?: ItemStack.EMPTY

            renderScaledGuiItemIcon(
                itemStack = itemStack,
                x = x.toDouble(),
                y = y.toDouble(),
                matrixStack = context.pose(),
                scale = PokedexGUIConstants.SCALE.toDouble()
            )

            context.pose().pushPose()

            val min = entry.quantityRange?.min() ?: entry.quantity
            val max = entry.quantityRange?.max() ?: entry.quantity
            if (min == max) {
                entry.quantity = min
                entry.quantityRange = null
            }

            val displayName = if (tag == null) {
                itemStack.hoverName.copy().withStyle(ChatFormatting.BOLD)
            } else {
                Component.translatable("tag.item.${tag.namespace}.${tag.path.replace('/', '.')}").withStyle(ChatFormatting.BOLD)
            }

            val displayText: MutableComponent = if (entry.quantityRange != null) {
                lang(
                    "ui.pokedex.info.drops_display",
                    displayName,
                    lang("ui.pokedex.info.drops_range", min, max)
                )
            } else {
                lang(
                    "ui.pokedex.info.drops_display",
                    displayName,
                    lang("ui.pokedex.info.drops_amount", entry.quantity)
                )
            }

            drawScaledText(
                context = context,
                text = displayText,
                x = x + 10,
                y = y + 2,
                colour = 0x606B6E,
                scale = PokedexGUIConstants.SCALE
            )

            drawScaledTextJustifiedRight(
                context = context,
                text = lang("ui.pokedex.info.drops_percentage", df.format(entry.percentage)),
                x = x + 120,
                y = y + 2,
                colour = 0x606B6E,
                scale = PokedexGUIConstants.SCALE
            )

            context.pose().popPose()
            context.pose().popPose()
        }

        override fun getNarration(): Component {
            return Component.translatable(entry.item.toLanguageKey())
        }

    }

}