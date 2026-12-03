package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.Decision;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;

import static me.obbyaddons.lootshare.LootshareCorrelation.Confidence.*;
import static me.obbyaddons.lootshare.LootshareCorrelation.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class LootshareAccuracyTest {

    @Test
    void oneNamedMobCanHaveMultipleCorroboratedRareRewards() {
        var notice = event(LOOTSHARE, 20, 1, "", "Titanoboa Shards", 3, "system chat");
        var rareA = event(RARE_DROP, 21, 2, "", "Titanoboa Shed", 1, "system chat");
        var rareB = event(RARE_DROP, 21, 3, "", "Condensed Lily Pad", 2, "system chat");
        var first = event(INVENTORY, 22, 5, "TITANOBOA_SHED", "Titanoboa Shed", 1, "last packet sequence=4");
        var second = event(INVENTORY, 22, 6, "CONDENSED_LILY_PAD", "Condensed Lily Pad", 2, "last packet sequence=4");
        assertEquals(List.of(INFERRED, INFERRED), run(notice, rareA, rareB, first, second).stream()
                .map(Decision::confidence).toList());
        assertEquals(AMBIGUOUS, run(notice, rareA, rareB, first).getFirst().confidence());
    }

    @Test
    void aCompetingMobContextLeavesItsSharedItemAmbiguous() {
        var first = event(LOOTSHARE, 20, 1, "", "Titanoboa Shards", 3, "system chat");
        var other = event(LOOTSHARE, 21, 2, "", "Alligator Shards", 2, "system chat");
        var gain = event(INVENTORY, 22, 4, "BOX_OF_JUNK", "Box of Junk", 3, "last packet sequence=3");
        assertEquals(AMBIGUOUS, run(first, other, gain).getFirst().confidence());
    }

    @Test
    void completeMixedBatchRecordsOnlyTheExactNamedRow() {
        var notice = event(LOOTSHARE, 20, 1, "", "Shard", 2, "system chat");
        var named = event(SACK, 350, 2, "SHARD", "Shard", 2, "complete mixed");
        var compost = event(SACK, 350, 3, "COMPOST", "Compost", 10, "complete mixed");

        assertEquals(List.of(INFERRED, UNATTRIBUTED), run(notice, named, compost).stream()
                .map(Decision::confidence).toList());
        var legacy = event(SACK, 350, 2, "SHARD", "Shard", 2, "mixed");
        assertEquals(AMBIGUOUS, run(notice, legacy).getFirst().confidence());
    }

    @Test
    void isolatedDelayedSackCanUseRareMessageAndGenericOrMobContext() {
        var generic = event(LOOTSHARE, 20, 1, "", "", 0, "system chat");
        var named = event(LOOTSHARE, 20, 1, "", "Alligator Shards", 2, "system chat");
        var rare = event(RARE_DROP, 21, 2, "", "Alligator Skin", 1, "system chat");
        var sack = event(SACK, 350, 4, "ALLIGATOR_SKIN", "Alligator Skin", 1, "isolated");

        assertEquals(INFERRED, run(generic, rare, sack).getFirst().confidence());
        assertEquals(INFERRED, run(named, rare, sack).getFirst().confidence());
        assertEquals(UNATTRIBUTED, run(named, sack).getFirst().confidence());
        assertEquals(UNATTRIBUTED, run(rare, sack).getFirst().confidence());
        var competing = event(BLOCK, 21, 3, "", "", 0, "local ground pickup");
        assertEquals(AMBIGUOUS, run(generic, rare, competing, sack).getFirst().confidence());
    }

    @Test
    void sackCorroborationCannotRecordAnEarlierInventoryDeliveryUnderAnAlias() {
        var generic = event(LOOTSHARE, 20, 1, "", "", 0, "system chat");
        var rare = event(RARE_DROP, 21, 2, "", "Alligator Skin", 1, "system chat");
        var inventory = event(INVENTORY, 22, 3, "ALLIGATOR_SKIN", "Skin Alias", 1, "");
        var sack = event(SACK, 350, 4, "ALLIGATOR_SKIN", "Alligator Skin", 1, "isolated");

        assertEquals(List.of(UNATTRIBUTED, AMBIGUOUS), run(generic, rare, inventory, sack).stream()
                .map(Decision::confidence).toList());
    }

    private static Event event(Kind kind, long tick, long sequence, String id, String name, int quantity, String detail) {
        return new Event(kind, tick, sequence, tick * 50_000_000L, 0, tick, id, name, quantity, null, detail);
    }

    private static List<Decision> run(Event... events) {
        LootshareCorrelation correlation = new LootshareCorrelation(3);
        for (Event event : events) {
            correlation.add(event);
        }
        return correlation.advance(events[events.length - 1].tick() + 6);
    }
}
