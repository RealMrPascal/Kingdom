/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common

import com.cobblemon.mod.common.api.apricorn.Apricorn
import com.cobblemon.mod.common.api.item.ability.AbilityChanger
import com.cobblemon.mod.common.api.mulch.MulchVariant
import com.cobblemon.mod.common.api.pokeball.PokeBalls
import com.cobblemon.mod.common.api.pokemon.Natures
import com.cobblemon.mod.common.api.pokemon.stats.Stat
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.api.text.blue
import com.cobblemon.mod.common.api.text.gray
import com.cobblemon.mod.common.block.ApricornBlock
import com.cobblemon.mod.common.block.BerryBlock
import com.cobblemon.mod.common.block.MintBlock
import com.cobblemon.mod.common.block.MintBlock.MintType
import com.cobblemon.mod.common.block.campfirepot.CampfirePotColor
import com.cobblemon.mod.common.client.pokedex.PokedexType
import com.cobblemon.mod.common.item.*
import com.cobblemon.mod.common.item.battle.DireHitItem
import com.cobblemon.mod.common.item.battle.GuardSpecItem
import com.cobblemon.mod.common.item.battle.XStatItem
import com.cobblemon.mod.common.item.berry.BerryItem
import com.cobblemon.mod.common.item.berry.FriendshipRaisingBerryItem
import com.cobblemon.mod.common.item.berry.HealingBerryItem
import com.cobblemon.mod.common.item.berry.PPRestoringBerryItem
import com.cobblemon.mod.common.item.berry.PortionHealingBerryItem
import com.cobblemon.mod.common.item.berry.StatusCuringBerryItem
import com.cobblemon.mod.common.item.components.PokemonItemComponent
import com.cobblemon.mod.common.item.interactive.PonigiriItem
import com.cobblemon.mod.common.item.food.SinisterTeaItem
import com.cobblemon.mod.common.item.interactive.*
import com.cobblemon.mod.common.item.interactive.ability.AbilityChangeItem
import com.cobblemon.mod.common.platform.PlatformRegistry
import com.cobblemon.mod.common.pokeball.PokeBall
import com.cobblemon.mod.common.pokemon.IVs
import com.cobblemon.mod.common.pokemon.Nature
import com.cobblemon.mod.common.pokemon.helditem.CobblemonHeldItemManager
import com.cobblemon.mod.common.util.cobblemonResource
import net.minecraft.core.Direction
import net.minecraft.core.Registry
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.Identifier
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.food.FoodProperties
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.BoatItem
import net.minecraft.world.item.HangingSignItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.Item.Properties
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.Rarity
import net.minecraft.world.item.SmithingTemplateItem
import net.minecraft.world.item.StandingAndWallBlockItem
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.Consumables
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SaplingBlock
import java.util.function.Consumer

@Suppress("unused", "SameParameterValue")
object CobblemonItems : PlatformRegistry<Registry<Item>, ResourceKey<Registry<Item>>, Item>() {
    override val registry: Registry<Item> = BuiltInRegistries.ITEM
    override val resourceKey: ResourceKey<Registry<Item>> = Registries.ITEM

    @JvmField
    val NPC_EDITOR = this.create("npc_editor", CobblemonItem(emptyProperties("npc_editor").stacksTo(1)))

    @JvmField
    val pokeBalls = mutableListOf<PokeBallItem>()
    @JvmField
    val POKE_BALL = pokeBallItem(PokeBalls.POKE_BALL)
    @JvmField
    val CITRINE_BALL = pokeBallItem(PokeBalls.CITRINE_BALL)
    @JvmField
    val VERDANT_BALL = pokeBallItem(PokeBalls.VERDANT_BALL)
    @JvmField
    val AZURE_BALL = pokeBallItem(PokeBalls.AZURE_BALL)
    @JvmField
    val ROSEATE_BALL = pokeBallItem(PokeBalls.ROSEATE_BALL)
    @JvmField
    val SLATE_BALL = pokeBallItem(PokeBalls.SLATE_BALL)
    @JvmField
    val PREMIER_BALL = pokeBallItem(PokeBalls.PREMIER_BALL)
    @JvmField
    val GREAT_BALL = pokeBallItem(PokeBalls.GREAT_BALL)
    @JvmField
    val ULTRA_BALL = pokeBallItem(PokeBalls.ULTRA_BALL)
    @JvmField
    val SAFARI_BALL = pokeBallItem(PokeBalls.SAFARI_BALL)
    @JvmField
    val FAST_BALL = pokeBallItem(PokeBalls.FAST_BALL)
    @JvmField
    val LEVEL_BALL = pokeBallItem(PokeBalls.LEVEL_BALL)
    @JvmField
    val LURE_BALL = pokeBallItem(PokeBalls.LURE_BALL)
    @JvmField
    val HEAVY_BALL = pokeBallItem(PokeBalls.HEAVY_BALL)
    @JvmField
    val LOVE_BALL = pokeBallItem(PokeBalls.LOVE_BALL)
    @JvmField
    val FRIEND_BALL = pokeBallItem(PokeBalls.FRIEND_BALL)
    @JvmField
    val MOON_BALL = pokeBallItem(PokeBalls.MOON_BALL)
    @JvmField
    val SPORT_BALL = pokeBallItem(PokeBalls.SPORT_BALL)
    @JvmField
    val PARK_BALL = pokeBallItem(PokeBalls.PARK_BALL)
    @JvmField
    val NET_BALL = pokeBallItem(PokeBalls.NET_BALL)
    @JvmField
    val DIVE_BALL = pokeBallItem(PokeBalls.DIVE_BALL)
    @JvmField
    val NEST_BALL = pokeBallItem(PokeBalls.NEST_BALL)
    @JvmField
    val REPEAT_BALL = pokeBallItem(PokeBalls.REPEAT_BALL)
    @JvmField
    val TIMER_BALL = pokeBallItem(PokeBalls.TIMER_BALL)
    @JvmField
    val LUXURY_BALL = pokeBallItem(PokeBalls.LUXURY_BALL)
    @JvmField
    val DUSK_BALL = pokeBallItem(PokeBalls.DUSK_BALL)
    @JvmField
    val HEAL_BALL = pokeBallItem(PokeBalls.HEAL_BALL)
    @JvmField
    val QUICK_BALL = pokeBallItem(PokeBalls.QUICK_BALL)
    @JvmField
    val DREAM_BALL = pokeBallItem(PokeBalls.DREAM_BALL)
    @JvmField
    val BEAST_BALL = pokeBallItem(PokeBalls.BEAST_BALL)
    @JvmField
    val MASTER_BALL = pokeBallItem(PokeBalls.MASTER_BALL)
    @JvmField
    val CHERISH_BALL = pokeBallItem(PokeBalls.CHERISH_BALL)
    @JvmField
    val ANCIENT_POKE_BALL = pokeBallItem(PokeBalls.ANCIENT_POKE_BALL)
    @JvmField
    val ANCIENT_CITRINE_BALL = pokeBallItem(PokeBalls.ANCIENT_CITRINE_BALL)
    @JvmField
    val ANCIENT_VERDANT_BALL = pokeBallItem(PokeBalls.ANCIENT_VERDANT_BALL)
    @JvmField
    val ANCIENT_AZURE_BALL = pokeBallItem(PokeBalls.ANCIENT_AZURE_BALL)
    @JvmField
    val ANCIENT_ROSEATE_BALL = pokeBallItem(PokeBalls.ANCIENT_ROSEATE_BALL)
    @JvmField
    val ANCIENT_SLATE_BALL = pokeBallItem(PokeBalls.ANCIENT_SLATE_BALL)
    @JvmField
    val ANCIENT_IVORY_BALL = pokeBallItem(PokeBalls.ANCIENT_IVORY_BALL)
    @JvmField
    val ANCIENT_GREAT_BALL = pokeBallItem(PokeBalls.ANCIENT_GREAT_BALL)
    @JvmField
    val ANCIENT_ULTRA_BALL = pokeBallItem(PokeBalls.ANCIENT_ULTRA_BALL)
    @JvmField
    val ANCIENT_FEATHER_BALL = pokeBallItem(PokeBalls.ANCIENT_FEATHER_BALL)
    @JvmField
    val ANCIENT_WING_BALL = pokeBallItem(PokeBalls.ANCIENT_WING_BALL)
    @JvmField
    val ANCIENT_JET_BALL = pokeBallItem(PokeBalls.ANCIENT_JET_BALL)
    @JvmField
    val ANCIENT_HEAVY_BALL = pokeBallItem(PokeBalls.ANCIENT_HEAVY_BALL)
    @JvmField
    val ANCIENT_LEADEN_BALL = pokeBallItem(PokeBalls.ANCIENT_LEADEN_BALL)
    @JvmField
    val ANCIENT_GIGATON_BALL = pokeBallItem(PokeBalls.ANCIENT_GIGATON_BALL)
    @JvmField
    val ANCIENT_ORIGIN_BALL = pokeBallItem(PokeBalls.ANCIENT_ORIGIN_BALL)

    val pokedexes = mutableListOf<PokedexItem>()
    @JvmField
    val POKEDEX_RED = pokedexItem(PokedexType.RED)
    @JvmField
    val POKEDEX_YELLOW = pokedexItem(PokedexType.YELLOW)
    @JvmField
    val POKEDEX_GREEN = pokedexItem(PokedexType.GREEN)
    @JvmField
    val POKEDEX_BLUE = pokedexItem(PokedexType.BLUE)
    @JvmField
    val POKEDEX_PINK = pokedexItem(PokedexType.PINK)
    @JvmField
    val POKEDEX_BLACK = pokedexItem(PokedexType.BLACK)
    @JvmField
    val POKEDEX_WHITE = pokedexItem(PokedexType.WHITE)

    val campfire_pots = mutableListOf<CampfirePotItem>()
    @JvmField
    val CAMPFIRE_POT_RED = campfirePotItem(CobblemonBlocks.RED_CAMPFIRE_POT, CampfirePotColor.RED)
    @JvmField
    val CAMPFIRE_POT_YELLOW = campfirePotItem(CobblemonBlocks.YELLOW_CAMPFIRE_POT, CampfirePotColor.YELLOW)
    @JvmField
    val CAMPFIRE_POT_GREEN = campfirePotItem(CobblemonBlocks.GREEN_CAMPFIRE_POT, CampfirePotColor.GREEN)
    @JvmField
    val CAMPFIRE_POT_BLUE = campfirePotItem(CobblemonBlocks.BLUE_CAMPFIRE_POT, CampfirePotColor.BLUE)
    @JvmField
    val CAMPFIRE_POT_PINK = campfirePotItem(CobblemonBlocks.PINK_CAMPFIRE_POT, CampfirePotColor.PINK)
    @JvmField
    val CAMPFIRE_POT_BLACK = campfirePotItem(CobblemonBlocks.BLACK_CAMPFIRE_POT, CampfirePotColor.BLACK)
    @JvmField
    val CAMPFIRE_POT_WHITE = campfirePotItem(CobblemonBlocks.WHITE_CAMPFIRE_POT, CampfirePotColor.WHITE)

    @JvmField
    val HEARTY_GRAINS = compostableItem("hearty_grains", BlockItem(CobblemonBlocks.HEARTY_GRAINS, emptyProperties("hearty_grains").useItemDescriptionPrefix().rarity(Rarity.COMMON)))
    @JvmField
    val HEARTY_GRAIN_BALE = compostableBlockItem("hearty_grain_bale", CobblemonBlocks.HEARTY_GRAIN_BALE, 0.85f)

    @JvmField
    val TATAMI_BLOCK = blockItem("tatami_block", CobblemonBlocks.TATAMI_BLOCK)
    @JvmField
    val TATAMI_MAT = blockItem("tatami_mat", CobblemonBlocks.TATAMI_MAT)

    @JvmField
    val VIVICHOKE = compostableItem("vivichoke", CobblemonItem(emptyProperties("vivichoke")), 0.80f)

    @JvmField
    val VIVICHOKE_SEEDS = compostableItem("vivichoke_seeds", VivichokeItem(CobblemonBlocks.VIVICHOKE_SEEDS, emptyProperties("vivichoke_seeds")), 0.30f)

    @JvmField
    val RED_APRICORN = apricornItem("red", CobblemonBlocks.RED_APRICORN)
    @JvmField
    val YELLOW_APRICORN = apricornItem("yellow", CobblemonBlocks.YELLOW_APRICORN)
    @JvmField
    val GREEN_APRICORN = apricornItem("green", CobblemonBlocks.GREEN_APRICORN)
    @JvmField
    val BLUE_APRICORN = apricornItem("blue", CobblemonBlocks.BLUE_APRICORN)
    @JvmField
    val PINK_APRICORN = apricornItem("pink", CobblemonBlocks.PINK_APRICORN)
    @JvmField
    val BLACK_APRICORN = apricornItem("black", CobblemonBlocks.BLACK_APRICORN)
    @JvmField
    val WHITE_APRICORN = apricornItem("white", CobblemonBlocks.WHITE_APRICORN)

    @JvmField
    val RED_APRICORN_SEED = apricornSeedItem("red", CobblemonBlocks.RED_APRICORN_SAPLING, CobblemonBlocks.RED_APRICORN)
    @JvmField
    val YELLOW_APRICORN_SEED = apricornSeedItem("yellow", CobblemonBlocks.YELLOW_APRICORN_SAPLING, CobblemonBlocks.YELLOW_APRICORN)
    @JvmField
    val GREEN_APRICORN_SEED = apricornSeedItem("green", CobblemonBlocks.GREEN_APRICORN_SAPLING, CobblemonBlocks.GREEN_APRICORN)
    @JvmField
    val BLUE_APRICORN_SEED = apricornSeedItem("blue", CobblemonBlocks.BLUE_APRICORN_SAPLING, CobblemonBlocks.BLUE_APRICORN)
    @JvmField
    val PINK_APRICORN_SEED = apricornSeedItem("pink", CobblemonBlocks.PINK_APRICORN_SAPLING, CobblemonBlocks.PINK_APRICORN)
    @JvmField
    val BLACK_APRICORN_SEED = apricornSeedItem("black",CobblemonBlocks.BLACK_APRICORN_SAPLING, CobblemonBlocks.BLACK_APRICORN)
    @JvmField
    val WHITE_APRICORN_SEED = apricornSeedItem("white", CobblemonBlocks.WHITE_APRICORN_SAPLING, CobblemonBlocks.WHITE_APRICORN)

    @JvmField
    val APRICORN_LOG = blockItem("apricorn_log", CobblemonBlocks.APRICORN_LOG)
    @JvmField
    val STRIPPED_APRICORN_LOG = blockItem("stripped_apricorn_log", CobblemonBlocks.STRIPPED_APRICORN_LOG)
    @JvmField
    val APRICORN_WOOD = blockItem("apricorn_wood", CobblemonBlocks.APRICORN_WOOD)
    @JvmField
    val STRIPPED_APRICORN_WOOD = blockItem("stripped_apricorn_wood", CobblemonBlocks.STRIPPED_APRICORN_WOOD)
    @JvmField
    val APRICORN_PLANKS = blockItem("apricorn_planks", CobblemonBlocks.APRICORN_PLANKS)
    @JvmField
    val APRICORN_LEAVES = compostableBlockItem("apricorn_leaves", CobblemonBlocks.APRICORN_LEAVES, 0.30f)
    @JvmField
    val APRICORN_BOAT = this.create("apricorn_boat", BoatItem(CobblemonEntities.APRICORN_BOAT, emptyProperties("apricorn_boat").stacksTo(1)))
    @JvmField
    val APRICORN_CHEST_BOAT = this.create("apricorn_chest_boat", BoatItem(CobblemonEntities.APRICORN_CHEST_BOAT, emptyProperties("apricorn_chest_boat").stacksTo(1)))

