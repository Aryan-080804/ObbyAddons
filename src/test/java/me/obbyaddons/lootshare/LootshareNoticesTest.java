package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareNotices.Item;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LootshareNoticesTest {

    @Test
    void recognizesGenericAndNamedServerNotices() {
        assertEquals(new Item("", 0), LootshareNotices.lootshare("LOOT SHARE You received loot for assisting Other!"));
        assertEquals(new Item("Mossybit Shards", 2),
                LootshareNotices.lootshare("LOOT SHARE You received 2 Mossybit Shards for assisting Other!"));
        assertEquals(new Item("Parakeet Shard", 2),
                LootshareNotices.lootshare("LOOT SHARE! You received 2x Parakeet Shard from Other catching a Parakeet!"));
        assertNull(LootshareNotices.lootshare("Other: LOOT SHARE You received loot for assisting Other!"));
    }

    @Test
    void extractsRareDropAndSackAmounts() {
        assertEquals(new Item("Relic", 1), LootshareNotices.rare("RARE DROP! Relic (+208% Magic Find)"));
        assertEquals(new Item("Foul Flesh", 2), LootshareNotices.rare("RARE DROP! (2x Foul Flesh) (+20% Magic Find)"));
        assertNull(LootshareNotices.rare("RARE DROP! You dug out a Griffin Feather!"));
        assertEquals(new Item("Fishet Shard", 1000), LootshareNotices.sack("+1,000 Fishet Shard (Fishing Sack)"));
        assertEquals(new Item("Fish Bait", -4), LootshareNotices.sack("-4 Fish Bait (Bait Sack)"));
    }
}
