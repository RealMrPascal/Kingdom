/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.client.gui.pc

import com.cobblemon.mod.common.CobblemonNetwork
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.gui.blitk
import com.cobblemon.mod.common.api.storage.party.PartyPosition
import com.cobblemon.mod.common.api.storage.pc.PCPosition
import com.cobblemon.mod.common.api.storage.pc.PCStore
import com.cobblemon.mod.common.api.text.bold
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.client.CobblemonResources
import com.cobblemon.mod.common.client.gui.pasture.PasturePCGUIConfiguration
import com.cobblemon.mod.common.client.gui.pasture.PastureWidget
import com.cobblemon.mod.common.client.gui.summary.widgets.SoundlessWidget
import com.cobblemon.mod.common.client.render.drawScaledText
import com.cobblemon.mod.common.client.render.gui.PCBoxWallpaperRepository
import com.cobblemon.mod.common.client.settings.ServerSettings
import com.cobblemon.mod.common.client.storage.ClientPC
import com.cobblemon.mod.common.client.storage.ClientParty
import com.cobblemon.mod.common.net.messages.server.storage.SwapPCPartyPokemonPacket
import com.cobblemon.mod.common.net.messages.server.storage.party.MovePartyPokemonPacket
import com.cobblemon.mod.common.net.messages.server.storage.party.ReleasePartyPokemonPacket
import com.cobblemon.mod.common.net.messages.server.storage.party.SwapPartyPokemonPacket
import com.cobblemon.mod.common.net.messages.server.storage.pc.*
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.lang
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvent
import java.util.UUID

