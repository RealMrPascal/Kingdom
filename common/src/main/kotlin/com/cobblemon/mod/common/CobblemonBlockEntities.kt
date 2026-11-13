/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common

import com.cobblemon.mod.common.block.appliances.fridge.CopperFridgeBlockEntity
import com.cobblemon.mod.common.block.appliances.mower.CopperMowerBlockEntity
import com.cobblemon.mod.common.block.appliances.oven.CopperOvenBlockEntity
import com.cobblemon.mod.common.block.appliances.washer.CopperWasherBlockEntity
import com.cobblemon.mod.common.block.entity.*
import com.cobblemon.mod.common.block.habitat.HabitatBlockEntity
import com.cobblemon.mod.common.block.multiblock.FossilMultiblockBuilder
import com.cobblemon.mod.common.platform.PlatformRegistry
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.block.entity.BlockEntityType

object CobblemonBlockEntities : PlatformRegistry<Registry<BlockEntityType<*>>, ResourceKey<Registry<BlockEntityType<*>>>, BlockEntityType<*>>() {

    override val registry: Registry<BlockEntityType<*>> = BuiltInRegistries.BLOCK_ENTITY_TYPE
    override val resourceKey: ResourceKey<Registry<BlockEntityType<*>>> = Registries.BLOCK_ENTITY_TYPE

    @JvmField
    val HEALING_MACHINE: BlockEntityType<HealingMachineBlockEntity> = this.create("healing_machine", BlockEntityType.Builder.of(::HealingMachineBlockEntity, CobblemonBlocks.HEALING_MACHINE).build(null))

    @JvmField
    val PC: BlockEntityType<PCBlockEntity> = this.create("pc", BlockEntityType.Builder.of(::PCBlockEntity, CobblemonBlocks.PC).build(null))

    @JvmField
    val LECTERN: BlockEntityType<LecternBlockEntity> = this.create("lectern", BlockEntityType.Builder.of(::LecternBlockEntity, CobblemonBlocks.LECTERN).build(null))

    @JvmField
    val DISC_SHELF: BlockEntityType<DiscShelfBlockEntity> = this.create("disc_shelf", BlockEntityType.Builder.of(::DiscShelfBlockEntity, CobblemonBlocks.DISC_SHELF).build(null))

    @JvmField
    val BERRY = this.create("berry", BlockEntityType.Builder.of(::BerryBlockEntity, *CobblemonBlocks.berries().values.toTypedArray()).build(null))

    @JvmField
    val PASTURE: BlockEntityType<PokemonPastureBlockEntity> = this.create("pasture", BlockEntityType.Builder.of(::PokemonPastureBlockEntity, CobblemonBlocks.PASTURE).build(null))
    @JvmField
    val SIGN: BlockEntityType<CobblemonSignBlockEntity> = this.create("sign", BlockEntityType.Builder.of(::CobblemonSignBlockEntity, CobblemonBlocks.APRICORN_SIGN, CobblemonBlocks.APRICORN_WALL_SIGN, CobblemonBlocks.SACCHARINE_SIGN, CobblemonBlocks.SACCHARINE_WALL_SIGN).build(null))
    @JvmField
    val HANGING_SIGN: BlockEntityType<CobblemonHangingSignBlockEntity> = this.create("hanging_sign", BlockEntityType.Builder.of(::CobblemonHangingSignBlockEntity, CobblemonBlocks.APRICORN_HANGING_SIGN, CobblemonBlocks.APRICORN_WALL_HANGING_SIGN, CobblemonBlocks.SACCHARINE_HANGING_SIGN, CobblemonBlocks.SACCHARINE_WALL_HANGING_SIGN).build(null))
    @JvmField
    val TM_MACHINE: BlockEntityType<TMMachineBlockEntity> = this.create("tm_machine", BlockEntityType.Builder.of(::TMMachineBlockEntity, CobblemonBlocks.TM_MACHINE).build(null))

    @JvmField
    val HABITAT_BLOCK: BlockEntityType<HabitatBlockEntity> = this.create("habitat_block",
            BlockEntityType.Builder.of(::HabitatBlockEntity, CobblemonBlocks.HABITAT_BLOCK).build(null)
    )

    @JvmField
    val GILDED_CHEST: BlockEntityType<GildedChestBlockEntity> = this.create("chest", BlockEntityType.Builder.of(::GildedChestBlockEntity,
        CobblemonBlocks.GILDED_CHEST,
        CobblemonBlocks.BLUE_GILDED_CHEST,
        CobblemonBlocks.YELLOW_GILDED_CHEST,
        CobblemonBlocks.PINK_GILDED_CHEST,
        CobblemonBlocks.BLACK_GILDED_CHEST,
        CobblemonBlocks.WHITE_GILDED_CHEST,
        CobblemonBlocks.GREEN_GILDED_CHEST,
        CobblemonBlocks.GIMMIGHOUL_CHEST
    ).build(null))

    @JvmField
    val FOSSIL_MULTIBLOCK: BlockEntityType<FossilMultiblockEntity> = this.create("fossil_multiblock",
        BlockEntityType.Builder.of({ pos, state -> FossilMultiblockEntity(pos, state, FossilMultiblockBuilder(pos)) },
            CobblemonBlocks.MONITOR
        ).build(null)
    )

    @JvmField
    val RESTORATION_TANK: BlockEntityType<RestorationTankBlockEntity> = this.create("restoration_tank",
        BlockEntityType.Builder.of({ pos, state -> RestorationTankBlockEntity(pos, state, FossilMultiblockBuilder(pos)) },
            CobblemonBlocks.RESTORATION_TANK
        ).build(null)
    )

