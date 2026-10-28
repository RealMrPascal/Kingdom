/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.pokeball

import com.bedrockk.molang.Expression
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.data.ServerJsonDataRegistry
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.molang.ExpressionLike
import com.cobblemon.mod.common.api.pokeball.catching.CaptureEffect
import com.cobblemon.mod.common.api.pokeball.catching.CatchRateModifier
import com.cobblemon.mod.common.api.pokeball.catching.effects.FriendshipEarningBoostEffect
import com.cobblemon.mod.common.api.pokeball.catching.modifiers.BaseStatModifier
import com.cobblemon.mod.common.api.pokeball.catching.modifiers.CatchRateModifiers
import com.cobblemon.mod.common.api.pokeball.catching.modifiers.DynamicMultiplierModifier
import com.cobblemon.mod.common.api.pokeball.catching.modifiers.ExpressionModifier
import com.cobblemon.mod.common.api.pokemon.labels.CobblemonPokemonLabels
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.api.reactive.SimpleObservable
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.cobblemon.mod.common.item.components.PokeBallComponent
import com.cobblemon.mod.common.net.messages.client.pokeballs.PokeBallsRegistrySyncPacket
import com.cobblemon.mod.common.pokeball.PokeBall
import com.cobblemon.mod.common.util.adapters.*
import com.cobblemon.mod.common.util.asExpressionLike
import com.cobblemon.mod.common.util.cobblemonResource
import com.cobblemon.mod.common.util.removeIf
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import net.minecraft.advancements.critereon.MinMaxBounds
import net.minecraft.core.HolderLookup
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.packs.PackType
import net.minecraft.util.LowerCaseEnumTypeAdapterFactory
import java.awt.Color
import kotlin.math.roundToInt

/**
 * The data registry for [PokeBall]s.
 * All the pokeball fields are guaranteed to exist
 */
object PokeBalls : ServerJsonDataRegistry<PokeBall> {
    // <editor-fold desc="Registry definitions">
    override val type = PackType.SERVER_DATA
    override val resourcePath = "pokeballs"
    override val id = cobblemonResource(resourcePath)
    override val observable = SimpleObservable<PokeBalls>()
    override val typeToken: TypeToken<PokeBall> = TypeToken.get(PokeBall::class.java)

    override fun setupParser(registry: HolderLookup.Provider): Gson = GsonBuilder()
        .registerTypeAdapter(ResourceLocation::class.java, IdentifierAdapter)
        .registerTypeAdapter(Expression::class.java, ExpressionAdapter)
        .registerTypeAdapter(ExpressionLike::class.java, ExpressionLikeAdapter)
        .registerTypeAdapter(IntRange::class.java, IntRangeAdapter)
        .registerTypeAdapter(MinMaxBounds.Doubles::class.java, FloatNumberRangeAdapter)
        .registerTypeAdapter(CatchRateModifier::class.java, CobblemonCatchRateModifierAdapter)
        .registerTypeAdapter(CaptureEffect::class.java, CobblemonCaptureEffectAdapter)
        .registerTypeAdapter(Color::class.java, LiteralHexColorAdapter)
        .registerTypeAdapter(PokeBall::class.java, PokeBallAdapter)
        .registerTypeAdapterFactory(OptionalTypeAdapterFactory())
        .registerTypeAdapterFactory(LowerCaseEnumTypeAdapterFactory())
        .disableHtmlEscaping()
        .setPrettyPrinting()
        .create()

    private val entries = hashMapOf<ResourceLocation, PokeBall>()
    // </editor-fold>

    // <editor-fold desc="Default balls">
    @JvmStatic
    @get:JvmName("getPokeBall")
    val POKE_BALL
        get() = getPokeBall("poke_ball")

    @JvmStatic
    @get:JvmName("getSlateBall")
    val SLATE_BALL
        get() = getPokeBall("slate_ball")

    @JvmStatic
    @get:JvmName("getAzureBall")
    val AZURE_BALL
        get() = getPokeBall("azure_ball")

