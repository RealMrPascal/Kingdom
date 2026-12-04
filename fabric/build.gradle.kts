/*
 *
 *  * Copyright (C) 2023 Cobblemon Contributors
 *  *
 *  * This Source Code Form is subject to the terms of the Mozilla Public
 *  * License, v. 2.0. If a copy of the MPL was not distributed with this
 *  * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 */

import net.fabricmc.loom.task.RemapJarTask
import utilities.ACCESS_WIDENER
import utilities.DEV_CLIENT_ARGS
import utilities.copyJarToRootLibs

configurations.all {
	resolutionStrategy {
		force(libs.fabric.loader)
	}
}

plugins {
	id("cobblemon.platform-conventions")
	id("cobblemon.publish-conventions")
	id("fabric-loom")
}

loom {
	accessWidenerPath.set(project(":common").file(ACCESS_WIDENER))
	mixin.useLegacyMixinAp.set(false)

	runConfigs.configureEach { isIdeConfigGenerated = true }
	runConfigs.named("client") {
		runDir = "runClient"
//        vmArg("-Dmixin.debug=true")
		programArgs(DEV_CLIENT_ARGS)
	}
	runConfigs.named("server") {
		runDir = "runServer"
	}

	mods.maybeCreate("main").apply {
		sourceSet(sourceSets.main.get())
		sourceSet("main", project(":common"))
	}
}

val generatedResources = file("src/generated/resources")

sourceSets.main {
	resources {
		srcDir(generatedResources)
	}
}

repositories {
	maven(url = "${rootProject.projectDir}/deps")
	mavenLocal()
	maven("https://oss.sonatype.org/content/repositories/snapshots")
	maven(url = "https://api.modrinth.com/maven")
	maven(url = "https://maven.terraformersmc.com/releases/")
}

dependencies {
	minecraft("net.minecraft:minecraft:${rootProject.property("mc_version")}")
	mappings(loom.layered {
		officialMojangMappings()
		parchment("org.parchmentmc.data:parchment-${libs.versions.parchment.minecraft.get()}:${libs.versions.parchment.mappings.get()}@zip")
	})
	modLocalRuntime(libs.fabric.debugutils)
	modImplementation(libs.fabric.loader)
	modApi(libs.fabric.api)
	modApi(libs.bundles.fabric)

	modCompileOnly(libs.bundles.common.integrations.compileOnly) {
		isTransitive = false
	}

	modImplementation(libs.bundles.fabric.integrations.implementation)
	modRuntimeOnly(libs.bundles.fabric.integrations.runtimeOnly)
	modRuntimeOnly(libs.bundles.mongo)

//    modImplementation(libs.flywheelFabric)
//    include(libs.flywheelFabric)

	listOf(
		libs.fabric.kotlin,
		libs.bundles.graal,
		libs.bundles.mongo
	).forEach {
		include(it)
	}

	modRuntimeOnly(libs.bundles.graal)

	include(libs.fabric.kotlin)

	listOf(
		libs.molang
	).forEach {
		bundle(it)
		runtimeOnly(it)
	}

	minecraftServerLibraries(libs.icu4j)

	// fabric version of AppleSkin api is broken, so we modCompileOnly the mod
	modCompileOnly(libs.appleskin.api.fabric) {
		exclude(module = "modmenu")
	}
}

publishing {
	publications.named<MavenPublication>(project.name) {
		artifact(tasks.remapJar)
		artifact(tasks.remapSourcesJar)

		@Suppress("UnstableApiUsage")
		loom.disableDeprecatedPomGeneration(this)

		pom.withXml {
			val root = asNode()
			val depsNode = (root["dependencies"] as? groovy.util.NodeList)
				?.firstOrNull() as? groovy.util.Node
				?: root.appendNode("dependencies")

			configurations.getByName("include").allDependencies
				.filterIsInstance<ExternalModuleDependency>()
				.forEach { dep ->
					depsNode.appendNode("dependency").apply {
						appendNode("groupId", dep.group)
						appendNode("artifactId", dep.name)
						appendNode("version", dep.version)
						appendNode("scope", "compile")
					}
				}
		}
	}
}

tasks {
	val copyAccessWidener by registering(Copy::class) {
		description = ""
		from(loom.accessWidenerPath)
		into(generatedResources)
		dependsOn(checkLicenseMain)
	}

	processResources {
		dependsOn(copyAccessWidener)
		inputs.property("version", rootProject.version)
		inputs.property("fabric_loader_version", libs.versions.fabric.loader.get())
		inputs.property("fabric_api_version", libs.versions.fabric.api.get())
		inputs.property("minecraft_version", rootProject.property("mc_version").toString())
		inputs.property("java_version", rootProject.property("java_version").toString())

		filesMatching("fabric.mod.json") {
			expand(
				"version" to rootProject.version,
				"fabric_loader_version" to libs.versions.fabric.loader.get(),
				"fabric_api_version" to libs.versions.fabric.api.get(),
				"minecraft_version" to rootProject.property("mc_version").toString(),
				"java_version" to rootProject.property("java_version").toString()
			)
		}
	}

	sourcesJar {
		dependsOn(copyAccessWidener)
	}

	remapJar {
		dependsOn(shadowJar)
		inputFile.set(shadowJar.flatMap { it.archiveFile })
		archiveBaseName.set("Cobblemon-${project.name}")
		archiveVersion.set("${rootProject.version}")
	}

	register<RemapJarTask>("remapCommonJar") {
		description = "Remaps the common jar to intermediary for Loom consumers"
		inputFile.set(project(":common").tasks.named<Jar>("jar").flatMap { it.archiveFile })
		archiveBaseName.set("Cobblemon-common-fabric")
		archiveVersion.set("${rootProject.version}")
		addNestedDependencies.set(false)
		manifest.attributes("Fabric-Loom-Remap" to "true")
	}
}

publishing {
	publications.create<MavenPublication>("commonFabric") {
		groupId = "com.cobblemon"
		artifactId = "mod-fabric"
		version = publishing.publications.getByName<MavenPublication>(project.name).version
		artifact(tasks.named("remapCommonJar"))
		artifact(project(":common").tasks.named("sourcesJar"))
	}
}

copyJarToRootLibs(tasks.remapJar)
