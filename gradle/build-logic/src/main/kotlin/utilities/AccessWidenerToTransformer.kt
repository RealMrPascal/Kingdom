package utilities

import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.*

/**
 * Converts a named-namespace access widener into a NeoForge access transformer, so the AW stays the single source of
 * truth for both loaders.
 */
@CacheableTask
abstract class AccessWidenerToTransformer : DefaultTask() {
	@get:InputFile
	@get:PathSensitive(PathSensitivity.NONE)
	abstract val accessWidener: RegularFileProperty

	@get:OutputFile
	abstract val accessTransformer: RegularFileProperty

	@TaskAction
	fun convert() {
		val lines = convert(accessWidener.get().asFile.readLines())
		accessTransformer.get().asFile.apply { parentFile.mkdirs() }.writeText(lines.joinToString("\n", postfix = "\n"))
	}

	companion object {
		fun convert(awLines: List<String>): List<String> {
			val entries = LinkedHashMap<String, Boolean>()
			for (raw in awLines.drop(1)) {
				val parts = raw.substringBefore('#').trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
				if (parts.isEmpty()) continue
				val access = parts[0].removePrefix("transitive-")
				val owner = parts[2].replace('/', '.')
				val target = when (parts[1]) {
					"class" -> owner
					"method" -> "$owner ${parts[3]}${parts[4]}"
					"field" -> "$owner ${parts[3]}"
					else -> error("Unknown access widener target '${parts[1]}' in: $raw")
				}
				entries[target] = when (access) {
					"accessible" -> entries[target] ?: false
					"extendable" -> true
					else -> error("Unsupported access widener access '$access' in: $raw")
				}
			}
			return entries.map { (target, extendable) ->
				"${if (extendable) "public-f" else "public"} $target"
			}
		}
	}
}
