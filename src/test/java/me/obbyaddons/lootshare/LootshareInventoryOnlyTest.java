package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static me.obbyaddons.lootshare.LootshareCorrelation.Confidence.*;
import static me.obbyaddons.lootshare.LootshareCorrelation.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class LootshareInventoryOnlyTest {
    @Test
    void sackRowsAndSackBlocksDoNotParticipateInEitherInventoryMode() {
        for (Mode mode : Mode.values()) {
            var engine = new LootshareCorrelation(3, mode, Scope.INVENTORY_ONLY);
            engine.add(event(LOOTSHARE, 10, 1, "", "", 0, "system chat"));
            engine.add(event(INVENTORY, 11, 3, "BOX_OF_JUNK", "Box of Junk", 1,
                    "[CONTAINER_SLOT], last packet sequence=2"));
            engine.add(event(SACK, 11, 4, "BOX_OF_JUNK", "Box of Junk", 1, "isolated"));
            engine.add(event(BLOCK, 11, 5, "", "Box of Junk", 1, "sack withdrawal"));
            engine.add(event(BLOCK, 11, 6, "", "", 0, "incomplete sack summary"));

            var decisions = engine.advance(17);
            assertEquals(1, decisions.size());
            assertEquals(INVENTORY, decisions.getFirst().reward().kind());
            assertEquals(INFERRED, decisions.getFirst().confidence());
            assertEquals(List.of(1L), decisions.getFirst().evidence());
        }
    }

    @Test
    void sackDecisionsCannotEnterNewTotalsAndHistoricalSackRecordsStillLoad() {
        var sack = event(SACK, 11, 3, "BOX_OF_JUNK", "Box of Junk", 1, "isolated");
        var inventory = event(INVENTORY, 11, 4, "BOX_OF_JUNK", "Box of Junk", 1, "");
        for (var confidence : Confidence.values()) {
            var decision = new Decision(sack, confidence, "", List.of(), List.of());
            assertFalse(LootshareStats.tracksInventoryDecision(decision, true));
            assertFalse(LootshareStats.tracksInventoryDecision(decision, false));
        }
        assertTrue(LootshareStats.tracksInventoryDecision(new Decision(inventory, VERIFIED, "", List.of(), List.of()), false));
        assertTrue(LootshareStats.tracksInventoryDecision(new Decision(inventory, INFERRED, "", List.of(), List.of()), true));
        assertFalse(LootshareStats.tracksInventoryDecision(new Decision(inventory, INFERRED, "", List.of(), List.of()), false));

        var historical = new LootshareStats.Drop("BOX_OF_JUNK", "Box of Junk", 2, 100L, 5.0, null, INFERRED, SACK);
        var stats = new LootshareStats(List.of(historical));
        stats.record(new LootshareStats.Drop("BOX_OF_JUNK", "Box of Junk", 1, 200L, 5.0, null));
        assertEquals(historical, stats.history().getFirst());
        assertEquals(15.0, stats.items(true).getFirst().value());
        assertEquals(5.0, stats.items(false).getFirst().value());
        assertEquals(0, stats.items(false).getFirst().sackQuantity());
    }

    private static Event event(Kind kind, long tick, long sequence, String id, String name, int quantity, String detail) {
        return new Event(kind, tick, sequence, tick * 50_000_000L, 0, tick * 50, id, name, quantity, null, detail);
    }
}
