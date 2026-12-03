package me.obbyaddons.items

import me.obbyaddons.items.SkyblockItemResolver.Source
import me.obbyaddons.lootshare.LootshareCorrelation
import me.obbyaddons.lootshare.LootshareCorrelation.Confidence.UNATTRIBUTED
import me.obbyaddons.lootshare.LootshareCorrelation.Kind.SACK
import me.obbyaddons.lootshare.LootshareCorrelation.Mode
import me.obbyaddons.lootshare.LootshareHistory
import me.obbyaddons.lootshare.LootshareNotices
import me.obbyaddons.lootshare.LootshareReplay
import me.obbyaddons.lootshare.LootshareStats
import me.obbyaddons.lootshare.LootshareStats.Drop
import me.obbyaddons.pricing.PriceCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class SkyblockItemResolverTest {
    @Test
    fun resolvesEverySackItemInThePostKotlinCaptureOffline() {
        val expected = mapOf(
            "Blue Ring" to "BLUE_RING",
            "Broken Radar" to "BROKEN_RADAR",
            "Bronze Bowl" to "BRONZE_BOWL",
            "Can of Worms" to "CAN_OF_WORMS",
            "Chum" to "CHUM",
            "Clay Ball" to "CLAY_BALL",
            "Enchanted Clay Ball" to "ENCHANTED_CLAY_BALL",
            "Enchanted Lily Pad" to "ENCHANTED_WATER_LILY",
            "Enchanted Raw Cod" to "ENCHANTED_RAW_FISH",
            "Half-Eaten Mushroom" to "HALF_EATEN_MUSHROOM",
            "Ink Sac" to "INK_SACK",
            "Lily Pad" to "WATER_LILY",
            "Raw Cod" to "RAW_FISH",
            "Slimeball" to "SLIME_BALL",
            "Torn Cloth" to "TORN_CLOTH",
            "Whale Bait" to "WHALE_BAIT",
            "Alligator Skin" to "ALLIGATOR_SKIN",
        )
        val lines = requireNotNull(javaClass.getResourceAsStream("/lootshare/hypixel-post-kotlin.events"))
            .bufferedReader().use { it.readLines() }
        for (mode in Mode.entries) {
            val before = LootshareReplay.replay(lines, 3, mode)
            val after = LootshareReplay.replay(lines, 3, mode, resolveLegacyNames = true)
            val sack = after.filter { it.reward().kind() == SACK }
            assertEquals(113, sack.size)
            assertEquals(2136, sack.sumOf { it.reward().quantity() })
            assertEquals(expected, sack.associate { it.reward().name() to it.reward().itemId() })
            assertEquals(setOf(UNATTRIBUTED), sack.map { it.confidence() }.toSet())
            assertEquals(before.map { it.confidence() to it.evidence() }, after.map { it.confidence() to it.evidence() })
        }
    }

    @Test
    fun handlesExactIdsFormattingUnicodeAndExplicitPlurals() {
        val formatted = SkyblockItemResolver.resolve("§aＥＮＣＨＡＮＴＥＤ\u00a0 Lily\tPad  ")
        assertEquals("enchanted lily pad", formatted.normalized)
        assertEquals("ENCHANTED_WATER_LILY", formatted.id)
        assertEquals(Source.CATALOG, formatted.source)
        assertEquals(Source.CANONICAL_ID, SkyblockItemResolver.resolve("raw_fish").source)
        assertEquals("INK_SACK", SkyblockItemResolver.resolve("Ink Sacs").id)
        assertEquals("SHARD_WIKI_TIKI", SkyblockItemResolver.resolve("Wiki Tiki Shards").id)
        assertEquals("SHARD_WIKI_TIKI", SkyblockItemResolver.resolve("Wiki Tiki Shard").id)
    }

    @Test
    fun refusesAmbiguousNamesAndRetainsUnknownDisplayText() {
        val duplicate = SkyblockItemResolver.resolve("Adaptive Boots", mapOf("adaptive boots" to "ADAPTIVE_BOOTS"))
        assertEquals(Source.AMBIGUOUS, duplicate.source)
        assertEquals("", duplicate.id)
        assertEquals(listOf("ADAPTIVE_BOOTS", "STARRED_ADAPTIVE_BOOTS"), duplicate.candidates)
        assertEquals(Source.AMBIGUOUS, SkyblockItemResolver.resolve("Apple").source)
        assertEquals("APPLE", SkyblockItemResolver.canonicalizeId("APPLE"))
        val observedConflict = SkyblockItemResolver.resolve("Raw Cod", mapOf("raw cod" to "CLAY_BALL"))
        assertEquals(Source.AMBIGUOUS, observedConflict.source)
        val unknown = SkyblockItemResolver.resolve("§dUnlisted Capture Item")
        assertEquals("§dUnlisted Capture Item", unknown.original)
        assertEquals("unlisted capture item", unknown.normalized)
        assertEquals("", unknown.id)
        assertEquals(Source.UNKNOWN, unknown.source)
    }

    @Test
    fun usesInventoryIdsIndependentlyOfMarketPrices() {
        val rawCod = SkyblockItemResolver.resolve("Raw Cod", mapOf("raw cod" to "RAW_FISH"))
        assertEquals(Source.INVENTORY, rawCod.source)
        assertEquals("RAW_FISH", rawCod.id)
        assertEquals(0.0, PriceCatalog.EMPTY.getPrice(rawCod.id))
        val market = PriceCatalog(mapOf("RAW_FISH" to 2.0), mapOf("RAW_FISH" to 4.0))
        assertEquals(4.0, market.getPrice(rawCod.id))
        assertEquals("DYNAMIC_ITEM", SkyblockItemResolver.resolve(
            "Dynamic item", mapOf("dynamic item" to "DYNAMIC_ITEM")).id)
    }

    @Test
    fun historicalAliasesAggregateWithCanonicalIdsWithoutRewritingSavedRecords(@TempDir directory: Path) {
        val path = directory.resolve("lootshare.json")
        val old = Drop("ENCHANTED_LILY_PAD", "Enchanted Lily Pad", 2, 100L, 5.0, null)
        val oldAnnouncement = Drop(null, "Titanoboa Shards", 3, 100L, null, null,
            LootshareCorrelation.Confidence.VERIFIED, LootshareCorrelation.Kind.ANNOUNCED)
        LootshareHistory.save(path, listOf(old, oldAnnouncement))
        val stats = LootshareStats(LootshareHistory.load(path).drops)
        stats.record(Drop("ENCHANTED_WATER_LILY", "Enchanted Lily Pad", 1, 200L, null, null))
        stats.record(Drop.announced(LootshareNotices.Item("Titanoboa Shard", 2), 200L))
        assertEquals(3L, stats.items(true).single().quantity())
        assertEquals(10.0, stats.items(true).single().value())
        assertEquals(mapOf("Titanoboa Shard" to 5L), stats.announced(true))
        assertEquals(listOf(old, oldAnnouncement), stats.history().take(2))
        assertEquals(listOf(old, oldAnnouncement), LootshareHistory.load(path).drops)
    }
}
