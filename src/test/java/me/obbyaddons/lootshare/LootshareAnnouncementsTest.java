package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareStats.Drop;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootshareAnnouncementsTest {

    @TempDir
    Path directory;

    @Test
    void countsOnlyNamedAnnouncementsFromTheSecondCapture() throws Exception {
        var stats = new LootshareStats(List.of());
        List<String> chat = List.of(
                "§e§lLOOT SHARE! §fYou received §b3 §9Wiki Tiki Shards §ffor assisting §bPlayer1§f!",
                "LOOT SHARE You received loot for assisting Player1!",
                "§e§lLOOT SHARE! §fYou received §b2 §5Alligator Shards §ffor assisting §bPlayer1§f!",
                "LOOT SHARE You received loot for assisting Player2!",
                "§e§lLOOT SHARE! §fYou received §b2 §5Alligator Shards §ffor assisting §bPlayer2§f!",
                "§e§lLOOT SHARE! §fYou received §b3 §9Wiki Tiki Shards §ffor assisting §bPlayer1§f!");
        long time = 100;
        for (String text : chat) {
            var notice = LootshareNotices.lootshare(text);
            if (notice != null && !notice.name().isEmpty()) {
                stats.record(Drop.announced(notice, time));
            }
            time++;
        }

        Map<String, Long> expected = Map.of("Wiki Tiki Shard", 6L, "Alligator Shard", 4L);
        assertEquals(4, stats.history().size());
        assertEquals(expected, stats.announced(false));
        assertTrue(stats.items(false, false).isEmpty());
        assertEquals(0, stats.sessionStart(false));

        var path = directory.resolve("lootshare.json");
        LootshareHistory.save(path, stats.history());
        var restored = new LootshareStats(LootshareHistory.load(path).drops());
        assertEquals(expected, restored.announced(true));
        assertTrue(restored.announced(false).isEmpty());

        stats.resetSession();
        assertEquals(expected, stats.announced(true));
        assertTrue(stats.announced(false).isEmpty());
    }

    @Test
    void announcementsAndDeliveryAreIndependentAndNotAddedTogether() {
        var stats = new LootshareStats(List.of());
        stats.record(Drop.announced(new LootshareNotices.Item("Alligator Shards", 2), 100));
        stats.record(new Drop("SHARD_ALLIGATOR", "Alligator Shard", 2, 101, 10.0, null,
                LootshareCorrelation.Confidence.INFERRED, LootshareCorrelation.Kind.INVENTORY));
        assertEquals(Map.of("Alligator Shard", 2L), stats.announced(false));
        assertEquals(2, stats.items(false).getFirst().quantity());
        assertEquals(20.0, stats.items(false).getFirst().value());
        assertTrue(stats.items(false, true).isEmpty());
    }

    @Test
    void acceptsBareRareDropFormatAndIgnoresFeeshPrefixedText() {
        assertEquals(new LootshareNotices.Item("Enchanted Clay Ball", 1),
                LootshareNotices.rare(LootshareNotices.plainText("RARE DROP! Enchanted Clay Ball (+173 Magic Find)")));
        assertNull(LootshareNotices.rare(LootshareNotices.plainText("§7[ Feesh§7] §r§6§lRARE DROP! §r§9Blue Ring")));
    }
}
