package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareStats.Drop;
import me.obbyaddons.lootshare.LootshareStats.Item;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LootshareStatsTest {

    private static final Drop PRICED = new Drop("ID", "Item", 2, 100L, 400.0, null);
    private static final Drop UNPRICED = new Drop("ID", "Item", 3, 200L, null, null);

    @Test
    void aggregatesKnownValueAndKeepsUnknownQuantities() {
        LootshareStats stats = new LootshareStats(List.of(PRICED));
        stats.record(UNPRICED);

        assertEquals(List.of(new Item("Item", 5, 2, 800, null)), stats.items(true));
        assertEquals(List.of(new Item("Item", 3, 0, 0, null)), stats.items(false));
        assertEquals(200L, stats.sessionStart());
    }

    @Test
    void resettingSessionLeavesLifetimeIntact() {
        LootshareStats stats = new LootshareStats(List.of());
        stats.record(PRICED);
        stats.resetSession();

        assertEquals(List.of(PRICED), stats.history());
        assertEquals(List.of(), stats.items(false));
        assertEquals(0L, stats.sessionStart());
        assertEquals(List.of(new Item("Item", 2, 2, 800, null)), stats.items(true));
    }

    @Test
    void loadsValidDropsAndDiscardsInvalidEntries() {
        Drop invalid = new Drop("ID", "Item", 0, 100L, 400.0, null);
        LootshareStats stats = new LootshareStats(Arrays.asList(PRICED, null, invalid));

        assertEquals(List.of(PRICED), stats.history());
        assertEquals(List.of(), stats.items(false));
    }
}
