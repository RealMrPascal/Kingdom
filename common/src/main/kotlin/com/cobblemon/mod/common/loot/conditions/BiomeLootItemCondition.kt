package com.cobblemon.mod.common.loot.conditions

import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition
import com.cobblemon.mod.common.api.conditional.makeCodecForRegistryLikeCondition
import com.cobblemon.mod.common.loot.CobblemonLootItemConditions
import com.cobblemon.mod.common.util.toBlockPos
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType

class BiomeLootItemCondition(
    val biome: RegistryLikeCondition<Biome>
) : LootItemCondition {
    override fun getType(): LootItemConditionType {
        return CobblemonLootItemConditions.BIOME_CONDITION
    }

    override fun test(t: LootContext): Boolean {
        val temp = biome.fits(t.level.getBiome(t.getParam(LootContextParams.ORIGIN).toBlockPos()))
        return temp
    }

    companion object {
        private val BIOME_CODEC = makeCodecForRegistryLikeCondition("biome", Registries.BIOME)

        val CODEC: MapCodec<BiomeLootItemCondition> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                BIOME_CODEC.fieldOf("biome")
                    .forGetter(BiomeLootItemCondition::biome)
                ).apply(instance, ::BiomeLootItemCondition)
        }
    }
}