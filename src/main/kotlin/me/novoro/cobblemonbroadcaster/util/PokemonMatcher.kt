package me.novoro.cobblemonbroadcaster.util

import com.cobblemon.mod.common.pokemon.Pokemon
import me.novoro.cobblemonbroadcaster.config.BroadcastConfig
import me.novoro.cobblemonbroadcaster.config.BroadcastConfig.MatchType

object PokemonMatcher {

    // Check custom categories first, then the original categories in priority order
    private val defaults = listOf("mythical", "legendary", "ultrabeast", "shiny")

    fun findCategory(pokemon: Pokemon, message: String): String? {
        val species = pokemon.species.resourceIdentifier
        val form = pokemon.form
        val aspects = pokemon.aspects.mapTo(mutableSetOf()) { it.lowercase() }
        val labels = form.labels.mapTo(mutableSetOf()) { it.lowercase() }
        val formName = form.name.lowercase()
        val isStandard = form === pokemon.species.standardForm

        SimpleLogger.debug("Pokemon $species ($message) has form: ${form.name}, aspects: $aspects, labels: $labels")

        var selected: String? = null
        var priority = defaults.size
        for (category in BroadcastConfig.categories) {
            val name = category.lowercase()
            val index = defaults.indexOf(name)
            if (index >= priority) continue

            val matches = when (BroadcastConfig.matchType(category)) {
                MatchType.ASPECT -> name in aspects
                MatchType.LABEL -> name in labels || (name == "ultrabeast" && "ultra_beast" in labels)
                MatchType.SPECIES -> name == species.path || name == species.toString()
                MatchType.FORM -> name == formName
                MatchType.AUTO -> when (name) {
                    "shiny" -> pokemon.shiny
                    "ultrabeast" -> "ultra_beast" in labels || "ultra_beast" in aspects || name in labels || name in aspects
                    else -> name in aspects || name in labels || name == species.path || name == species.toString()
                            || (!isStandard && name == formName)
                }
            }
            if (!matches || LangManager.getLang("$category.$message") == null) continue
            if (index == -1) return category

            selected = category
            priority = index
        }
        return selected
    }
}