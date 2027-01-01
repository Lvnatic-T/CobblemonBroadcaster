package me.novoro.cobblemonbroadcaster.util

import com.cobblemon.mod.common.pokemon.Pokemon
import me.novoro.cobblemonbroadcaster.config.BroadcastConfig
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity

object NotificationManager {

    fun send(
        server: MinecraftServer,
        pokemon: Pokemon,
        targetPlayer: ServerPlayerEntity?,
        message: String,
        canSend: () -> Boolean = { true },
        placeholders: () -> Map<String, String> = { emptyMap() }
    ) {
        val category = PokemonMatcher.findCategory(pokemon, message) ?: return
        val isGlobalAlert = BroadcastConfig.isGlobal(category)
        if (isGlobalAlert && server.playerManager.playerList.isEmpty()) return
        if (!isGlobalAlert && targetPlayer == null) return
        if (!canSend()) return

        val langKey = "$category.$message"
        val replacements = mapOf(
            "pokemon" to pokemon.species.name,
            "player" to (targetPlayer?.name?.string ?: "Unknown")
        ) + placeholders()

        if (isGlobalAlert) {
            server.playerManager.playerList.forEach { player ->
                LangManager.send(player, langKey, replacements)
            }
        } else if (targetPlayer != null) {
            LangManager.send(targetPlayer, langKey, replacements)
        }
    }
}