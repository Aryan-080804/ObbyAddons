package me.obbyaddons.client.features.dungeon.shared

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import java.util.regex.Pattern

object DungeonBossTracker {
    private var inBoss = false
    private var trackedWorld: ClientLevel? = null
    private val dungeonEntry = Pattern.compile(
        """entered\s+(?:MM\s+)?The Catacombs,\s*Floor\s+[IVX]+!""",
        Pattern.CASE_INSENSITIVE,
    )

    @JvmStatic
    fun init() {
        ClientReceiveMessageEvents.GAME.register { message, _ -> onMessage(message) }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            if (client.level !== trackedWorld) {
                trackedWorld = client.level
                inBoss = false
            }
            if (!DungeonLocationTracker.inDungeon()) inBoss = false
        }
    }

    private fun onMessage(message: Component?) {
        if (message == null || !DungeonLocationTracker.inDungeon()) return

        @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
        val text = (message.string as java.lang.String).trim()
        if ('!' in text && dungeonEntry.matcher(text).find()) {
            inBoss = false
            return
        }
        // Watcher dialogue belongs to the Blood Room.
        if (text.startsWith("[BOSS]") && !text.startsWith("[BOSS] The Watcher:")) inBoss = true
    }

    @JvmStatic
    fun inBoss(): Boolean = inBoss
}
