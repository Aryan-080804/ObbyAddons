package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.Decision;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import me.obbyaddons.lootshare.LootshareCorrelation.Mode;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.UnaryOperator;

import static me.obbyaddons.lootshare.LootshareCorrelation.Confidence.INFERRED;
import static me.obbyaddons.lootshare.LootshareCorrelation.Confidence.UNATTRIBUTED;
import static me.obbyaddons.lootshare.LootshareCorrelation.Kind.BLOCK;
import static me.obbyaddons.lootshare.LootshareCorrelation.Kind.INVENTORY;
import static me.obbyaddons.lootshare.LootshareCorrelation.Kind.LOOTSHARE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class LootshareBalancedCaptureTest {
    private static final long BOX_SEQUENCE = 2165;
    private static final String BOX_PACKET = "last packet sequence=2162";

    @Test
    void preservesInkSplatCorroborationAndRejectsInkSplatWithoutNotice() {
        for (Mode mode : Mode.values()) {
            var decisions = LootshareReplay.replay(capture(), 3, mode);
            var matched = decision(decisions, 3259);
            assertEquals(INFERRED, matched.confidence());
            assertEquals(List.of(3252L, 3251L), matched.evidence());
            assertEquals(List.of(-2L, -2L), matched.tickOffsets());
            assertEquals(UNATTRIBUTED, decision(decisions, 3273).confidence());
        }
    }

    @Test
    void balancedEvaluatesSameTickBulkGainWithoutChangingSackDecisions() {
        var conservative = LootshareReplay.replay(capture(), 3);
        var balanced = LootshareReplay.replay(capture(), 3, Mode.BALANCED);
        assertEquals(116, conservative.size());
        assertEquals(UNATTRIBUTED, decision(conservative, BOX_SEQUENCE).confidence());
        // The packet proves a gain, but actual ownership is unknown. Assert the heuristic output.
        var inferred = decision(balanced, BOX_SEQUENCE);
        assertEquals(INFERRED, inferred.confidence());
        assertEquals(List.of(2161L), inferred.evidence());
        assertEquals(List.of(0L), inferred.tickOffsets());
        assertEquals(113, balanced.stream()
                .filter(d -> d.reward().kind() == LootshareCorrelation.Kind.SACK)
                .filter(d -> d.confidence() == UNATTRIBUTED).count());
        assertEquals(conservative.stream().filter(d -> d.reward().sequence() != BOX_SEQUENCE).toList(),
                balanced.stream().filter(d -> d.reward().sequence() != BOX_SEQUENCE).toList());
    }

    @Test
    void balancedNeedsPostNoticePacketAndRejectsCompetingEvidence() {
        assertEquals(UNATTRIBUTED, confidenceAfter(line -> line.replace(BOX_PACKET, "last packet sequence=2160")));
        assertEquals(UNATTRIBUTED, confidenceAfter(line -> line.replace(BOX_PACKET, "last packet sequence=2165")));
        assertEquals(UNATTRIBUTED, confidenceAfter(line -> line.replace(BOX_PACKET, "unknown packet")));
        for (var competing : List.of(
                new Event(INVENTORY, 6505, 2164, 338680620000000L, 6451, 1796217630832L,
                        "WHALE_BAIT", "Whale Bait", 1, null, BOX_PACKET),
                new Event(LOOTSHARE, 6505, 2164, 338680620000000L, 6451, 1796217630832L,
                        "", "", 0, null, "system chat", "other_player"),
                new Event(BLOCK, 6505, 2164, 338680620000000L, 6451, 1796217630832L,
                        "", "", 0, null, "local ground pickup"))) {
            var modified = capture().stream().flatMap(line -> isBox(line)
                    ? java.util.stream.Stream.of(LootshareReplay.encode(competing), line)
                    : java.util.stream.Stream.of(line)).toList();
            var confidence = decision(LootshareReplay.replay(modified, 3, Mode.BALANCED), BOX_SEQUENCE).confidence();
            assertNotEquals(INFERRED, confidence);
        }
    }

    private static LootshareCorrelation.Confidence confidenceAfter(UnaryOperator<String> edit) {
        var modified = capture().stream().map(line -> isBox(line) ? edit.apply(line) : line).toList();
        return decision(LootshareReplay.replay(modified, 3, Mode.BALANCED), BOX_SEQUENCE).confidence();
    }

    private static boolean isBox(String line) {
        return line.contains("\"sequence\":" + BOX_SEQUENCE + ",");
    }

    private static Decision decision(List<Decision> decisions, long sequence) {
        return decisions.stream().filter(d -> d.reward().sequence() == sequence).findFirst().orElseThrow();
    }

    private static List<String> capture() {
        try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                LootshareBalancedCaptureTest.class.getResourceAsStream("/lootshare/hypixel-post-kotlin.events"),
                java.nio.charset.StandardCharsets.UTF_8))) {
            return reader.lines().toList();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
