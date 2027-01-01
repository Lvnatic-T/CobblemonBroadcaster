package me.novoro.cobblemonbroadcaster.util

import com.cobblemon.mod.common.pokemon.Pokemon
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
        val players = server.playerManager
        if (players.playerList.isEmpty()) return

        val (privateCategory, globalCategory) = PokemonMatcher.findCategories(pokemon, message)
        val recipient = if (privateCategory != null && targetPlayer != null) players.getPlayer(targetPlayer.uuid) else null
        if (globalCategory == null && recipient == null) return
        if (!canSend()) return

        val replacements = mapOf(
            "pokemon" to pokemon.species.name,
            "player" to (targetPlayer?.name?.string ?: "Unknown")
        ) + placeholders()

        if (recipient != null) {
            LangManager.send(recipient, "$privateCategory.$message", replacements)
        }
        if (globalCategory != null) {
            val langKey = "$globalCategory.$message"
            players.playerList.forEach { player ->
                if (player !== recipient) LangManager.send(player, langKey, replacements)
            }
        }
    }
}