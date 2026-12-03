package me.obbyaddons.lootshare;

import com.google.gson.Gson;
import me.obbyaddons.lootshare.LootshareCorrelation.Confidence;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LootshareSackDiagnosticsTest {

    @Test
    void distinguishesCompleteMixedBatchesFromTruncatedHoverText() {
        var complete = LootshareSackSummary.parse("[Sacks] +855 items -1 item", List.of(
                "Added items\n────\n+855 Enchanted Melon Slice (Large Agronomy Sack)",
                "Removed items\n-1 Compost (Garden Sack)"));
        assertTrue(complete.complete());
        assertFalse(complete.isolatedAddition());
        assertEquals(855, complete.additions().getFirst().quantity());
        assertEquals(-1, complete.withdrawals().getFirst().quantity());

        var truncated = LootshareSackSummary.parse("[Sacks] +900 items", List.of(
                "Added items\n+855 Enchanted Melon Slice (Large Agronomy Sack)\n+45 other items"));
        assertFalse(truncated.complete());
        assertEquals(855, truncated.additions().getFirst().quantity());
        assertTrue(truncated.issues().stream().anyMatch(issue -> issue.contains("omitted items")));
        assertTrue(truncated.issues().stream().anyMatch(issue -> issue.contains("differs from parsed")));
    }

    @Test
    void canonicalIdsDoNotOverrideObservedAmbiguity() {
        assertEquals("ENCHANTED_MELON", LootshareSackItems.resolve("Enchanted Melon Slice", Map.of()));
        assertEquals("CHEESE_FUEL", LootshareSackItems.resolve("Tasty Cheese", Map.of()));
        assertEquals("", LootshareSackItems.resolve("Enchanted Melon Slice", Map.of("enchanted melon slice", "")));
        assertEquals("", LootshareSackItems.resolve("No Such Item", Map.of()));
    }

    @Test
    void resolvingTheFourthCapturesSackIdsDoesNotCountAnyFarmingRewards() throws Exception {
        try (var reader = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/lootshare/hypixel-fourth-capture.events"), StandardCharsets.UTF_8))) {
            var lines = reader.lines().toList();
            Gson gson = new Gson();
            var resolved = lines.stream().map(line -> {
                int start = line.indexOf(LootshareReplay.MARKER) + LootshareReplay.MARKER.length();
                Event event = gson.fromJson(line.substring(start), Event.class);
                if (event.kind() != Kind.SACK) {
                    return line;
                }
                String id = LootshareSackItems.resolve(event.name(), Map.of());
                assertFalse(id.isBlank(), event.name());
                return LootshareReplay.encode(new Event(event.kind(), event.tick(), event.sequence(), event.nanos(),
                        event.pingSequence(), event.timestamp(), id, event.name(), event.quantity(), event.color(), event.detail()));
            }).toList();
            assertEquals(33, LootshareReplay.replay(lines, 3).size());
            var decisions = LootshareReplay.replay(resolved, 3);
            assertEquals(33, decisions.size());
            assertTrue(decisions.stream().allMatch(decision -> decision.confidence() == Confidence.UNATTRIBUTED));
        }
    }
}
