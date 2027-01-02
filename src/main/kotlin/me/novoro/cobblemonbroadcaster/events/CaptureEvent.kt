package me.novoro.cobblemonbroadcaster.events

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import me.novoro.cobblemonbroadcaster.util.BlacklistedWorlds
import me.novoro.cobblemonbroadcaster.util.NotificationManager
import net.minecraft.server.world.ServerWorld

class CaptureEvent {

    private var captureEvent: ObservableSubscription<PokemonCapturedEvent>? = null

    fun unsubscribe() {
        captureEvent?.unsubscribe()
    }

    init {
        captureEvent = CobblemonEvents.POKEMON_CAPTURED.subscribe(priority = Priority.LOWEST) { event ->

            val pokemon = event.pokemon
            val player = event.player

            // Blacklist Stuff
            val world = player.world as? ServerWorld ?: return@subscribe
            if (BlacklistedWorlds.isBlacklisted(world.registryKey.value.toString())) return@subscribe

            NotificationManager.send(world.server, pokemon, player, "CaptureMessage") {
                val ball = event.pokeBallEntity.pokeBall.item()
                mapOf("ball" to "<lang:${ball.translationKey}>")
            }
        }
    }
}