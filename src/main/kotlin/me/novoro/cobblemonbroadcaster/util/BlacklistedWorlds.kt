package me.novoro.cobblemonbroadcaster.util

import me.novoro.cobblemonbroadcaster.config.BroadcastConfig

/**
 * Stores and manages the list of blacklisted worlds.
 */
object BlacklistedWorlds {
    /**
     * Checks if a given world name is on the blacklist.
     */
    fun isBlacklisted(worldName: String): Boolean {
        return worldName in BroadcastConfig.worlds
    }

    val getBlacklistedWorlds: Set<String> get() = BroadcastConfig.worlds
}