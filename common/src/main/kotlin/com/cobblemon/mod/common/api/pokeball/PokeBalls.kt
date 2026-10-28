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
import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.data.ServerJsonDataRegistry
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.molang.ExpressionLike
import com.cobblemon.mod.common.api.pokeball.catching.CaptureEffect
import com.cobblemon.mod.common.api.pokeball.catching.CatchRateModifier
import com.cobblemon.mod.common.api.pokeball.catching.effects.FriendshipEarningBoostEffect
import com.cobblemon.mod.common.api.pokeball.catching.modifiers.*
import com.cobblemon.mod.common.api.pokemon.labels.CobblemonPokemonLabels
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.api.pokemon.status.Statuses
import com.cobblemon.mod.common.api.reactive.SimpleObservable
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.cobblemon.mod.common.item.components.PokeBallComponent
import com.cobblemon.mod.common.pokeball.PokeBall
import com.cobblemon.mod.common.util.adapters.*
import com.cobblemon.mod.common.util.asExpressionLike
import com.cobblemon.mod.common.util.cobblemonResource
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
        .registerTypeAdapterFactory(LowerCaseEnumTypeAdapterFactory())
        .disableHtmlEscaping()
        .setPrettyPrinting()
        .create()

    private val pokeBalls = hashMapOf<ResourceLocation, PokeBall>()
    // </editor-fold>

    // <editor-fold desc="Default balls">
    @JvmStatic
    val POKE_BALL
        get() = getPokeBall("poke_ball")
    @JvmStatic
    val SLATE_BALL
        get() = getPokeBall("slate_ball")
    @JvmStatic
    val AZURE_BALL
        get() = getPokeBall("azure_ball")
    @JvmStatic
    val VERDANT_BALL
        get() = getPokeBall("verdant_ball")
    @JvmStatic
    val ROSEATE_BALL
        get() = getPokeBall("roseate_ball")
    @JvmStatic
    val CITRINE_BALL
        get() = getPokeBall("citrine_ball")
    @JvmStatic
    val GREAT_BALL
        get() = getPokeBall("great_ball")
    @JvmStatic
    val ULTRA_BALL
        get() = getPokeBall("ultra_ball")
    @JvmStatic
    val MASTER_BALL
        get() = getPokeBall("master_ball")
    @JvmStatic
    val SAFARI_BALL
        get() = getPokeBall("safari_ball")
    @JvmStatic
    val FAST_BALL
        get() = getPokeBall("fast_ball")
    @JvmStatic
    val LEVEL_BALL
        get() = getPokeBall("level_ball")
    @JvmStatic
    val LURE_BALL
        get() = getPokeBall("lure_ball")
    @JvmStatic
    val HEAVY_BALL
        get() = getPokeBall("heavy_ball")
    @JvmStatic
    val LOVE_BALL
        get() = getPokeBall("love_ball")
    @JvmStatic
    val FRIEND_BALL
        get() = getPokeBall("friend_ball")
    @JvmStatic
    val MOON_BALL
        get() = getPokeBall("moon_ball")
    @JvmStatic
    val SPORT_BALL
        get() = getPokeBall("sport_ball")
    @JvmStatic
    val NET_BALL
        get() = getPokeBall("net_ball")
    @JvmStatic
    val DIVE_BALL
        get() = getPokeBall("dive_ball")
    @JvmStatic
    val NEST_BALL
        get() = getPokeBall("nest_ball")
    @JvmStatic
    val REPEAT_BALL
        get() = getPokeBall("repeat_ball")
    @JvmStatic
    val TIMER_BALL
        get() = getPokeBall("timer_ball")
    @JvmStatic
    val LUXURY_BALL
        get() = getPokeBall("luxury_ball")
    @JvmStatic
    val PREMIER_BALL
        get() = getPokeBall("premier_ball")
    @JvmStatic
    val DUSK_BALL
        get() = getPokeBall("dusk_ball")
    @JvmStatic
    val HEAL_BALL
        get() = getPokeBall("heal_ball")
    @JvmStatic
    val QUICK_BALL
        get() = getPokeBall("quick_ball")
    @JvmStatic
    val CHERISH_BALL
        get() = getPokeBall("cherish_ball")
    @JvmStatic
    val PARK_BALL
        get() = getPokeBall("park_ball")
    @JvmStatic
    val DREAM_BALL
        get() = getPokeBall("dream_ball")
    @JvmStatic
    val BEAST_BALL
        get() = getPokeBall("beast_ball")
    @JvmStatic
    val ANCIENT_POKE_BALL
        get() = getPokeBall("ancient_poke_ball")
    @JvmStatic
    val ANCIENT_CITRINE_BALL
        get() = getPokeBall("ancient_citrine_ball")
    @JvmStatic
    val ANCIENT_VERDANT_BALL
        get() = getPokeBall("ancient_verdant_ball")
    @JvmStatic
    val ANCIENT_AZURE_BALL
        get() = getPokeBall("ancient_azure_ball")
    @JvmStatic
    val ANCIENT_ROSEATE_BALL
        get() = getPokeBall("ancient_roseate_ball")
    @JvmStatic
    val ANCIENT_SLATE_BALL
        get() = getPokeBall("ancient_slate_ball")
    @JvmStatic
    val ANCIENT_IVORY_BALL
        get() = getPokeBall("ancient_ivory_ball")
    @JvmStatic
    val ANCIENT_GREAT_BALL
        get() = getPokeBall("ancient_great_ball")
    @JvmStatic
    val ANCIENT_ULTRA_BALL
        get() = getPokeBall("ancient_ultra_ball")
    @JvmStatic
    val ANCIENT_HEAVY_BALL
        get() = getPokeBall("ancient_heavy_ball")
    @JvmStatic
    val ANCIENT_LEADEN_BALL
        get() = getPokeBall("ancient_leaden_ball")
    @JvmStatic
    val ANCIENT_GIGATON_BALL
        get() = getPokeBall("ancient_gigaton_ball")
    @JvmStatic
    val ANCIENT_FEATHER_BALL
        get() = getPokeBall("ancient_feather_ball")
    @JvmStatic
    val ANCIENT_WING_BALL
        get() = getPokeBall("ancient_wing_ball")
    @JvmStatic
    val ANCIENT_JET_BALL
        get() = getPokeBall("ancient_jet_ball")
    @JvmStatic
    val ANCIENT_ORIGIN_BALL
        get() = getPokeBall("ancient_origin_ball")
    @JvmStatic
    val STRANGE_BALL = getPokeBall("strange_ball")
    // </editor-fold>

    init {
        // we need at least one default ball in case of shenanigans
        createDefault("strange_ball")

        createDefault("great_ball", MultiplierModifier(1.5F))
        createDefault("ultra_ball", MultiplierModifier(2F))
        createDefault("master_ball", GuaranteedModifier())
        createDefault("safari_ball", CatchRateModifiers.SAFARI)
        createDefault("fast_ball", BaseStatModifier(Stats.SPEED, 100, BaseStatModifier.Comparator.GTE, 4F))
        createDefault("level_ball", CatchRateModifiers.LEVEL)
        createDefault("lure_ball", CatchRateModifiers.LURE)
        createDefault("heavy_ball", CatchRateModifiers.WEIGHT_BASED)
        createDefault("love_ball", CatchRateModifiers.LOVE)
        createDefault("friend_ball", effects = listOf("q.pokemon.set_friendship(150.0)".asExpressionLike()))
        createDefault("moon_ball", CatchRateModifiers.MOON_PHASES)
        createDefault("sport_ball", MultiplierModifier(1.5F))
        createDefault("net_ball", CatchRateModifiers.typeBoosting(3F, ElementalTypes.BUG, ElementalTypes.WATER))
        createDefault("dive_ball", CatchRateModifiers.SUBMERGED_IN_WATER, waterDragValue = 0.99F)
        createDefault("nest_ball", CatchRateModifiers.NEST)
        createDefault("repeat_ball", CatchRateModifiers.REPEAT)
        createDefault("timer_ball", CatchRateModifiers.turnBased { turn -> (1F + turn * (1229F / 4096F)).coerceAtMost(4F) })
        createDefault("luxury_ball", /*effects = listOf(FriendshipEarningBoostEffect(2F))*/)
        createDefault("dusk_ball", CatchRateModifiers.LIGHT_LEVEL)
        createDefault("heal_ball", effects = listOf("q.pokemon.heal()".asExpressionLike()))
        createDefault("quick_ball", CatchRateModifiers.turnBased { turn -> if (turn == 1) 5F else 1F })
        createDefault("park_ball", CatchRateModifiers.PARK)
        createDefault("dream_ball", CatchRateModifiers.statusBoosting(4F, Statuses.SLEEP))
        createDefault("beast_ball", DynamicMultiplierModifier({ _, pokemon -> if (pokemon.hasLabels(CobblemonPokemonLabels.ULTRA_BEAST)) 5F else 0.1F }) { _, _ -> true })
        createDefault("ancient_great_ball", MultiplierModifier(1.5F), ancient = true)
        createDefault("ancient_ultra_ball", MultiplierModifier(2F), ancient = true)
        createDefault("ancient_heavy_ball", throwPower = 0.75f, ancient = true)
        createDefault("ancient_leaden_ball", MultiplierModifier(1.5F), throwPower = 0.75f, ancient = true)
        createDefault("ancient_gigaton_ball", MultiplierModifier(2F), throwPower = 0.75f, ancient = true)
        createDefault("ancient_feather_ball", throwPower = 2.5f, ancient = true)
        createDefault("ancient_wing_ball", MultiplierModifier(1.5F), throwPower = 2.5f, ancient = true)
        createDefault("ancient_jet_ball", MultiplierModifier(2F), throwPower = 2.5f, ancient = true)
        createDefault("ancient_origin_ball", GuaranteedModifier(), ancient = true)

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
        this.pokeBalls.clear()

        data.entries.forEach {
            val (key, ball) = it
            ball.name = it.key
            ball.stack = PokeBallComponent.createStack(ball)
            this.pokeBalls[key] = ball
        }

        Cobblemon.LOGGER.info("Loaded ${data.size} poke balls.")
    }

    override fun sync(player: ServerPlayer) {
        // ToDo once datapack pokeball is implemented sync them here
    }

    /**
     * Gets a Pokeball from registry name.
     * @return the pokeball object if found otherwise strange ball.
     */
    @JvmStatic
    fun getPokeBall(name : ResourceLocation): PokeBall = this.pokeBalls[name] ?: STRANGE_BALL

    @JvmStatic
    fun getPokeBall(name: String): PokeBall = getPokeBall(cobblemonResource(name))

    @JvmStatic
    fun all() = this.pokeBalls.values

    private fun createDefault(
        name: String,
        modifier: CatchRateModifier = ExpressionModifier(),
        effects: List<ExpressionLike> = emptyList(),
        waterDragValue: Float = 0.8F,
        model2d: ResourceLocation = cobblemonResource(name),
        model3d: ResourceLocation = cobblemonResource("item/${name}_model"),
        throwPower: Float = 1.25f,
        ancient: Boolean = false,
        color: Color = Color.decode("#ff1111")
    ): PokeBall {
        val identifier = cobblemonResource(name)
        val pokeball = PokeBall(identifier, modifier, effects, PokeBall.PokeBallProperties(), waterDragValue, model2d, model3d, throwPower, ancient, color)
        this.pokeBalls[identifier] = pokeball
        return pokeball
    }
}