    @JvmField
    val APRICORN_DOOR = blockItem("apricorn_door", CobblemonBlocks.APRICORN_DOOR)
    @JvmField
    val APRICORN_TRAPDOOR = blockItem("apricorn_trapdoor", CobblemonBlocks.APRICORN_TRAPDOOR)
    @JvmField
    val APRICORN_FENCE = blockItem("apricorn_fence", CobblemonBlocks.APRICORN_FENCE)
    @JvmField
    val APRICORN_FENCE_GATE = blockItem("apricorn_fence_gate", CobblemonBlocks.APRICORN_FENCE_GATE)
    @JvmField
    val APRICORN_BUTTON = blockItem("apricorn_button", CobblemonBlocks.APRICORN_BUTTON)
    @JvmField
    val APRICORN_PRESSURE_PLATE = blockItem("apricorn_pressure_plate", CobblemonBlocks.APRICORN_PRESSURE_PLATE)
    @JvmField
    val APRICORN_SLAB = blockItem("apricorn_slab", CobblemonBlocks.APRICORN_SLAB)
    @JvmField
    val APRICORN_STAIRS = blockItem("apricorn_stairs", CobblemonBlocks.APRICORN_STAIRS)
    @JvmField
    val APRICORN_SIGN = this.create("apricorn_sign", StandingAndWallBlockItem(CobblemonBlocks.APRICORN_SIGN, CobblemonBlocks.APRICORN_WALL_SIGN, Direction.DOWN, emptyProperties("apricorn_sign").stacksTo(16).signText()))
    @JvmField
    val APRICORN_HANGING_SIGN = this.create("apricorn_hanging_sign", HangingSignItem(CobblemonBlocks.APRICORN_HANGING_SIGN, CobblemonBlocks.APRICORN_WALL_HANGING_SIGN, emptyProperties("apricorn_hanging_sign").signText().stacksTo(16)))
    @JvmField
    val GILDED_CHEST = this.create("gilded_chest", BlockItem(CobblemonBlocks.GILDED_CHEST, emptyProperties("gilded_chest")))
    @JvmField
    val BLUE_GILDED_CHEST = this.create("blue_gilded_chest", BlockItem(CobblemonBlocks.BLUE_GILDED_CHEST, emptyProperties("blue_gilded_chest")))
    @JvmField
    val YELLOW_GILDED_CHEST = this.create("yellow_gilded_chest", BlockItem(CobblemonBlocks.YELLOW_GILDED_CHEST, emptyProperties("yellow_gilded_chest")))
    @JvmField
    val PINK_GILDED_CHEST = this.create("pink_gilded_chest", BlockItem(CobblemonBlocks.PINK_GILDED_CHEST, emptyProperties("pink_gilded_chest")))
    @JvmField
    val BLACK_GILDED_CHEST = this.create("black_gilded_chest", BlockItem(CobblemonBlocks.BLACK_GILDED_CHEST, emptyProperties("black_gilded_chest")))
    @JvmField
    val WHITE_GILDED_CHEST = this.create("white_gilded_chest", BlockItem(CobblemonBlocks.WHITE_GILDED_CHEST, emptyProperties("white_gilded_chest")))
    @JvmField
    val GREEN_GILDED_CHEST = this.create("green_gilded_chest", BlockItem(CobblemonBlocks.GREEN_GILDED_CHEST, emptyProperties("green_gilded_chest")))
    @JvmField
    val GIMMIGHOUL_CHEST = this.create("gimmighoul_chest", BlockItem(CobblemonBlocks.GIMMIGHOUL_CHEST, emptyProperties("gimmighoul_chest")))

    // Saccharines
    @JvmField
    val SACCHARINE_LOG = blockItem("saccharine_log", CobblemonBlocks.SACCHARINE_LOG)
    @JvmField
    val SACCHARINE_LOG_SLATHERED = blockItem("saccharine_log_slathered", CobblemonBlocks.SACCHARINE_LOG_SLATHERED)
    @JvmField
    val STRIPPED_SACCHARINE_LOG = blockItem("stripped_saccharine_log", CobblemonBlocks.STRIPPED_SACCHARINE_LOG)
    @JvmField
    val SACCHARINE_WOOD = blockItem("saccharine_wood", CobblemonBlocks.SACCHARINE_WOOD)
    @JvmField
    val STRIPPED_SACCHARINE_WOOD = blockItem("stripped_saccharine_wood", CobblemonBlocks.STRIPPED_SACCHARINE_WOOD)
    @JvmField
    val SACCHARINE_PLANKS = blockItem("saccharine_planks", CobblemonBlocks.SACCHARINE_PLANKS)
    @JvmField
    val SACCHARINE_LEAVES = compostableBlockItem("saccharine_leaves", CobblemonBlocks.SACCHARINE_LEAVES, 0.35f)
    @JvmField
    val SACCHARINE_BOAT = this.create("saccharine_boat", BoatItem(CobblemonEntities.SACCHARINE_BOAT, emptyProperties("saccharine_boat").stacksTo(1)))
    @JvmField
    val SACCHARINE_CHEST_BOAT = this.create("saccharine_chest_boat", BoatItem(CobblemonEntities.SACCHARINE_CHEST_BOAT, emptyProperties("saccharine_chest_boat").stacksTo(1)))

    @JvmField
    val SACCHARINE_DOOR = blockItem("saccharine_door", CobblemonBlocks.SACCHARINE_DOOR)
    @JvmField
    val SACCHARINE_TRAPDOOR = blockItem("saccharine_trapdoor", CobblemonBlocks.SACCHARINE_TRAPDOOR)
    @JvmField
    val SACCHARINE_FENCE = blockItem("saccharine_fence", CobblemonBlocks.SACCHARINE_FENCE)
    @JvmField
    val SACCHARINE_FENCE_GATE = blockItem("saccharine_fence_gate", CobblemonBlocks.SACCHARINE_FENCE_GATE)
    @JvmField
    val SACCHARINE_BUTTON = blockItem("saccharine_button", CobblemonBlocks.SACCHARINE_BUTTON)
    @JvmField
    val SACCHARINE_PRESSURE_PLATE = blockItem("saccharine_pressure_plate", CobblemonBlocks.SACCHARINE_PRESSURE_PLATE)
    @JvmField
    val SACCHARINE_SLAB = blockItem("saccharine_slab", CobblemonBlocks.SACCHARINE_SLAB)
    @JvmField
    val SACCHARINE_STAIRS = blockItem("saccharine_stairs", CobblemonBlocks.SACCHARINE_STAIRS)
    @JvmField
    val SACCHARINE_SIGN = this.create("saccharine_sign", StandingAndWallBlockItem( CobblemonBlocks.SACCHARINE_SIGN, CobblemonBlocks.SACCHARINE_WALL_SIGN, Direction.DOWN, emptyProperties("saccharine_sign").stacksTo(16).signText()))
    @JvmField
    val SACCHARINE_HANGING_SIGN = this.create("saccharine_hanging_sign", HangingSignItem(CobblemonBlocks.SACCHARINE_HANGING_SIGN, CobblemonBlocks.SACCHARINE_WALL_HANGING_SIGN, emptyProperties("saccharine_hanging_sign").stacksTo(16).signText()))
    @JvmField
    val SACCHARINE_SAPLING = compostableBlockItem("saccharine_sapling", CobblemonBlocks.SACCHARINE_SAPLING, 0.30f)

//    @JvmField
//    val BUGWORT = compostableBlockItem("bugwort", CobblemonBlocks.BUGWORT) // TODO after 1.7
    @JvmField
    val POKE_BAIT = noSettingsItem("poke_bait")

    @JvmField
    val POKE_CAKE = this.create("poke_cake", BlockItem(CobblemonBlocks.POKE_CAKE, emptyProperties("poke_cake").stacksTo(1)))
    @JvmField
    val POKE_SNACK = this.create("poke_snack", BlockItem(CobblemonBlocks.POKE_SNACK, emptyProperties("poke_snack").stacksTo(16)))

    val aprijuices = mutableListOf<AprijuiceItem>()
    @JvmField
    val APRIJUICE_RED = aprijuiceItem(Apricorn.RED)
    @JvmField
    val APRIJUICE_YELLOW = aprijuiceItem(Apricorn.YELLOW)
    @JvmField
    val APRIJUICE_GREEN = aprijuiceItem(Apricorn.GREEN)
    @JvmField
    val APRIJUICE_BLUE = aprijuiceItem(Apricorn.BLUE)
    @JvmField
    val APRIJUICE_PINK = aprijuiceItem(Apricorn.PINK)
    @JvmField
    val APRIJUICE_BLACK = aprijuiceItem(Apricorn.BLACK)
    @JvmField
    val APRIJUICE_WHITE = aprijuiceItem(Apricorn.WHITE)

    @JvmField
    val PONIGIRI = this.create("ponigiri", PonigiriItem(emptyProperties("ponigiri")
        .stacksTo(64)
        .food(FoodProperties.Builder()
            .nutrition(2)
            .saturationModifier(0.55f)
            .build())))

    @JvmField
    val SINISTER_TEA = this.create("sinister_tea", SinisterTeaItem(emptyProperties("sinister_tea")
        .stacksTo(16)
        .food(FoodProperties.Builder()
            .alwaysEdible()
            .nutrition(0)
            .saturationModifier(0.0f)
            .build(), Consumables.DEFAULT_DRINK)
        .usingConvertsTo(Items.BOWL)))

    // @JvmField
    // val POKE_PUFF = pokepuffItem("poke_puff")

    // FOODS
    @JvmField
    val SWEET_HEART = noSettingsItem("sweet_heart") // TODO make a SweetHeartItem class for breeding purposes

    @JvmField
    val TASTY_TAIL = foodItem("tasty_tail", 3, 0.3f)

    @JvmField
    val PEWTER_CRUNCHIES = regionalFoodItem("pewter_crunchies", 64, 7, 0.3f, false)
    @JvmField
    val RAGE_CANDY_BAR = regionalFoodItem("rage_candy_bar", 64, 8, 0.2f, false)
    @JvmField
    val LAVA_COOKIE = regionalFoodItem("lava_cookie", 64, 2, 0.3f, false)
    @JvmField
    val OLD_GATEAU = regionalFoodItem("old_gateau", 64, 9, 0.1f, false)
    @JvmField
    val CASTELIACONE = regionalFoodItem("casteliacone", 64, 5, 0.3f, false)
    @JvmField
    val LUMIOSE_GALETTE = regionalFoodItem("lumiose_galette", 64, 4, 0.4f, false)
    @JvmField
    val BIG_MALASADA = regionalFoodItem("big_malasada", 64, 7, 0.3f, false)
    @JvmField
    val SMOKED_TAIL_CURRY = regionalFoodItem("smoked_tail_curry", 64, 10, 0.6f, false)
    @JvmField
    val JUBILIFE_MUFFIN = regionalFoodItem("jubilife_muffin", 64, 7, 0.3f, false)
    @JvmField
    val OPEN_FACED_SANDWICH = regionalFoodItem("open_faced_sandwich", 64, 13, 0.5f, false)

    // todo we might need to wait on these for later? These impact battles and may be harder to do
    /*@JvmField
    val CHOICE_DUMPLING = noSettingsItem("choice_dumpling") // todo make a ChoiceDumpingItem class for battle purposes
    @JvmField
    val SWAP_SNACK = noSettingsItem("swap_snack") // todo make a SwapSnackItem class for battle purposes
    @JvmField
    val TWICE_SPICED_BEETROOT = noSettingsItem("twice_spiced_beetroot") // todo make a TwiceSpiceBeetrootItem class for battle purposes
*/
    @JvmField
    val POTATO_MOCHI = this.create("potato_mochi", CobblemonItem(emptyProperties("potato_mochi").stacksTo(64)
        .food(FoodProperties.Builder()
            .nutrition(4)
            .saturationModifier(0.4F)
            .build())))
    @JvmField
    val CANDIED_APPLE = this.create("candied_apple",  CobblemonItem(emptyProperties("candied_apple").stacksTo(64)
        .usingConvertsTo(Items.STICK)
        .food(FoodProperties.Builder()
            .nutrition(6)
            .saturationModifier(0.2F)
            .build())))
    @JvmField
    val CANDIED_BERRY = this.create("candied_berry",  CobblemonItem(emptyProperties("candied_berry").stacksTo(64)
        .usingConvertsTo(Items.STICK)
        .food(FoodProperties.Builder()
            .nutrition(5)
            .saturationModifier(0.22F)
            .build())))

    //@JvmField
    //val SCATTER_BANG = this.create("scatter_bang", ScatterBangItem(Item.Settings()))
    //@JvmField
    //val STICKY_GLOB = this.create("sticky_glob", StickyGlobItem(Item.Settings()))

    @JvmField
    val RESTORATION_TANK = blockItem("restoration_tank", CobblemonBlocks.RESTORATION_TANK)
    @JvmField
    val FOSSIL_ANALYZER = blockItem("fossil_analyzer", CobblemonBlocks.FOSSIL_ANALYZER)
    @JvmField
    val MONITOR = blockItem("monitor", CobblemonBlocks.MONITOR)
    @JvmField
    val DAMAGED_MONITOR = blockItem("damaged_monitor", CobblemonBlocks.DAMAGED_MONITOR)
    @JvmField
    val HEALING_MACHINE = blockItem("healing_machine", CobblemonBlocks.HEALING_MACHINE, Rarity.UNCOMMON)
    @JvmField
    val PC = blockItem("pc", CobblemonBlocks.PC)
    @JvmField
    val TM_MACHINE = blockItem("tm_machine", CobblemonBlocks.TM_MACHINE)
    @JvmField
    val DISC_SHELF = blockItem("disc_shelf", CobblemonBlocks.DISC_SHELF)
    @JvmField
    val PASTURE = blockItem("pasture", CobblemonBlocks.PASTURE)
    @JvmField
    val DISPLAY_CASE = blockItem("display_case", CobblemonBlocks.DISPLAY_CASE)
//    @JvmField
//    val INCENSE_SWEET = blockItem("incense_sweet", CobblemonBlocks.INCENSE_SWEET) // TODO after 1.7


    // Evolution items
    @JvmField val LINK_CABLE = this.create("link_cable", LinkCableItem(emptyProperties("link_cable")))
    @JvmField val DRAGON_SCALE = noSettingsItem("dragon_scale")
    @JvmField val METAL_COAT = itemNameBlockItem("metal_coat", CobblemonBlocks.METAL_COAT)
    @JvmField val UPGRADE = itemNameBlockItem("upgrade", CobblemonBlocks.UPGRADE)
    @JvmField val DUBIOUS_DISC = itemNameBlockItem("dubious_disc", CobblemonBlocks.DUBIOUS_DISC)
    @JvmField val DEEP_SEA_SCALE = noSettingsItem("deep_sea_scale")
    @JvmField val DEEP_SEA_TOOTH = noSettingsItem("deep_sea_tooth")
    @JvmField val ELECTIRIZER = itemNameBlockItem("electirizer", CobblemonBlocks.ELECTIRIZER)
    @JvmField val MAGMARIZER = itemNameBlockItem("magmarizer", CobblemonBlocks.MAGMARIZER)
    @JvmField val OVAL_STONE = noSettingsItem("oval_stone")
    @JvmField val PROTECTOR = noSettingsItem("protector")
    @JvmField val REAPER_CLOTH = noSettingsItem("reaper_cloth")
    @JvmField val PRISM_SCALE = noSettingsItem("prism_scale")
    @JvmField val SACHET = itemNameBlockItem("sachet", CobblemonBlocks.SACHET)
    @JvmField val WHIPPED_DREAM = foodItem("whipped_dream", 8, 0.3f)
    @JvmField val STRAWBERRY_SWEET = foodItem("strawberry_sweet", 6, 0.125f)
    @JvmField val LOVE_SWEET = foodItem("love_sweet", 6, 0.125f)
    @JvmField val BERRY_SWEET = foodItem("berry_sweet", 6, 0.125f)
    @JvmField val CLOVER_SWEET = foodItem("clover_sweet", 6, 0.125f)
    @JvmField val FLOWER_SWEET = foodItem("flower_sweet", 6, 0.125f)
    @JvmField val STAR_SWEET = foodItem("star_sweet", 6, 0.125f)
    @JvmField val RIBBON_SWEET = foodItem("ribbon_sweet", 6, 0.125f)
    @JvmField val CHIPPED_POT = itemNameBlockItem("chipped_pot", CobblemonBlocks.CHIPPED_POT)
    @JvmField val CRACKED_POT = itemNameBlockItem("cracked_pot", CobblemonBlocks.CRACKED_POT)
    @JvmField val MASTERPIECE_TEACUP = itemNameBlockItem("masterpiece_teacup", CobblemonBlocks.MASTERPIECE_TEACUP)
    @JvmField val UNREMARKABLE_TEACUP = itemNameBlockItem("unremarkable_teacup", CobblemonBlocks.UNREMARKABLE_TEACUP)
    @JvmField val SWEET_APPLE = compostableItem("sweet_apple", foodItem("sweet_apple", 4, 0.3f), 0.65f)
    @JvmField val TART_APPLE = compostableItem("tart_apple", foodItem("tart_apple", 4, 0.3f), 0.65f)
    @JvmField val SYRUPY_APPLE = compostableItem("syrupy_apple", foodItem("syrupy_apple", 4, 0.3f), 0.65f)
    @JvmField val GALARICA_CUFF = itemNameBlockItem("galarica_cuff", CobblemonBlocks.GALARICA_CUFF)
    @JvmField val BLACK_AUGURITE = noSettingsItem("black_augurite")
    @JvmField val PEAT_BLOCK = noSettingsItem("peat_block")
    @JvmField val RAZOR_CLAW = noSettingsItem("razor_claw")
    @JvmField val RAZOR_FANG = noSettingsItem("razor_fang")
    @JvmField val AUSPICIOUS_ARMOR = heldItem("auspicious_armor")
    @JvmField val MALICIOUS_ARMOR = heldItem("malicious_armor")
    @JvmField val METAL_ALLOY = noSettingsItem("metal_alloy")
    @JvmField val SCROLL_OF_DARKNESS = noSettingsItem("scroll_of_darkness")
    @JvmField val SCROLL_OF_WATERS = noSettingsItem("scroll_of_waters")

