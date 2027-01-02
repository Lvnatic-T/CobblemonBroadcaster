package me.novoro.cobblemonbroadcaster.events

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.cooking.PokeSnackSpawnPokemonEvent
import com.cobblemon.mod.common.api.events.entity.SpawnEvent
import com.cobblemon.mod.common.api.events.fishing.BobberSpawnPokemonEvent
import com.cobblemon.mod.common.api.reactive.ObservableSubscription
import com.cobblemon.mod.common.api.spawning.fishing.FishingSpawnCause
import com.cobblemon.mod.common.api.spawning.position.SpawnablePosition
import com.cobblemon.mod.common.api.spawning.spawner.PlayerSpawner
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import me.novoro.cobblemonbroadcaster.util.NotificationManager
import me.novoro.cobblemonbroadcaster.util.PlaceholderUtils
import me.novoro.cobblemonbroadcaster.util.BlacklistedWorlds
import net.minecraft.registry.RegistryKeys
import net.minecraft.server.world.ServerWorld
import net.minecraft.util.Identifier
import java.util.UUID

class SpawnEvent {

    var spawnEvent: ObservableSubscription<SpawnEvent<PokemonEntity>>? = null
    var snackSpawnEvent: ObservableSubscription<PokeSnackSpawnPokemonEvent.Post>? = null
    var fishingSpawnEvent: ObservableSubscription<BobberSpawnPokemonEvent.Post>? = null

    fun unsubscribe() {
        spawnEvent?.unsubscribe()
        snackSpawnEvent?.unsubscribe()
        fishingSpawnEvent?.unsubscribe()
        NotificationManager.clearSpawns()
    }

    init {
        spawnEvent = CobblemonEvents.POKEMON_ENTITY_SPAWN.subscribe(priority = Priority.LOWEST) { event ->
            // Apparently both PokéSnacks and fishing have their own post events smh
            val position = event.spawnablePosition
            if (event.isCanceled || position.cause is FishingSpawnCause
                || position.spawner.name.startsWith("poke_snack")) return@subscribe

            handleSpawn(event.entity, position, (position.spawner as? PlayerSpawner)?.uuid, "SpawnMessage")
        }
        snackSpawnEvent = CobblemonEvents.POKE_SNACK_SPAWN_POKEMON_POST.subscribe(priority = Priority.LOWEST) { event ->
            handleSpawn(event.pokemonEntity, event.spawnAction.spawnablePosition, event.pokeSnackBlockEntity.placedBy, "SpawnMessage-Snack")
        }
        fishingSpawnEvent = CobblemonEvents.BOBBER_SPAWN_POKEMON_POST.subscribe(priority = Priority.LOWEST) { event ->
            val position = event.spawnAction.spawnablePosition
            handleSpawn(event.pokemon, position, position.cause.entityUUID, "SpawnMessage-Fishing")
        }
    }

    private fun handleSpawn(pokemonEntity: PokemonEntity, spawnablePosition: SpawnablePosition, playerId: UUID?, message: String) {
        // Blacklist Stuff
        val world = pokemonEntity.world as? ServerWorld ?: return
        val worldName = world.registryKey.value.toString()
        if (BlacklistedWorlds.isBlacklisted(worldName)) return

        val targetPlayer = playerId?.let { world.server.playerManager.getPlayer(it) }
        NotificationManager.recordSpawn(pokemonEntity.pokemon, playerId, targetPlayer)
        NotificationManager.send(world.server, pokemonEntity.pokemon, targetPlayer, message) {
            val spawnPos = spawnablePosition.position
            // Get world and biome information
            val biome = world.getBiome(spawnPos).value()
            val biomeRegistry = world.registryManager.get(RegistryKeys.BIOME)
            val biomeId = biomeRegistry.getId(biome) ?: Identifier.of("minecraft", "plains")

            mapOf(
                "gender" to PlaceholderUtils.getGenderReplacements(pokemonEntity),
                "x" to spawnPos.x.toString(),
                "y" to spawnPos.y.toString(),
                "z" to spawnPos.z.toString(),
                "dimension" to PlaceholderUtils.getWorldName(world),
                "biome" to PlaceholderUtils.getBiomeTranslatable(biomeId)
            )
        }
    }
}