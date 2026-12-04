package me.obbyaddons.client.gui;

import java.util.HashMap;
import java.util.List;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunRecord;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DungeonLootFrameTest {
    @Test
    void runValuesUseRawPricesAndSummaryUsesNormalizedPricesWithPerItemFallbacks() {
        var opened = new DungeonRunRecord("F7", 1000, 1);
        opened.addLootItem(" bonzo_shard ", "Bonzo Shard", 2, 2);
        opened.addLootItem("SHARD_BONZO", "Bonzo Shard", 1, 3);
        opened.addLootItem("MISSING", "Missing", 2, 11);
        opened.addLootItem("MISSING", "Missing", 1, 19);
        opened.setOpenedChest("Gold Chest", 10, opened.getLootValueCoins());
        var pending = new DungeonRunRecord("F7", 1000, 2);
        pending.addLootItem(" bonzo_shard ", "Bonzo Shard", 1, 63);
        pending.addKismet(5);
        var calls = new HashMap<String, Integer>();

        var frame = DungeonLootFrameKt.prepareDungeonLootFrame(List.of(opened, pending), "ALL", 0, 2, id -> {
            calls.merge(id, 1, Integer::sum);
            return switch (id) {
                case " bonzo_shard " -> 37L;
                case "SHARD_BONZO" -> 81L;
                default -> 0L;
            };
        });

        assertEquals(233, frame.getGross());
        assertEquals(218, frame.getProfit());
        assertEquals(32, frame.getRunProfits()[0]);
        assertEquals(186, frame.getRunProfits()[1]);
        var summary = frame.getLoot();
        assertEquals(List.of("SHARD_BONZO", "MISSING"), summary.stream().map(LootAggregate::getItemId).toList());
        assertEquals(List.of(3, 3), summary.stream().map(LootAggregate::getQuantity).toList());
        assertEquals(List.of(243L, 41L), summary.stream().map(LootAggregate::getCurrentValueCoins).toList());
        assertEquals(java.util.Map.of(" bonzo_shard ", 1, "SHARD_BONZO", 1, "MISSING", 1), calls);
    }
}
