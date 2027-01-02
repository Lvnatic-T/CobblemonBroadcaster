package me.novoro.cobblemonbroadcaster.util

import com.cobblemon.mod.common.pokemon.Pokemon
import me.novoro.cobblemonbroadcaster.config.BroadcastConfig
import me.novoro.cobblemonbroadcaster.config.BroadcastConfig.MatchType

object PokemonMatcher {

    data class Matches(val privateKey: String?, val globalKey: String?)

    fun findMessages(pokemon: Pokemon, message: String, otherPlayer: Boolean = false): Matches {
        val species = pokemon.species.resourceIdentifier
        val form = pokemon.form
        val aspects = pokemon.aspects.mapTo(mutableSetOf()) { it.lowercase() }
        val labels = form.labels.mapTo(mutableSetOf()) { it.lowercase() }
        val formName = form.name.lowercase()
        val isStandard = form === pokemon.species.standardForm

        SimpleLogger.debug("Pokemon $species ($message) has form: ${form.name}, aspects: $aspects, labels: $labels")

        var privateKey: String? = null
        for (category in BroadcastConfig.categories) {
            val conditions = BroadcastConfig.conditions(category)
            if (conditions.isEmpty()) continue
            val matches = conditions.all { condition ->
                val name = condition.value
                val matched = when (condition.type) {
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
                matched != condition.excluded
            }
            if (!matches) continue

            val key = "$category.$message"
            val selected = when {
                otherPlayer && LangManager.getLang("${key}Others") != null -> "${key}Others"
                LangManager.getLang(key) != null -> key
                else -> continue
            }

            // The first global match covers everyone without a higher-priority private match
            if (BroadcastConfig.isGlobal(category)) return Matches(privateKey, selected)
            if (privateKey == null) privateKey = selected
        }
        return Matches(privateKey, null)
    }
}