    @JvmField
    val FOSSIL_ANALYZER: BlockEntityType<FossilAnalyzerBlockEntity> = this.create("fossil_analyzer",
        BlockEntityType.Builder.of({ pos, state -> FossilAnalyzerBlockEntity(pos, state, FossilMultiblockBuilder(pos)) },
            CobblemonBlocks.FOSSIL_ANALYZER
        ).build(null)
    )

    @JvmField
    val DISPLAY_CASE: BlockEntityType<DisplayCaseBlockEntity> = this.create("display_case",
        BlockEntityType.Builder.of(::DisplayCaseBlockEntity, CobblemonBlocks.DISPLAY_CASE).build(null)
    )

    // TODO after 1.7
//    @JvmField
//    val INCENSE_SWEET: BlockEntityType<SweetIncenseBlockEntity> = this.create("incense_sweet",
//            BlockEntityType.Builder.of(::SweetIncenseBlockEntity, CobblemonBlocks.INCENSE_SWEET).build(null)
//    )

    @JvmField
    val CAMPFIRE: BlockEntityType<CampfireBlockEntity> = this.create("campfire_pot",
            BlockEntityType.Builder.of(::CampfireBlockEntity,
                CobblemonBlocks.CAMPFIRE,
                CobblemonBlocks.SOUL_CAMPFIRE
            ).build(null)
    )

    @JvmField
    val POKE_SNACK: BlockEntityType<PokeSnackBlockEntity> = this.create(
        "poke_snack",
        BlockEntityType.Builder.of(::PokeSnackBlockEntity, CobblemonBlocks.POKE_SNACK, CobblemonBlocks.POKE_CAKE).build(null)
    )

    @JvmField
    val TERRAIN_PLANT: BlockEntityType<TerrainPlantBlockEntity> = this.create(
        "terrain_plant",
        BlockEntityType.Builder.of(::TerrainPlantBlockEntity,
            CobblemonBlocks.VOLTACONIA,
            CobblemonBlocks.LUCIBELL,
            CobblemonBlocks.VERDROOT
        ).build(null)
    )
    @JvmField
    val MISTLEAF_FLOWER: BlockEntityType<MistleafFlowerBlockEntity> = this.create(
        "mistleaf",
        BlockEntityType.Builder.of(::MistleafFlowerBlockEntity,
            CobblemonBlocks.MISTLEAF
        ).build(null)
    )

    @JvmField
    val COPPER_FRIDGE: BlockEntityType<CopperFridgeBlockEntity> = this.create(
        "copper_fridge",
        BlockEntityType.Builder.of(::CopperFridgeBlockEntity,
            CobblemonBlocks.COPPER_FRIDGE,
            CobblemonBlocks.EXPOSED_COPPER_FRIDGE,
            CobblemonBlocks.WEATHERED_COPPER_FRIDGE,
            CobblemonBlocks.OXIDIZED_COPPER_FRIDGE,
            CobblemonBlocks.WAXED_COPPER_FRIDGE,
            CobblemonBlocks.WAXED_EXPOSED_COPPER_FRIDGE,
            CobblemonBlocks.WAXED_WEATHERED_COPPER_FRIDGE,
            CobblemonBlocks.WAXED_OXIDIZED_COPPER_FRIDGE
        ).build(null)
    )

    @JvmField
    val COPPER_WASHER: BlockEntityType<CopperWasherBlockEntity> = this.create(
        "copper_washer",
        BlockEntityType.Builder.of(::CopperWasherBlockEntity,
            CobblemonBlocks.COPPER_WASHER,
            CobblemonBlocks.EXPOSED_COPPER_WASHER,
            CobblemonBlocks.WEATHERED_COPPER_WASHER,
            CobblemonBlocks.OXIDIZED_COPPER_WASHER,
            CobblemonBlocks.WAXED_COPPER_WASHER,
            CobblemonBlocks.WAXED_EXPOSED_COPPER_WASHER,
            CobblemonBlocks.WAXED_WEATHERED_COPPER_WASHER,
            CobblemonBlocks.WAXED_OXIDIZED_COPPER_WASHER
        ).build(null)
    )

    @JvmField
    val COPPER_MOWER: BlockEntityType<CopperMowerBlockEntity> = this.create(
        "copper_mower",
        BlockEntityType.Builder.of(::CopperMowerBlockEntity,
            CobblemonBlocks.COPPER_MOWER,
            CobblemonBlocks.EXPOSED_COPPER_MOWER,
            CobblemonBlocks.WEATHERED_COPPER_MOWER,
            CobblemonBlocks.OXIDIZED_COPPER_MOWER,
            CobblemonBlocks.WAXED_COPPER_MOWER,
            CobblemonBlocks.WAXED_EXPOSED_COPPER_MOWER,
            CobblemonBlocks.WAXED_WEATHERED_COPPER_MOWER,
            CobblemonBlocks.WAXED_OXIDIZED_COPPER_MOWER
        ).build(null)
    )

    @JvmField
    val COPPER_OVEN: BlockEntityType<CopperOvenBlockEntity> = this.create(
        "copper_oven",
        BlockEntityType.Builder.of(::CopperOvenBlockEntity,
            CobblemonBlocks.COPPER_OVEN,
            CobblemonBlocks.EXPOSED_COPPER_OVEN,
            CobblemonBlocks.WEATHERED_COPPER_OVEN,
            CobblemonBlocks.OXIDIZED_COPPER_OVEN,
            CobblemonBlocks.WAXED_COPPER_OVEN,
            CobblemonBlocks.WAXED_EXPOSED_COPPER_OVEN,
            CobblemonBlocks.WAXED_WEATHERED_COPPER_OVEN,
            CobblemonBlocks.WAXED_OXIDIZED_COPPER_OVEN
        ).build(null)
    )
}
