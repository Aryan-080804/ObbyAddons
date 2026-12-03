package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.Confidence;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LootshareLatestCaptureTest {

    @Test
    void widerWindowsReachTheCapturedBoxButDoNotCorroborateItsBulkUpdate() throws Exception {
        try (var reader = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/lootshare/hypixel-fifth-capture.events"), StandardCharsets.UTF_8))) {
            var lines = reader.lines().toList();
            for (int window = 3; window <= 6; window++) {
                var box = LootshareReplay.replay(lines, window).stream()
                        .filter(decision -> decision.reward().sequence() == 1865)
                        .findFirst().orElseThrow();
                assertEquals(Confidence.UNATTRIBUTED, box.confidence());
                assertEquals(window == 3 ? List.of() : List.of(-4L), box.tickOffsets());
            }
        }
    }

    @Test
    void namedWikiTikiRewardRetainsThePlayerAndQuantity() {
        var notice = LootshareNotices.lootshareNotice(
                "§e§lLOOT SHARE! §fYou received §b3 §9Wiki Tiki Shards §ffor assisting §bPlayerOne§f!");
        assertNotNull(notice);
        assertEquals(new LootshareNotices.Item("Wiki Tiki Shards", 3), notice.reward());
        assertEquals("PlayerOne", notice.assistedPlayer());
        assertFalse(notice.critterCapture());
    }

    @Test
    void sameTickNoticesRemainDistinctEvenWhenTheirTextMatches() {
        for (String assisted : List.of("PlayerOne", "PlayerTwo")) {
            var engine = new LootshareCorrelation(3);
            Event first = generic(1, "PlayerOne");
            engine.add(first);
            engine.add(first); // Replay delivery of the same event sequence.
            engine.add(generic(2, assisted)); // Separate message sequence.
            engine.add(gain(3, "Box of Junk", 1));
            var result = engine.advance(28).getFirst();
            assertEquals(Confidence.AMBIGUOUS, result.confidence());
            assertEquals(List.of(1L, 2L), result.evidence());
        }
    }

    @Test
    void ordinaryMultiItemInventoryGainDoesNotMatchGenericNotice() {
        var engine = new LootshareCorrelation(5);
        engine.add(generic(1, "PlayerOne"));
        engine.add(gain(2, "Whale Bait", 64));
        assertEquals(Confidence.UNATTRIBUTED, engine.advance(32).getFirst().confidence());
    }

    @Test
    void footerDoesNotInvalidateCapturedMixedAdditionsAndWithdrawals() {
        var summary = LootshareSackSummary.parse("[Sacks] +46 items, -14 items. (Last 28s.)", List.of(
                "Added items\n+2 Alligator Skin (Fishing Sack)\n+1 Can of Worms (Fishing Sack)\n"
                + "+5 Chum (Fishing Sack)\n+4 Clay Ball (Fishing Sack)\n+3 Enchanted Lily Pad (Fishing Sack)\n"
                + "+3 Half-Eaten Mushroom (Fishing Sack)\n+12 Lily Pad (Fishing Sack)\n+4 Raw Cod (Fishing Sack)\n"
                + "+12 Whale Bait (Bait Sack)\n§7This message can be disabled in the settings.",
                "Removed items\n-14 Whale Bait (Bait Sack)\nThis message can be disabled in the settings."));
        assertTrue(summary.complete(), summary.issues().toString());
        assertFalse(summary.isolatedAddition());
        assertEquals(-14, summary.withdrawals().getFirst().quantity());
    }

    @Test
    void omittedRowsKeepBatch18IncompleteEvenWithTheFooterIgnored() {
        var summary = LootshareSackSummary.parse("[Sacks] +556 items, -19 items. (Last 30s.)", List.of(
                "Added items\n+518 Ice (Fishing Sack)\n+38 other items.\nThis message can be disabled in the settings.",
                "Removed items\n-19 Whale Bait (Bait Sack)\nThis message can be disabled in the settings."));
        assertFalse(summary.complete());
        assertEquals(List.of("tooltip omitted items: +38 other items.", "headline +556/-19 differs from parsed +518/-19"),
                summary.issues());
    }

    private static Event generic(long sequence, String player) {
        var notice = LootshareNotices.lootshareNotice("LOOT SHARE You received loot for assisting " + player + "!");
        return new Event(Kind.LOOTSHARE, 20, sequence, 20, 0, 100, "", "", 0, null,
                "system chat", notice.assistedPlayer());
    }

    private static Event gain(long sequence, String name, int count) {
        return new Event(Kind.INVENTORY, 22, sequence, 22, 0, 100, name, name, count, null,
                "[CONTAINER_SLOT], last packet sequence=2");
    }
}
