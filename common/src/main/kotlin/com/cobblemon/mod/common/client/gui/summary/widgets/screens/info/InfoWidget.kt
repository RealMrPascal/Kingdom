/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.summary.widgets.screens.info

import com.cobblemon.mod.common.api.gui.ColourLibrary
import com.cobblemon.mod.common.api.gui.MultiLineLabelK
import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.api.text.*
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.gui.summary.widgets.SoundlessWidget
import com.cobblemon.mod.common.client.gui.summary.widgets.common.reformatNatureTextIfMinted
import com.cobblemon.mod.common.client.gui.summary.widgets.screens.stats.StatWidget.Companion.SCALE
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.client.settings.ServerSettings
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.PokemonSizeCategory
import com.cobblemon.mod.common.util.asTranslated
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation

class InfoWidget(
    pX: Int,
    pY: Int,
    private val pokemon: Pokemon
) : SoundlessWidget(pX, pY, WIDTH, HEIGHT, Component.literal("InfoWidget")) {
    companion object {
        private const val WIDTH = 134
        private const val HEIGHT = 148
        private const val ROW_HEIGHT = 15
        private const val HALF_SCALE = 0.5F

        private const val SIZE_ICON_WIDTH = 37
        private const val SIZE_ICON_HEIGHT = 16

        private val infoBaseResource = cobblemonResource("textures/gui/summary/summary_info_base.png")
    }

//    private var metDataWidget: HorizontalScrollingBox =
//        HorizontalScrollingBox(x + 9, y + 126, 58, 15, HALF_SCALE, mutableListOf())
    private var metDataWidget: MetDataScrollList = MetDataScrollList(x + 5, y + 122, 22, 60, 5)

    init {
        addWidget(metDataWidget)
    }

    override fun renderWidget(context: GuiGraphics, pMouseX: Int, pMouseY: Int, pPartialTicks: Float) {
        val matrices = context.pose()
        // Base texture
        blitk(
            matrixStack = matrices,
            texture = infoBaseResource,
            x = x,
            y = y,
            width = width,
            height = height
        )

        // Pokédex Number
        // Add preceding zeroes if Pokédex number is less than 4 digits
        var dexNo = pokemon.species.nationalPokedexNumber.toString()
        while (dexNo.length < 4) {
            dexNo = "0$dexNo"
        }

        val pokedexNumberWidget = InfoOneLineWidget(
            pX = x,
            pY = y,
            width = width,
            label = lang("ui.info.pokedex_number"),
            value = dexNo.text()
        )
        pokedexNumberWidget.render(context, pMouseX, pMouseY, pPartialTicks)

        // Size
        val size = if (pokemon.isAlpha) "alpha" else pokemon.getSizeCategory().name.lowercase()
        blitk(
            matrixStack = matrices,
            texture = cobblemonResource("textures/gui/summary/icon_size_${size}.png"),
            x = (x + 107.5) / HALF_SCALE,
            y = (y + 6.5) / HALF_SCALE,
            width = SIZE_ICON_WIDTH,
            height = SIZE_ICON_HEIGHT,
            scale = HALF_SCALE
        )

        // Species
        val speciesWidget = InfoOneLineWidget(
            pX = x,
            pY = y + ROW_HEIGHT,
            width = width,
            label = lang("ui.info.species"),
            value = pokemon.species.translatedName
        )
        speciesWidget.render(context, pMouseX, pMouseY, pPartialTicks)

        // Type
        val type = pokemon.types.map { it.displayName.copy() }.reduce { acc, next -> acc.plus("/").plus(next) }
        val typeWidget = InfoOneLineWidget(
            pX = x,
            pY = y + 2 * ROW_HEIGHT,
            width = width,
            label = lang("ui.info.type"),
            value = type
        )
        typeWidget.render(context, pMouseX, pMouseY, pPartialTicks)

        // Original Trainer
        val otName: MutableComponent = pokemon.originalTrainerName?.let { name ->
            Component.literal(name)
        } ?: pokemon.originalTrainer?.let { trainer ->
            Component.literal("${trainer.take(15)}...")
        } ?: Component.literal("")

        val otWidget = InfoOneLineWidget(
            pX = x,
            pY = y + 3 * ROW_HEIGHT,
            width = width,
            label = lang("ui.info.original_trainer"),
            value = otName
        )
        otWidget.render(context, pMouseX, pMouseY, pPartialTicks)


        // Nature
        // Get the name of the MintItem used to mint the Pokémon's nature
        val natureText = reformatNatureTextIfMinted(pokemon)

        val natureWidget = InfoOneLineWidget(
            pX = x,
            pY = y + 4 * ROW_HEIGHT,
            width = width,
            label = lang("ui.info.nature"),
            value = natureText,
        )
        natureWidget.render(context, pMouseX, pMouseY, pPartialTicks)


        // Ability
        val abilityWidget = InfoOneLineWidget(
            pX = x,
            pY = y + 5 * ROW_HEIGHT,
            width = width,
            label = lang("ui.info.ability").bold(),
            value = pokemon.ability.displayName.asTranslated().bold()
        )
        abilityWidget.render(context, pMouseX, pMouseY, pPartialTicks)

        matrices.pushPose()
        matrices.scale(HALF_SCALE, HALF_SCALE, 1F)
        MultiLineLabelK.create(
            component = pokemon.ability.description.asTranslated(),
            width = 117 / HALF_SCALE,
            maxLines = 3
        ).renderLeftAligned(
            context = context,
            x = (x + 8) / HALF_SCALE,
            y = (y + 94.5) / HALF_SCALE,
            ySpacing = 5.5 / HALF_SCALE,
            colour = ColourLibrary.WHITE,
            shadow = true
        )
        matrices.popPose()

        pokemon.metData?.let { metData ->
            val biome = ResourceLocation.parse(metData.biome.registeredName)
            val biomeName = Component.translatable("biome.${biome.namespace}.${biome.path}")
            metDataWidget.setText(lang("ui.info.met_data",
            biomeName,
                metData.date.monthValue,
                metData.date.dayOfMonth,
                metData.date.year,
                metData.level
            ))
        } ?: run {
            metDataWidget.setText(lang("ui.info.met_data_unavailable"))
        }
        metDataWidget.render(context, pMouseX, pMouseY, pPartialTicks)


//        val textLines = mutableListOf<MutableComponent>()
//        pokemon.metData?.let { metData ->

//        }
//
//        metDataWidget.textLines = textLines
//        metDataWidget.render(context, pMouseX, pMouseY, pPartialTicks)

        drawScaledText(
            context = context,
            text = lang("ui.info.experience_points"),
            x = x + 72.5,
            y = y + 125,
            scale = HALF_SCALE,
            shadow = true
        )

        drawScaledText(
            context = context,
            text = lang("ui.info.to_next_level"),
            x = x + 72.5,
            y = y + 137,
            scale = HALF_SCALE,
            shadow = true
        )

        val mcFont = Minecraft.getInstance().font
        val experience = pokemon.experience.toString().text()
        val experienceForThisLevel =
            pokemon.experience - if (pokemon.level == 1) 0 else pokemon.experienceGroup.getExperience(pokemon.level)
        val nextLevel = (pokemon.level + 1).coerceAtMost(ServerSettings.maxPokemonLevel)
        val experienceToNext =
            pokemon.experienceGroup.getExperience(nextLevel) - pokemon.experienceGroup.getExperience(pokemon.level)

        drawScaledText(
            context = context,
            text = experience,
            x = (x + 127) - (mcFont.width(experience) * HALF_SCALE),
            y = y + 125,
            scale = HALF_SCALE,
            shadow = true
        )

        val experienceToNextText = Component.literal(experienceToNext.toString())
        drawScaledText(
            context = context,
            text = experienceToNextText,
            x = (x + 127) - (mcFont.width(experienceToNextText) * HALF_SCALE),
            y = y + 137,
            scale = HALF_SCALE,
            shadow = true
        )

        val expRatio = experienceForThisLevel.toFloat() / experienceToNext.toFloat()
        val expBarWidthMax = 55
        val expBarWidth = expRatio * expBarWidthMax

        blitk(
            matrixStack = matrices,
            texture = CobblemonResources.WHITE,
            x = x + 72,
            y = y + 131,
            width = expBarWidth,
            height = 1,
            textureWidth = expBarWidth / expRatio,
            uOffset = expBarWidthMax - expBarWidth,
            red = 0.2,
            green = 0.65,
            blue = 0.84
        )

        if (pMouseX >= (x + 107.5) && pMouseY >= (y + 6.5) && pMouseX <= ((x + 107.5) + (SIZE_ICON_WIDTH * SCALE)) && pMouseY <= ((y + 6.5) + (SIZE_ICON_HEIGHT * SCALE))) {
            val sizeLabel = if (pokemon.isAlpha) lang("ui.pokemon.alpha") else lang("size_category.prefix", PokemonSizeCategory.translationKey(pokemon.getSizeCategory()).text())
            context.renderTooltip( Minecraft.getInstance().font, sizeLabel, pMouseX, pMouseY)
        }
    }
}
