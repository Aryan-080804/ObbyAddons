package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.Decision;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static me.obbyaddons.lootshare.LootshareCorrelation.Confidence.*;
import static me.obbyaddons.lootshare.LootshareCorrelation.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class LootshareThirdCaptureTest {

    @Test
    void replaysConfirmedTitanoboaRewardAndKeepsShardAnnouncementSeparate() throws Exception {
        var results = LootshareReplay.replay(capture(), 3);
        var inferred = results.stream().filter(decision -> decision.confidence() == INFERRED).toList();
        assertEquals(1, inferred.size());
        var decision = inferred.getFirst();
        assertEquals(17240, decision.reward().sequence());
        assertEquals("BOX_OF_JUNK", decision.reward().itemId());
        assertEquals(3, decision.reward().quantity());
        assertEquals(List.of(17234L), decision.evidence());
        assertEquals(List.of(-2L), decision.tickOffsets());
        assertFalse(results.stream().anyMatch(result -> result.reward().kind() == INVENTORY && result.reward().itemId().equals("WHALE_BAIT")));

        var stats = new LootshareStats(List.of());
        stats.record(LootshareStats.Drop.announced(new LootshareNotices.Item("Titanoboa Shards", 3), 1796064502644L));
        var reward = decision.reward();
        stats.record(new LootshareStats.Drop(reward.itemId(), reward.name(), reward.quantity(), reward.timestamp(),
                100.0, null, decision.confidence(), reward.kind()));
        assertEquals(Map.of("Titanoboa Shard", 3L), stats.announced(false));
        assertEquals(3, stats.items(false).getFirst().quantity());
        assertEquals(300, stats.items(false).getFirst().value());
    }

    @Test
    void widerWindowDoesNotOverrideInkSplatGroundPickupConflict() throws Exception {
        var lines = capture();
        for (int window = 1; window <= 10; window++) {
            var decisions = LootshareReplay.replay(lines, window);
            var ink = decisions.stream().filter(decision -> decision.reward().sequence() == 16625)
                    .findFirst().orElseThrow();
            assertEquals(window < 4 ? UNATTRIBUTED : AMBIGUOUS, ink.confidence(), "window " + window);
            if (window >= 4) {
                assertTrue(ink.reason().contains("local ground pickup"));
            }
        }
    }

    @Test
    void menuReplacementDoesNotBlacklistTheReplacingItemInOtherSlots() {
        var slots = new LootshareInventorySlots();
        slots.observe(8, "SKYBLOCK_MENU");
        assertFalse(slots.eligible(8, "WHALE_BAIT"));
        assertFalse(slots.eligible(8, "BOX_OF_JUNK"));
        assertTrue(slots.eligible(9, "WHALE_BAIT"));
        assertTrue(new LootshareInventorySlots().eligible(8, "WHALE_BAIT"));
    }

    @Test
    void knownMobDoesNotCaptureUnrelatedOrCompetingOwnKillDrops() {
        var notice = event(LOOTSHARE, 20, 1, "", "Alligator Shards", 2, "system chat");
        var ownKill = event(BLOCK, 21, 2, "", "", 0, "local Slayer quest completed");
        var eligible = event(INVENTORY, 22, 4, "ALLIGATOR_SKIN", "Alligator Skin", 1, "last packet sequence=3");
        var unrelated = event(INVENTORY, 22, 5, "WHALE_BAIT", "Whale Bait", 64, "last packet sequence=3");

        assertEquals(List.of(INFERRED, UNATTRIBUTED), run(notice, eligible, unrelated).stream()
                .map(Decision::confidence).toList());
        var competingRare = event(RARE_DROP, 21, 2, "", "Own Kill Drop", 1, "system chat");
        assertEquals(AMBIGUOUS, run(notice, competingRare, eligible).getFirst().confidence());
        assertEquals(AMBIGUOUS, run(notice, ownKill, eligible).getFirst().confidence());
    }

    @Test
    void fullInventoryUpdatesNeedIndependentCorroboration() {
        var generic = event(LOOTSHARE, 20, 1, "", "", 0, "system chat");
        var named = event(LOOTSHARE, 20, 1, "", "Alligator Shards", 2, "system chat");
        var gain = event(INVENTORY, 22, 3, "ALLIGATOR_SKIN", "Alligator Skin", 1,
                "[CONTAINER_CONTENT], last packet sequence=2");
        assertEquals(UNATTRIBUTED, run(generic, gain).getFirst().confidence());
        assertEquals(INFERRED, run(named, gain).getFirst().confidence());
    }

    @Test
    void delayedSacksRequireAnIsolatedItemAndReconcileAgainstEarlierDelivery() {
        var notice = event(LOOTSHARE, 20, 1, "", "Alligator Shards", 2, "system chat");
        var inventory = event(INVENTORY, 22, 2, "SHARD_ALLIGATOR", "Alligator Shard", 2, "");
        var sack = event(SACK, 420, 3, "SHARD_ALLIGATOR", "Alligator Shard", 2, "isolated");
        assertEquals(INFERRED, run(notice, sack).getFirst().confidence());
        assertEquals(List.of(INFERRED, AMBIGUOUS), run(notice, inventory, sack).stream()
                .map(Decision::confidence).toList());
        var mixed = event(SACK, 420, 3, "SHARD_ALLIGATOR", "Alligator Shard", 2, "mixed");
        assertEquals(AMBIGUOUS, run(notice, mixed).getFirst().confidence());
    }

    private static List<String> capture() throws Exception {
        try (var reader = new BufferedReader(new InputStreamReader(
                LootshareThirdCaptureTest.class.getResourceAsStream("/lootshare/hypixel-third-capture.events"),
                StandardCharsets.UTF_8))) {
            return reader.lines().toList();
        }
    }

    private static List<Decision> run(Event... events) {
        var engine = new LootshareCorrelation(3);
        for (Event event : events) {
            engine.add(event);
        }
        return engine.advance(events[events.length - 1].tick() + 6);
    }

    private static Event event(LootshareCorrelation.Kind kind, long tick, long sequence, String id, String name,
                               int quantity, String detail) {
        return new Event(kind, tick, sequence, tick * 50_000_000L, 0, tick, id, name, quantity, null, detail);
    }
}