    @JvmField val WHITE_PLAQUE = blockItem("white_plaque", CobblemonBlocks.WHITE_PLAQUE)
    @JvmField val LIGHT_GRAY_PLAQUE = blockItem("light_gray_plaque", CobblemonBlocks.LIGHT_GRAY_PLAQUE)
    @JvmField val GRAY_PLAQUE = blockItem("gray_plaque", CobblemonBlocks.GRAY_PLAQUE)
    @JvmField val BLACK_PLAQUE = blockItem("black_plaque", CobblemonBlocks.BLACK_PLAQUE)
    @JvmField val BROWN_PLAQUE = blockItem("brown_plaque", CobblemonBlocks.BROWN_PLAQUE)
    @JvmField val RED_PLAQUE = blockItem("red_plaque", CobblemonBlocks.RED_PLAQUE)
    @JvmField val ORANGE_PLAQUE = blockItem("orange_plaque", CobblemonBlocks.ORANGE_PLAQUE)
    @JvmField val YELLOW_PLAQUE = blockItem("yellow_plaque", CobblemonBlocks.YELLOW_PLAQUE)
    @JvmField val LIME_PLAQUE = blockItem("lime_plaque", CobblemonBlocks.LIME_PLAQUE)
    @JvmField val GREEN_PLAQUE = blockItem("green_plaque", CobblemonBlocks.GREEN_PLAQUE)
    @JvmField val CYAN_PLAQUE = blockItem("cyan_plaque", CobblemonBlocks.CYAN_PLAQUE)
    @JvmField val LIGHT_BLUE_PLAQUE = blockItem("light_blue_plaque", CobblemonBlocks.LIGHT_BLUE_PLAQUE)
    @JvmField val BLUE_PLAQUE = blockItem("blue_plaque", CobblemonBlocks.BLUE_PLAQUE)
    @JvmField val PURPLE_PLAQUE = blockItem("purple_plaque", CobblemonBlocks.PURPLE_PLAQUE)
    @JvmField val MAGENTA_PLAQUE = blockItem("magenta_plaque", CobblemonBlocks.MAGENTA_PLAQUE)
    @JvmField val PINK_PLAQUE = blockItem("pink_plaque", CobblemonBlocks.PINK_PLAQUE)

    private val berries = mutableMapOf<Identifier, BerryItem>()
    // Plants
    @JvmField val CHERI_BERRY = berryItem("cheri_berry", StatusCuringBerryItem(CobblemonBlocks.CHERI_BERRY, emptyProperties("cheri_berry"), Statuses.PARALYSIS))
    @JvmField val CHESTO_BERRY = berryItem("chesto_berry", StatusCuringBerryItem(CobblemonBlocks.CHESTO_BERRY, emptyProperties("chesto_berry"), Statuses.SLEEP))
    @JvmField val PECHA_BERRY = berryItem("pecha_berry", StatusCuringBerryItem(CobblemonBlocks.PECHA_BERRY, emptyProperties("pecha_berry"), Statuses.POISON, Statuses.POISON_BADLY))
    @JvmField val RAWST_BERRY = berryItem("rawst_berry", StatusCuringBerryItem(CobblemonBlocks.RAWST_BERRY, emptyProperties("rawst_berry"), Statuses.BURN))
    @JvmField val ASPEAR_BERRY = berryItem("aspear_berry", StatusCuringBerryItem(CobblemonBlocks.ASPEAR_BERRY, emptyProperties("aspear_berry"), Statuses.FROZEN))
    @JvmField val LEPPA_BERRY = berryItem("leppa_berry", PPRestoringBerryItem(CobblemonBlocks.LEPPA_BERRY, emptyProperties("leppa_berry")) { CobblemonMechanics.berries.ppRestoreAmount })
    @JvmField val ORAN_BERRY = berryItem("oran_berry", HealingBerryItem(CobblemonBlocks.ORAN_BERRY, emptyProperties("oran_berry")) { CobblemonMechanics.berries.oranRestoreAmount })
    @JvmField val PERSIM_BERRY = berryItem("persim_berry", StatusCuringBerryItem(CobblemonBlocks.PERSIM_BERRY, emptyProperties("persim_berry"), Statuses.CONFUSE))
    @JvmField val LUM_BERRY = berryItem("lum_berry", StatusCuringBerryItem(CobblemonBlocks.LUM_BERRY, emptyProperties("lum_berry"), *(Statuses.getPersistentStatuses().toTypedArray() + Statuses.CONFUSE)))
    @JvmField val SITRUS_BERRY = berryItem("sitrus_berry", HealingBerryItem(CobblemonBlocks.SITRUS_BERRY, emptyProperties("sitrus_berry")) { CobblemonMechanics.berries.sitrusHealAmount })
    @JvmField val EGGANT_BERRY = berryItem("eggant_berry", StatusCuringBerryItem(CobblemonBlocks.EGGANT_BERRY, emptyProperties("eggant_berry"), Statuses.ATTRACT))
    @JvmField val FIGY_BERRY = berryItem("figy_berry", PortionHealingBerryItem(CobblemonBlocks.FIGY_BERRY, true, emptyProperties("figy_berry")) { CobblemonMechanics.berries.portionHealRatio })
    @JvmField val WIKI_BERRY = berryItem("wiki_berry", PortionHealingBerryItem(CobblemonBlocks.WIKI_BERRY, true, emptyProperties("wiki_berry")) { CobblemonMechanics.berries.portionHealRatio })
    @JvmField val MAGO_BERRY = berryItem("mago_berry", PortionHealingBerryItem(CobblemonBlocks.MAGO_BERRY, true, emptyProperties("mago_berry")) { CobblemonMechanics.berries.portionHealRatio })
    @JvmField val AGUAV_BERRY = berryItem("aguav_berry", PortionHealingBerryItem(CobblemonBlocks.AGUAV_BERRY, true, emptyProperties("aguav_berry")) { CobblemonMechanics.berries.portionHealRatio })
    @JvmField val IAPAPA_BERRY = berryItem("iapapa_berry", PortionHealingBerryItem(CobblemonBlocks.IAPAPA_BERRY, true, emptyProperties("iapapa_berry")) { CobblemonMechanics.berries.portionHealRatio })
    @JvmField val RAZZ_BERRY = berryItem("razz", CobblemonBlocks.RAZZ_BERRY)
    @JvmField val BLUK_BERRY = berryItem("bluk", CobblemonBlocks.BLUK_BERRY)
    @JvmField val NANAB_BERRY = berryItem("nanab", CobblemonBlocks.NANAB_BERRY)
    @JvmField val WEPEAR_BERRY = berryItem("wepear", CobblemonBlocks.WEPEAR_BERRY)
    @JvmField val PINAP_BERRY = berryItem("pinap", CobblemonBlocks.PINAP_BERRY)
    @JvmField val POMEG_BERRY = berryItem("pomeg_berry", FriendshipRaisingBerryItem(CobblemonBlocks.POMEG_BERRY, Stats.HP, emptyProperties("pomeg_berry")))
    @JvmField val KELPSY_BERRY = berryItem("kelpsy_berry", FriendshipRaisingBerryItem(CobblemonBlocks.KELPSY_BERRY, Stats.ATTACK, emptyProperties("kelpsy_berry")))
    @JvmField val QUALOT_BERRY = berryItem("qualot_berry", FriendshipRaisingBerryItem(CobblemonBlocks.QUALOT_BERRY, Stats.DEFENCE, emptyProperties("qualot_berry")))
    @JvmField val HONDEW_BERRY = berryItem("hondew_berry", FriendshipRaisingBerryItem(CobblemonBlocks.HONDEW_BERRY, Stats.SPECIAL_ATTACK, emptyProperties("hondew_berry")))
    @JvmField val GREPA_BERRY = berryItem("grepa_berry", FriendshipRaisingBerryItem(CobblemonBlocks.GREPA_BERRY, Stats.SPECIAL_DEFENCE, emptyProperties("grepa_berry")))
    @JvmField val TAMATO_BERRY = berryItem("tamato_berry", FriendshipRaisingBerryItem(CobblemonBlocks.TAMATO_BERRY, Stats.SPEED, emptyProperties("tamato_berry")))
    @JvmField val TOUGA_BERRY = berryItem("touga", CobblemonBlocks.TOUGA_BERRY)
    @JvmField val CORNN_BERRY = berryItem("cornn", CobblemonBlocks.CORNN_BERRY)
    @JvmField val MAGOST_BERRY = berryItem("magost", CobblemonBlocks.MAGOST_BERRY)
    @JvmField val RABUTA_BERRY = berryItem("rabuta", CobblemonBlocks.RABUTA_BERRY)
    @JvmField val NOMEL_BERRY = berryItem("nomel", CobblemonBlocks.NOMEL_BERRY)
    @JvmField val SPELON_BERRY = berryItem("spelon", CobblemonBlocks.SPELON_BERRY)
    @JvmField val PAMTRE_BERRY = berryItem("pamtre", CobblemonBlocks.PAMTRE_BERRY)
    @JvmField val WATMEL_BERRY = berryItem("watmel", CobblemonBlocks.WATMEL_BERRY)
    @JvmField val DURIN_BERRY = berryItem("durin", CobblemonBlocks.DURIN_BERRY)
    @JvmField val BELUE_BERRY = berryItem("belue", CobblemonBlocks.BELUE_BERRY)
    @JvmField val OCCA_BERRY = berryItem("occa", CobblemonBlocks.OCCA_BERRY)
    @JvmField val PASSHO_BERRY = berryItem("passho", CobblemonBlocks.PASSHO_BERRY)
    @JvmField val WACAN_BERRY = berryItem("wacan", CobblemonBlocks.WACAN_BERRY)
    @JvmField val RINDO_BERRY = berryItem("rindo", CobblemonBlocks.RINDO_BERRY)
    @JvmField val YACHE_BERRY = berryItem("yache", CobblemonBlocks.YACHE_BERRY)
    @JvmField val CHOPLE_BERRY = berryItem("chople", CobblemonBlocks.CHOPLE_BERRY)
    @JvmField val KEBIA_BERRY = berryItem("kebia", CobblemonBlocks.KEBIA_BERRY)
    @JvmField val SHUCA_BERRY = berryItem("shuca", CobblemonBlocks.SHUCA_BERRY)
    @JvmField val COBA_BERRY = berryItem("coba", CobblemonBlocks.COBA_BERRY)
    @JvmField val PAYAPA_BERRY = berryItem("payapa", CobblemonBlocks.PAYAPA_BERRY)
    @JvmField val TANGA_BERRY = berryItem("tanga", CobblemonBlocks.TANGA_BERRY)
    @JvmField val CHARTI_BERRY = berryItem("charti", CobblemonBlocks.CHARTI_BERRY)
    @JvmField val KASIB_BERRY = berryItem("kasib", CobblemonBlocks.KASIB_BERRY)
    @JvmField val HABAN_BERRY = berryItem("haban", CobblemonBlocks.HABAN_BERRY)
    @JvmField val COLBUR_BERRY = berryItem("colbur", CobblemonBlocks.COLBUR_BERRY)
    @JvmField val BABIRI_BERRY = berryItem("babiri", CobblemonBlocks.BABIRI_BERRY)
    @JvmField val CHILAN_BERRY = berryItem("chilan", CobblemonBlocks.CHILAN_BERRY)
    @JvmField val LIECHI_BERRY = berryItem("liechi", CobblemonBlocks.LIECHI_BERRY)
    @JvmField val GANLON_BERRY = berryItem("ganlon", CobblemonBlocks.GANLON_BERRY)
    @JvmField val SALAC_BERRY = berryItem("salac", CobblemonBlocks.SALAC_BERRY)
    @JvmField val PETAYA_BERRY = berryItem("petaya", CobblemonBlocks.PETAYA_BERRY)
    @JvmField val APICOT_BERRY = berryItem("apicot", CobblemonBlocks.APICOT_BERRY)
    @JvmField val LANSAT_BERRY = berryItem("lansat", CobblemonBlocks.LANSAT_BERRY)
    @JvmField val STARF_BERRY = berryItem("starf", CobblemonBlocks.STARF_BERRY)
    @JvmField val ENIGMA_BERRY = berryItem("enigma", CobblemonBlocks.ENIGMA_BERRY)
    @JvmField val MICLE_BERRY = berryItem("micle", CobblemonBlocks.MICLE_BERRY)
    @JvmField val CUSTAP_BERRY = berryItem("custap", CobblemonBlocks.CUSTAP_BERRY)
    @JvmField val JABOCA_BERRY = berryItem("jaboca", CobblemonBlocks.JABOCA_BERRY)
    @JvmField val ROWAP_BERRY = berryItem("rowap", CobblemonBlocks.ROWAP_BERRY)
    @JvmField val ROSELI_BERRY = berryItem("roseli", CobblemonBlocks.ROSELI_BERRY)
    @JvmField val KEE_BERRY = berryItem("kee", CobblemonBlocks.KEE_BERRY)
    @JvmField val MARANGA_BERRY = berryItem("maranga", CobblemonBlocks.MARANGA_BERRY)
    @JvmField val HOPO_BERRY = berryItem("hopo_berry", PPRestoringBerryItem(CobblemonBlocks.HOPO_BERRY, emptyProperties("hopo_berry")) { CobblemonMechanics.berries.ppRestoreAmount })

    @JvmField val BERRY_JUICE = this.create("berry_juice", BerryJuiceItem(emptyProperties("berry_juice")))

    @JvmField
    val HABITAT_BLOCK = blockItem("habitat_block", CobblemonBlocks.HABITAT_BLOCK)

    @JvmField
    val GALARICA_NUTS = compostableItemNameBlockItem("galarica_nuts", CobblemonBlocks.GALARICA_NUT_BUSH)

