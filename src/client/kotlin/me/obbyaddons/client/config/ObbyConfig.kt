package me.obbyaddons.client.config

import com.google.gson.GsonBuilder
import com.google.gson.annotations.JsonAdapter
import me.obbyaddons.keybinds.CommandBinding
import me.obbyaddons.lootshare.LootshareHudLayout
import net.fabricmc.loader.api.FabricLoader
import java.io.IOException
import java.nio.file.Files

class ObbyConfig private constructor() {
    // Chat cleaner
    @JvmField var chatCleanerEnabled = true
    @JvmField var dungeonSpamEnabled = true
    @JvmField var m7BossSpamEnabled = true

    // Storm timer
    @JvmField var stormTimerX = 100
    @JvmField var stormTimerY = 60
    @JvmField var stormTimerScale = 1.0f
    @JvmField var stormTimerColor = 0xFF7C3AED.toInt()
    @JvmField var stormTickTimerEnabled = true
    @JvmField var stormTickDownFrom5 = true

    // Storm first death timer
    @JvmField var stormFirstDeathTime = true
    @JvmField var stormDeathTimerX = 100
    @JvmField var stormDeathTimerY = 80
    @JvmField var stormDeathTimerScale = 1.0f
    @JvmField var stormDeathTimerColor = 0xFFFFFF55.toInt()

    // Spirit Mask
    @JvmField var stormSpiritMaskWarning = true

    // Storm Last Breath
    @JvmField var stormLbEnabled = true
    @JvmField var stormLbTickOffset = 0
    @JvmField var stormLbColor = 0xFF7C3AED.toInt()
    @JvmField var stormLbX = 100
    @JvmField var stormLbY = 100
    @JvmField var stormLbScale = 1.0f

    // Explosive Arrow
    @JvmField var explosiveArrowEnabled = true
    @JvmField var explosiveArrowDamageTrackerHudEnabled = true
    @JvmField var explosiveArrowDamageTrackerColor = 0xFF7C3AED.toInt()
    @JvmField var explosiveArrowDamageTrackerX = 10
    @JvmField var explosiveArrowDamageTrackerY = 10
    @JvmField var explosiveArrowDamageTrackerScale = 1.0f

    // Terminator overlay
    @JvmField var terminatorOverlayEnabled = true
    @JvmField var terminatorOverlayColor = 0xFFFFFFFF.toInt()

    // M7 Arch Bows
    @JvmField var m7ArchBowsEnabled = true

    // Terminal click timer
    @JvmField var terminalClickTimerEnabled = true
    @JvmField var terminalClickDelayMs = 400
    @JvmField var terminalClickTimerColor = 0xFFFFFFFF.toInt()
    @JvmField var terminalClickTimerX = 100
    @JvmField var terminalClickTimerY = 30
    @JvmField var terminalClickTimerScale = 1.0f

    // Command keybinds
    @JvmField var commandKeybindsEnabled = false
    // Gson can assign null to this field. Feature initialization sanitizes it before gameplay.
    @field:JsonAdapter(CommandBinding.ListReader::class)
    @JvmField var commandKeybinds: MutableList<CommandBinding> = ArrayList()

    // Fishing hotspots
    @JvmField var fishingHotspotEnabled = false
    @JvmField var fishingHotspotWaypoint = true
    @JvmField var fishingHotspotDistance = true
    @JvmField var fishingHotspotTextSize = 120
    @JvmField var fishingHotspotGuidingLine = false
    @JvmField var fishingHotspotDebug = false
    @JvmField var fishingHotspotWaypointColor = 0xFFF0A3FF.toInt()
    @JvmField var fishingHotspotGuideColor = 0xFFF0A3FF.toInt()

    // Lootshare
    @JvmField var lootshareEnabled = false
    @JvmField var lootshareDebug = false
    @JvmField var lootshareExperimental = false
    @JvmField var lootshareBalanced = false
    @JvmField var lootshareSacks = false
    @JvmField var lootshareWindow = 3
    @JvmField var lootshareAdvancedHud = false
    @JvmField var lootshareHudEnabled = true
    @JvmField var lootshareLifetime = false
    @JvmField var lootshareShowValues = true
    @JvmField var lootshareShowRate = true
    @JvmField var lootshareShowDuration = true
    @JvmField var lootshareX = LootshareHudLayout.DEFAULT_X
    @JvmField var lootshareY = LootshareHudLayout.DEFAULT_Y
    @JvmField var lootshareScale = LootshareHudLayout.DEFAULT_SCALE
    @JvmField var lootshareColor = 0xFFFFFFFF.toInt()

    // Dungeon run tracker
    @JvmField var dungeonRunTrackerEnabled = true
    @JvmField var dungeonRunTrackerHudEnabled = true
    @JvmField var dungeonRunTrackerX = 10
    @JvmField var dungeonRunTrackerY = 120
    @JvmField var dungeonRunTrackerScale = 1.0f
    @JvmField var dungeonRunTrackerColor = 0xFFFFFFFF.toInt()

    // Dungeon item highlight
    @JvmField var dungeonItemHighlightEnabled = false

    // Pearl trajectory
    @JvmField var pearlTrajectoryEnabled = false
    @JvmField var pearlTrajectoryColor = 0xFF7C3AED.toInt()

    // Fishing pet helper
    @JvmField var fishingPetHelperEnabled = false
    @JvmField var fishingPetSlot = 1
    @JvmField var petMenuKeybindsEnabled = false
    @JvmField var fishingPetOpenMinMs = 100
    @JvmField var fishingPetOpenMaxMs = 250
    @JvmField var fishingPetSwapMinMs = 100
    @JvmField var fishingPetSwapMaxMs = 300

    fun getFishingHotspotTextSize(): Int = fishingHotspotTextSize.coerceIn(50, 250)

    private object ConfigFile {
        val path = FabricLoader.getInstance().configDir.resolve("obbyaddons.json")
    }

    companion object {
        private val gson = GsonBuilder().setPrettyPrinting().create()
        private var instance = ObbyConfig()

        @JvmStatic
        fun get(): ObbyConfig = instance

        @JvmStatic
        fun load() {
            val path = ConfigFile.path
            if (!Files.exists(path)) {
                save()
                return
            }

            try {
                Files.newBufferedReader(path).use { reader ->
                    val loaded = gson.fromJson(reader, ObbyConfig::class.java)
                    if (loaded != null) instance = loaded
                }
            } catch (exception: IOException) {
                System.err.println("[ObbyAddons] Failed to load config.")
                exception.printStackTrace()
            }
        }

        @JvmStatic
        fun save() {
            try {
                val path = ConfigFile.path
                Files.createDirectories(path.parent)
                Files.newBufferedWriter(path).use { writer -> gson.toJson(instance, writer) }
            } catch (exception: IOException) {
                System.err.println("[ObbyAddons] Failed to save config.")
                exception.printStackTrace()
            }
        }
    }
}
