package me.novoro.cobblemonbroadcaster

import me.novoro.cobblemonbroadcaster.commands.BroadcastCommands
import me.novoro.cobblemonbroadcaster.config.BroadcastConfig
import me.novoro.cobblemonbroadcaster.events.CaptureEvent
import me.novoro.cobblemonbroadcaster.events.FaintEvent
import me.novoro.cobblemonbroadcaster.events.FossilEvent
import me.novoro.cobblemonbroadcaster.events.SpawnEvent
import me.novoro.cobblemonbroadcaster.util.Permissions
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class CobblemonBroadcaster : ModInitializer {

	override fun onInitialize() {
		displayAsciiArt()
		try {
			getOrCreateConfigurationFile("config.yml")
			getOrCreateConfigurationFile("world-blacklist.yml")
			BroadcastConfig.load(configFolder)
			LOGGER.info("Configuration loaded successfully.")
			LOGGER.info("Blacklisted worlds loaded: {}", BroadcastConfig.worlds)
		} catch (e: Exception) {
			LOGGER.error("Broadcasts unavailable until a successful reload: ${e.message}", e)
		}
		Permissions.initialize()
		registerCommands()
		registerServerLifecycleListeners()
	}

	/**
	 * Register all commands provided by the mod.
	 */
	private fun registerCommands() {
		CommandRegistrationCallback.EVENT.register { dispatcher, registryAccess, environment ->
			BroadcastCommands.register(dispatcher)
		}
	}

	private fun registerServerLifecycleListeners() {
		ServerLifecycleEvents.SERVER_STARTED.register { server ->
			spawnEvent = SpawnEvent()
			faintEvent = FaintEvent(server)
			captureEvent = CaptureEvent()
			fossilEvent = FossilEvent()
			LOGGER.info("Event listeners registered!")
		}

		ServerLifecycleEvents.SERVER_STOPPING.register {
			spawnEvent?.unsubscribe()
			faintEvent?.unsubscribe()
			captureEvent?.unsubscribe()
			fossilEvent?.unsubscribe()
			spawnEvent = null
			faintEvent = null
			captureEvent = null
			fossilEvent = null
		}
	}

	@Throws(IOException::class)
	fun getOrCreateConfigurationFile(fileName: String): File {
		val configFolder = configFolder
		val configFile = File(configFolder, fileName)

		if (!configFile.exists()) {
			configFolder.mkdirs()
			val resourcePath = "/CobblemonBroadcaster/$fileName"
			val resourceStream = javaClass.getResourceAsStream(resourcePath)
				?: throw IOException("Default configuration file not found in resources: $resourcePath")

			resourceStream.use { input ->
				FileOutputStream(configFile).use { output ->
					input.copyTo(output)
				}
			}
		}
		return configFile
	}

	/**
	 *
	 * Displays an ASCII Art representation of the mod's name in the log.
	 */
	private fun displayAsciiArt() {
		LOGGER.info("\u001B[0;31m  ____ ____                      _               _            \u001B[0m")
		LOGGER.info("\u001B[0;31m / ___| __ ) _ __ ___   __ _  __| | ___ __ _ ___| |_ ___ _ __ \u001B[0m")
		LOGGER.info("\u001B[0;31m| |   |  _ \\| '__/ _ \\ / _` |/ _` |/ __/ _` / __| __/ _ \\ '__|\u001B[0m")
		LOGGER.info("\u001B[0;31m| |___| |_) | | | (_) | (_| | (_| | (_| (_| \\__ \\ ||  __/ |   \u001B[0m")
		LOGGER.info("\u001B[0;31m \\____|____/|_|  \\___/ \\__,_|\\__,_|\\___\\__,_|___/\\__\\___|_|   \u001B[0m")
		LOGGER.info("\u001B[0;31m  By Novoro: https://discord.gg/wzpp8jeJ9s                     \u001B[0m")
	}

	companion object {
		val LOGGER: Logger = LoggerFactory.getLogger("CobblemonBroadcaster")
		private var spawnEvent: SpawnEvent? = null
		private var faintEvent: FaintEvent? = null
		private var captureEvent: CaptureEvent? = null
		private var fossilEvent: FossilEvent? = null

		val configFolder: File
			get() {
				val configFolder = FabricLoader.getInstance().configDir.resolve("CobblemonBroadcaster").toFile()
				if (!configFolder.exists()) configFolder.mkdirs()
				return configFolder
			}

		/**
		 * Reloads both configuration files.
		 */
		fun reloadConfigurations() {
			try {
				BroadcastConfig.load(configFolder)
				LOGGER.info("Cobblemon Broadcaster configuration reloaded successfully.")
				LOGGER.info("Blacklisted worlds reloaded: {}", BroadcastConfig.worlds)
			} catch (e: Exception) {
				LOGGER.error("Failed to reload configuration. Keeping previous settings: ${e.message}", e)
				throw e
			}
		}
	}
}