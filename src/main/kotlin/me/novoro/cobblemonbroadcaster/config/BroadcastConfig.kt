package me.novoro.cobblemonbroadcaster.config

import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.error.MarkedYAMLException
import java.io.File

object BroadcastConfig {
    enum class MatchType {
        AUTO, ASPECT, LABEL, SPECIES, FORM
    }

    private data class Settings(
        val categories: Map<String, Map<*, *>>,
        val worlds: Set<String>,
        val matchTypes: Map<String, MatchType>
    )

    @Volatile
    private var current = Settings(emptyMap(), emptySet(), emptyMap())

    val categories: Set<String> get() = current.categories.keys
    val worlds: Set<String> get() = current.worlds

    fun matchType(category: String): MatchType = current.matchTypes[category] ?: MatchType.AUTO
    fun isGlobal(category: String): Boolean = current.categories[category]?.get("Global-Alert") as? Boolean ?: true
    fun isEnabled(category: String): Boolean = current.categories[category]?.get("enabled") as? Boolean ?: true

    fun message(key: String): String? {
        val category = key.substringBeforeLast('.')
        if (!isEnabled(category)) return null
        val message = current.categories[category]?.get(key.substringAfterLast('.')) as? String
        return message?.takeIf { it.isNotBlank() }
    }

    /**
     * Only replace the active settings once both files have been validated.
     */
    fun load(folder: File) {
        val matchTypes = mutableMapOf<String, MatchType>()
        val categories = read(File(folder, "config.yml")) { yaml ->
            val result = linkedMapOf<String, Map<*, *>>()
            for ((name, section) in yaml) {
                if (name == "Config-Version") continue
                require(name is String && name.isNotBlank()) { "Expected a category name" }
                require(section is Map<*, *>) { "Expected a section for $name" }
                for ((key, value) in section) {
                    when (key) {
                        "Priority" -> require(value is Int) { "$name.$key must be a 32-bit integer" }
                        "Match-Type" -> {
                            val type = (value as? String)?.trim()
                            matchTypes[name] = MatchType.entries.firstOrNull { it.name.equals(type, ignoreCase = true) }
                                ?: error("$name.$key must be auto, aspect, label, species or form")
                        }
                        "Global-Alert", "enabled" -> require(value is Boolean) { "$name.$key must be true or false" }
                        "SpawnMessage", "SpawnMessage-Snack", "CaptureMessage", "FaintMessage", "ReviveMessage" ->
                            require(value == null || value is String) { "$name.$key must be a string" }
                        else -> error("Unknown setting $name.$key")
                    }
                }
                result[name] = section
            }
            require(result.isNotEmpty()) { "No categories found" }

            // Equal priorities keep their order in config.yml
            result.entries.sortedByDescending { it.value["Priority"] as? Int ?: 0 }
                .associate { it.key to it.value }
        }

        val worlds = read(File(folder, "world-blacklist.yml")) { yaml ->
            require(yaml.containsKey("Blacklisted-Worlds")) { "Missing Blacklisted-Worlds" }
            val list = yaml["Blacklisted-Worlds"] ?: emptyList<String>()
            require(list is List<*>) { "Blacklisted-Worlds must be a list" }
            list.mapIndexed { index, world ->
                require(world is String && world.isNotBlank()) { "Invalid world at entry ${index + 1}" }
                world
            }.toSet()
        }

        current = Settings(categories, worlds, matchTypes)
    }

    private fun <T> read(file: File, parse: (Map<*, *>) -> T): T {
        try {
            val options = LoaderOptions().apply { isAllowDuplicateKeys = false }
            val yaml = Yaml(SafeConstructor(options))
            val data = file.inputStream().use { yaml.load<Any?>(it) }
            require(data is Map<*, *>) { "Expected a YAML mapping" }
            require(data["Config-Version"] == "1.2.0") { "Expected Config-Version: 1.2.0" }
            return parse(data)
        } catch (e: MarkedYAMLException) {
            val line = e.problemMark?.let { " at line ${it.line + 1}" } ?: ""
            throw IllegalArgumentException("${file.name}$line: ${e.problem}", e)
        } catch (e: Exception) {
            throw IllegalArgumentException("${file.name}: ${e.message}", e)
        }
    }
}