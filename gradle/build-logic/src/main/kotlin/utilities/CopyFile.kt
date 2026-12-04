package utilities

import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.bundling.AbstractArchiveTask
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "Not worth caching")
abstract class CopyFile : DefaultTask() {
	@get:InputFile
	abstract val fileToCopy: RegularFileProperty

	@get:OutputFile
	abstract val destination: RegularFileProperty

	@TaskAction
	fun copyFile() {
		destination.get().asFile.parentFile.mkdirs()
		fileToCopy.get().asFile.copyTo(destination.get().asFile, overwrite = true)
	}
}

/** Copies the release jar into the root project's build/libs as part of `assemble`. */
fun Project.copyJarToRootLibs(productionJarTask: TaskProvider<out AbstractArchiveTask>) {
	val copyJar = tasks.register("copyJar", CopyFile::class.java) {
		val productionJar = productionJarTask.flatMap { it.archiveFile }
		fileToCopy.set(productionJar)
		destination.set(productionJar.flatMap { rootProject.layout.buildDirectory.file("libs/${it.asFile.name}") })
	}
	tasks.named("assemble") { dependsOn(copyJar) }
}
