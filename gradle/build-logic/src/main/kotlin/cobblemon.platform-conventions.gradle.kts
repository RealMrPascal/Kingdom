import utilities.VersionType
import utilities.writeVersion

plugins {
	id("cobblemon.base-conventions")
	id("com.gradleup.shadow")
}

writeVersion(type = VersionType.FULL)

evaluationDependsOn(":common")
val commonMain: SourceSet = project(":common").sourceSets.main.get()

val bundle: Configuration by configurations.creating {
	isCanBeConsumed = false
	isCanBeResolved = true
}

dependencies {
	"compileOnly"(project(":common"))
	"runtimeOnly"(files(commonMain.output))
}

tasks {
	jar {
		archiveBaseName.set("Cobblemon-${project.name}")
		archiveClassifier.set("dev-slim")
		from(commonMain.output)
		duplicatesStrategy = DuplicatesStrategy.EXCLUDE
	}

	shadowJar {
		archiveClassifier.set("dev-shadow")
		entryCompression = ZipEntryCompression.STORED
		archiveBaseName.set("Cobblemon-${project.name}")
		from(commonMain.output)
		duplicatesStrategy = DuplicatesStrategy.EXCLUDE
		configurations.set(listOf(bundle))
		filesMatching("META-INF/services/**") { duplicatesStrategy = DuplicatesStrategy.INCLUDE }
		mergeServiceFiles()

		relocate("com.oracle", "com.cobblemon.mod.relocations.oracle")
	}
}