    @JvmStatic
    @get:JvmName("getVerdantBall")
    val VERDANT_BALL
        get() = getPokeBall("verdant_ball")

    @JvmStatic
    @get:JvmName("getRoseateBall")
    val ROSEATE_BALL
        get() = getPokeBall("roseate_ball")

    @JvmStatic
    @get:JvmName("getCitrineBall")
    val CITRINE_BALL
        get() = getPokeBall("citrine_ball")

    @JvmStatic
    @get:JvmName("getGreatBall")
    val GREAT_BALL
        get() = getPokeBall("great_ball")

    @JvmStatic
    @get:JvmName("getUltraBall")
    val ULTRA_BALL
        get() = getPokeBall("ultra_ball")

    @JvmStatic
    @get:JvmName("getMasterBall")
    val MASTER_BALL
        get() = getPokeBall("master_ball")

    @JvmStatic
    @get:JvmName("getSafariBall")
    val SAFARI_BALL
        get() = getPokeBall("safari_ball")

    @JvmStatic
    @get:JvmName("getFastBall")
    val FAST_BALL
        get() = getPokeBall("fast_ball")

    @JvmStatic
    @get:JvmName("getLevelBall")
    val LEVEL_BALL
        get() = getPokeBall("level_ball")

    @JvmStatic
    @get:JvmName("getLureBall")
    val LURE_BALL
        get() = getPokeBall("lure_ball")

    @JvmStatic
    @get:JvmName("getHeavyBall")
    val HEAVY_BALL
        get() = getPokeBall("heavy_ball")

    @JvmStatic
    @get:JvmName("getLoveBall")
    val LOVE_BALL
        get() = getPokeBall("love_ball")

    @JvmStatic
    @get:JvmName("getFriendBall")
    val FRIEND_BALL
        get() = getPokeBall("friend_ball")

    @JvmStatic
    @get:JvmName("getMoonBall")
    val MOON_BALL
        get() = getPokeBall("moon_ball")

    @JvmStatic
    @get:JvmName("getSportBall")
    val SPORT_BALL
        get() = getPokeBall("sport_ball")

    @JvmStatic
    @get:JvmName("getNetBall")
    val NET_BALL
        get() = getPokeBall("net_ball")

    @JvmStatic
    @get:JvmName("getDiveBall")
    val DIVE_BALL
        get() = getPokeBall("dive_ball")

    @JvmStatic
    @get:JvmName("getNestBall")
    val NEST_BALL
        get() = getPokeBall("nest_ball")

    @JvmStatic
    @get:JvmName("getRepeatBall")
    val REPEAT_BALL
        get() = getPokeBall("repeat_ball")

    @JvmStatic
    @get:JvmName("getTimerBall")
    val TIMER_BALL
        get() = getPokeBall("timer_ball")

    @JvmStatic
    @get:JvmName("getLuxuryBall")
    val LUXURY_BALL
        get() = getPokeBall("luxury_ball")

    @JvmStatic
    @get:JvmName("getPremierBall")
    val PREMIER_BALL
        get() = getPokeBall("premier_ball")

    @JvmStatic
    @get:JvmName("getDuskBall")
    val DUSK_BALL
        get() = getPokeBall("dusk_ball")

    @JvmStatic
    @get:JvmName("getHealBall")
    val HEAL_BALL
        get() = getPokeBall("heal_ball")

    @JvmStatic
    @get:JvmName("getQuickBall")
    val QUICK_BALL
        get() = getPokeBall("quick_ball")

    @JvmStatic
    @get:JvmName("getCherishBall")
    val CHERISH_BALL
        get() = getPokeBall("cherish_ball")

    @JvmStatic
    @get:JvmName("getParkBall")
    val PARK_BALL
        get() = getPokeBall("park_ball")

    @JvmStatic
    @get:JvmName("getDreamBall")
    val DREAM_BALL
        get() = getPokeBall("dream_ball")

