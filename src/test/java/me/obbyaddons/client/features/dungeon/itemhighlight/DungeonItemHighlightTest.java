package me.obbyaddons.client.features.dungeon.itemhighlight;

import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.dungeon.shared.DungeonBossTracker;
import me.obbyaddons.client.features.dungeon.shared.DungeonLocationTracker;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DungeonItemHighlightTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void rechecksTheLiveItemNameAndMatchesOnlyTheExistingNames() {
        var highlight = DungeonItemHighlight.INSTANCE;
        var stack = new ItemStack(Holder.direct(Items.PAPER, DataComponentMap.EMPTY));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(" Revive Stone "));
        assertTrue(highlight.matchesStack(stack));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("revive stone"));
        assertFalse(highlight.matchesStack(stack));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Healing VIII Splash Potion"));
        assertTrue(highlight.matchesStack(stack));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Healing VII Splash Potion"));
        assertFalse(highlight.matchesStack(stack));
    }

    @Test
    void retainsColorAndVisibilityBoundaries() {
        var highlight = DungeonItemHighlight.INSTANCE;
        assertEquals(0xFFFFAA00, highlight.colorForDistance(3.5, 5));
        assertEquals(0xFF55FF55, highlight.colorForDistance(3.5, 6));
        assertEquals(0xFFFF5555, highlight.colorForDistance(Math.nextUp(3.5), 6));
        assertEquals(0xFFFF5555, highlight.colorForDistance(20.0, 1));
        assertEquals(0, highlight.colorForDistance(Math.nextUp(20.0), 1));
    }

    @Test
    void onlyEnablesRenderingInDungeonOutsideBossPhase() throws Exception {
        var skyblock = DungeonLocationTracker.class.getDeclaredField("inSkyblock");
        var dungeon = DungeonLocationTracker.class.getDeclaredField("inDungeon");
        var boss = DungeonBossTracker.class.getDeclaredField("inBoss");
        skyblock.setAccessible(true);
        dungeon.setAccessible(true);
        boss.setAccessible(true);
        boolean oldSkyblock = skyblock.getBoolean(null);
        boolean oldDungeon = dungeon.getBoolean(null);
        boolean oldBoss = boss.getBoolean(null);
        boolean oldEnabled = DungeonItemHighlightSettings.enabled;
        boolean savedEnabled = ObbyConfig.get().dungeonItemHighlightEnabled;
        try {
            var highlight = DungeonItemHighlight.INSTANCE;
            ObbyConfig.get().dungeonItemHighlightEnabled = false;
            assertFalse(new DungeonItemHighlightFeature().isEnabled());
            skyblock.setBoolean(null, true);
            dungeon.setBoolean(null, true);
            boss.setBoolean(null, false);
            assertFalse(highlight.inHighlightContext());

            ObbyConfig.get().dungeonItemHighlightEnabled = true;
            assertTrue(new DungeonItemHighlightFeature().isEnabled());
            assertTrue(highlight.inHighlightContext());
            boss.setBoolean(null, true);
            assertFalse(highlight.inHighlightContext());
            dungeon.setBoolean(null, false);
            boss.setBoolean(null, false);
            assertFalse(highlight.inHighlightContext());
        } finally {
            skyblock.setBoolean(null, oldSkyblock);
            dungeon.setBoolean(null, oldDungeon);
            boss.setBoolean(null, oldBoss);
            DungeonItemHighlightSettings.enabled = oldEnabled;
            ObbyConfig.get().dungeonItemHighlightEnabled = savedEnabled;
        }
    }
}
