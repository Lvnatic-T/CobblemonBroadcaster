package me.novoro.cobblemonbroadcaster.events

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleFaintedEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import me.novoro.cobblemonbroadcaster.util.BlacklistedWorlds
import me.novoro.cobblemonbroadcaster.util.NotificationManager
import net.minecraft.server.MinecraftServer
import java.util.UUID
import java.util.concurrent.TimeUnit

class FaintEvent(private val server: MinecraftServer) {

    // Cache to avoid duplicate announcements
    private data class FaintKey(val battle: UUID, val pokemon: UUID, val turn: Int)
    private val faintedPokemonCache = linkedMapOf<FaintKey, Long>()
    private val cacheDuration = TimeUnit.SECONDS.toNanos(10)
    private var faintEvent: ObservableSubscription<BattleFaintedEvent>? = null

    fun unsubscribe() {
        faintEvent?.unsubscribe()
        faintedPokemonCache.clear()
    }

    init {
        faintEvent = CobblemonEvents.BATTLE_FAINTED.subscribe(priority = Priority.LOWEST) { event ->

            val pokemon = event.killed.effectedPokemon

            // Ensure the Pokémon is wild
            // why tf does isNPCOwned() get ignored if not accompanied with !isWild()!!!
            // I have no idea - Lvnatic
            if (pokemon.isPlayerOwned() || pokemon.isNPCOwned() || !pokemon.isWild()) return@subscribe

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

            NotificationManager.send(server, pokemon, player, "FaintMessage", canSend = {
                !isDuplicate(FaintKey(event.battle.battleId, pokemon.uuid, event.battle.turn))
            })
        }
    }

    private fun isDuplicate(key: FaintKey): Boolean {
        val now = System.nanoTime()
        val entries = faintedPokemonCache.entries.iterator()
        while (entries.hasNext()) {
            if (now - entries.next().value < cacheDuration) break
            entries.remove()
        }

        if (key in faintedPokemonCache) return true
        if (faintedPokemonCache.size >= 1024) faintedPokemonCache.remove(faintedPokemonCache.keys.first())
        faintedPokemonCache[key] = now
        return false
    }
}