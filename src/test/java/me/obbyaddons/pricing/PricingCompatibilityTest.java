package me.obbyaddons.pricing;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PricingCompatibilityTest {
    @Test
    void preservesJavaWhitespaceAndPunctuationRules() {
        assertEquals("", PriceIds.normalize(null));
        assertEquals("", PriceIds.normalize("\u2003"));
        assertEquals("\u00a0", PriceIds.normalize("\u00a0"));
        assertEquals("SHARD_BONZO", PriceIds.normalize("\u0000bonzo_shard\u001f"));
        assertEquals("ENCHANTMENT_2_NAME_5", PriceIds.toNeuBazaarId("enchantment_2_name_5"));
        assertEquals("A-B:C", PriceIds.normalize(" a-b:c "));
        assertEquals("A-B-C", PriceIds.toNeuBazaarId(" a-b:c "));
    }

    @Test
    void keepsSourcePrecedenceAcrossAliasesAndSnapshots() {
        var input = new HashMap<>(Map.of("ENCHANTMENT_TEST_5", 25.0, "A-B", 12.0));
        var original = new PriceCatalog(input, Map.of("ENCHANTMENT_TEST;5", 9.0, "A:B", 4.0));
        input.clear();
        assertEquals(9.0, original.getPrice("enchantment_test_5"));
        assertEquals(4.0, original.getPrice("A-B"));
        assertEquals(4, original.getPriceCount());
        var changed = original.withBazaar(null);
        assertEquals(25.0, changed.getPrice("enchantment_test_5"));
        assertEquals(12.0, changed.getPrice("a:b"));
        assertEquals(2, changed.getPriceCount());
        assertEquals(PriceCatalog.SOURCE_AUCTION_HOUSE, changed.getSource("A:B"));
        assertEquals(PriceCatalog.SOURCE_BAZAAR, original.getSource("A:B"));
        assertEquals("", changed.getSource(null));
        assertEquals(0, changed.getPriceCoins("missing"));
        assertFalse(changed.hasPrice("missing"));
    }

    @Test
    void distinguishesPresentZeroAndNonfiniteValuesInManuallyBuiltCatalogs() {
        var catalog = new PriceCatalog(Map.of("ITEM", 40.0), Map.of("ITEM", -0.0, "NAN", Double.NaN));
        assertEquals(-0.0, catalog.getPrice("ITEM"));
        assertEquals(0, catalog.getPriceCoins("ITEM"));
        assertEquals(0, catalog.getPriceCoins("NAN"));
        assertTrue(catalog.hasPrice("NAN"));
        assertEquals(2, catalog.getPriceCount());
    }

    @Test
    void preservesParserRecoveryOrderingAndErrors() throws IOException {
        var parsed = PriceCatalogParser.parseEliteLowestBin("""
                {" item ":3, "bad":"12", "ITEM":4, "huge":1e400, "GOOD":2}
                """);
        assertEquals(List.of("ITEM", "GOOD"), List.copyOf(parsed.keySet()));
        assertEquals(4.0, parsed.get("ITEM"));
        assertEquals("Elite SkyBlock lowest BIN response was empty.",
                assertThrows(IOException.class, () -> PriceCatalogParser.parseEliteLowestBin((String) null)).getMessage());
        assertEquals("Elite SkyBlock lowest BIN JSON was missing.",
                assertThrows(IOException.class, () -> PriceCatalogParser.parseEliteLowestBin((JsonObject) null)).getMessage());
        assertNotNull(assertThrows(IOException.class, () -> PriceCatalogParser.parseEliteLowestBin("{")).getCause());
        assertNull(assertThrows(IOException.class, () -> PriceCatalogParser.parseEliteLowestBin("[]")).getCause());
        assertEquals("Hypixel Bazaar response success=false.",
                assertThrows(IOException.class, () -> PriceCatalogParser.parseHypixelBazaar(
                        "{\"success\":\"true\",\"products\":{}}")).getMessage());
    }
}
