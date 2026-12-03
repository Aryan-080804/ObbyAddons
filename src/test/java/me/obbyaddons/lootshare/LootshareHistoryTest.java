package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareStats.Drop;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class LootshareHistoryTest {

    @TempDir
    Path directory;

    @Test
    void savesAndLoadsHistoryIncludingUnavailablePrice() throws IOException {
        Path path = directory.resolve("lootshare.json");
        List<Drop> drops = List.of(new Drop("ITEM", "Item", 3, 100L, null, 0xFFFFFF));
        assertEquals(new LootshareHistory.Loaded(List.of(), true), LootshareHistory.load(path));

        LootshareHistory.save(path, List.of());
        LootshareHistory.save(path, drops);

        assertEquals(new LootshareHistory.Loaded(drops, true), LootshareHistory.load(path));
    }

    @Test
    void preservesInferredConfidenceAndDestinationAcrossRestarts() throws IOException {
        Path path = directory.resolve("lootshare.json");
        Drop inferred = new Drop("SHARD", "Shard", 2, 100L, 12.0, null,
                LootshareCorrelation.Confidence.INFERRED, LootshareCorrelation.Kind.SACK);
        Drop verified = new Drop("STICK", "Stick", 1, 200L, null, null);
        LootshareHistory.save(path, List.of(inferred, verified));

        var loaded = LootshareHistory.load(path);
        LootshareStats restored = new LootshareStats(loaded.drops());
        assertEquals(List.of(inferred, verified), restored.history());
        assertEquals(2, restored.items(true, false).size());
        assertEquals(1, restored.items(true, true).size());
        assertEquals(0, restored.items(false, false).size());
    }

    @Test
    void returnsValidEntriesFromPartiallyMalformedHistory() throws IOException {
        Path path = directory.resolve("lootshare.json");
        String contents = """
                [{"itemId":"ITEM","name":"Item","quantity":1,"timestamp":100,"unitValue":5}, null, "bad"]
                """;
        Files.writeString(path, contents);

        LootshareHistory.Loaded loaded = LootshareHistory.load(path);
        assertFalse(loaded.complete());
        assertEquals(List.of(new Drop("ITEM", "Item", 1, 100L, 5.0, null)), loaded.drops());
        assertEquals(contents, Files.readString(path));
    }
}
