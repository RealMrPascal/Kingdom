import utilities.*

/*
 *
 *  * Copyright (C) 2023 Cobblemon Contributors
 *  *
 *  * This Source Code Form is subject to the terms of the Mozilla Public
 *  * License, v. 2.0. If a copy of the MPL was not distributed with this
 *  * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */

plugins {
	id("cobblemon.base-conventions")
	id("cobblemon.publish-conventions")
	id("net.neoforged.moddev")

	id("net.kyori.blossom")
	id("org.jetbrains.gradle.plugin.idea-ext")
}

val generateAccessTransformer by tasks.registering(AccessWidenerToTransformer::class) {
	description = "AW to AT"
	accessWidener = file(ACCESS_WIDENER)
	accessTransformer = layout.buildDirectory.file("generated/accesstransformer/accesstransformer.cfg")
}

neoForge {
	enable {
		neoFormVersion = libs.versions.neoform.get()
		isDisableRecompilation = true
	}
	parchment {
		minecraftVersion = libs.versions.parchment.minecraft.get()
		mappingsVersion = libs.versions.parchment.mappings.get()
	}
	accessTransformers.from(generateAccessTransformer.flatMap { it.accessTransformer })
	interfaceInjectionData.from(file("src/main/resources/interfaces.json"))
	addModdingDependenciesTo(sourceSets.test.get())
}

repositories {
	maven(url = "${rootProject.projectDir}/deps")
	maven(url = "https://api.modrinth.com/maven")
	maven(url = "https://maven.neoforged.net/releases")
	maven(url = "https://maven.gegy.dev")
	maven(url = "https://maven.fabricmc.net/")
	mavenLocal()
}

dependencies {
	implementation(libs.bundles.kotlin)
	compileOnly(libs.fabric.loader)
	compileOnly(libs.bundles.common.compileOnly)
	api(libs.molang)

	// Integrations
	compileOnlyApi(libs.jei.api)
	compileOnly(libs.bundles.common.integrations.compileOnly) {
		isTransitive = false
	}
	// LambDynamicLights is handled differently because we need the Mojang-mappings version of it.
	compileOnly(libs.lambDynamicLights) {
		capabilities {
			requireCapability("dev.lambdaurora.lambdynamiclights:api-mojmap")
		}
	}
	// Flywheel has no common dep so just pick one and don't use any platform specific code in common
	// modCompileOnly(libs.flywheelFabric)

	// Showdown
	compileOnly(libs.graal.core)

	// Data Storage
	compileOnly(libs.bundles.mongo)

	// Unit Testing
	testImplementation(libs.bundles.unitTesting)
	testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<Test> {
	useJUnitPlatform()
	testLogging {
		setEvents(listOf("failed"))
		setExceptionFormat("full")
	}
}

val writeGitInfo by tasks.registering(WriteProperties::class) {
	description = ""
	destinationFile = layout.buildDirectory.file("generated/gitInfo/cobblemon-git.properties")
	property("commit", gitCommit())
	property("branch", gitBranch())
}
sourceSets.main { output.dir(mapOf("builtBy" to writeGitInfo), layout.buildDirectory.dir("generated/gitInfo")) }

tasks.processResources {
	exclude("data/**/README.md")
}

sourceSets {
	main {
		blossom {
			kotlinSources {
				fun generateLicenseHeader(): String {
					val builder = StringBuilder()
					builder.append("/*\n")
					rootProject.file("HEADER").forEachLine {
						if (it.isEmpty()) {
							builder.append(" *").append("\n")
						} else {
							builder.append(" * ").append(it).append("\n")
						}
					}

					return builder.append(" */").append("\n").toString()
				}

				property("license", generateLicenseHeader())
				property("modid", "cobblemon")
				property("version", project.version())
				property("isSnapshot", if (rootProject.isSnapshot()) "true" else "false")
				System.getProperty("buildNumber")?.let { property("buildNumber", it) }
			}
		}
	}
}

publishing.publications.named<MavenPublication>(project.name) {
	artifact(tasks.jar)
	artifact(tasks.named("sourcesJar"))
}
