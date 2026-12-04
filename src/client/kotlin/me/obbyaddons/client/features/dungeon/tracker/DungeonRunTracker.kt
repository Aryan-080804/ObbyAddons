package me.obbyaddons.client.features.dungeon.tracker

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.network.chat.Component
import java.util.Collections
import java.util.Locale
import java.util.regex.Pattern

object DungeonRunTracker {
    private val dungeonEntry = Pattern.compile(
        """entered\s+(MM\s+)?The Catacombs,\s*Floor\s+([IVX]+)!""", Pattern.CASE_INSENSITIVE,
    )
    private val shortFloor = Pattern.compile(
        """(?:^|[^A-Z0-9])([FM])\s*([1-7])(?:$|[^A-Z0-9])""", Pattern.CASE_INSENSITIVE,
    )
    private val bossTime = Pattern.compile("""Defeated .+ in (\d+)m\s+(\d+)s""", Pattern.CASE_INSENSITIVE)
    private val chestRewards = Pattern.compile(
        """^(WOOD|GOLD|DIAMOND|EMERALD|OBSIDIAN|BEDROCK|FREE|PAID)\s+CHEST\s+REWARDS$""",
        Pattern.CASE_INSENSITIVE,
    )
    private const val COMPLETION_DEBOUNCE_MS = 3000L

    private var active = false
    private var currentFloor = ""
    private var lastCompletionTime = 0L
    private val sessionRuns = ArrayList<DungeonRunRecord>()

    @JvmStatic
    fun init() {
        ClientReceiveMessageEvents.GAME.register { message, _ -> onMessage(message) }
    }

    private fun onMessage(message: Component?) {
        val raw = message?.string?.trim { it <= ' ' } ?: return
        if (raw.isEmpty()) return
        val upper = raw.uppercase(Locale.ROOT)

        val entry = dungeonEntry.matcher(raw)
        if (entry.find()) {
            val floorNumber = romanToInt(entry.group(2))
            if (floorNumber in 1..7) {
                currentFloor = (if (entry.group(1) != null) "M" else "F") + floorNumber
                active = true
                println("[ObbyAddons] Dungeon started: $currentFloor")
                println("[ObbyAddons] Dungeon floor detected: $currentFloor")
            }
        }

        if (currentFloor.isEmpty() && upper.contains("CATACOMBS")) {
            val floor = shortFloor.matcher(upper)
            if (floor.find()) {
                currentFloor = floor.group(1).uppercase(Locale.ROOT) + floor.group(2)
                println("[ObbyAddons] Dungeon floor detected from fallback: $currentFloor")
            }
        }

        if (upper.contains("YOU USED A KISMET FEATHER")) {
            println("[ObbyAddons] Kismet chat message detected.")
            DungeonKismetTracker.recordKismetUsed()
        }

        val rewards = chestRewards.matcher(raw)
        if (rewards.find()) {
            val chest = rewards.group(1).uppercase(Locale.ROOT)
            println("[ObbyAddons] Chest rewards confirmation detected: $chest")
            if (!DungeonChestCommitter.confirmOpened()) {
                println("[ObbyAddons] Chest confirmation did not commit a staged reward preview.")
            }
        }

        val boss = bossTime.matcher(raw)
        if (!boss.find()) return
        if (!active || currentFloor.isEmpty()) {
            println("[ObbyAddons] Ignored completion because no dungeon is active: $raw")
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastCompletionTime < COMPLETION_DEBOUNCE_MS) {
            println("[ObbyAddons] Ignored duplicate dungeon completion: $raw")
            return
        }
        val minutes = Integer.parseInt(boss.group(1))
        val seconds = Integer.parseInt(boss.group(2))
        lastCompletionTime = now
        completeRun((minutes * 60L + seconds) * 1000)
    }

    private fun romanToInt(roman: String?): Int = when (roman?.uppercase(Locale.ROOT)) {
        "I" -> 1
        "II" -> 2
        "III" -> 3
        "IV" -> 4
        "V" -> 5
        "VI" -> 6
        "VII" -> 7
        else -> 0
    }

    private fun completeRun(durationMs: Long) {
        val floor = currentFloor.ifEmpty { "UNKNOWN" }
        val run = DungeonRunRecord(floor, durationMs, System.currentTimeMillis())
        DungeonRunHistory.addRun(run)
        DungeonRewardContext.setCurrentRewardRun(run)
        sessionRuns.add(run)
        val seconds = durationMs / 1000
        val duration = String.format("%d:%02d", seconds / 60, seconds % 60)
        println("[ObbyAddons] Dungeon completed: $floor / $duration")
        active = false
        currentFloor = ""
    }

    @JvmStatic fun isActive(): Boolean = active
    @JvmStatic fun getCurrentFloor(): String = currentFloor
    @JvmStatic fun getSessionRuns(): Int = sessionRuns.size
    @JvmStatic fun getSessionRunRecords(): List<DungeonRunRecord> = Collections.unmodifiableList(sessionRuns)

    internal fun latestSessionRun(): DungeonRunRecord? = sessionRuns.lastOrNull()
}
