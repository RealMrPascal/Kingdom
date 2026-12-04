/*
 *
 *  * Copyright (C) 2023 Cobblemon Contributors
 *  *
 *  * This Source Code Form is subject to the terms of the Mozilla Public
 *  * License, v. 2.0. If a copy of the MPL was not distributed with this
 *  * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
	id("java")
	id("java-library")

	id("net.neoforged.licenser")
	kotlin("jvm")
}

group = rootProject.group
version = rootProject.version
description = rootProject.description

java {
	toolchain {
		languageVersion.set(JavaLanguageVersion.of(21))
	}
}

repositories {
	mavenCentral()
	//JEI
	maven("https://maven.blamejared.com/")
	maven("https://maven.parchmentmc.org")

	// AppleSkin
	maven("https://maven.ryanliptak.com/")
}

license {
	header(rootProject.file("HEADER"))
	include("**/*.kt", "**/*.java")
}

tasks {
	withType<JavaCompile> {
		options.encoding = "UTF-8"
		options.release.set(21)
		options.compilerArgs.add("-Xlint:-processing,-classfile,-serial")
	}

	withType<KotlinCompile> {
		compilerOptions.jvmTarget.set(JvmTarget.JVM_21)
	}

	withType<Jar> {
		from(rootProject.file("LICENSE"))
	}

	named<Jar>("jar") {
		entryCompression = ZipEntryCompression.STORED
	}

	withType<Jar>().named { it == "sourcesJar" }.configureEach {
		exclude("assets/**", "data/**")
	}
}
