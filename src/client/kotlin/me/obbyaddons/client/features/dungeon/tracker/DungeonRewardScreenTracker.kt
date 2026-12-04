package me.obbyaddons.client.features.dungeon.tracker

import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import java.util.Locale
import java.util.regex.Pattern

object DungeonRewardScreenTracker {
    private val croesusTitle = Pattern.compile("""^(?:\(\d+/\d+\)\s*)?CROESUS$""", Pattern.CASE_INSENSITIVE)
    private const val CROESUS_SCAN_INTERVAL_MS = 300L
    private var lastCroesusScanTime = 0L
    private var rewardScreenOpen = false
    private var lastScreenTitle = ""
    private val seenKismetSignals = HashSet<String>()

    @JvmStatic
    fun onScreenRendered(screen: Screen?) {
        val title = screen?.title?.string?.trim { it <= ' ' } ?: return
        if (title.isEmpty()) return
        val rewardChest = isDungeonRewardChestTitle(title)
        val croesus = title.endsWith("CROESUS", ignoreCase = true) && croesusTitle.matcher(title).matches()
        if (!rewardChest && !croesus) {
            if (rewardScreenOpen) {
                rewardScreenOpen = false
                lastScreenTitle = ""
                lastCroesusScanTime = 0
                seenKismetSignals.clear()
                println("[ObbyAddons] Reward-related screen closed.")
            }
            return
        }
        if (!rewardScreenOpen || title != lastScreenTitle) {
            rewardScreenOpen = true
            lastScreenTitle = title
            seenKismetSignals.clear()
        }
        if (screen !is AbstractContainerScreen<*>) return

        if (croesus) {
            val now = System.currentTimeMillis()
            if (now - lastCroesusScanTime < CROESUS_SCAN_INTERVAL_MS) return
            lastCroesusScanTime = now
        }

        val menu = screen.menu ?: return
        val slots = readRewardMenu(menu)
        if (croesus) DungeonCroesusTracker.scan(title, slots)
        scanForKismetSignals(slots)
        val snapshot = DungeonChestTracker.scan(screen, slots)
        if (snapshot != null && !snapshot.lootItems.isNullOrEmpty()) DungeonChestCommitter.commit(snapshot)
    }

    private fun scanForKismetSignals(slots: List<DungeonRewardSlot>) {
        for (slot in slots) {
            val name = slot.name()
            if (indicatesKismetUse(name)) recordKismetSignal("name:${slot.index}:$name")
            val lines = slot.lore() ?: continue
            for (index in lines.indices) {
                val line = lines[index]
                if (indicatesKismetUse(line)) recordKismetSignal("lore:${slot.index}:$index:$line")
            }
        }
    }

    private fun indicatesKismetUse(text: String): Boolean {
        val upper = text.uppercase(Locale.ROOT)
        return upper.contains("KISMET") && (upper.contains("USED") || upper.contains("CONSUMED") ||
            upper.contains("REROLLED") || upper.contains("RE-ROLLED") || upper.contains("REROLL USED") ||
            upper.contains("ALREADY REROLLED"))
    }

    private fun recordKismetSignal(rawSignal: String) {
        if (seenKismetSignals.add(rawSignal)) DungeonKismetTracker.recordKismetUsed()
    }

    private fun isDungeonRewardChestTitle(title: String): Boolean = when (title.uppercase(Locale.ROOT)) {
        "WOOD", "WOOD CHEST", "GOLD", "GOLD CHEST", "DIAMOND", "DIAMOND CHEST",
        "EMERALD", "EMERALD CHEST", "OBSIDIAN", "OBSIDIAN CHEST", "BEDROCK", "BEDROCK CHEST",
        "FREE", "FREE CHEST", "PAID", "PAID CHEST" -> true
        else -> false
    }

    @JvmStatic fun isRewardScreenOpen(): Boolean = rewardScreenOpen
    @JvmStatic fun getLastScreenTitle(): String = lastScreenTitle
}