    // Hyper Training Items
    val hyperTrainingItems = mutableListOf<HyperTrainingItem>()
    @JvmField
    val HEALTH_CANDY = hyperTrainingItem("health_candy", 1, setOf(Stats.HP), 0..IVs.MAX_VALUE)
    @JvmField
    val MIGHTY_CANDY = hyperTrainingItem("mighty_candy", 1, setOf(Stats.ATTACK), 0..IVs.MAX_VALUE)
    @JvmField
    val TOUGH_CANDY = hyperTrainingItem("tough_candy", 1, setOf(Stats.DEFENCE), 0..IVs.MAX_VALUE)
    @JvmField
    val SMART_CANDY = hyperTrainingItem("smart_candy", 1, setOf(Stats.SPECIAL_ATTACK), 0..IVs.MAX_VALUE)
    @JvmField
    val COURAGE_CANDY = hyperTrainingItem("courage_candy", 1, setOf(Stats.SPECIAL_DEFENCE), 0..IVs.MAX_VALUE)
    @JvmField
    val QUICK_CANDY = hyperTrainingItem("quick_candy", 1, setOf(Stats.SPEED), 0..IVs.MAX_VALUE)
    @JvmField
    val SICKLY_CANDY = hyperTrainingItem("sickly_candy", -1, setOf(Stats.HP), 0..IVs.MAX_VALUE)
    @JvmField
    val WEAK_CANDY = hyperTrainingItem("weak_candy", -1, setOf(Stats.ATTACK), 0..IVs.MAX_VALUE)
    @JvmField
    val BRITTLE_CANDY = hyperTrainingItem("brittle_candy", -1, setOf(Stats.DEFENCE), 0..IVs.MAX_VALUE)
    @JvmField
    val NUMB_CANDY = hyperTrainingItem("numb_candy", -1, setOf(Stats.SPECIAL_ATTACK), 0..IVs.MAX_VALUE)
    @JvmField
    val COWARD_CANDY = hyperTrainingItem("coward_candy", -1, setOf(Stats.SPECIAL_DEFENCE), 0..IVs.MAX_VALUE)
    @JvmField
    val SLOW_CANDY = hyperTrainingItem("slow_candy", -1, setOf(Stats.SPEED), 0..IVs.MAX_VALUE)

    // Medicine
    @JvmField
    val RARE_CANDY = candyItem("rare_candy", Rarity.RARE) { _, pokemon -> pokemon.getExperienceToNextLevel() }
    @JvmField
    val EXPERIENCE_CANDY_XS = candyItem("exp_candy_xs") { _, _ -> CandyItem.DEFAULT_XS_CANDY_YIELD }
    @JvmField
    val EXPERIENCE_CANDY_S = candyItem("exp_candy_s") { _, _ -> CandyItem.DEFAULT_S_CANDY_YIELD }
    @JvmField
    val EXPERIENCE_CANDY_M = candyItem("exp_candy_m") { _, _ -> CandyItem.DEFAULT_M_CANDY_YIELD }
    @JvmField
    val EXPERIENCE_CANDY_L = candyItem("exp_candy_l") { _, _ -> CandyItem.DEFAULT_L_CANDY_YIELD }
    @JvmField
    val EXPERIENCE_CANDY_XL = candyItem("exp_candy_xl") { _, _ -> CandyItem.DEFAULT_XL_CANDY_YIELD }
    @JvmField
    val CALCIUM = this.create("calcium", VitaminItem(Stats.SPECIAL_ATTACK, CobblemonBlocks.CALCIUM, emptyProperties("calcium")))
    @JvmField
    val CARBOS = this.create("carbos", VitaminItem(Stats.SPEED, CobblemonBlocks.CARBOS, emptyProperties("carbos")))
    @JvmField
    val HP_UP = this.create("hp_up", VitaminItem(Stats.HP, CobblemonBlocks.HP_UP, emptyProperties("hp_up")))
    @JvmField
    val IRON = this.create("iron", VitaminItem(Stats.DEFENCE, CobblemonBlocks.IRON, emptyProperties("iron")))
    @JvmField
    val PROTEIN = this.create("protein", VitaminItem(Stats.ATTACK, CobblemonBlocks.PROTEIN, emptyProperties("protein")))
    @JvmField
    val ZINC = this.create("zinc", VitaminItem(Stats.SPECIAL_DEFENCE, CobblemonBlocks.ZINC, emptyProperties("zinc")))
    @JvmField
    val HEALTH_MOCHI = this.create("health_mochi", MochiItem(Stats.HP, emptyProperties("health_mochi")))
    @JvmField
    val MUSCLE_MOCHI = this.create("muscle_mochi", MochiItem(Stats.ATTACK, emptyProperties("muscle_mochi")))
    @JvmField
    val RESIST_MOCHI = this.create("resist_mochi", MochiItem(Stats.DEFENCE, emptyProperties("resist_mochi")))
    @JvmField
    val GENIUS_MOCHI = this.create("genius_mochi", MochiItem(Stats.SPECIAL_ATTACK, emptyProperties("genius_mochi")))
    @JvmField
    val CLEVER_MOCHI = this.create("clever_mochi", MochiItem(Stats.SPECIAL_DEFENCE, emptyProperties("clever_mochi")))
    @JvmField
    val SWIFT_MOCHI = this.create("swift_mochi", MochiItem(Stats.SPEED, emptyProperties("swift_mochi")))
    @JvmField
    val FRESH_START_MOCHI = this.create("fresh_start_mochi", FreshStartMochiItem(emptyProperties("fresh_start_mochi")))
    @JvmField
    val GENIUS_FEATHER = this.create("genius_feather", FeatherItem(Stats.SPECIAL_ATTACK, emptyProperties("genius_feather")))
    @JvmField
    val SWIFT_FEATHER = this.create("swift_feather", FeatherItem(Stats.SPEED, emptyProperties("swift_feather")))
    @JvmField
    val HEALTH_FEATHER = this.create("health_feather", FeatherItem(Stats.HP, emptyProperties("health_feather")))
    @JvmField
    val RESIST_FEATHER = this.create("resist_feather", FeatherItem(Stats.DEFENCE, emptyProperties("resist_feather")))
    @JvmField
    val MUSCLE_FEATHER = this.create("muscle_feather", FeatherItem(Stats.ATTACK, emptyProperties("muscle_feather")))
    @JvmField
    val CLEVER_FEATHER = this.create("clever_feather", FeatherItem(Stats.SPECIAL_DEFENCE, emptyProperties("clever_feather")))
    @JvmField
    val MEDICINAL_LEEK = heldItem("medicinal_leek", MedicinalLeekItem(CobblemonBlocks.MEDICINAL_LEEK, emptyProperties("medicinal_leek")
        .component(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD)
        .food(FoodProperties.Builder().nutrition(1).saturationModifier(0.2f).build())), "leek")
    @JvmField
    val ROASTED_LEEK = compostableItem("roasted_leek", CobblemonItem(emptyProperties("roasted_leek")
        .component(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD)
        .food(FoodProperties.Builder().nutrition(3).saturationModifier(0.2f).build())), 0.85f)
    @JvmField
    val VIVICHOKE_DIP = this.create("vivichoke_dip", object : CobblemonItem(emptyProperties("vivichoke_dip").stacksTo(1)
        .food(FoodProperties.Builder()
            .nutrition(10)
            .saturationModifier(0.6F)
            .alwaysEdible()
            .build(), Consumables.defaultFood()
                .onConsume(ApplyStatusEffectsConsumeEffect(MobEffectInstance(MobEffects.ABSORPTION, 900, 0), 1F))
                .build())
            .usingConvertsTo(Items.BOWL)) {
        override fun finishUsingItem(stack: ItemStack, world: Level, user: LivingEntity): ItemStack {
            user.removeAllEffects()
            return super.finishUsingItem(stack, world, user)
        }
    })
    @JvmField
    val ENERGY_ROOT = compostableItem("energy_root", EnergyRootItem(CobblemonBlocks.ENERGY_ROOT, emptyProperties("energy_root").useItemDescriptionPrefix()), 0.65f)
    @JvmField
    val REVIVAL_HERB = compostableItem("revival_herb", RevivalHerbItem(CobblemonBlocks.REVIVAL_HERB, emptyProperties("revival_herb").useItemDescriptionPrefix()))
    @JvmField
    val PEP_UP_FLOWER = compostableBlockItem("pep_up_flower", CobblemonBlocks.PEP_UP_FLOWER)
    @JvmField
    val MEDICINAL_BREW = itemNameBlockItem("medicinal_brew", CobblemonBlocks.MEDICINAL_BREW)
    @JvmField
    val REMEDY = compostableItem("remedy", RemedyItem(RemedyItem.NORMAL, emptyProperties("remedy")), 0.65f)
    @JvmField
    val FINE_REMEDY = compostableItem("fine_remedy", RemedyItem(RemedyItem.FINE, emptyProperties("fine_remedy")), 0.85f)
    @JvmField
    val SUPERB_REMEDY = compostableItem("superb_remedy", RemedyItem(RemedyItem.SUPERB, emptyProperties("superb_remedy")), 1f)
    @JvmField
    val MOOMOO_MILK = this.create("moomoo_milk", MoomooMilk(emptyProperties("moomoo_milk").craftRemainder(Items.GLASS_BOTTLE).stacksTo((16)), CobblemonBlocks.MOOMOO_MILK))

    @JvmField
    val POTION = this.create("potion", PotionItem(PotionType.POTION, CobblemonBlocks.POTION, emptyProperties("potion")))
    @JvmField
    val SUPER_POTION = this.create("super_potion", PotionItem(PotionType.SUPER_POTION, CobblemonBlocks.SUPER_POTION, emptyProperties("super_potion")))
    @JvmField
    val HYPER_POTION = this.create("hyper_potion", PotionItem(PotionType.HYPER_POTION, CobblemonBlocks.HYPER_POTION, emptyProperties("hyper_potion")))
    @JvmField
    val MAX_POTION = this.create("max_potion", PotionItem(PotionType.MAX_POTION, CobblemonBlocks.MAX_POTION, emptyProperties("max_potion")))
    @JvmField
    val FULL_RESTORE = this.create("full_restore", PotionItem(PotionType.FULL_RESTORE, CobblemonBlocks.FULL_RESTORE, emptyProperties("full_restore")))

    @JvmField
    val HEAL_POWDER = this.create("heal_powder", HealPowderItem(emptyProperties("heal_powder")))
    @JvmField
    val LEEK_AND_POTATO_STEW = this.create("leek_and_potato_stew", CobblemonItem(emptyProperties("leek_and_potato_stew").food(FoodProperties.Builder().nutrition(6).saturationModifier(0.6f).build()).usingConvertsTo(Items.BOWL).stacksTo(1)))
    @JvmField
    val REVIVE = this.create("revive", ReviveItem(max = false, emptyProperties("revive")))
    @JvmField
    val MAX_REVIVE = this.create("max_revive", ReviveItem(max = true, emptyProperties("max_revive").rarity(Rarity.UNCOMMON)))
    @JvmField
    val PP_UP = this.create("pp_up", PPUpItem(1, CobblemonBlocks.PP_UP, emptyProperties("pp_up")))
    @JvmField
    val PP_MAX = this.create("pp_max", PPUpItem(3, CobblemonBlocks.PP_MAX, emptyProperties("pp_max")))

    @JvmField
    val RED_MINT_SEEDS = mintSeed("red", MintType.RED.getCropBlock())
    @JvmField
    val RED_MINT_LEAF = compostableItemNameBlockItem("red_mint_leaf", CobblemonBlocks.RED_MINT_LEAF_LITTER, 0.50f)
    @JvmField
    val BLUE_MINT_SEEDS = mintSeed("blue", MintType.BLUE.getCropBlock())
    @JvmField
    val BLUE_MINT_LEAF = compostableItemNameBlockItem("blue_mint_leaf", CobblemonBlocks.BLUE_MINT_LEAF_LITTER, 0.50f)
    @JvmField
    val CYAN_MINT_SEEDS = mintSeed("cyan", MintType.CYAN.getCropBlock())
    @JvmField
    val CYAN_MINT_LEAF = compostableItemNameBlockItem("cyan_mint_leaf", CobblemonBlocks.CYAN_MINT_LEAF_LITTER, 0.50f)
    @JvmField
    val PINK_MINT_SEEDS = mintSeed("pink", MintType.PINK.getCropBlock())
    @JvmField
    val PINK_MINT_LEAF = compostableItemNameBlockItem("pink_mint_leaf", CobblemonBlocks.PINK_MINT_LEAF_LITTER, 0.50f)
    @JvmField
    val GREEN_MINT_SEEDS = mintSeed("green", MintType.GREEN.getCropBlock())
    @JvmField
    val GREEN_MINT_LEAF = compostableItemNameBlockItem("green_mint_leaf", CobblemonBlocks.GREEN_MINT_LEAF_LITTER, 0.50f)
    @JvmField
    val WHITE_MINT_SEEDS = mintSeed("white", MintType.WHITE.getCropBlock())
    @JvmField
    val WHITE_MINT_LEAF = compostableItemNameBlockItem("white_mint_leaf", CobblemonBlocks.WHITE_MINT_LEAF_LITTER, 0.50f)

    val mints = mutableMapOf<String, MintItem>()

    @JvmField
    val LONELY_MINT = mintItem("lonely_mint", Natures.LONELY)
    @JvmField
    val ADAMANT_MINT = mintItem("adamant_mint", Natures.ADAMANT)
    @JvmField
    val NAUGHTY_MINT = mintItem("naughty_mint", Natures.NAUGHTY)
    @JvmField
    val BRAVE_MINT = mintItem("brave_mint", Natures.BRAVE)
    @JvmField
    val BOLD_MINT = mintItem("bold_mint", Natures.BOLD)
    @JvmField
    val IMPISH_MINT = mintItem("impish_mint", Natures.IMPISH)
    @JvmField
    val LAX_MINT = mintItem("lax_mint", Natures.LAX)
    @JvmField
    val RELAXED_MINT = mintItem("relaxed_mint", Natures.RELAXED)
    @JvmField
    val MODEST_MINT = mintItem("modest_mint", Natures.MODEST)
    @JvmField
    val MILD_MINT = mintItem("mild_mint", Natures.MILD)
    @JvmField
    val RASH_MINT = mintItem("rash_mint", Natures.RASH)
    @JvmField
    val QUIET_MINT = mintItem("quiet_mint", Natures.QUIET)
    @JvmField
    val CALM_MINT = mintItem("calm_mint", Natures.CALM)
    @JvmField
    val GENTLE_MINT = mintItem("gentle_mint", Natures.GENTLE)
    @JvmField
    val CAREFUL_MINT = mintItem("careful_mint", Natures.CAREFUL)
    @JvmField
    val SASSY_MINT = mintItem("sassy_mint", Natures.SASSY)
    @JvmField
    val TIMID_MINT = mintItem("timid_mint", Natures.TIMID)
    @JvmField
    val HASTY_MINT = mintItem("hasty_mint", Natures.HASTY)
    @JvmField
    val JOLLY_MINT = mintItem("jolly_mint", Natures.JOLLY)
    @JvmField
    val NAIVE_MINT = mintItem("naive_mint", Natures.NAIVE)
    @JvmField
    val SERIOUS_MINT = mintItem("serious_mint", Natures.SERIOUS)

    @JvmField val X_ACCURACY = this.create("x_${Stats.ACCURACY.identifier.path}", XStatItem(Stats.ACCURACY, block = CobblemonBlocks.X_ACCURACY, properties = emptyProperties("x_${Stats.ACCURACY.identifier.path}")))
    @JvmField val X_ATTACK = this.create("x_${Stats.ATTACK.identifier.path}", XStatItem(Stats.ATTACK, block = CobblemonBlocks.X_ATTACK, properties = emptyProperties("x_${Stats.ATTACK.identifier.path}")))
    @JvmField val X_DEFENSE = this.create("x_${Stats.DEFENCE.identifier.path}", XStatItem(Stats.DEFENCE, block = CobblemonBlocks.X_DEFENSE, properties = emptyProperties("x_${Stats.DEFENCE.identifier.path}")))
    @JvmField val X_SP_ATK = this.create("x_${Stats.SPECIAL_ATTACK.identifier.path}", XStatItem(Stats.SPECIAL_ATTACK, block = CobblemonBlocks.X_SP_ATK, properties = emptyProperties("x_${Stats.SPECIAL_ATTACK.identifier.path}")))
    @JvmField val X_SP_DEF = this.create("x_${Stats.SPECIAL_DEFENCE.identifier.path}", XStatItem(Stats.SPECIAL_DEFENCE, block = CobblemonBlocks.X_SP_DEF, properties = emptyProperties("x_${Stats.SPECIAL_DEFENCE.identifier.path}")))
    @JvmField val X_SPEED = this.create("x_${Stats.SPEED.identifier.path}", XStatItem(Stats.SPEED, block = CobblemonBlocks.X_SPEED, properties = emptyProperties("x_${Stats.SPEED.identifier.path}")))

