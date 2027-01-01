package me.novoro.cobblemonbroadcaster.events

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleFaintedEvent
import com.cobblemon.mod.common.api.pokemon.aspect.AspectProvider
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import me.novoro.cobblemonbroadcaster.config.BroadcastConfig
import me.novoro.cobblemonbroadcaster.util.BlacklistedWorlds
import me.novoro.cobblemonbroadcaster.util.LabelHelper
import me.novoro.cobblemonbroadcaster.util.LangManager
import me.novoro.cobblemonbroadcaster.util.SimpleLogger
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity

class FaintEvent(private val server: MinecraftServer) {

    // Cache to avoid duplicate announcements
    private val faintedPokemonCache = mutableSetOf<String>()
    private var faintEvent: ObservableSubscription<BattleFaintedEvent>? = null

    fun unsubscribe() {
        faintEvent?.unsubscribe()
    }

    init {
        faintEvent = CobblemonEvents.BATTLE_FAINTED.subscribe(priority = Priority.LOWEST) { event ->

            val pokemon = event.killed.effectedPokemon

            // Ensure the Pokémon is wild and not already processed
            // why tf does isNPCOwned() get ignored if not accompanied with !isWild()!!!
            if (pokemon.isPlayerOwned() || pokemon.isNPCOwned() || !pokemon.isWild()) return@subscribe
            if (faintedPokemonCache.contains(pokemon.uuid.toString())) return@subscribe

            // Use the source of the faint, or the only player in a solo battle
            val participants = event.battle.playerUUIDs.toSet()
            if (participants.isEmpty()) return@subscribe
            val source = event.context?.origin?.actor as? PlayerBattleActor
            val playerId = if (source != null) source.uuid.takeIf { it in participants }
            else participants.singleOrNull()
            val player = playerId?.let { server.playerManager.getPlayer(it) }

            // Blacklist Stuff
            val world = event.killed.entity?.world ?: player?.world ?: return@subscribe
            val worldName = world.registryKey.value.toString()
            if (BlacklistedWorlds.isBlacklisted(worldName)) {
                return@subscribe
            }

            // Check if the Pokémon is a boss (if applicable). Love u Guitar pookie
            val nbt = pokemon.persistentData
            val isBoss = nbt.getBoolean("boss")
            if (isBoss) return@subscribe

            val aspects = AspectProvider.providers.flatMap { it.provide(pokemon) }
            val labels = LabelHelper.filterValidLabels(pokemon.species.labels.map { it })
            val allIdentifiers = mutableSetOf<String>()
            allIdentifiers.addAll(aspects)
            allIdentifiers.addAll(labels)

            SimpleLogger.debug("Pokemon ${pokemon.species.name} fainted in battle with ${player?.name?.string ?: "Unknown"} has aspects: $aspects, labels: $labels")

            // Dynamically check user-defined aspects first
            BroadcastConfig.categories.forEach { customCategory ->
                if (customCategory !in setOf("shiny", "legendary", "mythical", "ultrabeast")) {
                    if (customCategory in allIdentifiers) {
                        if (handlePokemonCategory(pokemon, player, customCategory) { true }) return@subscribe
                    }
                }
            }

            // Check categories with guard clauses in priority order
            if (handlePokemonCategory(pokemon, player, "mythical") { pokemon.isMythical() }) return@subscribe
            if (handlePokemonCategory(pokemon, player, "legendary") { pokemon.isLegendary() }) return@subscribe
            if (handlePokemonCategory(pokemon, player, "ultrabeast") { pokemon.isUltraBeast() }) return@subscribe
            if (handlePokemonCategory(pokemon, player, "shiny") { pokemon.shiny }) return@subscribe

            // Add the Pokémon to the cache
            faintedPokemonCache.add(pokemon.uuid.toString())
        }
    }

    private fun handlePokemonCategory(
        pokemon: com.cobblemon.mod.common.pokemon.Pokemon,
        targetPlayer: ServerPlayerEntity?,
        category: String,
        condition: () -> Boolean
    ): Boolean {
        if (!condition()) {
            return false
        }

        val langKey = "$category.FaintMessage"
        val replacements = mapOf(
            "pokemon" to pokemon.species.name,
            "player" to (targetPlayer?.name?.string ?: "Unknown")
        )

        val isGlobalAlert = BroadcastConfig.isGlobal(category)

        if (isGlobalAlert) {
            server.playerManager.playerList.forEach { player ->
                LangManager.send(player, langKey, replacements)
            }
        } else if (targetPlayer != null) {
            LangManager.send(targetPlayer, langKey, replacements)
        }

        return true
    }
}