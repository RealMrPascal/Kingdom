/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.api.ai.config.objective

import com.bedrockk.molang.runtime.value.StringValue
import com.cobblemon.mod.common.api.ai.BehaviourConfigurationContext
import com.cobblemon.mod.common.api.ai.ExpressionOrEntityVariable
import com.cobblemon.mod.common.api.ai.asExpression
import com.cobblemon.mod.common.api.ai.biggerbrain.BiggerBrain
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.Objective
import com.cobblemon.mod.common.api.ai.biggerbrain.objective.ObjectiveStatus
import com.cobblemon.mod.common.api.ai.config.task.RunScriptTaskConfig.Companion.SCRIPT_CATEGORY
import com.cobblemon.mod.common.api.ai.stringVariable
import com.cobblemon.mod.common.api.npc.configuration.MoLangConfigVariable
import com.cobblemon.mod.common.api.scripting.CobblemonScripts
import com.cobblemon.mod.common.util.asIdentifierDefaultingNamespace
import com.cobblemon.mod.common.util.resolveString
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.memory.MemoryModuleType

class RunScript(
    val description: String,
    val script: ExpressionOrEntityVariable,
): Objective {
    override fun getDescription(entity: LivingEntity) = description

    override fun perform(
        entity: LivingEntity,
        brain: BiggerBrain,
        activeObjectiveTags: MutableSet<String>
    ): ObjectiveStatus {
        val result = CobblemonScripts.run(
            identifier = molang.resolveString(script.asExpression()).asIdentifierDefaultingNamespace(),
            runtime = molang
        )
        return if (result != null && result is StringValue) {
            ObjectiveStatus.valueOf(result.asString().uppercase())
        } else {
            ObjectiveStatus.ACTIVE
        }
    }

    class Config : ObjectiveConfig {
        val script = stringVariable(SCRIPT_CATEGORY, "script", "cobblemon:dummy_script").asExpressible()
        val description = createVariable("'Run script'")
        val variables = mutableListOf<MoLangConfigVariable>()
        val memories = mutableSetOf<MemoryModuleType<*>>()

        override fun getVariables(
            entity: LivingEntity,
            ctx: BehaviourConfigurationContext
        ): List<MoLangConfigVariable> {
            ctx.addMemories(memories)
            return variables
        }

        override fun create(entity: LivingEntity, ctx: BehaviourConfigurationContext): Objective {
            return RunScript(
                description = ctx.runtime.resolveString(description.asExpression()),
                script = script,
            )
        }
    }
}