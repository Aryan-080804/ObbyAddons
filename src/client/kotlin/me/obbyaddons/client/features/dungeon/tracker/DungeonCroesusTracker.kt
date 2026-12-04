package me.obbyaddons.client.features.dungeon.tracker

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import java.util.Locale
import java.util.regex.Pattern

object DungeonCroesusTracker {
    private val pagePattern = Pattern.compile("""^\((\d+)/(\d+)\)\s*CROESUS$""", Pattern.CASE_INSENSITIVE)
    private val longFloorPattern = Pattern.compile("""(?i)(MM\s+|MASTER MODE\s+)?THE CATACOMBS.*?FLOOR\s+([IVX]+)""")
    private val shortFloorPattern = Pattern.compile(
        """(?:^|[^A-Z0-9])([FM])\s*([1-7])(?:$|[^A-Z0-9])""", Pattern.CASE_INSENSITIVE,
    )
    private val openedChestPattern = Pattern.compile("""^OPENED CHESTS?\s*:\s*(.*)$""", Pattern.CASE_INSENSITIVE)
    private val slotMappings = HashMap<Int, DungeonRunRecord>()
    private var observedPageSize = 0

    @JvmStatic
    fun scan(screen: AbstractContainerScreen<*>?) {
        if (screen == null) return
        val title = screen.title.string.trim { it <= ' ' }
        if (!title.uppercase(Locale.ROOT).contains("CROESUS")) {
            slotMappings.clear()
            return
        }
        val menu = screen.menu ?: return
        scan(title, readRewardMenu(menu, includePlayerInventory = false))
    }

    internal fun scan(title: String, slots: List<DungeonRewardSlot>) {
        val entries = findRunEntries(slots)
        if (entries.isEmpty()) return
        observedPageSize = maxOf(observedPageSize, entries.size)
        buildMappings(entries, getPageNumber(title))
    }

    private fun buildMappings(entries: List<CroesusRunEntry>, page: Int) {
        slotMappings.clear()
        // Opened history still occupies positions on the Croesus pages.
        val runs = DungeonRunHistory.runsNewestFirst()
        if (runs.isEmpty()) return
        val pageSize = maxOf(observedPageSize, entries.size)
        val pageOffset = maxOf(0, (page - 1) * pageSize)
        val usedRunIds = HashSet<String>()

        for (index in entries.indices) {
            val entry = entries[index]
            val run = findBestRun(entry, runs, pageOffset + index, usedRunIds)
            if (run == null) {
                val floor = entry.floor.ifEmpty { "?" }
                println("[ObbyAddons] Croesus entry unmapped: slot=${entry.slotIndex} floor=$floor state=${entry.openState}")
                continue
            }
            slotMappings[entry.slotIndex] = run
            run.id?.let { usedRunIds.add(it) }
            println("[ObbyAddons] Croesus mapped slot ${entry.slotIndex} -> ${run.id} / ${run.floor} / opened=${run.isChestOpened()}")
        }
    }

    private fun findBestRun(
        entry: CroesusRunEntry,
        runs: List<DungeonRunRecord>,
        expectedIndex: Int,
        usedRunIds: Set<String>,
    ): DungeonRunRecord? {
        val expected = runs.getOrNull(expectedIndex)
        if (expected != null && isCompatible(entry, expected, usedRunIds)) return expected

        var best: DungeonRunRecord? = null
        var bestDistance = Int.MAX_VALUE
        for (index in runs.indices) {
            val candidate = runs[index]
            if (!isCompatible(entry, candidate, usedRunIds)) continue
            val distance = Math.abs(index - expectedIndex)
            if (distance < bestDistance) {
                best = candidate
                bestDistance = distance
            }
        }
        return best
    }

    private fun isCompatible(entry: CroesusRunEntry, run: DungeonRunRecord, usedRunIds: Set<String>): Boolean {
        val id = run.id
        if (id != null && id in usedRunIds) return false
        if (!floorsCompatible(entry.floor, run.floor)) return false
        return when (entry.openState) {
            CroesusOpenState.UNKNOWN -> true
            CroesusOpenState.OPENED -> run.isChestOpened()
            CroesusOpenState.PENDING -> !run.isChestOpened()
        }
    }

