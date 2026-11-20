package me.obbyaddons.pricing;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceCatalogTest {

    @Test
    void publicLookupMethodsMatchPriceProviderContract() {

        PriceCatalog catalog =
                new PriceCatalog(
                        Map.of(
                                "HYPERION",
                                1_000_000.4D,
                                "SPIRIT_WING",
                                2_500_000.0D
                        ),
                        Map.of(
                                "KISMET_FEATHER",
                                1_619_999.5D,
                                "ENCHANTMENT_ULTIMATE_WISDOM;5",
                                4_099_976.4D
                        )
                );

        assertTrue(
                catalog.hasPrice(
                        "hyperion"
                )
        );
        assertEquals(
                1_000_000L,
                catalog.getPriceCoins(
                        "HYPERION"
                )
        );
        assertEquals(
                "auction_house",
                catalog.getSource(
                        "HYPERION"
                )
        );

        assertEquals(
                1_619_999.5D,
                catalog.getPrice(
                        "KISMET_FEATHER"
                )
        );
        assertEquals(
                "bazaar",
                catalog.getSource(
                        "kismet_feather"
                )
        );
        assertEquals(
                4_099_976L,
                catalog.getPriceCoins(
                        "ENCHANTMENT_ULTIMATE_WISDOM_5"
                )
        );

        assertFalse(
                catalog.hasPrice(
                        "UNKNOWN_ITEM"
                )
        );
        assertEquals(
                0L,
                catalog.getPriceCoins(
                        "UNKNOWN_ITEM"
                )
        );
        assertEquals(
                0.0D,
                catalog.getPrice(
                        null
                )
        );
        assertEquals(
                "",
                catalog.getSource(
                        "UNKNOWN_ITEM"
                )
        );
        assertEquals(
                4,
                catalog.getPriceCount()
        );
    }

    @Test
    void bazaarOverridesAuctionHouseForTheSameId() {

        PriceCatalog catalog =
                new PriceCatalog(
                        Map.of(
                                "KISMET_FEATHER",
                                9_999_999.0D
                        ),
                        Map.of(
                                "KISMET_FEATHER",
                                1_600_000.0D
                        )
                );

        assertEquals(
                1_600_000.0D,
                catalog.getPrice(
                        "KISMET_FEATHER"
                )
        );
        assertEquals(
                "bazaar",
                catalog.getSource(
                        "KISMET_FEATHER"
                )
        );
        assertEquals(
                1,
                catalog.getPriceCount()
        );
    }

    @Test
    void partialUpdateKeepsTheOtherSource() {

        PriceCatalog original =
                new PriceCatalog(
                        Map.of(
                                "HYPERION",
                                100.0D
                        ),
                        Map.of(
                                "KISMET_FEATHER",
                                200.0D
                        )
                );

        PriceCatalog afterBazaarFailure =
                original.withAuctionHouse(
                        Map.of(
                                "HYPERION",
                                150.0D,
                                "SPIRIT_WING",
                                50.0D
                        )
                );

        assertEquals(
                150.0D,
                afterBazaarFailure.getPrice(
                        "HYPERION"
                )
        );
        assertEquals(
                200.0D,
                afterBazaarFailure.getPrice(
                        "KISMET_FEATHER"
                )
        );
        assertEquals(
                "bazaar",
                afterBazaarFailure.getSource(
                        "KISMET_FEATHER"
                )
        );
        assertEquals(
                "auction_house",
                afterBazaarFailure.getSource(
                        "SPIRIT_WING"
                )
        );

        PriceCatalog afterAuctionHouseFailure =
                original.withBazaar(
                        Map.of(
                                "KISMET_FEATHER",
                                250.0D
                        )
                );

        assertEquals(
                100.0D,
                afterAuctionHouseFailure.getPrice(
                        "HYPERION"
                )
        );
        assertEquals(
                250.0D,
                afterAuctionHouseFailure.getPrice(
                        "KISMET_FEATHER"
                )
        );
    }

    @Test
    void shardAliasesResolveAgainstBazaarIds() {

        PriceCatalog catalog =
                new PriceCatalog(
                        Map.of(),
                        Map.of(
                                "SHARD_APEX_DRAGON",
                                435_597.0D
                        )
                );

        assertTrue(
                catalog.hasPrice(
                        "APEX_DRAGON_SHARD"
                )
        );
        assertEquals(
                435_597L,
                catalog.getPriceCoins(
                        "apex_dragon_shard"
                )
        );
        assertEquals(
                "bazaar",
                catalog.getSource(
                        "APEX_DRAGON_SHARD"
                )
        );
    }
}