    @JvmField val DIRE_HIT = this.create("dire_hit", DireHitItem(CobblemonBlocks.DIRE_HIT, emptyProperties("dire_hit")))
    @JvmField val GUARD_SPEC = this.create("guard_spec", GuardSpecItem(CobblemonBlocks.GUARD_SPEC, emptyProperties("guard_spec")))

    @JvmField val FULL_HEAL = this.create("full_heal", StatusCureItem("item.cobblemon.full_heal", *Statuses.getPersistentStatuses().toTypedArray(), block = CobblemonBlocks.FULL_HEAL, properties = emptyProperties("full_heal")))
    @JvmField val ANTIDOTE = this.create("antidote", StatusCureItem("item.cobblemon.antidote", Statuses.POISON, Statuses.POISON_BADLY, block = CobblemonBlocks.ANTIDOTE, properties = emptyProperties("antidote")))
    @JvmField val AWAKENING = this.create("awakening", StatusCureItem("item.cobblemon.awakening", Statuses.SLEEP, block = CobblemonBlocks.AWAKENING, properties = emptyProperties("awakening")))
    @JvmField val BURN_HEAL = this.create("burn_heal", StatusCureItem("item.cobblemon.burn_heal", Statuses.BURN, block = CobblemonBlocks.BURN_HEAL, properties = emptyProperties("burn_heal")))
    @JvmField val ICE_HEAL = this.create("ice_heal", StatusCureItem("item.cobblemon.ice_heal", Statuses.FROZEN, block = CobblemonBlocks.ICE_HEAL, properties = emptyProperties("ice_heal")))
    @JvmField val PARALYZE_HEAL = this.create("paralyze_heal", StatusCureItem("item.cobblemon.paralyze_heal", Statuses.PARALYSIS, block = CobblemonBlocks.PARALYZE_HEAL, properties = emptyProperties("paralyze_heal")))

    @JvmField val ETHER = this.create("ether", EtherItem(max = false, CobblemonBlocks.ETHER, emptyProperties("ether")))
    @JvmField val MAX_ETHER = this.create("max_ether", EtherItem(max = true, CobblemonBlocks.MAX_ETHER, emptyProperties("max_ether").rarity(Rarity.UNCOMMON)))
    @JvmField val ELIXIR = this.create("elixir", ElixirItem(max = false, CobblemonBlocks.ELIXIR, emptyProperties("elixir")))
    @JvmField val MAX_ELIXIR = this.create("max_elixir", ElixirItem(max = true, CobblemonBlocks.MAX_ELIXIR, emptyProperties("max_elixir").rarity(Rarity.UNCOMMON)))

    @JvmField
    val ABILITY_CAPSULE = this.create("ability_capsule", AbilityChangeItem(AbilityChanger.COMMON_ABILITY, emptyProperties("ability_capsule").rarity(Rarity.RARE)))
    @JvmField
    val ABILITY_PATCH = this.create("ability_patch", AbilityChangeItem(AbilityChanger.HIDDEN_ABILITY, emptyProperties("ability_patch").rarity(Rarity.EPIC)))

    /**
     * Evolution Ores and Stones
     */
    @JvmField
    val DAWN_STONE_ORE = blockItem("dawn_stone_ore", CobblemonBlocks.DAWN_STONE_ORE)
    @JvmField
    val DUSK_STONE_ORE = blockItem("dusk_stone_ore", CobblemonBlocks.DUSK_STONE_ORE)
    @JvmField
    val FIRE_STONE_ORE = blockItem("fire_stone_ore", CobblemonBlocks.FIRE_STONE_ORE)
    @JvmField
    val ICE_STONE_ORE = blockItem("ice_stone_ore", CobblemonBlocks.ICE_STONE_ORE)
    @JvmField
    val LEAF_STONE_ORE = blockItem("leaf_stone_ore", CobblemonBlocks.LEAF_STONE_ORE)
    @JvmField
    val MOON_STONE_ORE = blockItem("moon_stone_ore", CobblemonBlocks.MOON_STONE_ORE)
    @JvmField
    val SHINY_STONE_ORE = blockItem("shiny_stone_ore", CobblemonBlocks.SHINY_STONE_ORE)
    @JvmField
    val SUN_STONE_ORE = blockItem("sun_stone_ore", CobblemonBlocks.SUN_STONE_ORE)
    @JvmField
    val TERRACOTTA_SUN_STONE_ORE = blockItem("terracotta_sun_stone_ore", CobblemonBlocks.TERRACOTTA_SUN_STONE_ORE)
    @JvmField
    val THUNDER_STONE_ORE = blockItem("thunder_stone_ore", CobblemonBlocks.THUNDER_STONE_ORE)
    @JvmField
    val WATER_STONE_ORE = blockItem("water_stone_ore", CobblemonBlocks.WATER_STONE_ORE)
    @JvmField
    val DEEPSLATE_DAWN_STONE_ORE = blockItem("deepslate_dawn_stone_ore", CobblemonBlocks.DEEPSLATE_DAWN_STONE_ORE)
    @JvmField
    val DEEPSLATE_DUSK_STONE_ORE = blockItem("deepslate_dusk_stone_ore", CobblemonBlocks.DEEPSLATE_DUSK_STONE_ORE)
    @JvmField
    val DEEPSLATE_FIRE_STONE_ORE = blockItem("deepslate_fire_stone_ore", CobblemonBlocks.DEEPSLATE_FIRE_STONE_ORE)
    @JvmField
    val DEEPSLATE_ICE_STONE_ORE = blockItem("deepslate_ice_stone_ore", CobblemonBlocks.DEEPSLATE_ICE_STONE_ORE)
    @JvmField
    val DEEPSLATE_LEAF_STONE_ORE = blockItem("deepslate_leaf_stone_ore", CobblemonBlocks.DEEPSLATE_LEAF_STONE_ORE)
    @JvmField
    val DEEPSLATE_MOON_STONE_ORE = blockItem("deepslate_moon_stone_ore", CobblemonBlocks.DEEPSLATE_MOON_STONE_ORE)
    @JvmField
    val DEEPSLATE_SHINY_STONE_ORE = blockItem("deepslate_shiny_stone_ore", CobblemonBlocks.DEEPSLATE_SHINY_STONE_ORE)
    @JvmField
    val DEEPSLATE_SUN_STONE_ORE = blockItem("deepslate_sun_stone_ore", CobblemonBlocks.DEEPSLATE_SUN_STONE_ORE)
    @JvmField
    val DEEPSLATE_THUNDER_STONE_ORE = blockItem("deepslate_thunder_stone_ore", CobblemonBlocks.DEEPSLATE_THUNDER_STONE_ORE)
    @JvmField
    val DEEPSLATE_WATER_STONE_ORE = blockItem("deepslate_water_stone_ore", CobblemonBlocks.DEEPSLATE_WATER_STONE_ORE)
    @JvmField
    val DRIPSTONE_MOON_STONE_ORE = blockItem("dripstone_moon_stone_ore", CobblemonBlocks.DRIPSTONE_MOON_STONE_ORE)
    @JvmField
    val NETHER_FIRE_STONE_ORE = blockItem("nether_fire_stone_ore", CobblemonBlocks.NETHER_FIRE_STONE_ORE)

    @JvmField
    val DAWN_STONE = noSettingsItem("dawn_stone")
    @JvmField
    val DUSK_STONE = noSettingsItem("dusk_stone")
    @JvmField
    val FIRE_STONE = noSettingsItem("fire_stone")
    @JvmField
    val ICE_STONE = noSettingsItem("ice_stone")
    @JvmField
    val LEAF_STONE = noSettingsItem("leaf_stone")
    @JvmField
    val MOON_STONE = noSettingsItem("moon_stone")
    @JvmField
    val SHINY_STONE = noSettingsItem("shiny_stone")
    @JvmField
    val SUN_STONE = noSettingsItem("sun_stone")
    @JvmField
    val THUNDER_STONE = noSettingsItem("thunder_stone")
    @JvmField
    val WATER_STONE = noSettingsItem("water_stone")

    // Wearable items (these items should have a corresponding 3D model)
    @JvmField val BLACK_GLASSES = wearableItem("black_glasses")
    @JvmField val CHOICE_BAND = wearableItem("choice_band")
    @JvmField val CHOICE_SPECS = wearableItem("choice_specs")
    @JvmField val EXP_SHARE = wearableItem("exp_share")
    @JvmField val FOCUS_BAND = wearableItem("focus_band")
    @JvmField val KINGS_ROCK = wearableBlockItem("kings_rock", CobblemonBlocks.KINGS_ROCK)
    @JvmField val NEVER_MELT_ICE = wearableBlockItem("never_melt_ice", CobblemonBlocks.NEVER_MELT_ICE)
    @JvmField val MUSCLE_BAND = wearableItem("muscle_band")
    @JvmField val ROCKY_HELMET = wearableItem("rocky_helmet")
    @JvmField val SAFETY_GOGGLES = wearableItem("safety_goggles")
    @JvmField val WISE_GLASSES = wearableItem("wise_glasses")
    @JvmField val SHARP_BEAK = wearableItem("sharp_beak")
    @JvmField val COVERT_CLOAK = wearableItem("covert_cloak")
    @JvmField val SHELL_HELMET = wearableItem("shell_helmet")
    @JvmField val GALARICA_WREATH = wearableBlockItem("galarica_wreath", CobblemonBlocks.GALARICA_WREATH)
    @JvmField val CLEANSE_TAG = wearableBlockItem("cleanse_tag", CobblemonBlocks.CLEANSE_TAG)
    @JvmField val SPELL_TAG = wearableBlockItem("spell_tag", CobblemonBlocks.SPELL_TAG)

    // Held Items
    @JvmField
    val ABILITY_SHIELD = heldItem("ability_shield")
    @JvmField
    val ABSORB_BULB = heldItem("absorb_bulb")
    @JvmField
    val AIR_BALLOON = heldItem("air_balloon")
    @JvmField
    val ASSAULT_VEST = heldItem("assault_vest")
    @JvmField
    val BIG_ROOT = compostableBlockItem("big_root", CobblemonBlocks.BIG_ROOT, 0.30f)
    @JvmField
    val BINDING_BAND = heldItem("binding_band")
    @JvmField
    val BLACK_BELT = heldItem("black_belt")
    @JvmField
    val BLACK_SLUDGE = heldItem("black_sludge")
    @JvmField
    val BLUNDER_POLICY = itemNameBlockItem("blunder_policy", CobblemonBlocks.BLUNDER_POLICY)
    @JvmField
    val CELL_BATTERY = heldItem("cell_battery")
    @JvmField
    val CHARCOAL = heldItem("charcoal_stick", remappedName = "charcoal")
    @JvmField
    val CHOICE_SCARF = heldItem("choice_scarf")
    @JvmField
    val CLEAR_AMULET = heldItem("clear_amulet")
    @JvmField
    val DESTINY_KNOT = itemNameBlockItem("destiny_knot", CobblemonBlocks.DESTINY_KNOT)
    @JvmField
    val DRAGON_FANG = heldItem("dragon_fang")
    @JvmField
    val EJECT_BUTTON = itemNameBlockItem("eject_button", CobblemonBlocks.EJECT_BUTTON)
    @JvmField
    val EJECT_PACK = heldItem("eject_pack")
    @JvmField
    val ELECTRIC_SEED = itemNameBlockItem("electric_seed", CobblemonBlocks.ELECTRIC_SEED)
    @JvmField
    val EVERSTONE = heldItem("everstone")
    @JvmField
    val EVIOLITE = heldItem("eviolite")
    @JvmField
    val EXPERT_BELT = heldItem("expert_belt")
    @JvmField
    val FAIRY_FEATHER = heldItem("fairy_feather")
    @JvmField
    val FLAME_ORB = itemNameBlockItem("flame_orb", CobblemonBlocks.FLAME_ORB)
    @JvmField
    val FLOAT_STONE = heldItem("float_stone")
    @JvmField
    val FOCUS_SASH = heldItem("focus_sash")
    @JvmField
    val GRASSY_SEED = itemNameBlockItem("grassy_seed", CobblemonBlocks.GRASSY_SEED)
    @JvmField
    val GRIP_CLAW = heldItem("grip_claw")
    @JvmField
    val HARD_STONE = heldItem("hard_stone")
    @JvmField
    val HEAVY_DUTY_BOOTS = heldItem("heavy_duty_boots")
    @JvmField
    val IRON_BALL = itemNameBlockItem("iron_ball", CobblemonBlocks.IRON_BALL)
    @JvmField
    val LAGGING_TAIL = heldItem("lagging_tail")
    @JvmField
    val LEFTOVERS = compostableHeldItem("leftovers", null, 0.50f)
    @JvmField
    val LIFE_ORB = itemNameBlockItem("life_orb", CobblemonBlocks.LIFE_ORB)
    @JvmField
    val LIGHT_BALL = itemNameBlockItem("light_ball", CobblemonBlocks.LIGHT_BALL)
    @JvmField
    val LIGHT_CLAY = heldItem("light_clay")
    @JvmField
    val LOADED_DICE = itemNameBlockItem("loaded_dice", CobblemonBlocks.LOADED_DICE)
    @JvmField
    val LUCKY_EGG = heldItem("lucky_egg")
    @JvmField
    val LUMINOUS_MOSS = itemNameBlockItem("luminous_moss", CobblemonBlocks.LUMINOUS_MOSS)
    @JvmField
    val MAGNET = itemNameBlockItem("magnet", CobblemonBlocks.MAGNET)
    @JvmField
    val METRONOME = itemNameBlockItem("metronome", CobblemonBlocks.METRONOME)
    @JvmField
    val MIRACLE_SEED = heldItem("miracle_seed")
    @JvmField
    val MYSTIC_WATER = heldItem("mystic_water")
    @JvmField
    val POISON_BARB = heldItem("poison_barb")
    @JvmField
    val POWER_ANKLET = heldItem("power_anklet")
    @JvmField
    val POWER_BAND = heldItem("power_band")
    @JvmField
    val POWER_BELT = heldItem("power_belt")
    @JvmField
    val POWER_BRACER = heldItem("power_bracer")
    @JvmField
    val POWER_LENS = heldItem("power_lens")
    @JvmField
    val POWER_WEIGHT = heldItem("power_weight")
    @JvmField
    val PSYCHIC_SEED = itemNameBlockItem("psychic_seed", CobblemonBlocks.PSYCHIC_SEED)
    @JvmField
    val PROTECTIVE_PADS = heldItem("protective_pads")
    @JvmField
    val PUNCHING_GLOVE = heldItem("punching_glove")
    @JvmField
    val QUICK_CLAW = heldItem("quick_claw")
    @JvmField
    val RED_CARD = heldItem("red_card")
    @JvmField
    val RING_TARGET = itemNameBlockItem("ring_target", CobblemonBlocks.RING_TARGET)
    @JvmField
    val ROOM_SERVICE = heldItem("room_service")
    @JvmField
    val SCOPE_LENS = itemNameBlockItem("scope_lens", CobblemonBlocks.SCOPE_LENS)
    @JvmField
    val SHED_SHELL = heldItem("shed_shell")
    @JvmField
    val SHELL_BELL = heldItem("shell_bell")
    @JvmField
    val SILK_SCARF = heldItem("silk_scarf")
    @JvmField
    val SILVER_POWDER = heldItem("silver_powder")
    @JvmField
    val SOFT_SAND = itemNameBlockItem("soft_sand", CobblemonBlocks.SOFT_SAND)
    @JvmField
    val SMOKE_BALL = itemNameBlockItem("smoke_ball", CobblemonBlocks.SMOKE_BALL)
    @JvmField
    val SOOTHE_BELL = heldItem("soothe_bell")
    @JvmField
    val STICKY_BARB = heldItem("sticky_barb")
    @JvmField
    val TERRAIN_EXTENDER = itemNameBlockItem("terrain_extender", CobblemonBlocks.TERRAIN_EXTENDER)
    @JvmField
    val THROAT_SPRAY = itemNameBlockItem("throat_spray", CobblemonBlocks.THROAT_SPRAY)
    @JvmField
    val TOXIC_ORB = itemNameBlockItem("toxic_orb", CobblemonBlocks.TOXIC_ORB)
    @JvmField
    val TWISTED_SPOON = heldItem("twisted_spoon")
    @JvmField
    val UTILITY_UMBRELLA = heldItem("utility_umbrella")
    @JvmField
    val WEAKNESS_POLICY = itemNameBlockItem("weakness_policy", CobblemonBlocks.WEAKNESS_POLICY)
    @JvmField
    val WIDE_LENS = itemNameBlockItem("wide_lens", CobblemonBlocks.WIDE_LENS)
    @JvmField
    val ZOOM_LENS = itemNameBlockItem("zoom_lens", CobblemonBlocks.ZOOM_LENS)
    @JvmField
    val MENTAL_HERB = compostableHeldItem("mental_herb", null, 0.85F)
    @JvmField
    val MIRROR_HERB = compostableHeldItem("mirror_herb", null, 0.85F)
    @JvmField
    val MISTY_SEED = itemNameBlockItem("misty_seed", CobblemonBlocks.MISTY_SEED)
    @JvmField
    val POWER_HERB = compostableHeldItem("power_herb", null, 0.85F)
    @JvmField
    val WHITE_HERB = compostableHeldItem("white_herb", null, 0.85F)
    @JvmField
    val BRIGHT_POWDER = glowItem("bright_powder", CobblemonBlocks.BRIGHT_POWDER)
    @JvmField
    val METAL_POWDER = itemNameBlockItem("metal_powder", CobblemonBlocks.METAL_POWDER)
    @JvmField
    val QUICK_POWDER = itemNameBlockItem("quick_powder", CobblemonBlocks.QUICK_POWDER)
    @JvmField
    val DAMP_ROCK = itemNameBlockItem("damp_rock", CobblemonBlocks.DAMP_ROCK)
    @JvmField
    val HEAT_ROCK = itemNameBlockItem("heat_rock", CobblemonBlocks.HEAT_ROCK)
    @JvmField
    val SMOOTH_ROCK = itemNameBlockItem("smooth_rock", CobblemonBlocks.SMOOTH_ROCK)
    @JvmField
    val ICY_ROCK = itemNameBlockItem("icy_rock", CobblemonBlocks.ICY_ROCK)

