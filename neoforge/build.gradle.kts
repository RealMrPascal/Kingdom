/*
 *
 *  * Copyright (C) 2023 Cobblemon Contributors
 *  *
 *  * This Source Code Form is subject to the terms of the Mozilla Public
 *  * License, v. 2.0. If a copy of the MPL was not distributed with this
 *  * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */

import utilities.ACCESS_WIDENER
import utilities.AccessWidenerToTransformer
import utilities.DEV_CLIENT_ARGS
import utilities.copyJarToRootLibs

plugins {
	id("cobblemon.platform-conventions")
	id("cobblemon.publish-conventions")
	id("net.neoforged.moddev")
}

val generateAccessTransformer by tasks.registering(AccessWidenerToTransformer::class) {
	description = "AW to AT"
	accessWidener = project(":common").file(ACCESS_WIDENER)
	accessTransformer = layout.buildDirectory.file("generated/accesstransformer/META-INF/accesstransformer.cfg")
}

val localRuntime: Configuration by configurations.creating
configurations.runtimeClasspath { extendsFrom(localRuntime) }

neoForge {
	enable {
		version = libs.versions.neoforge.get()
		isDisableRecompilation = true
	}
	parchment {
		minecraftVersion = libs.versions.parchment.minecraft.get()
		mappingsVersion = libs.versions.parchment.mappings.get()
	}
	accessTransformers.from(generateAccessTransformer.flatMap { it.accessTransformer })

	runs {
		create("client") {
			client()
			gameDirectory = file("runClient")
//            jvmArgument("-Dmixin.debug=true")
			programArguments.addAll(DEV_CLIENT_ARGS)
		}
		create("server") {
			server()
			gameDirectory = file("runServer")
		}
	}

	mods {
		create("cobblemon") {
			sourceSet(sourceSets.main.get())
			sourceSet(project(":common").sourceSets.main.get())
		}
	}
}

repositories {
	maven(url = "${rootProject.projectDir}/deps")
	maven(url = "https://thedarkcolour.github.io/KotlinForForge/")
	maven(url = "https://api.modrinth.com/maven")
	maven(url = "https://maven.neoforged.net/releases")
	mavenLocal()
}

dependencies {
	//shadowCommon group: 'commons-io', name: 'commons-io', version: '2.6'
	//modImplementation(libs.flywheelForge)
	//include(libs.flywheelForge)
	localRuntime(libs.neoforge.debugutils)
	runtimeOnly(libs.bundles.neoforge.integrations.runtimeOnly)
	runtimeOnly(libs.bundles.mongo)
	"additionalRuntimeClasspath"(libs.bundles.mongo)

	implementation(libs.neo.kotlin.forge)

	testImplementation(project(":common"))

	jarJar(libs.bundles.mongo)
	runtimeOnly(libs.bundles.graal)

	listOf(
		libs.bundles.graal,
		libs.molang
	).forEach {
		"additionalRuntimeClasspath"(it)
		bundle(it)
	}

	// AppleSkin stores api under `api` classifier in their coordinates
	// Because of that, we cannot just add it to integrations bundle
	compileOnly(variantOf(libs.appleskin.api.neoforge) { classifier("api") })
}

tasks {
	jar {
		destinationDirectory = layout.buildDirectory.dir("devlibs")
	}

	shadowJar {
		from(generateAccessTransformer.flatMap { it.accessTransformer }) {
			into("META-INF")
		}

		relocate("org.graalvm", "com.cobblemon.mod.relocations.graalvm")
		relocate("com.ibm.icu", "com.cobblemon.mod.relocations.ibm.icu")
	}

	processResources {
		inputs.property("version", rootProject.version)
		inputs.property("minecraft_version", rootProject.property("mc_version").toString())
		inputs.property("java_version", rootProject.property("java_version").toString())

		filesMatching("META-INF/neoforge.mods.toml") {
			expand(
				"version" to rootProject.version,
				"minecraft_version" to rootProject.property("mc_version").toString(),
				"java_version" to rootProject.property("java_version").toString()
			)
		}
	}

	register<Jar>("productionJar") {
		description = ""
		archiveBaseName.set("Cobblemon-${project.name}")
		archiveVersion.set("${rootProject.version}")
		from(shadowJar.flatMap { it.archiveFile }.map { zipTree(it) })
		from(jarJar)
		manifest.from(shadowJar.get().manifest)
		duplicatesStrategy = DuplicatesStrategy.EXCLUDE
		exclude("cobblemon-common.accesswidener", "**/module-info.class")
		includeEmptyDirs = false
	}

	assemble {
		dependsOn("productionJar")
	}

	sourcesJar {
		val depSources = project(":common").tasks.sourcesJar
		duplicatesStrategy = DuplicatesStrategy.EXCLUDE
		dependsOn(depSources)
		from(depSources.get().archiveFile.map { zipTree(it) })
	}
}

publishing {
	publications.named<MavenPublication>(project.name) {
		artifact(tasks.named("productionJar"))
		artifact(tasks.sourcesJar)
	}
}

copyJarToRootLibs(tasks.named<Jar>("productionJar"))

//jar {
//    classifier("dev")
//    manifest {
//        attributes(
//                "Specification-Title" to rootProject.mod_id,
//                "Specification-Vendor" to "Cable MC",
//                "Specification-Version" to "1",
//                "Implementation-Title" to rootProject.mod_id,
//                "Implementation-Version" to project.version,
//                "Implementation-Vendor" to "Cable MC",
//        )
//    }
//}
//
//sourcesJar {
//    def commonSources = project(":common").sourcesJar
//    dependsOn commonSources
//    from commonSources.archiveFile.map { zipTree(it) }
//}
//
//components.java {
//    withVariantsFromConfiguration(project.configurations.shadowRuntimeElements) {
//        skip()
//    }
//}