    @JvmStatic
    @get:JvmName("getBeastBall")
    val BEAST_BALL
        get() = getPokeBall("beast_ball")

    @JvmStatic
    @get:JvmName("getAncientPokeBall")
    val ANCIENT_POKE_BALL
        get() = getPokeBall("ancient_poke_ball")

    @JvmStatic
    @get:JvmName("getAncientCitrineBall")
    val ANCIENT_CITRINE_BALL
        get() = getPokeBall("ancient_citrine_ball")

    @JvmStatic
    @get:JvmName("getAncientVerdantBall")
    val ANCIENT_VERDANT_BALL
        get() = getPokeBall("ancient_verdant_ball")

    @JvmStatic
    @get:JvmName("getAncientAzureBall")
    val ANCIENT_AZURE_BALL
        get() = getPokeBall("ancient_azure_ball")

    @JvmStatic
    @get:JvmName("getAncientRoseateBall")
    val ANCIENT_ROSEATE_BALL
        get() = getPokeBall("ancient_roseate_ball")

    @JvmStatic
    @get:JvmName("getAncientSlateBall")
    val ANCIENT_SLATE_BALL
        get() = getPokeBall("ancient_slate_ball")

    @JvmStatic
    @get:JvmName("getAncientIvoryBall")
    val ANCIENT_IVORY_BALL
        get() = getPokeBall("ancient_ivory_ball")

    @JvmStatic
    @get:JvmName("getAncientGreatBall")
    val ANCIENT_GREAT_BALL
        get() = getPokeBall("ancient_great_ball")

    @JvmStatic
    @get:JvmName("getAncientUltraBall")
    val ANCIENT_ULTRA_BALL
        get() = getPokeBall("ancient_ultra_ball")

    @JvmStatic
    @get:JvmName("getAncientHeavyBall")
    val ANCIENT_HEAVY_BALL
        get() = getPokeBall("ancient_heavy_ball")

    @JvmStatic
    @get:JvmName("getAncientLeadenBall")
    val ANCIENT_LEADEN_BALL
        get() = getPokeBall("ancient_leaden_ball")

    @JvmStatic
    @get:JvmName("getAncientGigatonBall")
    val ANCIENT_GIGATON_BALL
        get() = getPokeBall("ancient_gigaton_ball")

    @JvmStatic
    @get:JvmName("getAncientFeatherBall")
    val ANCIENT_FEATHER_BALL
        get() = getPokeBall("ancient_feather_ball")

    @JvmStatic
    @get:JvmName("getAncientWingBall")
    val ANCIENT_WING_BALL
        get() = getPokeBall("ancient_wing_ball")

    @JvmStatic
    @get:JvmName("getAncientJetBall")
    val ANCIENT_JET_BALL
        get() = getPokeBall("ancient_jet_ball")

    @JvmStatic
    @get:JvmName("getAncientOriginBall")
    val ANCIENT_ORIGIN_BALL
        get() = getPokeBall("ancient_origin_ball")

    @JvmStatic
    @get:JvmName("getStrangeBall")
    val STRANGE_BALL = create("strange_ball")
    // </editor-fold>

