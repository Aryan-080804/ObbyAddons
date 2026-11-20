package me.obbyaddons.pricing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriceIdsTest {

    @Test
    void normalizeUppercasesAndAppliesShardAliases() {

        assertEquals(
                "",
                PriceIds.normalize(
                        null
                )
        );
        assertEquals(
                "",
                PriceIds.normalize(
                        "   "
                )
        );
        assertEquals(
                "HYPERION",
                PriceIds.normalize(
                        " hyperion "
                )
        );
        assertEquals(
                "SHARD_APEX_DRAGON",
                PriceIds.normalize(
                        "APEX_DRAGON_SHARD"
                )
        );
        assertEquals(
                "SHARD_POWER_DRAGON",
                PriceIds.normalize(
                        "power_dragon_shard"
                )
        );
        assertEquals(
                "SHARD_BONZO",
                PriceIds.normalize(
                        "BONZO_SHARD"
                )
        );
        assertEquals(
                "SHARD_SCARF",
                PriceIds.normalize(
                        "SCARF_SHARD"
                )
        );
        assertEquals(
                "SHARD_THORN",
                PriceIds.normalize(
                        "THORN_SHARD"
                )
        );
        assertEquals(
                "SHARD_APEX_DRAGON",
                PriceIds.normalize(
                        "SHARD_APEX_DRAGON"
                )
        );
    }

    @Test
    void toNeuBazaarIdConvertsEnchantmentsAndColons() {

        assertEquals(
                "ENCHANTMENT_ULTIMATE_WISDOM;5",
                PriceIds.toNeuBazaarId(
                        "ENCHANTMENT_ULTIMATE_WISDOM_5"
                )
        );
        assertEquals(
                "ENCHANTMENT_PROTECTION;7",
                PriceIds.toNeuBazaarId(
                        "enchantment_protection_7"
                )
        );
        assertEquals(
                "LOG-1",
                PriceIds.toNeuBazaarId(
                        "LOG:1"
                )
        );
        assertEquals(
                "KISMET_FEATHER",
                PriceIds.toNeuBazaarId(
                        "KISMET_FEATHER"
                )
        );
        assertEquals(
                "",
                PriceIds.toNeuBazaarId(
                        " "
                )
        );
    }
}
