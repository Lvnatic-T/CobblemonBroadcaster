package me.novoro.cobblemonbroadcaster.util

import me.novoro.cobblemonbroadcaster.config.BroadcastConfig
import net.kyori.adventure.audience.Audience
import net.minecraft.server.network.ServerPlayerEntity

object LangManager {
    /**
     * Retrieve a language entry by key.
     */
    fun getLang(langKey: String): String? = BroadcastConfig.message(langKey)

    /**
     * Send a message to a player with optional replacements.
     */
    fun send(player: ServerPlayerEntity, langKey: String, replacements: Map<String, String> = emptyMap()) {
        // Retrieve the raw message from language entries
        var rawMessage = getLang(langKey) ?: return

        // Perform placeholder replacements
        replacements.forEach { (key, value) ->
            rawMessage = rawMessage.replace("{$key}", value)
        }

        // Parse the message for color tags and formatting using ColorUtil
        val formattedMessage = ColorUtil.parseColour(rawMessage)

        // Convert ServerPlayerEntity to Adventure Audience
        val audience: Audience = player

        // Send the formatted message
        audience.sendMessage(formattedMessage)
    }
}