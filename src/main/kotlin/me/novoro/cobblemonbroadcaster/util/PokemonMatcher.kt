package me.novoro.cobblemonbroadcaster.util

import com.cobblemon.mod.common.pokemon.Pokemon
import me.novoro.cobblemonbroadcaster.config.BroadcastConfig

object PokemonMatcher {

    // Check custom categories first, then the original categories in priority order
    private val defaults = listOf("mythical", "legendary", "ultrabeast", "shiny")

    fun findCategory(pokemon: Pokemon, message: String): String? {
        val aspects = pokemon.aspects
        val labels = pokemon.form.labels
        val identifiers = aspects.mapTo(mutableSetOf()) { it.lowercase() }
        labels.mapTo(identifiers) { it.lowercase() }

        SimpleLogger.debug("Pokemon ${pokemon.species.name} ($message) has aspects: $aspects, labels: $labels")

        var selected: String? = null
        var priority = defaults.size
        for (category in BroadcastConfig.categories) {
            val name = category.lowercase()
            val index = defaults.indexOf(name)
            if (index >= priority) continue

            val matches = when (name) {
                "shiny" -> pokemon.shiny
                "ultrabeast" -> "ultra_beast" in identifiers || name in identifiers
                else -> name in identifiers
            }
            if (!matches || LangManager.getLang("$category.$message") == null) continue
            if (index == -1) return category

            selected = category
            priority = index
        }
        return selected
    }
}