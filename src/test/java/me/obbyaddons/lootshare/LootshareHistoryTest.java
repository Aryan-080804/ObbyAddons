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
