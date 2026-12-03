package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.Confidence;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;
import me.obbyaddons.lootshare.LootshareStats.Drop;
import me.obbyaddons.lootshare.LootshareStats.Item;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LootshareHudSummaryTest {

    @Test
    void ranksSevenUniqueItemsByAggregateValueAndIncludesTheRestInTheTotal() {
        var stats = new LootshareStats(List.of());
        for (int i = 1; i <= 9; i++) {
            stats.record(drop("Item " + i, 1, (double) i, Kind.INVENTORY));
        }
        stats.record(drop("Item 1", 4, 3.0, Kind.SACK));

        var summary = LootshareHudSummary.from(stats.items(false));
        assertEquals(List.of("Item 1", "Item 9", "Item 8", "Item 7", "Item 6", "Item 5", "Item 4"),
                summary.topItems().stream().map(Item::name).toList());
        assertEquals(5, summary.topItems().getFirst().quantity());
        assertEquals(13, summary.topItems().getFirst().value());
        assertEquals(57, summary.totalValue());
        assertEquals(13, summary.totalQuantity());
        assertEquals(13, summary.pricedQuantity());
    }

    @Test
    void missingPricesPreserveQuantitiesAndRankBelowPositiveValues() {
        var stats = new LootshareStats(List.of());
        stats.record(drop("Priced", 2, 50.0, Kind.INVENTORY));
        stats.record(drop("Priced", 3, null, Kind.SACK));
        stats.record(drop("Unpriced", 4, null, Kind.INVENTORY));
        var summary = LootshareHudSummary.from(stats.items(false));

        assertEquals(List.of("Priced", "Unpriced"), summary.topItems().stream().map(Item::name).toList());
        assertEquals(100, summary.totalValue());
        assertEquals(9, summary.totalQuantity());
        assertEquals(2, summary.pricedQuantity());
        assertEquals(0, summary.topItems().get(1).pricedQuantity());
    }

    @Test
    void rankingChangesWhenAnExistingItemOvertakesAnother() {
        var stats = new LootshareStats(List.of());
        stats.record(drop("First", 1, 20.0, Kind.INVENTORY));
        stats.record(drop("Second", 1, 15.0, Kind.INVENTORY));
        assertEquals("First", LootshareHudSummary.from(stats.items(false)).topItems().getFirst().name());

        stats.record(drop("Second", 1, 15.0, Kind.INVENTORY));
        assertEquals("Second", LootshareHudSummary.from(stats.items(false)).topItems().getFirst().name());
    }

    @Test
    void deliveryReconciliationProtectsTheSharedTotalAndRetainsDiagnosticEvidence() {
        var stats = new LootshareStats(List.of());
        stats.record(Drop.announced(new LootshareNotices.Item("Shard", 2), 100));
        var notice = event(Kind.LOOTSHARE, 20, 1, "", "system chat");
        var inventory = event(Kind.INVENTORY, 22, 2, "SHARD", "");
        var sack = event(Kind.SACK, 350, 3, "SHARD", "isolated");
        var log = List.of(notice, inventory, sack, event(Kind.TICK, 356, 4, "", ""))
                .stream().map(LootshareReplay::encode).toList();
        var decisions = LootshareReplay.replay(log, 3);

        assertEquals(List.of(Confidence.INFERRED, Confidence.AMBIGUOUS),
                decisions.stream().map(LootshareCorrelation.Decision::confidence).toList());
        assertEquals(List.of(2L), decisions.getLast().evidence());
        assertTrue(decisions.getLast().reason().contains("competing inventory"));

        var recorded = decisions.getFirst().reward();
        stats.record(drop(recorded.name(), recorded.quantity(), 40.0, recorded.kind()));
        var summary = LootshareHudSummary.from(stats.items(false));
        assertEquals(2, summary.totalQuantity());
        assertEquals(80, summary.totalValue());
        assertEquals(2L, stats.announced(false).get("Shard"));
    }

    private static Drop drop(String name, int quantity, Double unitValue, Kind destination) {
        return new Drop(name, name, quantity, 100, unitValue, null, Confidence.INFERRED, destination);
    }

    private static Event event(Kind kind, long tick, long sequence, String id, String detail) {
        return new Event(kind, tick, sequence, tick * 50_000_000L, 0, tick, id, "Shard", 2, null, detail);
    }
}
