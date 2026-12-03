package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.Confidence;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootshareCaptureTest {

    @Test
    void replaysBayouCaptureWithoutCountingDuplicateSacksOrBait() throws Exception {
        try (var reader = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/lootshare/hypixel-bayou.events"), StandardCharsets.UTF_8))) {
            var decisions = LootshareReplay.replay(reader.lines().toList(), 3);
            var recorded = decisions.stream().filter(decision -> decision.confidence() == Confidence.INFERRED)
                    .map(decision -> decision.reward().itemId()).toList();
            assertEquals(List.of("BOX_OF_JUNK"), recorded);
            assertEquals(9, decisions.stream().filter(decision -> decision.reward().kind() == LootshareCorrelation.Kind.SACK).count());
            assertTrue(decisions.stream().anyMatch(decision -> decision.reward().itemId().equals("WHALE_BAIT")));
            assertFalse(decisions.stream().anyMatch(decision -> decision.confidence() == Confidence.VERIFIED));
        }
    }

    @Test
    void readsTheColoredNamedNoticesFromTheCaptureWithPlayerNamesRedacted() {
        assertEquals(new LootshareNotices.Item("Wiki Tiki Shards", 2), LootshareNotices.lootshare(
                "§e§lLOOT SHARE! §fYou received §b2 §9Wiki Tiki Shards §ffor assisting §bPlayer§f!"));
        assertEquals(new LootshareNotices.Item("Alligator Shards", 3), LootshareNotices.lootshare(
                "§e§lLOOT SHARE! §fYou received §b3 §5Alligator Shards §ffor assisting §bPlayer§f!"));
        assertEquals(new LootshareNotices.Item("Titanoboa Shards", 2), LootshareNotices.lootshare(
                "§e§lLOOT SHARE! §fYou received §b2 §6Titanoboa Shards §ffor assisting §bPlayer§f!"));
    }
}