    // Mulch
    @JvmField
    val MULCH_BASE = noSettingsItem("mulch_base")
    @JvmField
    val COARSE_MULCH = mulchItem("coarse_mulch", MulchVariant.COARSE)
    @JvmField
    val GROWTH_MULCH = mulchItem("growth_mulch", MulchVariant.GROWTH)
    @JvmField
    val HUMID_MULCH = mulchItem("humid_mulch", MulchVariant.HUMID)
    @JvmField
    val LOAMY_MULCH = mulchItem("loamy_mulch", MulchVariant.LOAMY)
    @JvmField
    val PEAT_MULCH = mulchItem("peat_mulch", MulchVariant.PEAT)
    @JvmField
    val RICH_MULCH = mulchItem("rich_mulch", MulchVariant.RICH)
    @JvmField
    val SANDY_MULCH = mulchItem("sandy_mulch", MulchVariant.SANDY)
    @JvmField
    val SURPRISE_MULCH = mulchItem("surprise_mulch", MulchVariant.SURPRISE)

    // Archaeology
    @JvmField
    val ARMOR_FOSSIL = itemWithRarity("armor_fossil", Rarity.UNCOMMON)
    @JvmField
    val FOSSILIZED_BIRD = itemWithRarity("fossilized_bird", Rarity.UNCOMMON)
    @JvmField
    val CLAW_FOSSIL = itemWithRarity("claw_fossil", Rarity.UNCOMMON)
    @JvmField
    val COVER_FOSSIL = itemWithRarity("cover_fossil", Rarity.UNCOMMON)
    @JvmField
    val FOSSILIZED_DINO = itemWithRarity("fossilized_dino", Rarity.UNCOMMON)
    @JvmField
    val DOME_FOSSIL = itemWithRarity("dome_fossil", Rarity.UNCOMMON)
    @JvmField
    val FOSSILIZED_DRAKE = itemWithRarity("fossilized_drake", Rarity.UNCOMMON)
    @JvmField
    val FOSSILIZED_FISH = itemWithRarity("fossilized_fish", Rarity.UNCOMMON)
    @JvmField
    val HELIX_FOSSIL = itemWithRarity("helix_fossil", Rarity.UNCOMMON)
    @JvmField
    val JAW_FOSSIL = itemWithRarity("jaw_fossil", Rarity.UNCOMMON)
    @JvmField
    val OLD_AMBER_FOSSIL = itemWithRarity("old_amber_fossil", Rarity.UNCOMMON)
    @JvmField
    val PLUME_FOSSIL = itemWithRarity("plume_fossil", Rarity.UNCOMMON)
    @JvmField
    val ROOT_FOSSIL = itemWithRarity("root_fossil", Rarity.UNCOMMON)
    @JvmField
    val SAIL_FOSSIL = itemWithRarity("sail_fossil", Rarity.UNCOMMON)
    @JvmField
    val SKULL_FOSSIL = itemWithRarity("skull_fossil", Rarity.UNCOMMON)

    @JvmField
    val BYGONE_SHERD = itemWithRarity("bygone_sherd", Rarity.UNCOMMON)
    @JvmField
    val CAPTURE_SHERD = itemWithRarity("capture_sherd",Rarity.UNCOMMON)
    @JvmField
    val DOME_SHERD = itemWithRarity("dome_sherd", Rarity.UNCOMMON)
    @JvmField
    val HELIX_SHERD = itemWithRarity("helix_sherd", Rarity.UNCOMMON)
    @JvmField
    val NOSTALGIC_SHERD = itemWithRarity("nostalgic_sherd",Rarity.UNCOMMON)
    @JvmField
    val SUSPICIOUS_SHERD = itemWithRarity("suspicious_sherd", Rarity.UNCOMMON)

    @JvmField
    val TUMBLESTONE = this.create("tumblestone", TumblestoneItem(emptyProperties("tumblestone"), CobblemonBlocks.SMALL_BUDDING_TUMBLESTONE))
    @JvmField
    val BLACK_TUMBLESTONE = this.create("black_tumblestone", TumblestoneItem(emptyProperties("black_tumblestone"), CobblemonBlocks.SMALL_BUDDING_BLACK_TUMBLESTONE))
    @JvmField
    val SKY_TUMBLESTONE = this.create("sky_tumblestone", TumblestoneItem(emptyProperties("sky_tumblestone"), CobblemonBlocks.SMALL_BUDDING_SKY_TUMBLESTONE))

    @JvmField
    val SMALL_BUDDING_TUMBLESTONE = blockItem("small_budding_tumblestone", CobblemonBlocks.SMALL_BUDDING_TUMBLESTONE)
    @JvmField
    val MEDIUM_BUDDING_TUMBLESTONE = blockItem("medium_budding_tumblestone", CobblemonBlocks.MEDIUM_BUDDING_TUMBLESTONE)
    @JvmField
    val LARGE_BUDDING_TUMBLESTONE = blockItem("large_budding_tumblestone", CobblemonBlocks.LARGE_BUDDING_TUMBLESTONE)
    @JvmField
    val TUMBLESTONE_CLUSTER = blockItem("tumblestone_cluster", CobblemonBlocks.TUMBLESTONE_CLUSTER)

    @JvmField
    val SMALL_BUDDING_SKY_TUMBLESTONE = blockItem("small_budding_sky_tumblestone", CobblemonBlocks.SMALL_BUDDING_SKY_TUMBLESTONE)
    @JvmField
    val MEDIUM_BUDDING_SKY_TUMBLESTONE = blockItem("medium_budding_sky_tumblestone", CobblemonBlocks.MEDIUM_BUDDING_SKY_TUMBLESTONE)
    @JvmField
    val LARGE_BUDDING_SKY_TUMBLESTONE = blockItem("large_budding_sky_tumblestone", CobblemonBlocks.LARGE_BUDDING_SKY_TUMBLESTONE)
    @JvmField
    val SKY_TUMBLESTONE_CLUSTER = blockItem("sky_tumblestone_cluster", CobblemonBlocks.SKY_TUMBLESTONE_CLUSTER)

    @JvmField
    val SMALL_BUDDING_BLACK_TUMBLESTONE = blockItem("small_budding_black_tumblestone", CobblemonBlocks.SMALL_BUDDING_BLACK_TUMBLESTONE)
    @JvmField
    val MEDIUM_BUDDING_BLACK_TUMBLESTONE = blockItem("medium_budding_black_tumblestone", CobblemonBlocks.MEDIUM_BUDDING_BLACK_TUMBLESTONE)
    @JvmField
    val LARGE_BUDDING_BLACK_TUMBLESTONE = blockItem("large_budding_black_tumblestone", CobblemonBlocks.LARGE_BUDDING_BLACK_TUMBLESTONE)
    @JvmField
    val BLACK_TUMBLESTONE_CLUSTER = blockItem("black_tumblestone_cluster", CobblemonBlocks.BLACK_TUMBLESTONE_CLUSTER)

    @JvmField
    val TUMBLESTONE_BLOCK = blockItem("tumblestone_block", CobblemonBlocks.TUMBLESTONE_BLOCK)
    @JvmField
    val SKY_TUMBLESTONE_BLOCK = blockItem("sky_tumblestone_block", CobblemonBlocks.SKY_TUMBLESTONE_BLOCK)
    @JvmField
    val BLACK_TUMBLESTONE_BLOCK = blockItem("black_tumblestone_block", CobblemonBlocks.BLACK_TUMBLESTONE_BLOCK)

    @JvmField
    val TYPE_GEM_CORE = blockItem("deepslate_crystal_core", CobblemonBlocks.TYPE_GEM_CORE)

