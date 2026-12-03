package me.obbyaddons.lootshare

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class InventoryDeltaTest {
    @Test
    fun detectsNewItemsAndStackGrowthInTheSameBatch() {
        val previous = mapOf("CLAW" to 10, "BOOK" to 1)
        val current = mapOf("CLAW" to 12, "SHELMET" to 1)
        assertEquals(mapOf("CLAW" to 2, "SHELMET" to 1), InventoryDelta.additions(previous, current))
    }

    @Test
    fun ignoresRemovals() {
        assertEquals(emptyMap<String, Int>(), InventoryDelta.additions(mapOf("CLAW" to 10), mapOf("CLAW" to 8)))
    }

    @Test
    fun ignoresDuplicatesAndRearrangementsWithUnchangedTotals() {
        val totals = mapOf("CLAW" to 10)
        assertEquals(emptyMap<String, Int>(), InventoryDelta.additions(totals, totals))
    }
}
