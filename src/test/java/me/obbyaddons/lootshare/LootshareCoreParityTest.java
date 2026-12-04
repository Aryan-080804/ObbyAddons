package me.obbyaddons.lootshare;

import com.google.gson.Gson;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

import static me.obbyaddons.lootshare.LootshareCorrelation.*;
import static org.junit.jupiter.api.Assertions.*;

class LootshareCoreParityTest {
    @Test
    void preservesOrderedEvidenceAndRejectsDuplicateSequence() {
        for (var mode : Mode.values()) {
            var engine = new LootshareCorrelation(3, mode, Scope.INVENTORY_ONLY);
            var first = event(Kind.LOOTSHARE, 10, 1, "", "", 0);
            var second = event(Kind.LOOTSHARE, 10, 2, "", "", 0);
            var gain = event(Kind.INVENTORY, 12, 3, "TEST_REWARD", "Test Reward", 2);
            engine.add(first);
            engine.add(event(Kind.BLOCK, 10, 1, "", "", 0));
            engine.add(second);
            engine.add(gain);
            assertTrue(engine.advance(17).isEmpty());
            assertEquals(List.of(new Decision(gain, Confidence.AMBIGUOUS,
                    "overlapping Lootshare notices", List.of(1L, 2L), List.of(-2L, -2L))), engine.advance(18));
            assertTrue(engine.advance(30).isEmpty());
        }
    }

    @Test
    void gsonRetainsLegacyReplayAliasAndHistoryDefaults() {
        var gson = new Gson();
        var event = gson.fromJson("""
                {"kind":"INVENTORY","tick":8,"sequence":9,"ping":21,"itemId":"TEST",
                 "name":"Test","quantity":1,"detail":""}
                """, Event.class);
        assertTrue(Event.class.isRecord());
        assertEquals(21, event.pingSequence());
        assertNull(event.assistedPlayer());
        assertTrue(gson.toJson(event).contains("\"pingSequence\":21"));
        assertFalse(gson.toJson(event).contains("\"ping\":"));

        var drop = gson.fromJson("""
                {"itemId":"TEST","name":"Test","quantity":3,"timestamp":123,"unitValue":5.0,
                 "confidence":null,"destination":null}
                """, LootshareStats.Drop.class);
        assertTrue(LootshareStats.Drop.class.isRecord());
        assertEquals(Confidence.VERIFIED, drop.confidence());
        assertEquals(Kind.INVENTORY, drop.destination());
        assertTrue(drop.valid());
    }

    @Test
    void aggregatesLargeHistoryAndKeepsReadSnapshotsIndependent() {
        var drop = new LootshareStats.Drop("TEST", "Test", 2, 100, 5.0, null);
        var empty = new LootshareStats(List.of());
        assertEquals(List.of(), empty.history());
        assertEquals(List.of(), empty.items(false));
        var stats = new LootshareStats(Collections.nCopies(10_000, drop));
        var before = stats.items(true, true);
        assertEquals(List.of(new LootshareStats.Item("Test", 20_000, 20_000, 100_000.0, null)), before);
        stats.record(new LootshareStats.Drop("TEST", "Test", 3, 200, 2.0, 17, Confidence.INFERRED, Kind.INVENTORY));
        assertEquals(20_000, before.getFirst().quantity());
        assertEquals(20_003, stats.items(true).getFirst().quantity());
        assertEquals(100_006.0, stats.items(true).getFirst().value());
        assertEquals(6.0, stats.items(false).getFirst().inferredValue());
        assertEquals(0, stats.sessionStart(true));
        assertEquals(200, stats.sessionStart());
        stats.resetSession();
        assertEquals(List.of(), stats.items(false));
        assertEquals(10_001, stats.history().size());
    }

    private static Event event(Kind kind, long tick, long sequence, String id, String name, int quantity) {
        return new Event(kind, tick, sequence, tick * 50_000_000, 0, tick, id, name, quantity, null, "");
    }
}