    @JvmField
    val TYPE_GEM_CLUSTER_NORMAL = blockItem("normal_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_NORMAL)
    @JvmField
    val TYPE_GEM_CLUSTER_FIRE = blockItem("fire_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_FIRE)
    @JvmField
    val TYPE_GEM_CLUSTER_WATER = blockItem("water_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_WATER)
    @JvmField
    val TYPE_GEM_CLUSTER_ELECTRIC = blockItem("electric_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_ELECTRIC)
    @JvmField
    val TYPE_GEM_CLUSTER_GRASS = blockItem("grass_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_GRASS)
    @JvmField
    val TYPE_GEM_CLUSTER_ICE = blockItem("ice_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_ICE)
    @JvmField
    val TYPE_GEM_CLUSTER_FIGHTING = blockItem("fighting_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_FIGHTING)
    @JvmField
    val TYPE_GEM_CLUSTER_POISON = blockItem("poison_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_POISON)
    @JvmField
    val TYPE_GEM_CLUSTER_GROUND = blockItem("ground_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_GROUND)
    @JvmField
    val TYPE_GEM_CLUSTER_FLYING = blockItem("flying_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_FLYING)
    @JvmField
    val TYPE_GEM_CLUSTER_PSYCHIC = blockItem("psychic_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_PSYCHIC)
    @JvmField
    val TYPE_GEM_CLUSTER_BUG = blockItem("bug_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_BUG)
    @JvmField
    val TYPE_GEM_CLUSTER_ROCK = blockItem("rock_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_ROCK)
    @JvmField
    val TYPE_GEM_CLUSTER_GHOST = blockItem("ghost_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_GHOST)
    @JvmField
    val TYPE_GEM_CLUSTER_DRAGON = blockItem("dragon_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_DRAGON)
    @JvmField
    val TYPE_GEM_CLUSTER_DARK = blockItem("dark_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_DARK)
    @JvmField
    val TYPE_GEM_CLUSTER_STEEL = blockItem("steel_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_STEEL)
    @JvmField
    val TYPE_GEM_CLUSTER_FAIRY = blockItem("fairy_gem_cluster", CobblemonBlocks.TYPE_GEM_CLUSTER_FAIRY)

    @JvmField
    val TYPE_GEM_BLOCK_NORMAL = blockItem("normal_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_NORMAL)
    @JvmField
    val TYPE_GEM_BLOCK_FIRE = blockItem("fire_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_FIRE)
    @JvmField
    val TYPE_GEM_BLOCK_WATER = blockItem("water_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_WATER)
    @JvmField
    val TYPE_GEM_BLOCK_ELECTRIC = blockItem("electric_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_ELECTRIC)
    @JvmField
    val TYPE_GEM_BLOCK_GRASS = blockItem("grass_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_GRASS)
    @JvmField
    val TYPE_GEM_BLOCK_ICE = blockItem("ice_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_ICE)
    @JvmField
    val TYPE_GEM_BLOCK_FIGHTING = blockItem("fighting_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_FIGHTING)
    @JvmField
    val TYPE_GEM_BLOCK_POISON = blockItem("poison_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_POISON)
    @JvmField
    val TYPE_GEM_BLOCK_GROUND = blockItem("ground_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_GROUND)
    @JvmField
    val TYPE_GEM_BLOCK_FLYING = blockItem("flying_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_FLYING)
    @JvmField
    val TYPE_GEM_BLOCK_PSYCHIC = blockItem("psychic_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_PSYCHIC)
    @JvmField
    val TYPE_GEM_BLOCK_BUG = blockItem("bug_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_BUG)
    @JvmField
    val TYPE_GEM_BLOCK_ROCK = blockItem("rock_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_ROCK)
    @JvmField
    val TYPE_GEM_BLOCK_GHOST = blockItem("ghost_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_GHOST)
    @JvmField
    val TYPE_GEM_BLOCK_DRAGON = blockItem("dragon_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_DRAGON)
    @JvmField
    val TYPE_GEM_BLOCK_DARK = blockItem("dark_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_DARK)
    @JvmField
    val TYPE_GEM_BLOCK_STEEL = blockItem("steel_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_STEEL)
    @JvmField
    val TYPE_GEM_BLOCK_FAIRY = blockItem("fairy_gem_block", CobblemonBlocks.TYPE_GEM_BLOCK_FAIRY)

    @JvmField
    val POKEROD_SMITHING_TEMPLATE = this.create("pokerod_smithing_template", pokerodSmithingTemplateItem())

    @JvmField
    val POLISHED_TUMBLESTONE = blockItem("polished_tumblestone", CobblemonBlocks.POLISHED_TUMBLESTONE)
    @JvmField
    val POLISHED_TUMBLESTONE_STAIRS = blockItem("polished_tumblestone_stairs", CobblemonBlocks.POLISHED_TUMBLESTONE_STAIRS)
    @JvmField
    val POLISHED_TUMBLESTONE_SLAB = blockItem("polished_tumblestone_slab", CobblemonBlocks.POLISHED_TUMBLESTONE_SLAB)
    @JvmField
    val POLISHED_TUMBLESTONE_WALL = blockItem("polished_tumblestone_wall", CobblemonBlocks.POLISHED_TUMBLESTONE_WALL)
    @JvmField
    val CHISELED_POLISHED_TUMBLESTONE = blockItem("chiseled_polished_tumblestone", CobblemonBlocks.CHISELED_POLISHED_TUMBLESTONE)
    @JvmField
    val SMOOTH_TUMBLESTONE = blockItem("smooth_tumblestone", CobblemonBlocks.SMOOTH_TUMBLESTONE)
    @JvmField
    val SMOOTH_TUMBLESTONE_STAIRS = blockItem("smooth_tumblestone_stairs", CobblemonBlocks.SMOOTH_TUMBLESTONE_STAIRS)
    @JvmField
    val SMOOTH_TUMBLESTONE_SLAB = blockItem("smooth_tumblestone_slab", CobblemonBlocks.SMOOTH_TUMBLESTONE_SLAB)
    @JvmField
    val TUMBLESTONE_BRICKS = blockItem("tumblestone_bricks", CobblemonBlocks.TUMBLESTONE_BRICKS)
    @JvmField
    val TUMBLESTONE_BRICK_STAIRS = blockItem("tumblestone_brick_stairs", CobblemonBlocks.TUMBLESTONE_BRICK_STAIRS)
    @JvmField
    val TUMBLESTONE_BRICK_SLAB = blockItem("tumblestone_brick_slab", CobblemonBlocks.TUMBLESTONE_BRICK_SLAB)
    @JvmField
    val TUMBLESTONE_BRICK_WALL = blockItem("tumblestone_brick_wall", CobblemonBlocks.TUMBLESTONE_BRICK_WALL)
    @JvmField
    val CHISELED_TUMBLESTONE_BRICKS = blockItem("chiseled_tumblestone_bricks", CobblemonBlocks.CHISELED_TUMBLESTONE_BRICKS)
    @JvmField
    val POLISHED_SKY_TUMBLESTONE = blockItem("polished_sky_tumblestone", CobblemonBlocks.POLISHED_SKY_TUMBLESTONE)
    @JvmField
    val POLISHED_SKY_TUMBLESTONE_STAIRS = blockItem("polished_sky_tumblestone_stairs", CobblemonBlocks.POLISHED_SKY_TUMBLESTONE_STAIRS)
    @JvmField
    val POLISHED_SKY_TUMBLESTONE_SLAB = blockItem("polished_sky_tumblestone_slab", CobblemonBlocks.POLISHED_SKY_TUMBLESTONE_SLAB)
    @JvmField
    val POLISHED_SKY_TUMBLESTONE_WALL = blockItem("polished_sky_tumblestone_wall", CobblemonBlocks.POLISHED_SKY_TUMBLESTONE_WALL)
    @JvmField
    val CHISELED_POLISHED_SKY_TUMBLESTONE = blockItem("chiseled_polished_sky_tumblestone", CobblemonBlocks.CHISELED_POLISHED_SKY_TUMBLESTONE)
    @JvmField
    val SMOOTH_SKY_TUMBLESTONE = blockItem("smooth_sky_tumblestone", CobblemonBlocks.SMOOTH_SKY_TUMBLESTONE)
    @JvmField
    val SMOOTH_SKY_TUMBLESTONE_STAIRS = blockItem("smooth_sky_tumblestone_stairs", CobblemonBlocks.SMOOTH_SKY_TUMBLESTONE_STAIRS)
    @JvmField
    val SMOOTH_SKY_TUMBLESTONE_SLAB = blockItem("smooth_sky_tumblestone_slab", CobblemonBlocks.SMOOTH_SKY_TUMBLESTONE_SLAB)
    @JvmField
    val SKY_TUMBLESTONE_BRICKS = blockItem("sky_tumblestone_bricks", CobblemonBlocks.SKY_TUMBLESTONE_BRICKS)
    @JvmField
    val SKY_TUMBLESTONE_BRICK_STAIRS = blockItem("sky_tumblestone_brick_stairs", CobblemonBlocks.SKY_TUMBLESTONE_BRICK_STAIRS)
    @JvmField
    val SKY_TUMBLESTONE_BRICK_SLAB = blockItem("sky_tumblestone_brick_slab", CobblemonBlocks.SKY_TUMBLESTONE_BRICK_SLAB)
    @JvmField
    val SKY_TUMBLESTONE_BRICK_WALL = blockItem("sky_tumblestone_brick_wall", CobblemonBlocks.SKY_TUMBLESTONE_BRICK_WALL)
    @JvmField
    val CHISELED_SKY_TUMBLESTONE_BRICKS = blockItem("chiseled_sky_tumblestone_bricks", CobblemonBlocks.CHISELED_SKY_TUMBLESTONE_BRICKS)
    @JvmField
    val POLISHED_BLACK_TUMBLESTONE = blockItem("polished_black_tumblestone", CobblemonBlocks.POLISHED_BLACK_TUMBLESTONE)
    @JvmField
    val POLISHED_BLACK_TUMBLESTONE_STAIRS = blockItem("polished_black_tumblestone_stairs", CobblemonBlocks.POLISHED_BLACK_TUMBLESTONE_STAIRS)
    @JvmField
    val POLISHED_BLACK_TUMBLESTONE_SLAB = blockItem("polished_black_tumblestone_slab", CobblemonBlocks.POLISHED_BLACK_TUMBLESTONE_SLAB)
    @JvmField
    val POLISHED_BLACK_TUMBLESTONE_WALL = blockItem("polished_black_tumblestone_wall", CobblemonBlocks.POLISHED_BLACK_TUMBLESTONE_WALL)
    @JvmField
    val CHISELED_POLISHED_BLACK_TUMBLESTONE = blockItem("chiseled_polished_black_tumblestone", CobblemonBlocks.CHISELED_POLISHED_BLACK_TUMBLESTONE)
    @JvmField
    val SMOOTH_BLACK_TUMBLESTONE = blockItem("smooth_black_tumblestone", CobblemonBlocks.SMOOTH_BLACK_TUMBLESTONE)
    @JvmField
    val SMOOTH_BLACK_TUMBLESTONE_STAIRS = blockItem("smooth_black_tumblestone_stairs", CobblemonBlocks.SMOOTH_BLACK_TUMBLESTONE_STAIRS)
    @JvmField
    val SMOOTH_BLACK_TUMBLESTONE_SLAB = blockItem("smooth_black_tumblestone_slab", CobblemonBlocks.SMOOTH_BLACK_TUMBLESTONE_SLAB)
    @JvmField
    val BLACK_TUMBLESTONE_BRICKS = blockItem("black_tumblestone_bricks", CobblemonBlocks.BLACK_TUMBLESTONE_BRICKS)
    @JvmField
    val BLACK_TUMBLESTONE_BRICK_STAIRS = blockItem("black_tumblestone_brick_stairs", CobblemonBlocks.BLACK_TUMBLESTONE_BRICK_STAIRS)
    @JvmField
    val BLACK_TUMBLESTONE_BRICK_SLAB = blockItem("black_tumblestone_brick_slab", CobblemonBlocks.BLACK_TUMBLESTONE_BRICK_SLAB)
    @JvmField
    val BLACK_TUMBLESTONE_BRICK_WALL = blockItem("black_tumblestone_brick_wall", CobblemonBlocks.BLACK_TUMBLESTONE_BRICK_WALL)
    @JvmField
    val CHISELED_BLACK_TUMBLESTONE_BRICKS = blockItem("chiseled_black_tumblestone_bricks", CobblemonBlocks.CHISELED_BLACK_TUMBLESTONE_BRICKS)

    @JvmField
    val FIRE_STONE_BLOCK = blockItem("fire_stone_block", CobblemonBlocks.FIRE_STONE_BLOCK)
    @JvmField
    val WATER_STONE_BLOCK = blockItem("water_stone_block", CobblemonBlocks.WATER_STONE_BLOCK)
    @JvmField
    val THUNDER_STONE_BLOCK = blockItem("thunder_stone_block", CobblemonBlocks.THUNDER_STONE_BLOCK)
    @JvmField
    val LEAF_STONE_BLOCK = blockItem("leaf_stone_block", CobblemonBlocks.LEAF_STONE_BLOCK)
    @JvmField
    val ICE_STONE_BLOCK = blockItem("ice_stone_block", CobblemonBlocks.ICE_STONE_BLOCK)
    @JvmField
    val SUN_STONE_BLOCK = blockItem("sun_stone_block", CobblemonBlocks.SUN_STONE_BLOCK)
    @JvmField
    val MOON_STONE_BLOCK = blockItem("moon_stone_block", CobblemonBlocks.MOON_STONE_BLOCK)
    @JvmField
    val SHINY_STONE_BLOCK = blockItem("shiny_stone_block", CobblemonBlocks.SHINY_STONE_BLOCK)
    @JvmField
    val DAWN_STONE_BLOCK = blockItem("dawn_stone_block", CobblemonBlocks.DAWN_STONE_BLOCK)
    @JvmField
    val DUSK_STONE_BLOCK = blockItem("dusk_stone_block", CobblemonBlocks.DUSK_STONE_BLOCK)

    @JvmField
    val AUTOMATON_ARMOR_TRIM_SMITHING_TEMPLATE: SmithingTemplateItem = this.create("automaton_armor_trim_smithing_template",
        automatonArmorTrimSmithingTemplateItem()
    )

    val pokeRods = mutableListOf<PokerodItem>()
    @JvmField
    val POKE_ROD = pokerodItem(cobblemonResource("poke_rod"))
    @JvmField
    val CITRINE_ROD = pokerodItem(cobblemonResource("citrine_rod"))
    @JvmField
    val VERDANT_ROD = pokerodItem(cobblemonResource("verdant_rod"))
    @JvmField
    val AZURE_ROD = pokerodItem(cobblemonResource("azure_rod"))
    @JvmField
    val ROSEATE_ROD = pokerodItem(cobblemonResource("roseate_rod"))
    @JvmField
    val SLATE_ROD = pokerodItem(cobblemonResource("slate_rod"))
    @JvmField
    val PREMIER_ROD = pokerodItem(cobblemonResource("premier_rod"))
    @JvmField
    val GREAT_ROD = pokerodItem(cobblemonResource("great_rod"))
    @JvmField
    val ULTRA_ROD = pokerodItem(cobblemonResource("ultra_rod"))
    @JvmField
    val SAFARI_ROD = pokerodItem(cobblemonResource("safari_rod"))
    @JvmField
    val FAST_ROD = pokerodItem(cobblemonResource("fast_rod"))
    @JvmField
    val LEVEL_ROD = pokerodItem(cobblemonResource("level_rod"))
    @JvmField
    val LURE_ROD = pokerodItem(cobblemonResource("lure_rod"))
    @JvmField
    val HEAVY_ROD = pokerodItem(cobblemonResource("heavy_rod"))
    @JvmField
    val LOVE_ROD = pokerodItem(cobblemonResource("love_rod"))
    @JvmField
    val FRIEND_ROD = pokerodItem(cobblemonResource("friend_rod"))
    @JvmField
    val MOON_ROD = pokerodItem(cobblemonResource("moon_rod"))
    @JvmField
    val SPORT_ROD = pokerodItem(cobblemonResource("sport_rod"))
    @JvmField
    val PARK_ROD = pokerodItem(cobblemonResource("park_rod"))
    @JvmField
    val NET_ROD = pokerodItem(cobblemonResource("net_rod"))
    @JvmField
    val DIVE_ROD = pokerodItem(cobblemonResource("dive_rod"))
    @JvmField
    val NEST_ROD = pokerodItem(cobblemonResource("nest_rod"))
    @JvmField
    val REPEAT_ROD = pokerodItem(cobblemonResource("repeat_rod"))
    @JvmField
    val TIMER_ROD = pokerodItem(cobblemonResource("timer_rod"))
    @JvmField
    val LUXURY_ROD = pokerodItem(cobblemonResource("luxury_rod"))
    @JvmField
    val DUSK_ROD = pokerodItem(cobblemonResource("dusk_rod"))
    @JvmField
    val HEAL_ROD = pokerodItem(cobblemonResource("heal_rod"))
    @JvmField
    val QUICK_ROD = pokerodItem(cobblemonResource("quick_rod"))
    @JvmField
    val DREAM_ROD = pokerodItem(cobblemonResource("dream_rod"))
    @JvmField
    val BEAST_ROD = pokerodItem(cobblemonResource("beast_rod"), Rarity.RARE)
    @JvmField
    val MASTER_ROD = pokerodItem(cobblemonResource("master_rod"), Rarity.EPIC)
    @JvmField
    val CHERISH_ROD = pokerodItem(cobblemonResource("cherish_rod"), Rarity.EPIC)
    @JvmField
    val ANCIENT_POKE_ROD = pokerodItem(cobblemonResource("ancient_poke_rod"))
    @JvmField
    val ANCIENT_CITRINE_ROD = pokerodItem(cobblemonResource("ancient_citrine_rod"))
    @JvmField
    val ANCIENT_VERDANT_ROD = pokerodItem(cobblemonResource("ancient_verdant_rod"))
    @JvmField
    val ANCIENT_AZURE_ROD = pokerodItem(cobblemonResource("ancient_azure_rod"))
    @JvmField
    val ANCIENT_ROSEATE_ROD = pokerodItem(cobblemonResource("ancient_roseate_rod"))
    @JvmField
    val ANCIENT_SLATE_ROD = pokerodItem(cobblemonResource("ancient_slate_rod"))
    @JvmField
    val ANCIENT_IVORY_ROD = pokerodItem(cobblemonResource("ancient_ivory_rod"))
    @JvmField
    val ANCIENT_GREAT_ROD = pokerodItem(cobblemonResource("ancient_great_rod"))
    @JvmField
    val ANCIENT_ULTRA_ROD = pokerodItem(cobblemonResource("ancient_ultra_rod"))
    @JvmField
    val ANCIENT_FEATHER_ROD = pokerodItem(cobblemonResource("ancient_feather_rod"))
    @JvmField
    val ANCIENT_WING_ROD = pokerodItem(cobblemonResource("ancient_wing_rod"))
    @JvmField
    val ANCIENT_JET_ROD = pokerodItem(cobblemonResource("ancient_jet_rod"))
    @JvmField
    val ANCIENT_HEAVY_ROD = pokerodItem(cobblemonResource("ancient_heavy_rod"))
    @JvmField
    val ANCIENT_LEADEN_ROD = pokerodItem(cobblemonResource("ancient_leaden_rod"))
    @JvmField
    val ANCIENT_GIGATON_ROD = pokerodItem(cobblemonResource("ancient_gigaton_rod"))
    @JvmField
    val ANCIENT_ORIGIN_ROD = pokerodItem(cobblemonResource("ancient_origin_rod"), Rarity.EPIC)

    // Misc
    @JvmField
    val POKEMON_MODEL = this.create("pokemon_model", PokemonItem(emptyProperties("pokemon_model")
        .stacksTo(1)
        .component(CobblemonItemComponents.POKEMON_ITEM, PokemonItemComponent(cobblemonResource("bulbasaur"), setOf(), null))
    ))
    @JvmField
    val RELIC_COIN = noSettingsItem("relic_coin")
    @JvmField
    val RELIC_COIN_POUCH = blockItem("relic_coin_pouch", CobblemonBlocks.RELIC_COIN_POUCH)
    @JvmField
    val RELIC_COIN_SACK = blockItem("relic_coin_sack", CobblemonBlocks.RELIC_COIN_SACK)
    @JvmField
    val TECHNICAL_MACHINE = this.create("technical_machine", TechnicalMachineItem(emptyProperties("technical_machine")))
    @JvmField
    val BLANK_TM = this.create("blank_tm", CobblemonItem(emptyProperties("blank_tm")))

    // Type Gems
    @JvmField
    val NORMAL_GEM = this.create("normal_gem", GemItem(emptyProperties("normal_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_NORMAL))
    @JvmField
    val FIRE_GEM = this.create("fire_gem", GemItem(emptyProperties("fire_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_FIRE))
    @JvmField
    val WATER_GEM = this.create("water_gem", GemItem(emptyProperties("water_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_WATER))
    @JvmField
    val GRASS_GEM = this.create("grass_gem", GemItem(emptyProperties("grass_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_GRASS))
    @JvmField
    val ELECTRIC_GEM = this.create("electric_gem", GemItem(emptyProperties("electric_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_ELECTRIC))
    @JvmField
    val ICE_GEM = this.create("ice_gem", GemItem(emptyProperties("ice_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_ICE))
    @JvmField
    val FIGHTING_GEM = this.create("fighting_gem", GemItem(emptyProperties("fighting_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_FIGHTING))
    @JvmField
    val POISON_GEM = this.create("poison_gem", GemItem(emptyProperties("poison_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_POISON))
    @JvmField
    val GROUND_GEM = this.create("ground_gem", GemItem(emptyProperties("ground_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_GROUND))
    @JvmField
    val FLYING_GEM = this.create("flying_gem", GemItem(emptyProperties("flying_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_FLYING))
    @JvmField
    val PSYCHIC_GEM = this.create("psychic_gem", GemItem(emptyProperties("psychic_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_PSYCHIC))
    @JvmField
    val BUG_GEM = this.create("bug_gem", GemItem(emptyProperties("bug_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_BUG))
    @JvmField
    val ROCK_GEM = this.create("rock_gem", GemItem(emptyProperties("rock_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_ROCK))
    @JvmField
    val GHOST_GEM = this.create("ghost_gem", GemItem(emptyProperties("ghost_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_GHOST))
    @JvmField
    val DRAGON_GEM = this.create("dragon_gem", GemItem(emptyProperties("dragon_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_DRAGON))
    @JvmField
    val DARK_GEM = this.create("dark_gem", GemItem(emptyProperties("dark_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_DARK))
    @JvmField
    val STEEL_GEM = this.create("steel_gem", GemItem(emptyProperties("steel_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_STEEL))
    @JvmField
    val FAIRY_GEM = this.create("fairy_gem", GemItem(emptyProperties("fairy_gem"), CobblemonBlocks.TYPE_GEM_CLUSTER_FAIRY))

    //@JvmField
    //val BINDING_SOIL = blockItem("binding_soil", CobblemonBlocks.BINDING_SOIL)

    // Plants, Flora, and Flowers
    @JvmField
    val LOBAILA = compostableBlockItem("lobaila", CobblemonBlocks.LOBAILA, 0.65f)
    @JvmField
    val POMOHANA = compostableBlockItem("pomohana", CobblemonBlocks.POMOHANA, 0.3f)
    @JvmField
    val PAUVILLEA = compostableBlockItem("pauvillea", CobblemonBlocks.PAUVILLEA, 0.65f)
    @JvmField
    val WISTENSU = compostableBlockItem("wistensu", CobblemonBlocks.WISTENSU, 0.5f)

    @JvmField
    val VOLTACONIA = compostableBlockItem("voltaconia", CobblemonBlocks.VOLTACONIA, 0.85f)
    @JvmField
    val VERDROOT = compostableBlockItem("verdroot", CobblemonBlocks.VERDROOT, 0.85f)
    @JvmField
    val MISTLEAF = compostableBlockItem("mistleaf", CobblemonBlocks.MISTLEAF, 0.85f)
    @JvmField
    val LUCIBELL = compostableBlockItem("lucibell", CobblemonBlocks.LUCIBELL, 0.85f)

    private fun blockItem(name: String, block: Block, rarity: Rarity = Rarity.COMMON): BlockItem = this.create(name, BlockItem(block, emptyProperties(name).rarity(rarity)))

    private fun itemNameBlockItem(name: String, block: Block, rarity: Rarity = Rarity.COMMON): BlockItem = this.create(name, BlockItem(block, emptyProperties(name).useItemDescriptionPrefix().rarity(rarity)))

    private fun noSettingsItem(name: String): CobblemonItem = this.create(name, CobblemonItem(emptyProperties(name)))

    private fun wearableItem(name: String): CobblemonItem = this.create(name, CobblemonItem(emptyProperties(name).equippable(EquipmentSlot.HEAD)))

    private fun wearableBlockItem(name: String, block: Block, rarity: Rarity = Rarity.COMMON): BlockItem = this.create(name, BlockItem(block, emptyProperties(name).rarity(rarity).equippable(EquipmentSlot.HEAD)))

    private fun itemWithRarity(name: String, rarity: Rarity): CobblemonItem = this.create(name, CobblemonItem(emptyProperties(name).rarity(rarity)))
    
    fun berries() = this.berries.toMap()

    private fun mulchItem(name: String, mulchVariant: MulchVariant): MulchItem = this.create(name, MulchItem(mulchVariant, emptyProperties(name)))

    private fun pokeBallItem(pokeBall: PokeBall): PokeBallItem {
        val item = this.create(pokeBall.name.path, PokeBallItem(pokeBall,
            Properties().setId(ResourceKey.create(Registries.ITEM, pokeBall.name)).apply {
                when (pokeBall.name) {
                    // Master balls are a netherite product and should be fire immune
                    PokeBalls.MASTER_BALL.name -> fireResistant().rarity(Rarity.EPIC)
                    PokeBalls.CHERISH_BALL.name -> rarity(Rarity.EPIC)
                    PokeBalls.ANCIENT_ORIGIN_BALL.name -> rarity(Rarity.EPIC)
                    PokeBalls.BEAST_BALL.name -> rarity(Rarity.RARE)
                }
            }))
        pokeBall.item = item
        pokeBalls.add(item)
        return item
    }

    private fun candyItem(name: String, rarity: Rarity = Rarity.COMMON, calculator: CandyItem.Calculator): CandyItem  = this.create(name, CandyItem(calculator, emptyProperties(name).rarity(rarity)))

    private fun pokerodItem(pokeRodId: Identifier, rarity: Rarity = Rarity.COMMON): PokerodItem {
        val settings = Item.Properties().stacksTo(1).durability(256).rarity(rarity).setId(ResourceKey.create(Registries.ITEM, pokeRodId)).overrideDescription("item.cobblemon.poke_rod")
        val item = this.create(pokeRodId.path, PokerodItem(pokeRodId, settings))
        pokeRods.add(item)
        return item
    }

    private fun pokedexItem(type: PokedexType): PokedexItem {
        val item = this.create("pokedex_${type.name.lowercase()}", PokedexItem(type, emptyProperties("pokedex_${type.name.lowercase()}").stacksTo(1)))
        pokedexes.add(item)
        return item
    }

    //private fun wearableItem(name: String, heldItemRemappedName: String? = null): CobblemonItem = this.create(
    //    name,
    //    WearableHatItem(name).also {
    //        wearables.add(it)
    //        if (heldItemRemappedName != null) {
    //            CobblemonHeldItemManager.registerRemap(it, heldItemRemappedName)
    //        }
    //    }
    //)

    //private fun wearableBlockItem(name: String, block: Block, heldItemRemappedName: String? = null): WearableBlockItem = create(
    //    name,
    //    WearableBlockItem(name, block, emptyProperties(name)).also {
    //        wearables.add(it)
    //        if (heldItemRemappedName != null) {
    //            CobblemonHeldItemManager.registerRemap(it, heldItemRemappedName)
    //        }
    //    }
    //)

    private fun campfirePotItem(block: Block, color: CampfirePotColor): CampfirePotItem {
        val item = this.create("campfire_pot_${color.suffix}", CampfirePotItem(block, color, emptyProperties("campfire_pot_${color.suffix}")))
        campfire_pots.add(item)
        return item
    }

    private fun aprijuiceItem(type: Apricorn): AprijuiceItem {
        val item = this.create("aprijuice_${type.name.lowercase()}", AprijuiceItem(type))
        aprijuices.add(item)
        return item
    }

    private fun regionalFoodItem(
        name: String,
        stacksTo: Int,
        nutrition: Int,
        saturationModifier: Float,
        alwaysEdible: Boolean = false,
        convertsToOnUse: Item? = null
    ): RegionalFoodItem {
        val foodPropertiesBuilder = FoodProperties.Builder()
            .nutrition(nutrition)
            .saturationModifier(saturationModifier)

        if (alwaysEdible) {
            foodPropertiesBuilder.alwaysEdible()
        }

        val properties = emptyProperties(name)
            .stacksTo(stacksTo)
            .food(foodPropertiesBuilder.build())

        if (convertsToOnUse != null) {
            properties.usingConvertsTo(convertsToOnUse)
        }

        return this.create(name, RegionalFoodItem(properties))
    }

    private fun heldItem(name: String, remappedName: String? = null): CobblemonItem = this.create(
        name,
        CobblemonItem(emptyProperties(name)).also {
            if (remappedName != null) {
                CobblemonHeldItemManager.registerRemap(it, remappedName)
            }
        }
    )

    private fun heldItem(name: String, item: Item, remappedName: String? = null) = this.create(
        name = name,
        entry = item.also {
            remappedName?.let { remappedName ->
                CobblemonHeldItemManager.registerRemap(it, remappedName)
            }
        }
    )

    private fun compostable(item: Item, increaseLevelChance: Float) = Cobblemon.implementation.registerCompostable(item, increaseLevelChance)

    private fun berryItem(name: String, berryBlock: BerryBlock): BerryItem {
        val finalName = "${name}_berry"
        val item = this.create(finalName, BerryItem(berryBlock, emptyProperties(finalName)))
        compostable(item, .65f)
        this.berries[cobblemonResource(finalName)] = item
        return item
    }

    private fun berryItem(name: String, berryItem: BerryItem): BerryItem {
        val item = this.create(name, berryItem)
        compostable(item, .65f)
        this.berries[cobblemonResource(name)] = item
        return item
    }

    private fun mintItem(name: String, nature: Nature): MintItem {
        val item = this.create(name, MintItem(nature, emptyProperties(name)))
        mints[item.nature.displayName] = item
        compostable(item, .95f)
        return item
    }

    private fun hyperTrainingItem(name: String, increaseAmount: Int, targetStats: Set<Stat>, validRange: IntRange): HyperTrainingItem {
        val item = this.create(name, HyperTrainingItem(increaseAmount, targetStats, validRange, emptyProperties(name)))
        hyperTrainingItems.add(item)
        return item
    }

    private fun apricornItem(name: String, apricornBlock: ApricornBlock): ApricornItem {
        val finalName = "${name}_apricorn"
        val item = this.create(finalName, ApricornItem(apricornBlock, emptyProperties(finalName)))
        compostable(item, .65f)
        return item
    }

    private fun apricornSeedItem(name: String, saplingBlock: SaplingBlock, apricornBlock: ApricornBlock): ApricornSeedItem {
        val finalName = "${name}_apricorn_seed"
        Items.BIRCH_SAPLING
        val item = this.create(finalName, ApricornSeedItem(saplingBlock, apricornBlock, emptyProperties(finalName).useItemDescriptionPrefix()))
        compostable(item, .30f)
        return item
    }


    private fun mintSeed(name: String, mintBlock: MintBlock): Item {
        val finalName = "${name}_mint_seeds"
        val item = this.blockItem(finalName, mintBlock)
        compostable(item, .30f)
        return item
    }

    private fun mintLeaf(name: String, mintType: MintType): MintLeafItem {
        val finalName = "${name}_mint_leaf"
        val item = this.create(finalName, MintLeafItem(mintType, emptyProperties(finalName)))
        compostable(item, .50f)
        return item
    }

    private fun compostableItem(name: String, item: Item? = null, increaseLevelChance: Float = .65f): Item {
        val createdItem = this.create(name, item ?: CobblemonItem(emptyProperties(name)))
        compostable(createdItem, increaseLevelChance)
        return createdItem
    }

    private fun compostableHeldItem(name: String, remappedName: String? = null, increaseLevelChance: Float = .65f): CobblemonItem {
        val createdItem = heldItem(name, remappedName)
        compostable(createdItem, increaseLevelChance)
        return createdItem
    }

    private fun compostableBlockItem(name: String, block: Block, increaseLevelChance: Float = .85f): Item {
        val createdItem = this.blockItem(name, block)
        compostable(createdItem, increaseLevelChance)
        return createdItem
    }

    private fun compostableItemNameBlockItem(name: String, block: Block, increaseLevelChance: Float = .30f): Item {
        val createdItem = this.itemNameBlockItem(name, block)
        compostable(createdItem, increaseLevelChance)
        return createdItem
    }

    private fun itemResourceKey(name: String) : ResourceKey<Item> {
        return ResourceKey.create(Registries.ITEM, cobblemonResource(name))
    }

    private fun emptyProperties(name: String): Properties {
        return Properties().setId(itemResourceKey(name))
    }

    private fun pokerodSmithingTemplateItem(): SmithingTemplateItem {
        val upgradeDescription = Component.translatable("upgrade.cobblemon.pokerod").gray()
        val appliesTo = Component.translatable("item.minecraft.fishing_rod").blue()
        val ingredients = Component.translatable("item.cobblemon.smithing_template.pokerod.ingredients").blue()

        return object : SmithingTemplateItem(
            appliesTo,
            ingredients,
            Component.translatable("item.cobblemon.smithing_template.pokerod.base_slot_description"),
            Component.translatable("item.cobblemon.smithing_template.pokerod.additions_slot_description"),
            listOf(cobblemonResource("item/empty_slot_fishing_rod")),
            listOf(cobblemonResource("item/empty_slot_pokeball")),
            emptyProperties("pokerod_smithing_template")
        ) {
            override fun appendHoverText(
                itemStack: ItemStack,
                tooltipContext: Item.TooltipContext,
                tooltipDisplay: TooltipDisplay,
                components: Consumer<Component>,
                tooltipFlag: TooltipFlag,
            ) {
                components.accept(upgradeDescription)
                components.accept(CommonComponents.EMPTY)
                components.accept(Component.translatable("item.minecraft.smithing_template.applies_to").gray())
                components.accept(CommonComponents.space().append(appliesTo))
                components.accept(Component.translatable("item.minecraft.smithing_template.ingredients").gray())
                components.accept(CommonComponents.space().append(ingredients))
            }
        }
    }

    private fun automatonArmorTrimSmithingTemplateItem(): SmithingTemplateItem {
        val upgradeDescription = Component.translatable("trim_pattern.cobblemon.automaton").gray()
        val appliesTo = Component.translatable("item.minecraft.smithing_template.armor_trim.applies_to").blue()
        val ingredients = Component.translatable("item.minecraft.smithing_template.armor_trim.ingredients").blue()

        return object : SmithingTemplateItem(
            appliesTo,
            ingredients,
            Component.translatable("item.minecraft.smithing_template.armor_trim.base_slot_description"),
            Component.translatable("item.minecraft.smithing_template.armor_trim.additions_slot_description"),
            listOf(
                Identifier.withDefaultNamespace("container/slot/helmet"),
                Identifier.withDefaultNamespace("container/slot/chestplate"),
                Identifier.withDefaultNamespace("container/slot/leggings"),
                Identifier.withDefaultNamespace("container/slot/boots"),
            ),
            listOf(
                Identifier.withDefaultNamespace("container/slot/ingot"),
                Identifier.withDefaultNamespace("container/slot/redstone_dust"),
                Identifier.withDefaultNamespace("container/slot/lapis_lazuli"),
                Identifier.withDefaultNamespace("container/slot/quartz"),
                Identifier.withDefaultNamespace("container/slot/diamond"),
                Identifier.withDefaultNamespace("container/slot/emerald"),
                Identifier.withDefaultNamespace("container/slot/amethyst_shard"),
            ),
            emptyProperties("automaton_armor_trim_smithing_template")
        ) {
            override fun appendHoverText(
                itemStack: ItemStack,
                tooltipContext: Item.TooltipContext,
                tooltipDisplay: TooltipDisplay,
                components: Consumer<Component>,
                tooltipFlag: TooltipFlag,
            ) {
                components.accept(upgradeDescription)
                components.accept(CommonComponents.EMPTY)
                components.accept(Component.translatable("item.minecraft.smithing_template.applies_to").gray())
                components.accept(CommonComponents.space().append(appliesTo))
                components.accept(Component.translatable("item.minecraft.smithing_template.ingredients").gray())
                components.accept(CommonComponents.space().append(ingredients))
            }
        }
    }

    private fun foodItem(name: String, nutrition: Int, saturationModifier: Float): CobblemonItem {
        return this.create(name, CobblemonItem(emptyProperties(name).food(FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturationModifier).build())))
    }

    private fun glowItem(name: String, block: Block): GlowItem  = this.create(name, GlowItem(block, emptyProperties(name)))
}