class StorageWidget(
    pX: Int, pY: Int,
    val pcGui: PCGUI,
    private val pc: ClientPC,
    private val party: ClientParty
) : SoundlessWidget(pX, pY, WIDTH, HEIGHT, Component.literal("PCWidget")) {

    companion object {
        const val WIDTH = 263
        const val HEIGHT = 155
        const val SCREEN_WIDTH = 174
        const val SCREEN_HEIGHT = 155
        const val BOX_SLOT_START_OFFSET_X = 7
        const val BOX_SLOT_START_OFFSET_Y = 11
        const val PARTY_SLOT_START_OFFSET_X = 193
        const val PARTY_SLOT_START_OFFSET_Y = 8
        const val BOX_SLOT_PADDING = 2
        const val PARTY_SLOT_PADDING = 6

        private val partyPanelResource = cobblemonResource("textures/gui/pc/party_panel.png")
        private val screenOverlayResource = cobblemonResource("textures/gui/pc/pc_screen_overlay.png")
        private val screenGridResource = cobblemonResource("textures/gui/pc/pc_screen_grid.png")
        private val screenGlowResource = cobblemonResource("textures/gui/pc/pc_screen_glow.png")
    }

    private val partySlots = arrayListOf<PartyStorageSlot>()
    private val boxSlots = arrayListOf<BoxStorageSlot>()
    private val releaseButton: ReleaseButton
    private val releaseYesButton: ReleaseConfirmButton
    private val releaseNoButton: ReleaseConfirmButton

    var pastureWidget: PastureWidget? = null

    var displayConfirmRelease = false
    var screenLoaded = false
    var selectedPosition: PartyPosition? = null
    var grabbedSlot: GrabbedStorageSlot? = null

    var multiSelection: PCMultiSelection? = null
    private val multiGrabbedSlots = mutableMapOf<UUID, GrabbedStorageSlot>()
    private var pendingStorageSlotClick: Button? = null
    private var movePending = false
    private var movePendingSince = 0L

    var box = 0
        set(value) {
            field =
                if (value > 0 && value < pc.boxes.size) value // If value is within min and max
                else if (value < 0) pc.boxes.size - 1 // If value is less than zero, wrap around to end
                else 0 // Else it's greater than max, wrap around to start

            CobblemonClient.lastPcBoxViewed = field
            this.setupStorageSlots()
        }

    init {
        this.setupStorageSlots()

        this.releaseButton = ReleaseButton(
            x = x + 194,
            y = y + 124,
            parent = this,
            onPress = {
                if (!displayConfirmRelease && canDeleteSelected()) {
                    displayConfirmRelease = true
                    playSound(CobblemonSounds.PC_CLICK)
                }
            }
        )

        this.releaseYesButton = ReleaseConfirmButton(
            x = x + 190,
            y = y + 131,
            parent = this,
            subKey = "ui.generic.yes",
            onPress = {
                if (canDeleteSelected() && displayConfirmRelease) {
                    val selection = multiSelection
                    if (selection != null) {
                        selection.pokemonEntries().forEach { (column, row, pokemon) ->
                            val position = PCPosition(
                                selection.sourceBox,
                                (selection.sourceRow + row) * 6 + selection.sourceColumn + column
                            )
                            CobblemonNetwork.sendToServer(ReleasePCPokemonPacket(pokemon.uuid, position))
                        }
                    } else {
                        val position = selectedPosition ?: return@ReleaseConfirmButton
                        val pokemon = getSelectedPokemon() ?: return@ReleaseConfirmButton

                        CobblemonNetwork.sendToServer(ReleasePartyPokemonPacket(pokemon.uuid, position))
                    }

                    playSound(CobblemonSounds.PC_RELEASE)
                    resetSelected()
                }
            }
        )

        this.releaseNoButton = ReleaseConfirmButton(
            x = x + 226,
            y = y + 131,
            parent = this,
            subKey = "ui.generic.no",
            onPress = {
                if (displayConfirmRelease) {
                    displayConfirmRelease = false
                    playSound(CobblemonSounds.PC_CLICK)
                }
            }
        )

        if (pcGui.configuration is PasturePCGUIConfiguration) {
            this.pastureWidget = PastureWidget(this, pcGui.configuration, x + 182, y - 19)
        }
    }

    fun canDeleteSelected(): Boolean {
        multiSelection?.let { return it.pokemonEntries().isNotEmpty() }
        return party.filterNotNull().size > 1 && selectedPosition != null && grabbedSlot != null
    }

    fun setupStorageSlots() {
        this.resetStorageSlots()
        var index = 0

        // Box Slots
        val boxStartX = x + BOX_SLOT_START_OFFSET_X
        val boxStartY = y + BOX_SLOT_START_OFFSET_Y + (if (pcGui.displayOptions) 5 else 0)

        for (row in 1..5) {
            for (col in 1..6) {
                BoxStorageSlot(
                    x = boxStartX + ((col - 1) * (StorageSlot.SIZE + BOX_SLOT_PADDING)),
                    y = boxStartY + ((row - 1) * (StorageSlot.SIZE + BOX_SLOT_PADDING)),
                    parent = this,
                    pc = pc,
                    position = PCPosition(box, index),
                    onPress = { pendingStorageSlotClick = it }
                ).also {  widget ->
                    this.addWidget(widget)
                    this.boxSlots.add(widget)
                }
                index++
            }
        }

        // Party Slots
        for (partyIndex in 0..5) {
            var partyX = x + PARTY_SLOT_START_OFFSET_X
            var partyY = y + PARTY_SLOT_START_OFFSET_Y

            if (partyIndex > 0) {
                val isEven = partyIndex % 2 == 0
                val offsetIndex = (partyIndex - (if (isEven) 0 else 1)) / 2
                val offsetX = if (isEven) 0 else (StorageSlot.SIZE + PARTY_SLOT_PADDING)
                val offsetY = if (isEven) 0 else 8

                partyX += offsetX
                partyY += ((StorageSlot.SIZE + PARTY_SLOT_PADDING) * offsetIndex) + offsetY
            }

            PartyStorageSlot(
                x = partyX,
                y = partyY,
                parent = this,
                party = party,
                position = PartyPosition(partyIndex),
                onPress = { pendingStorageSlotClick = it }
            ).also { widget ->
                this.addWidget(widget)
                this.partySlots.add(widget)
            }
        }
    }

    private fun getSelectedPokemon(): Pokemon? {
        val selectedPosition = this.selectedPosition ?: return null
        return party.get(selectedPosition)
    }

    fun getSelectedPokemon(area: PCGUI.SelectionArea): List<BoxStorageSlot> {
        return boxSlots.filter { slot ->
            slot.x < area.right && slot.x + StorageSlot.SIZE > area.left &&
                slot.y < area.bottom && slot.y + StorageSlot.SIZE > area.top &&
                slot.getPokemon()?.let(pcGui.search::passes) == true
        }
    }

    fun clearPendingStorageSlotClick() {
        pendingStorageSlotClick = null
    }

    fun completePendingStorageSlotClick(mouseX: Double, mouseY: Double) {
        val button = pendingStorageSlotClick ?: return
        pendingStorageSlotClick = null
        if (button.isMouseOver(mouseX, mouseY)) {
            onStorageSlotClicked(button)
        }
    }

    fun updateSelection() {
        val area = pcGui.getSelectionArea()
        if (area == null) {
            multiSelection = null
            return
        }

        selectedPosition = null
        grabbedSlot = null
        pcGui.setPreviewPokemon(null)

        val selectedSlots = getSelectedPokemon(area)
        if (selectedSlots.isEmpty()) {
            multiSelection = null
            return
        }

        val minColumn = selectedSlots.minOf { it.position.slot % 6 }
        val maxColumn = selectedSlots.maxOf { it.position.slot % 6 }
        val minRow = selectedSlots.minOf { it.position.slot / 6 }
        val maxRow = selectedSlots.maxOf { it.position.slot / 6 }
        val selection = PCMultiSelection(maxColumn - minColumn + 1, maxRow - minRow + 1, box, minColumn, minRow)

        selectedSlots.forEach { slot ->
            val pokemon = slot.getPokemon() ?: return@forEach
            val slotIndex = slot.position.slot
            val column = slotIndex % 6
            val row = slotIndex / 6
            if (column in minColumn..maxColumn && row in minRow..maxRow) {
                selection.setPokemon(column - minColumn, row - minRow, pokemon)
            }
        }
        playSound(CobblemonSounds.PC_GRAB)

        multiSelection = selection
    }

    private fun moveMultiSelectionTo(destination: PCPosition): Boolean {
        val selection = multiSelection ?: return false

        val width = selection.getHorizontalSize()
        val height = selection.getVerticalSize()
        val destinationColumn = destination.slot % 6
        val destinationRow = destination.slot / 6
        if (destinationColumn + width > 6 || destinationRow + height > 5) return false

        val moves = mutableListOf<PCStore.PCPokemonMove>()
        val selectedSources = mutableSetOf<PCPosition>()

        repeat(height) { row ->
            repeat(width) { column ->
                val pokemon = selection.getPokemon(column, row) ?: return@repeat
                val source = PCPosition(selection.sourceBox, (selection.sourceRow + row) * 6 + selection.sourceColumn + column)
                val target = PCPosition(destination.box, (destinationRow + row) * 6 + destinationColumn + column)
                selectedSources.add(source)
                moves.add(PCStore.PCPokemonMove(pokemon.uuid, source, target))
            }
        }

        if (moves.isEmpty()) return false

        repeat(height) { row ->
            repeat(width) { column ->
                if (selection.getPokemon(column, row) == null) return@repeat
                val target = PCPosition(destination.box, (destinationRow + row) * 6 + destinationColumn + column)
                val displacedPokemon = pc.get(target) ?: return@repeat
                if (target in selectedSources) return@repeat

                val displacedSource = PCPosition(
                    selection.sourceBox,
                    (selection.sourceRow + row) * 6 + selection.sourceColumn + column
                )
                if (pc.get(displacedSource) != null && displacedSource !in selectedSources) return false
                moves.add(PCStore.PCPokemonMove(displacedPokemon.uuid, target, displacedSource))
            }
        }

        if (moves.map { it.newPosition }.toSet().size != moves.size) return false
        MovePCPokemonBatchPacket(moves).sendToServer()
        return true
    }

    fun isInMultiSelection(pokemon: Pokemon, position: PCPosition): Boolean {
        val selection = multiSelection ?: return false
        return selection.sourceBox == position.box && selection.pokemonEntries().any { it.third == pokemon }
    }

    override fun renderWidget(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        updatePendingMove()
        val matrices = context.pose()
        // Party  Label
        if (pcGui.configuration.showParty) {
            blitk(
                matrixStack = context.pose(),
                texture = partyPanelResource,
                x = x + 182,
                y = y - 19,
                width = PCGUI.RIGHT_PANEL_WIDTH,
                height = PCGUI.RIGHT_PANEL_HEIGHT
            )

            drawScaledText(
                context = context,
                font = CobblemonResources.DEFAULT_LARGE,
                text = lang("ui.party").bold(),
                x = x + 213,
                y = y - 15.5,
                centered = true,
                shadow = true
            )

            val pokemonCount = multiSelection?.getPokemonCount() ?: 0

            if (canDeleteSelected() && displayConfirmRelease) {
                drawScaledText(
                    context = context,
                    font = CobblemonResources.DEFAULT_LARGE,
                    text = if (pokemonCount > 1)
                    { lang("ui.pc.release_all").bold() } else { lang("ui.pc.release").bold() },
                    x = x + 223,
                    y = y + 119,
                    centered = true
                )
            }

            this.releaseButton.render(context, mouseX, mouseY, delta)
            this.releaseYesButton.render(context, mouseX, mouseY, delta)
            this.releaseNoButton.render(context, mouseX, mouseY, delta)
        }

        val boxWallpaper = pc.boxes[box].wallpaper
        // Get wallpaper data by matching resource. If box wallpaper has no match, attempt matching alternate wallpaper resource
        val wallpaperData = PCBoxWallpaperRepository.allWallpapers.find { it.first == boxWallpaper } ?: PCBoxWallpaperRepository.allWallpapers.find { it.second == boxWallpaper }
        val screenResource = wallpaperData
            ?: PCBoxWallpaperRepository.allWallpapers.find { it.first == PCBoxWallpaperRepository.defaultWallpaper }
            ?: Triple(PCBoxWallpaperRepository.defaultWallpaper, null, null)

        blitk(
            matrixStack = matrices,
            texture = if (wallpaperData != null) boxWallpaper else screenResource.first,
            x = x,
            y = y,
            width = SCREEN_WIDTH,
            height = SCREEN_HEIGHT,
            alpha = if (screenLoaded) 1F else ((pcGui.ticksElapsed).toFloat() / 10F).coerceIn(0F, 1F)
        )

        if (screenResource.third !== null) {
            blitk(
                matrixStack = matrices,
                texture = screenResource.third,
                x = x - 17,
                y = y - 17,
                width = 208,
                height = 189,
                alpha = if (screenLoaded) 1F else ((pcGui.ticksElapsed).toFloat() / 10F).coerceIn(0F, 1F)
            )
        }

        blitk(
            matrixStack = matrices,
            texture = screenGridResource,
            x = x + 7,
            y = y + if (pcGui.displayOptions) 16 else 11,
            width = 160,
            height = 133
        )

        blitk(
            matrixStack = matrices,
            texture = screenOverlayResource,
            x = x,
            y = y,
            width = SCREEN_WIDTH,
            height = SCREEN_HEIGHT
        )

        if (screenLoaded) {
            this.boxSlots.forEach { slot ->
                slot.render(context, mouseX, mouseY, delta)
                val pokemon = slot.getPokemon()
                if (grabbedSlot == null && slot.isHovered(mouseX, mouseY)
                    && multiSelection == null
                    && pokemon != null && pokemon != pcGui.previewPokemon
                ) {
                    pcGui.setPreviewPokemon(pokemon, pcGui.isPreviewInParty ?: false)
                    pcGui.isPreviewInParty = false
                }
            }
        } else {
            if (pcGui.ticksElapsed >= 10)  screenLoaded = true
        }

        // Party slots
        if (pcGui.configuration.showParty) {
            this.partySlots.forEach { slot ->
                slot.render(context, mouseX, mouseY, delta)
                val pokemon = slot.getPokemon()
                if (grabbedSlot == null && slot.isHovered(mouseX, mouseY)
                    && multiSelection == null
                    && pokemon != null && pokemon != pcGui.previewPokemon
                ) {
                    pcGui.setPreviewPokemon(pokemon, pcGui.isPreviewInParty ?: true)
                    pcGui.isPreviewInParty = true
                } // TODO: Hovering from party to party or pc not saving marks
            }
        }

        pastureWidget?.render(context, mouseX, mouseY, delta)
        matrices.pushPose()
        matrices.translate(0.0, 0.0, 1000.0)
        renderSelectedPokemon(context, mouseX, mouseY, delta)
        matrices.popPose()
    }

    private fun renderSelectedPokemon(context: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        if (movePending) return
        val selection = multiSelection
        if (selection == null) {
            grabbedSlot?.render(context, mouseX, mouseY, delta)
            return
        }

        val slotOffset = StorageSlot.SIZE + BOX_SLOT_PADDING
        selection.pokemonEntries().forEach { (column, row, pokemon) ->
            val grabbed = multiGrabbedSlots.getOrPut(pokemon.uuid) {
                GrabbedStorageSlot(0, 0, this, pokemon)
            }
            grabbed.render(
                context,
                mouseX + column * slotOffset,
                mouseY + row * slotOffset,
                delta
            )
        }
    }

    override fun mouseClicked(pMouseX: Double, pMouseY: Double, pButton: Int): Boolean {
        if (displayConfirmRelease) {
            if (releaseYesButton.isHovered(pMouseX, pMouseY)) releaseYesButton.mouseClicked(pMouseX, pMouseY, pButton)
            if (releaseNoButton.isHovered(pMouseX, pMouseY)) releaseNoButton.mouseClicked(pMouseX, pMouseY, pButton)
        } else {
            if (releaseButton.isHovered(pMouseX, pMouseY)) releaseButton.mouseClicked(pMouseX, pMouseY, pButton)
        }

        pastureWidget?.mouseClicked(pMouseX, pMouseY, pButton)
        return super.mouseClicked(pMouseX, pMouseY, pButton)
    }

    private fun resetStorageSlots() {
        this.partySlots.forEach(this::removeWidget)
        this.partySlots.clear()

        this.boxSlots.forEach(this::removeWidget)
        this.boxSlots.clear()
    }

    private fun playSound(soundEvent: SoundEvent) {
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(soundEvent, 1.0F))
    }

    private fun onStorageSlotClicked(button: Button) {
        // Check if storage slot
        val clickedPosition = when(button) {
            is BoxStorageSlot -> button.position
            is PartyStorageSlot -> button.position
            else -> return
        }

        val clickedPokemon = when (clickedPosition) {
            is PCPosition -> pc.get(clickedPosition)
            is PartyPosition -> party.get(clickedPosition)
            else -> null
        }

        multiSelection?.let { selection ->
            when (clickedPosition) {
                is PCPosition -> {
                    if (clickedPosition.box == selection.sourceBox &&
                        clickedPosition.slot == selection.sourceRow * 6 + selection.sourceColumn
                    ) {
                        resetSelected()
                    } else if (moveMultiSelectionTo(clickedPosition)) {
                        playSound(CobblemonSounds.PC_DROP)
                        movePending = true
                    }
                }
                is PartyPosition -> {
                    val selectedPokemon = selection.pokemonEntries().singleOrNull() ?: return
                    val (column, row, pokemon) = selectedPokemon
                    val source = PCPosition(
                        selection.sourceBox,
                        (selection.sourceRow + row) * 6 + selection.sourceColumn + column
                    )
                    if (pc.get(source) !== pokemon) return
                    val packet = clickedPokemon?.let {
                        SwapPCPartyPokemonPacket(it.uuid, clickedPosition, pokemon.uuid, source)
                    } ?: MovePCPokemonToPartyPacket(pokemon.uuid, source, clickedPosition)
                    packet.sendToServer()
                    playSound(CobblemonSounds.PC_DROP)
                    movePending = true
                }
                else -> Unit
            }
            return
        }

        // Reset release confirmation
        displayConfirmRelease = false

        // Clicking on itself, so unselect position
        if (selectedPosition == clickedPosition) {
            if (grabbedSlot != null) playSound(CobblemonSounds.PC_DROP)
            resetSelected()
            return
        }

        // Check for selecting a Pokémon
        val selectOverride = pcGui.configuration.selectOverride
        if (selectOverride != null) {
            selectOverride(pcGui, clickedPosition, clickedPokemon)
            return
        }

        if (grabbedSlot == null) {
            if (clickedPokemon != null && pcGui.search.passes(clickedPokemon)) {
                val shiftClicked = Screen.hasShiftDown()
                if (shiftClicked) {
                    if (clickedPosition is PCPosition) {
                        val firstEmptySpace = party.slots.indexOfFirst { it == null }
                        if (firstEmptySpace != -1) {
                            val packet = MovePCPokemonToPartyPacket(clickedPokemon.uuid, clickedPosition, PartyPosition(firstEmptySpace))
                            packet.sendToServer()
                            playSound(CobblemonSounds.PC_DROP)
                            return
                        }
                    } else if (clickedPosition is PartyPosition) {
                        if (ServerSettings.preventCompletePartyDeposit && party.count { it != null } == 1) {
                            return
                        }
                        val firstEmptySpace = pc.boxes[box].indexOfFirst { it == null }
                        if (firstEmptySpace != -1) {
                            val packet = MovePartyPokemonToPCPacket(clickedPokemon.uuid, clickedPosition, PCPosition(box, firstEmptySpace))
                            packet.sendToServer()
                            playSound(CobblemonSounds.PC_DROP)
                            return
                        }
                    }
                }

                if (clickedPosition is PCPosition) {
                    val column = clickedPosition.slot % 6
                    val row = clickedPosition.slot / 6
                    multiSelection = PCMultiSelection(1, 1, clickedPosition.box, column, row).also {
                        it.setPokemon(0, 0, clickedPokemon)
                    }
                    playSound(CobblemonSounds.PC_GRAB)
                    return
                } else if (clickedPosition is PartyPosition) {
                    this.selectedPosition = clickedPosition
                    this.pcGui.setPreviewPokemon(clickedPokemon, pcGui.isPreviewInParty ?: false)
                    grabbedSlot = GrabbedStorageSlot(
                        x = button.x,
                        y = button.y,
                        parent = this,
                        pokemon = clickedPokemon
                    )
                    playSound(CobblemonSounds.PC_GRAB)
                }
            }
        } else  {
            val sourcePosition = selectedPosition ?: return
            val selectedPokemon = party.get(sourcePosition) ?: return
            // Party to Box
            if (clickedPosition is PCPosition) {
                if (ServerSettings.preventCompletePartyDeposit && this.party.filterNotNull().size == 1 && clickedPokemon == null) {
                    return
                }
                val packet = clickedPokemon?.let { SwapPCPartyPokemonPacket(selectedPokemon.uuid, sourcePosition, clickedPokemon.uuid, clickedPosition) }
                    ?: MovePartyPokemonToPCPacket(selectedPokemon.uuid, sourcePosition, clickedPosition)
                packet.sendToServer()
                playSound(CobblemonSounds.PC_DROP)
                movePending = true
            }
            // Party to Party
            else if (clickedPosition is PartyPosition) {
                val packet = clickedPokemon?.let { SwapPartyPokemonPacket(it.uuid, clickedPosition, selectedPokemon.uuid, sourcePosition) }
                    ?: MovePartyPokemonPacket(selectedPokemon.uuid, sourcePosition, clickedPosition)
                packet.sendToServer()
                playSound(CobblemonSounds.PC_DROP)
                movePending = true
            }
        }
    }

    fun resetSelected() {
        selectedPosition = null
        grabbedSlot = null
        multiSelection = null
        multiGrabbedSlots.clear()
        displayConfirmRelease = false
        pcGui.setPreviewPokemon(null)
    }

    // annoyingly complex solution, but server/client desync causes flashing when moving pokemon. this should fix it
    // if you can think of a simpler solution, feel free to implement it
    private fun updatePendingMove() {
        if (!movePending) return
        val selection = multiSelection

        if (selection != null) {
            val updated = selection.pokemonEntries().any { (column, row, pokemon) ->
                val source = PCPosition(selection.sourceBox, (selection.sourceRow + row) * 6 + selection.sourceColumn + column)
                pc.get(source)?.uuid != pokemon.uuid
            }
            if (updated) {
                movePending = false
                resetSelected()
            }
            return
        }

        val source = selectedPosition
        val pokemon = grabbedSlot?.getPokemon()
        if (source != null && pokemon != null) {
            if (party.get(source)?.uuid != pokemon.uuid) {
                movePending = false
                resetSelected()
            }
        }
    }
}