    private fun floorsCompatible(croesusFloor: String?, runFloor: String?): Boolean {
        if (croesusFloor == null || croesusFloor.all(Character::isWhitespace)) return true
        if (runFloor == null || runFloor.all(Character::isWhitespace) || runFloor.equals("UNKNOWN", ignoreCase = true)) {
            return false
        }
        return croesusFloor.equals(runFloor, ignoreCase = true)
    }

    private fun findRunEntries(slots: List<DungeonRewardSlot>): List<CroesusRunEntry> {
        val entries = ArrayList<CroesusRunEntry>()
        for (slot in slots) {
            if (slot.playerInventory) continue
            parseCroesusRunEntry(slot)?.let { entries.add(it) }
        }
        entries.sortWith(Comparator.comparingInt { it.slotIndex })
        return entries
    }

    private fun parseCroesusRunEntry(slot: DungeonRewardSlot): CroesusRunEntry? {
        val lore = slot.lore() ?: return null
        var dungeonSignal = false
        var runStateSignal = false
        var floor = ""
        var openState = CroesusOpenState.UNKNOWN
        for (index in -1 until lore.size) {
            val line = (if (index < 0) slot.name() else lore[index]).trim { it <= ' ' }
            if (line.all(Character::isWhitespace)) continue
            val upper = line.uppercase(Locale.ROOT)
            if (upper.contains("CATACOMBS") || upper.contains("MASTER MODE")) dungeonSignal = true
            if (floor.isEmpty()) floor = detectFloor(line)

            if (upper.contains("CLICK TO OPEN") || upper.contains("UNOPENED")) {
                openState = CroesusOpenState.PENDING
                runStateSignal = true
            }
            if (upper.contains("ALREADY OPENED")) {
                openState = CroesusOpenState.OPENED
                runStateSignal = true
            }

            val opened = openedChestPattern.matcher(line)
            if (opened.find()) {
                runStateSignal = true
                val value = opened.group(1).trim { it <= ' ' }.uppercase(Locale.ROOT)
                when {
                    value == "0" || value == "0/1" || value == "NONE" || value == "NO" ->
                        openState = CroesusOpenState.PENDING
                    !value.all(Character::isWhitespace) -> openState = CroesusOpenState.OPENED
                }
            }
            if (upper.contains("CLICK TO VIEW")) runStateSignal = true
        }

        return if (dungeonSignal && runStateSignal) CroesusRunEntry(slot.index, floor, openState) else null
    }

    private fun detectFloor(text: String?): String {
        if (text == null || text.all(Character::isWhitespace)) return ""
        val long = longFloorPattern.matcher(text)
        if (long.find()) {
            val floor = romanToInt(long.group(2))
            if (floor in 1..7) return (if (long.group(1) != null) "M" else "F") + floor
        }
        val short = shortFloorPattern.matcher(text)
        return if (short.find()) short.group(1).uppercase(Locale.ROOT) + short.group(2) else ""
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

    private fun getPageNumber(title: String): Int {
        val match = pagePattern.matcher(title)
        if (!match.find()) return 1
        return match.group(1).toIntOrNull()?.coerceAtLeast(1) ?: 1
    }

    @JvmStatic
    fun selectRunForSlot(screen: AbstractContainerScreen<*>?, slotIndex: Int) {
        val title = screen?.title?.string?.trim { it <= ' ' }?.uppercase(Locale.ROOT) ?: return
        if (!title.contains("CROESUS")) return
        scan(screen)
        val run = slotMappings[slotIndex]
        if (run == null) {
            println("[ObbyAddons] Croesus click unmapped: slot=$slotIndex")
            return
        }
        DungeonRewardContext.setCurrentRewardRun(run)
        println("[ObbyAddons] Croesus selected run: ${run.id} / ${run.floor} / opened=${run.isChestOpened()}")
    }

    private enum class CroesusOpenState { OPENED, PENDING, UNKNOWN }
    private class CroesusRunEntry(val slotIndex: Int, val floor: String, val openState: CroesusOpenState)
}