    init {
        // we need at least one default ball in case of shenanigans
        create("strange_ball")

        create("safari_ball", CatchRateModifiers.SAFARI)
        create("fast_ball", BaseStatModifier(Stats.SPEED, 100, BaseStatModifier.Comparator.GTE, 4F))
        create("level_ball", CatchRateModifiers.LEVEL)
        create("lure_ball", CatchRateModifiers.LURE)
        create("heavy_ball", CatchRateModifiers.WEIGHT_BASED)
        create("love_ball", CatchRateModifiers.LOVE)
        create("friend_ball", effects = listOf("q.pokemon.set_friendship(150.0)".asExpressionLike()))
        create("moon_ball", CatchRateModifiers.MOON_PHASES)
        create("net_ball", CatchRateModifiers.typeBoosting(3F, ElementalTypes.BUG, ElementalTypes.WATER))
        create("dive_ball", CatchRateModifiers.SUBMERGED_IN_WATER, waterDragValue = 0.99F)
        create("nest_ball", CatchRateModifiers.NEST)
        create("repeat_ball", CatchRateModifiers.REPEAT)
        create("timer_ball", CatchRateModifiers.turnBased { turn -> (1F + turn * (1229F / 4096F)).coerceAtMost(4F) })
        create("luxury_ball" /*effects = listOf(FriendshipEarningBoostEffect(2F))*/)
        create("dusk_ball", CatchRateModifiers.LIGHT_LEVEL)
        create("heal_ball", effects = listOf("q.pokemon.heal()".asExpressionLike()))
        create("quick_ball", CatchRateModifiers.turnBased { turn -> if (turn == 1) 5F else 1F })
        create("park_ball", CatchRateModifiers.PARK)
        create("dream_ball", CatchRateModifiers.statusBoosting(4F, Statuses.SLEEP))
        create(
            "beast_ball",
            DynamicMultiplierModifier({ _, pokemon -> if (pokemon.hasLabels(CobblemonPokemonLabels.ULTRA_BEAST)) 5F else 0.1F }) { _, _ -> true })

        // Luxury ball effect, low priority as it must be triggered before soothe bell as of gen 4
        CobblemonEvents.FRIENDSHIP_UPDATED.subscribe(priority = Priority.LOW) { event ->
            if (!event.earned) {
                return@subscribe
            }
            var increment = (event.newFriendship - event.pokemon.friendship).toFloat()
            if (increment <= 0) {
                return@subscribe
            }
            event.pokemon.caughtBall.effects.filterIsInstance<FriendshipEarningBoostEffect>()
                .forEach { increment *= it.multiplier }
            event.newFriendship = event.pokemon.friendship + increment.roundToInt()
        }
    }

    override fun reload(
        data: Map<ResourceLocation, PokeBall>,
        registry: HolderLookup.Provider
    ) {
        this.entries.removeIf { it.key != cobblemonResource("strange_ball") }

        data.entries.forEach {
            val (key, ball) = it
            ball.name = key
            when(CobblemonItems.pokeBalls.containsKey(key)) {
                true -> {
                    val item = CobblemonItems.pokeBalls.get(key)!!
                    item.pokeBall = ball
                    ball.stack = item.defaultInstance
                }

                false -> {
                    ball.stack = PokeBallComponent.createStack(ball)
                }
            }

            this.entries[key] = ball
        }

        Cobblemon.LOGGER.info("Loaded ${data.size} poke balls.")
    }

    override fun sync(player: ServerPlayer) {
        PokeBallsRegistrySyncPacket(this.entries).sendToPlayer(player)
    }

    /**
     * Gets a Pokeball from registry name.
     * @return the pokeball object if found otherwise strange ball.
     */
    @JvmStatic
    fun getPokeBall(name: ResourceLocation): PokeBall = this.entries[name] ?: STRANGE_BALL

    @JvmStatic
    fun getPokeBall(name: String): PokeBall = getPokeBall(cobblemonResource(name))

    @JvmStatic
    fun all() = this.entries.values

    fun create(
        name: String,
        modifier: CatchRateModifier = ExpressionModifier(),
        effects: List<ExpressionLike> = emptyList(),
        waterDragValue: Float = 0.8F,
        model2d: ResourceLocation = cobblemonResource(name),
        model3d: ResourceLocation = cobblemonResource("item/${name}_model"),
        throwPower: Float = 1.25f,
        ancient: Boolean = false,
        color: Color = Color.RED
    ): PokeBall = PokeBall(
        cobblemonResource(name),
        modifier,
        effects,
        PokeBall.PokeBallProperties(),
        waterDragValue,
        model2d,
        model3d,
        throwPower,
        ancient,
        color
    ).also {
        this.entries[it.name] = it
        return it
    }
}
