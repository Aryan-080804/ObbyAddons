package me.obbyaddons.client.features.dungeon.tracker;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DungeonRunRecordTest {
    @Test
    void tracksChestProfitAndKismetCostSeparately() {
        var run = new DungeonRunRecord("M7", 123000, 1234);
        assertTrue(run.hasPendingLoot());
        run.addKismet(-1);
        run.addKismet(20);
        run.addLootItem("UNPRICED_TEST_ITEM", "Test reward", 3, 10);
        run.setOpenedChest("Bedrock", 4, 30);

        assertFalse(run.hasPendingLoot());
        assertEquals(2, run.getKismetsUsed());
        assertEquals(20, run.getKismetCostCoins());
        assertEquals(6, run.getProfitCoins());
        assertEquals(6, run.getCurrentProfitCoins());
        assertThrows(UnsupportedOperationException.class, () -> run.getLootItems().clear());

        run.clearLootItems();
        assertEquals(-24, run.getProfitCoins());
        assertFalse(run.hasPendingLoot());
    }

    @Test
    void readsLegacySnapshotsWithoutItemDetailsOrIcons() {
        var gson = new Gson();
        var legacy = gson.fromJson("""
                {"id":"old","floor":"F5","lootValueCoins":250,"chestCostCoins":100,"lootItems":null}
                """, DungeonRunRecord.class);
        assertEquals(150, legacy.getCurrentProfitCoins());
        assertTrue(legacy.getLootItems().isEmpty());
        legacy.addLootItem((DungeonLootItem) null);
        assertTrue(legacy.getLootItems().isEmpty());

        var item = gson.fromJson("""
                {"itemId":"TEST","displayName":"Test","quantity":2,"priceAtOpenCoins":45}
                """, DungeonLootItem.class);
        assertEquals(90, item.getHistoricalValueCoins());
        assertEquals("", item.getIconData());
        assertFalse(item.hasIconData());
        legacy.addLootItem(item);
        var reloaded = gson.fromJson(gson.toJson(legacy), DungeonRunRecord.class);
        assertEquals("old", reloaded.getId());
        assertEquals(90, reloaded.getLootValueCoins());
        assertEquals("TEST", reloaded.getLootItems().getFirst().getItemId());
    }

    @Test
    void keepsExistingTimeFormattingBoundaries() {
        assertEquals("--:--", DungeonRunStats.formatTime(0));
        assertEquals("0:00", DungeonRunStats.formatTime(1));
        assertEquals("1:01", DungeonRunStats.formatTime(61_999));
    }
}
