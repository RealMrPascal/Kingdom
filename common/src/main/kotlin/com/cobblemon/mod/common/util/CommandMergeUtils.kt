/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.util

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.exceptions.CommandSyntaxException
import com.mojang.brigadier.tree.CommandNode
import java.util.function.Predicate

/**
 * Merges [branch] into an already registered root command while keeping each side's requirements.
 *
 * Nodes shared by both trees become usable as soon as any of their children is, and every original-only child
 * inherits the requirements of the shared nodes above it. So vanilla's op check keeps guarding vanilla's syntax,
 * while the merged branch only needs its own requirements (e.g. Cobblemon permission nodes).
 *
 * Put requirements (e.g. `.permission(...)`) on the first node that is new to the tree; requirements and commands on
 * nodes that already exist in the original tree are ignored in favour of the original ones.
 *
 * Must run after the original command is registered. Falls back to a plain register if it doesn't exist.
 */
fun <S> CommandDispatcher<S>.mergeInto(branch: LiteralArgumentBuilder<S>) {
	val existing = root.getChild(branch.literal) ?: run { register(branch); return }
	val merged = merge(existing, branch.build(), Predicate { true })
	root.children.remove(existing)
	root.addChild(merged)
}

private fun <S> merge(existing: CommandNode<S>, ours: CommandNode<S>, inherited: Predicate<S>): CommandNode<S> {
	val originalRequirement = inherited.and(existing.requirement)
	val builder = existing.createBuilder()
	val existingCommand = existing.command
	if (existingCommand != null) {
		builder.executes { ctx ->
			if (!originalRequirement.test(ctx.source)) throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand()
				.create()
			existingCommand.run(ctx)
		}
	} else {
		ours.command?.let { builder.executes(it) }
	}

	for (child in existing.children) {
		val match = ours.getChild(child.name)
		builder.then(
			if (match == null) withRequirement(child, child.requirement.and(originalRequirement)) else merge(
				child,
				match,
				originalRequirement
			)
		)
	}
	for (child in ours.children) {
		if (existing.getChild(child.name) == null) builder.then(child)
	}

	lateinit var node: CommandNode<S>
	builder.requires { src ->
		(existingCommand != null && originalRequirement.test(src)) || node.children.any {
			it.canUse(
				src
			)
		}
	}
	node = builder.build()
	return node
}

private fun <S> withRequirement(node: CommandNode<S>, requirement: Predicate<S>): CommandNode<S> {
	val builder = node.createBuilder().requires(requirement)
	node.children.forEach { builder.then(it) }
	return builder.build()
}
