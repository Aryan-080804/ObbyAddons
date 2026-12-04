package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.Decision;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;

import static me.obbyaddons.lootshare.LootshareCorrelation.Confidence.*;
import static me.obbyaddons.lootshare.LootshareCorrelation.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class LootshareCorrelationTest {

    private long sequence;

    @Test
    void idleWatermarksStillRejectLateEventsAndAllowFreshRewards() {
        var engine = new LootshareCorrelation(3, LootshareCorrelation.Mode.CONSERVATIVE,
                LootshareCorrelation.Scope.INVENTORY_ONLY);
        assertTrue(engine.advance(100).isEmpty());
        engine.add(notice(94, "Shard", 1));
        engine.add(reward(INVENTORY, 94, "Shard", 1, ""));
        assertTrue(engine.advance(100).isEmpty());

        Event notice = notice(101, "Shard", 1);
        engine.add(notice);
        engine.add(reward(INVENTORY, 102, "Shard", 1, ""));
        assertTrue(engine.advance(107).isEmpty());
        var decisions = engine.advance(108);
        assertEquals(1, decisions.size());
        assertEquals(INFERRED, decisions.getFirst().confidence());
        assertEquals(List.of(notice.sequence()), decisions.getFirst().evidence());
        assertTrue(engine.advance(109).isEmpty());
    }

    @Test
    void acceptsNamedRewardsInBothPacketOrders() {
        for (int direction : List.of(-1, 1)) {
            Event notice = notice(20, "Mossybit Shards", 2);
            Event gain = reward(INVENTORY, 20 + direction, "Mossybit Shard", 2, "");
            var engine = new LootshareCorrelation(3);
            if (direction < 0) {
                gain = reward(INVENTORY, 19, "Mossybit Shard", 2, "");
                notice = notice(20, "Mossybit Shards", 2);
                engine.add(gain);
                engine.add(notice);
            } else {
                engine.add(notice);
                engine.add(gain);
            }
            assertEquals(List.of(), engine.advance(gain.tick() + 5));
            Decision result = engine.advance(gain.tick() + 6).getFirst();
            assertEquals(INFERRED, result.confidence());
            assertEquals(List.of((long) -direction), result.tickOffsets());
            engine.add(gain);
            assertTrue(engine.advance(40).isEmpty());
        }
    }

    @Test
    void genericNoticeNeedsCorroborationAndSupportsMultipleDistinctItems() {
        var decisions = run(notice(20, "", 0), event(RARE_DROP, 20, "Relic", 1, ""),
                event(RARE_DROP, 20, "Stick", 1, ""), reward(INVENTORY, 21, "Relic", 1, ""),
                reward(INVENTORY, 21, "Stick", 1, ""), reward(INVENTORY, 21, "Ordinary", 1, ""));
        assertEquals(List.of(INFERRED, INFERRED, UNATTRIBUTED),
                decisions.stream().map(Decision::confidence).toList());
    }

    @Test
    void blocksOverlappingGenericContextsAndSameNameDestinations() {
        assertEquals(AMBIGUOUS, run(notice(20, "", 0), notice(21, "", 0),
                event(RARE_DROP, 22, "Stick", 1, ""), reward(INVENTORY, 22, "Stick", 1, "")).getFirst().confidence());
        assertTrue(run(notice(20, "Shard", 1), reward(INVENTORY, 20, "Shard", 1, ""),
                reward(SACK, 23, "Shard", 1, "isolated")).stream()
                .allMatch(decision -> decision.confidence() == AMBIGUOUS));
    }

    @Test
    void rejectsMultipleSameItemGainsEvenAcrossTheEntireWindow() {
        var decisions = run(reward(INVENTORY, 17, "Shard", 1, ""), notice(20, "Shard", 1),
                reward(INVENTORY, 23, "Shard", 1, ""));
        assertEquals(List.of(AMBIGUOUS, AMBIGUOUS), decisions.stream().map(Decision::confidence).toList());
    }

    @Test
    void explicitCompetingActivityVetoesOtherwiseValidGains() {
        for (String reason : List.of("own Slayer completion", "container withdrawal", "bulk sync",
                "purchase", "old ground pickup", "sack withdrawal", "rearrangement")) {
            Decision result = run(reward(INVENTORY, 18, "Shard", 1, ""), notice(20, "Shard", 1),
                    event(BLOCK, 23, "", 0, reason)).getFirst();
            assertEquals(AMBIGUOUS, result.confidence());
            assertTrue(result.reason().contains(reason));
        }
    }

    @Test
    void onlyIsolatedNamedSackRewardsCanBeInferred() {
        assertEquals(INFERRED, run(notice(20, "Shard", 2), reward(SACK, 21, "Shard", 2, "isolated"))
                .getFirst().confidence());
        assertEquals(AMBIGUOUS, run(notice(20, "Shard", 2), reward(SACK, 21, "Shard", 2, "mixed"))
                .getFirst().confidence());
        assertEquals(AMBIGUOUS, run(notice(20, "Shard", 2), event(SACK, 21, "Shard", 2, "isolated"))
                .getFirst().confidence());
    }

    @Test
    void missingDelayedOrMismatchedNoticesNeverCount() {
        assertEquals(UNATTRIBUTED, run(reward(INVENTORY, 20, "Shard", 2, "")).getFirst().confidence());
        assertEquals(UNATTRIBUTED, run(reward(INVENTORY, 20, "Shard", 2, ""), notice(24, "Shard", 2))
                .getFirst().confidence());
        assertEquals(UNATTRIBUTED, run(notice(20, "Shard", 1), reward(INVENTORY, 20, "Shard", 2, ""))
                .getFirst().confidence());
    }

    @Test
    void worldResetDropsPendingEvidenceAndReplayProducesSameDecisions() {
        var log = List.of(notice(20, "Shard", 2), event(RESET, 21, "", 0, ""),
                reward(INVENTORY, 22, "Shard", 2, ""), event(TICK, 28, "", 0, ""));
        var replay = LootshareReplay.replay(log.stream().map(event -> "[Render thread] " + LootshareReplay.encode(event)).toList(), 3);
        assertEquals(List.of(UNATTRIBUTED), replay.stream().map(Decision::confidence).toList());

        var capture = List.of(notice(30, "Shard", 2), reward(INVENTORY, 32, "Shard", 2, ""),
                event(TICK, 38, "", 0, ""), event(TICK, 40, "", 0, ""));
        var inferred = LootshareReplay.replay(capture.stream().map(LootshareReplay::encode).toList(), 3);
        assertEquals(List.of(INFERRED), inferred.stream().map(Decision::confidence).toList());
    }

    @Test
    void consumesAContextAtMostOnceForTheSameRewardWithLiveTickAdvances() {
        var engine = new LootshareCorrelation(3);
        engine.add(reward(INVENTORY, 20, "Stick", 1, ""));
        engine.advance(20);
        engine.add(notice(23, "Stick", 1));
        engine.advance(23);
        engine.add(reward(INVENTORY, 26, "Stick", 1, ""));
        assertEquals(AMBIGUOUS, engine.advance(26).getFirst().confidence());
        assertEquals(AMBIGUOUS, engine.advance(32).getFirst().confidence());
        assertTrue(engine.advance(35).isEmpty());
    }

    @Test
    void aNamedNoticeTakesPriorityOverAGenericNoticeOnTheSameTick() {
        var decisions = run(notice(20, "", 0), notice(20, "Titanoboa Shards", 2),
                reward(INVENTORY, 21, "Titanoboa Shard", 2, ""));
        assertEquals(INFERRED, decisions.getFirst().confidence());
        assertEquals(List.of(2L), decisions.getFirst().evidence());
    }

    @Test
    void genericWithoutRareRequiresOneLaterSingletonWithNoCompetingRewards() {
        Event notice = notice(20, "", 0);
        String packet = "last packet sequence=" + (notice.sequence() + 1);
        assertEquals(UNATTRIBUTED, run(notice, reward(INVENTORY, 21, "Whale Bait", 64, packet)).getFirst().confidence());
        assertEquals(UNATTRIBUTED, run(notice, reward(INVENTORY, 20, "Box of Junk", 1, packet)).getFirst().confidence());
        assertEquals(UNATTRIBUTED, run(notice, event(RARE_DROP, 20, "Bronze Bowl", 1, ""),
                reward(INVENTORY, 21, "Box of Junk", 1, packet)).getFirst().confidence());
        assertTrue(run(notice, reward(INVENTORY, 21, "Box of Junk", 1, packet),
                        reward(INVENTORY, 22, "Other Item", 1, packet)).stream()
                .allMatch(decision -> decision.confidence() == UNATTRIBUTED));
    }

    private List<Decision> run(Event... events) {
        var engine = new LootshareCorrelation(3);
        for (Event event : events) {
            engine.add(event);
        }
        return engine.advance(events[events.length - 1].tick() + 6);
    }

    private Event notice(long tick, String name, int quantity) {
        return event(LOOTSHARE, tick, name, quantity, "");
    }

    private Event event(Kind kind, long tick, String name, int quantity, String detail) {
        return new Event(kind, tick, ++sequence, tick * 50_000_000, tick, tick, "", name, quantity, null, detail);
    }

    private Event reward(Kind kind, long tick, String name, int quantity, String detail) {
        return new Event(kind, tick, ++sequence, tick * 50_000_000, tick, tick, "ID_" + name, name, quantity, null, detail);
    }
}
