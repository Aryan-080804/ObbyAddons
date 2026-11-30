package me.obbyaddons.lootshare;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InventoryDeltaTest {

    @Test
    void detectsNewItemsAndStackGrowthInTheSameBatch() {
        assertEquals(Map.of("CLAW", 2, "SHELMET", 1), InventoryDelta.additions(
                Map.of("CLAW", 10, "BOOK", 1),
                Map.of("CLAW", 12, "SHELMET", 1)));
    }

    @Test
    void ignoresRemovals() {
        assertEquals(Map.of(), InventoryDelta.additions(Map.of("CLAW", 10), Map.of("CLAW", 8)));
    }

    @Test
    void ignoresDuplicatesAndRearrangementsWithUnchangedTotals() {
        assertEquals(Map.of(), InventoryDelta.additions(Map.of("CLAW", 10), Map.of("CLAW", 10)));
    }
}
