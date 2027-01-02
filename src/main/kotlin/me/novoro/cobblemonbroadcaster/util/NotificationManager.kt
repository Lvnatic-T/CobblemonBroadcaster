package me.novoro.cobblemonbroadcaster.util

import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import java.util.UUID
import java.util.WeakHashMap

object NotificationManager {

    // Keep the original name while the wild Pokémon is loaded
    private data class SpawnPlayer(val id: UUID, val name: String?)
    private val spawnPlayers = WeakHashMap<UUID, SpawnPlayer>()

    fun recordSpawn(pokemon: Pokemon, playerId: UUID?, player: ServerPlayerEntity?) {
        if (playerId != null) spawnPlayers[pokemon.uuid] = SpawnPlayer(playerId, player?.name?.string)
        else spawnPlayers.remove(pokemon.uuid)
    }

    fun clearSpawns() {
        spawnPlayers.clear()
    }

    fun send(
        server: MinecraftServer,
        pokemon: Pokemon,
        targetPlayer: ServerPlayerEntity?,
        message: String,
        canSend: () -> Boolean = { true },
        placeholders: () -> Map<String, String> = { emptyMap() }
    ) {
        val origin = when (message) {
            "CaptureMessage" -> spawnPlayers.remove(pokemon.uuid)
            "ReviveMessage" -> null
            else -> spawnPlayers[pokemon.uuid]
        }
        val players = server.playerManager
        if (players.playerList.isEmpty()) return

        val spawnPlayer = origin?.name ?: origin?.let { players.getPlayer(it.id)?.name?.string }
        val otherPlayer = (message == "CaptureMessage" || message == "FaintMessage")
                && origin != null && targetPlayer != null && origin.id != targetPlayer.uuid && !spawnPlayer.isNullOrBlank()

        val (privateKey, globalKey) = PokemonMatcher.findMessages(pokemon, message, otherPlayer)
        val recipient = if (privateKey != null && targetPlayer != null) players.getPlayer(targetPlayer.uuid) else null
        if (globalKey == null && recipient == null) return
        if (!canSend()) return

        val replacements = mapOf(
            "spawn_player" to (spawnPlayer ?: "Unknown"),
            "pokemon" to pokemon.species.name,
            "player" to (targetPlayer?.name?.string ?: "Unknown")
        ) + placeholders()

        if (recipient != null && privateKey != null) {
            LangManager.send(recipient, privateKey, replacements)
        }
        if (globalKey != null) {
            players.playerList.forEach { player ->
                if (player !== recipient) LangManager.send(player, globalKey, replacements)
            }
        }
    }
}