package me.novoro.cobblemonbroadcaster.events

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import me.novoro.cobblemonbroadcaster.CobblemonBroadcaster
import me.novoro.cobblemonbroadcaster.util.BlacklistedWorlds
import me.novoro.cobblemonbroadcaster.util.NotificationManager
import me.novoro.cobblemonbroadcaster.util.PlaceholderUtils
import net.minecraft.registry.RegistryKeys
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.util.Identifier

object SafariEvent {

    @JvmStatic
    fun handleSpawn(pokemonEntity: PokemonEntity, player: ServerPlayerEntity) {
        val world = pokemonEntity.world as? ServerWorld ?: return
        try {
            if (BlacklistedWorlds.isBlacklisted(world.registryKey.value.toString())) return

            NotificationManager.recordSpawn(pokemonEntity.pokemon, player.uuid, player)
            NotificationManager.send(world.server, pokemonEntity.pokemon, player, "SpawnMessage-Safari") {
                val spawnPos = pokemonEntity.blockPos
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
        } catch (e: Exception) {
            CobblemonBroadcaster.LOGGER.error("Failed to broadcast a CobbleSafari encounter", e)
        }
    }
}