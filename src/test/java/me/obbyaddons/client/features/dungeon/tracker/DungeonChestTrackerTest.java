package me.obbyaddons.client.features.dungeon.tracker;

import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DungeonChestTrackerTest {
    @Test
    void retainsChestTierPriorityAndPriceParsing() throws Exception {
        assertEquals("Bedrock Chest", call("detectChestTitleFromText", "Gold Chest / Bedrock Chest"));
        assertEquals(2_500_000L, call("parseCoinsFromLine", "Cost: 2.5M coins"));
        assertEquals(1_234L, call("parseCoinsFromLine", "Cost: 1,234 coins"));
        assertEquals(0L, call("parseCoinsFromLine", "Free"));
        assertEquals("SHARD_BONZO", call("getFallbackItemId", "Bonzo Shard x2"));
    }

    private Object call(String name, String input) throws Exception {
        var method = DungeonChestTracker.class.getDeclaredMethod(name, String.class);
        method.setAccessible(true);
        var receiver = Modifier.isStatic(method.getModifiers())
                ? null : DungeonChestTracker.class.getField("INSTANCE").get(null);
        return method.invoke(receiver, input);
    }
}
