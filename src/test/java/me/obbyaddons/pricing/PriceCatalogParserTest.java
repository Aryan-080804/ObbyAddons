package me.obbyaddons.pricing;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PriceCatalogParserTest {

    @Test
    void parseEliteLowestBinKeepsPositiveFinitePrices()
            throws IOException {

        Map<String, Double> prices =
                PriceCatalogParser.parseEliteLowestBin(
                        """
                        {
                          "HYPERION": 123456789,
                          "SPIRIT_WING": 2500000.5,
                          "BAD_ZERO": 0,
                          "BAD_NEGATIVE": -12,
                          "BAD_NESTED": { "lbin": 1 },
                          "  kismet_feather  ": 1600000
                        }
                        """
                );

        assertEquals(
                123456789.0D,
                prices.get("HYPERION")
        );
        assertEquals(
                2500000.5D,
                prices.get("SPIRIT_WING")
        );
        assertEquals(
                1600000.0D,
                prices.get("KISMET_FEATHER")
        );
        assertFalse(
                prices.containsKey("BAD_ZERO")
        );
        assertFalse(
                prices.containsKey("BAD_NEGATIVE")
        );
        assertFalse(
                prices.containsKey("BAD_NESTED")
        );
    }

    @Test
    void parseEliteLowestBinRejectsInvalidRootAndEmptyUsablePrices() {

        assertThrows(
                IOException.class,
                () -> PriceCatalogParser.parseEliteLowestBin(
                        "[1, 2]"
                )
        );

        assertThrows(
                IOException.class,
                () -> PriceCatalogParser.parseEliteLowestBin(
                        "{ \"NONE\": 0, \"ALSO\": -1 }"
                )
        );
    }

    @Test
    void parseHypixelBazaarUsesMinimumBuySummaryPrice()
            throws IOException {

        Map<String, Double> prices =
                PriceCatalogParser.parseHypixelBazaar(
                        """
                        {
                          "success": true,
                          "products": {
                            "KISMET_FEATHER": {
                              "buy_summary": [
                                { "amount": 2, "pricePerUnit": 1619999.5, "orders": 1 },
                                { "amount": 8, "pricePerUnit": 1625000, "orders": 3 }
                              ]
                            },
                            "ENCHANTMENT_ULTIMATE_WISDOM_5": {
                              "buy_summary": [
                                { "pricePerUnit": 4100000 },
                                { "pricePerUnit": 4099976.4 }
                              ]
                            },
                            "LOG:1": {
                              "buy_summary": [
                                { "pricePerUnit": 12 }
                              ]
                            }
                          }
                        }
                        """
                );

        assertEquals(
                1619999.5D,
                prices.get("KISMET_FEATHER")
        );
        assertEquals(
                4099976.4D,
                prices.get("ENCHANTMENT_ULTIMATE_WISDOM_5")
        );
        assertEquals(
                4099976.4D,
                prices.get("ENCHANTMENT_ULTIMATE_WISDOM;5")
        );
        assertEquals(
                12.0D,
                prices.get("LOG:1")
        );
        assertEquals(
                12.0D,
                prices.get("LOG-1")
        );
    }

    @Test
    void parseHypixelBazaarSkipsMissingAndInvalidSummaries()
            throws IOException {

        Map<String, Double> prices =
                PriceCatalogParser.parseHypixelBazaar(
                        """
                        {
                          "success": true,
                          "products": {
                            "EMPTY": { "buy_summary": [] },
                            "MISSING": { "sell_summary": [] },
                            "BAD_NUMBERS": {
                              "buy_summary": [
                                { "pricePerUnit": 0 },
                                { "pricePerUnit": -5 },
                                { "pricePerUnit": "nope" }
                              ]
                            },
                            "GOOD": {
                              "buy_summary": [
                                { "pricePerUnit": 44 }
                              ]
                            }
                          }
                        }
                        """
                );

        assertEquals(
                1,
                prices.size()
        );
        assertEquals(
                44.0D,
                prices.get("GOOD")
        );
        assertNull(
                PriceCatalogParser.instantBuyPrice(
                        com.google.gson.JsonParser.parseString(
                                "{ \"buy_summary\": [] }"
                        ).getAsJsonObject()
                )
        );
    }

    @Test
    void parseHypixelBazaarRequiresSuccessAndProducts() {

        assertThrows(
                IOException.class,
                () -> PriceCatalogParser.parseHypixelBazaar(
                        """
                        { "success": false, "cause": "down", "products": { "A": { "buy_summary": [{ "pricePerUnit": 1 }] } } }
                        """
                )
        );

        assertThrows(
                IOException.class,
                () -> PriceCatalogParser.parseHypixelBazaar(
                        """
                        { "success": true }
                        """
                )
        );

        assertThrows(
                IOException.class,
                () -> PriceCatalogParser.parseHypixelBazaar(
                        "[]"
                )
        );
    }

    @Test
    void parseHypixelBazaarRejectsAllInvalidProducts() {

        assertThrows(
                IOException.class,
                () -> PriceCatalogParser.parseHypixelBazaar(
                        """
                        {
                          "success": true,
                          "products": {
                            "EMPTY": { "buy_summary": [] }
                          }
                        }
                        """
                )
        );
    }
}
