package me.novoro.cobblemonbroadcaster.events

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.pokemon.FossilRevivedEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import me.novoro.cobblemonbroadcaster.util.BlacklistedWorlds
import me.novoro.cobblemonbroadcaster.util.NotificationManager
import net.minecraft.server.world.ServerWorld

class FossilEvent {

    private var fossilEvent: ObservableSubscription<FossilRevivedEvent>? = null

    fun unsubscribe() {
        fossilEvent?.unsubscribe()
    }

    init {
        fossilEvent = CobblemonEvents.FOSSIL_REVIVED.subscribe(priority = Priority.LOWEST) { event ->

            val pokemon = event.pokemon
            val player = event.player ?: return@subscribe

            // Blacklist Stuff
            val world = player.world as? ServerWorld ?: return@subscribe
            if (BlacklistedWorlds.isBlacklisted(world.registryKey.value.toString())) return@subscribe

            NotificationManager.send(world.server, pokemon, player, "ReviveMessage")
        }
    }
}