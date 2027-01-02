package me.novoro.cobblemonbroadcaster.config

import me.novoro.cobblemonbroadcaster.util.SimpleLogger
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.error.MarkedYAMLException
import java.io.File

object BroadcastConfig {
    enum class MatchType {
        AUTO, ASPECT, LABEL, SPECIES, FORM
    }

    data class Condition(val type: MatchType, val value: String, val excluded: Boolean = false)

    private data class Settings(
        val categories: Map<String, Map<*, *>>,
        val worlds: Set<String>,
        val conditions: Map<String, List<Condition>>
    )

    private var legacyNoticeShown = false

    @Volatile
    private var current = Settings(emptyMap(), emptySet(), emptyMap())

    val categories: Set<String> get() = current.categories.keys
    val worlds: Set<String> get() = current.worlds

    fun conditions(category: String): List<Condition> = current.conditions[category].orEmpty()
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
        var legacy = false
        val conditions = mutableMapOf<String, List<Condition>>()
        val categories = read(File(folder, "config.yml")) { yaml ->
            legacy = yaml["Config-Version"] == "1.2.0"
            val result = linkedMapOf<String, Map<*, *>>()
            for ((name, section) in yaml) {
                if (name == "Config-Version") continue
                require(name is String && name.isNotBlank()) { "Expected a category name" }
                require(section is Map<*, *>) { "Expected a section for $name" }
                require("Conditions" !in section || "Match-Type" !in section) {
                    "$name cannot use both Conditions and Match-Type"
                }
                var matchType = MatchType.AUTO
                for ((key, value) in section) {
                    when (key) {
                        "Conditions" -> conditions[name] = parseConditions(name, value)
                        "Priority" -> require(value is Int) { "$name.$key must be a 32-bit integer" }
                        "Match-Type" -> {
                            val type = (value as? String)?.trim()
                            matchType = MatchType.entries.firstOrNull { it.name.equals(type, ignoreCase = true) }
                                ?: error("$name.$key must be auto, aspect, label, species or form")
                        }
                        "Global-Alert", "enabled" -> require(value is Boolean) { "$name.$key must be true or false" }
                        "SpawnMessage", "SpawnMessage-Snack", "SpawnMessage-Fishing", "SpawnMessage-Safari",
                        "CaptureMessage", "CaptureMessageOthers",
                        "FaintMessage", "FaintMessageOthers", "ReviveMessage" ->
                            require(value == null || value is String) { "$name.$key must be a string" }
                        else -> error("Unknown setting $name.$key")
                    }
                }
                if (name !in conditions) conditions[name] = listOf(Condition(matchType, name.lowercase()))
                result[name] = section
            }
            require(result.isNotEmpty()) { "No categories found" }

            // Equal priorities keep their order in config.yml
            result.entries.sortedByDescending { it.value["Priority"] as? Int ?: 0 }
                .associate { it.key to it.value }
        }

        val worlds = read(File(folder, "world-blacklist.yml")) { yaml ->
            legacy = legacy || yaml["Config-Version"] == "1.2.0"
            require(yaml.containsKey("Blacklisted-Worlds")) { "Missing Blacklisted-Worlds" }
            val list = yaml["Blacklisted-Worlds"] ?: emptyList<String>()
            require(list is List<*>) { "Blacklisted-Worlds must be a list" }
            list.mapIndexed { index, world ->
                require(world is String && world.isNotBlank()) { "Invalid world at entry ${index + 1}" }
                world
            }.toSet()
        }

        current = Settings(categories, worlds, conditions)
        if (legacy && !legacyNoticeShown) {
            legacyNoticeShown = true
            SimpleLogger.info("Loaded a 1.2.0 configuration. Existing files are preserved. Equal priorities follow config.yml order.")
        }
    }

    private fun parseConditions(category: String, value: Any?): List<Condition> {
        require(value is List<*> && value.isNotEmpty()) { "$category.Conditions must be a non-empty list" }
        val conditions = linkedSetOf<Condition>()
        for ((index, entry) in value.withIndex()) {
            val key = "$category.Conditions[${index + 1}]"
            require(entry is String && entry.isNotBlank()) { "$key must be a non-empty string" }
            val text = entry.trim().lowercase()
            val excluded = text.startsWith('!')
            val rule = text.removePrefix("!")
            require(rule.isNotBlank() && '!' !in rule && rule == rule.trim()) { "$key has an invalid exclusion" }

            val type = if (':' in rule) {
                val prefix = rule.substringBefore(':')
                MatchType.entries.firstOrNull { it.name.equals(prefix, ignoreCase = true) }
                    ?: error("$key has unknown match type '$prefix'")
            } else MatchType.AUTO

            val name = rule.substringAfter(':').trim()
            require(name.isNotEmpty() && name.split(':').none { it.isBlank() }) { "$key has an empty value" }
            if (type == MatchType.SPECIES) {
                require(speciesId.matches(name)) { "$key has an invalid species identifier" }
            }

            val condition = Condition(type, name, excluded)
            require(condition !in conditions) { "$key duplicates '$entry'" }
            require(condition.copy(excluded = !excluded) !in conditions) { "$key contradicts another condition" }
            conditions.add(condition)
        }

        val required = conditions.filterNot { it.excluded }
        for (condition in required) {
            val name = condition.value
            val automatic = when (condition.type) {
                MatchType.ASPECT, MatchType.LABEL -> name != "shiny"
                MatchType.SPECIES -> name != "shiny" && name != "ultrabeast"
                else -> false
            }
            if (automatic) {
                require(Condition(MatchType.AUTO, name, true) !in conditions) {
                    "$category.Conditions excludes the required identifier '$name'"
                }
            }
        }

        // A Pokémon can only have one current form and species
        require(required.count { it.type == MatchType.FORM } <= 1) { "$category.Conditions requires different forms" }
        val species = required.filter { it.type == MatchType.SPECIES }.map { it.value }
        require(species.map { it.substringAfter(':') }.distinct().size <= 1 && species.count { ':' in it } <= 1) {
            "$category.Conditions requires different species"
        }
        for (id in species) {
            require(Condition(MatchType.SPECIES, id.substringAfter(':'), true) !in conditions) {
                "$category.Conditions excludes its required species"
            }
        }
        return conditions.toList()
    }

    private val speciesId = Regex("([a-z0-9_.-]+:)?[a-z0-9_./-]+")

    private fun <T> read(file: File, parse: (Map<*, *>) -> T): T {
        try {
            val options = LoaderOptions().apply { isAllowDuplicateKeys = false }
            val yaml = Yaml(SafeConstructor(options))
            val data = file.inputStream().use { yaml.load<Any?>(it) }
            require(data is Map<*, *>) { "Expected a YAML mapping" }
            require(data["Config-Version"] == "2.0.0" || data["Config-Version"] == "1.2.0") {
                "Expected Config-Version: 2.0.0 or 1.2.0"
            }
            return parse(data)
        } catch (e: MarkedYAMLException) {
            val line = e.problemMark?.let { " at line ${it.line + 1}" } ?: ""
            throw IllegalArgumentException("${file.name}$line: ${e.problem}", e)
        } catch (e: Exception) {
            throw IllegalArgumentException("${file.name}: ${e.message}", e)
        }
    }
}