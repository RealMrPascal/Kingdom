/*
 * Copyright (C) 2023 Cobblemon Contributors
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.cobblemon.mod.common.util

import com.cobblemon.mod.common.Cobblemon
import java.io.File
import java.nio.file.FileVisitResult
import java.nio.file.FileVisitResult.CONTINUE
import java.nio.file.FileVisitResult.SKIP_SUBTREE
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import kotlin.io.path.toPath
import net.minecraft.resources.ResourceLocation
import kotlin.io.path.name
import kotlin.text.endsWith

/**
 * Basic functions for dealing with assets inside the mod, using the standard file visitor
 * strategy.
 *
 * @author Hiroku
 * @since February 10th, 2022
 */
object AssetLoading {
    fun ResourceLocation.toPath() = toURL()?.toPath()
    fun ResourceLocation.toURL() =
        Cobblemon::class.java.getResource(String.format("/assets/%s/%s", namespace, path))?.toURI()

    fun fileSearch(dir: Path, filter: (Path) -> Boolean, recursive: Boolean): List<Path> {
        val files = mutableListOf<Path>()
        Files.walkFileTree(dir, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, fileAttributes: BasicFileAttributes): FileVisitResult {
                if (filter(file)) {
                    files.add(file)
                }
                return when (recursive) {
                    true -> CONTINUE
                    false -> SKIP_SUBTREE
                }
            }
        })
        return files
    }

    fun searchFor(dir: String, suffix: String, list: MutableList<File>) {
        val file = File(dir)
        val ls = file.list() ?: return
        for (name in ls) {
            val subFile = File("$dir/$name")
            if (subFile.isFile && name.endsWith(suffix)) {
                list.add(subFile)
            } else if (subFile.isDirectory) {
                searchFor(dir = "$dir/$name", suffix = suffix, list = list)
            }
        }
    }

    /**
     * very "clever" way to get all files in asset folder in loaded minecraft client env
     *
     */
    fun allAtPath(dir: Path, recursive: Boolean = false, suffix: String = ".json", take: Int = 2) = fileSearch(
        dir = dir,
        recursive = recursive,
        filter = { path -> path.name.endsWith(suffix) },
    ).map { it.toString().removeSuffix(suffix).split("/").takeLast(take).joinToString("/") }
}
