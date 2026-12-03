package me.obbyaddons.client.config;

import com.google.gson.Gson;
import me.obbyaddons.lootshare.LootshareHudLayout;
import me.obbyaddons.lootshare.LootshareHudSummary;
import me.obbyaddons.lootshare.LootshareStats;
import me.obbyaddons.lootshare.LootshareStats.Drop;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LootshareHudConfigTest {

    private final Gson gson = new Gson();

    @Test
    void switchingDisplayScopeUsesSeparateQuantitiesAndValuesWithoutMutatingHistory() {
        var config = gson.fromJson("{}", ObbyConfig.class);
        var stats = new LootshareStats(List.of(new Drop("BOX", "Box of Junk", 4, 100, 50.0, null)));
        stats.record(new Drop("BOX", "Box of Junk", 2, 200, 100.0, null));
        var history = stats.history();

        assertFalse(config.lootshareLifetime);
        var session = LootshareHudSummary.from(stats.items(config.lootshareLifetime, true));
        config.lootshareLifetime = true;
        var lifetime = LootshareHudSummary.from(stats.items(config.lootshareLifetime, true));
        assertEquals(2, session.totalQuantity());
        assertEquals(200, session.totalValue());
        assertEquals(6, lifetime.totalQuantity());
        assertEquals(400, lifetime.totalValue());
        assertEquals(history, stats.history());
        assertTrue(gson.fromJson(gson.toJson(config), ObbyConfig.class).lootshareLifetime);
    }

    @Test
    void legacyFlatPositionScaleAndVisibilitySurviveConfigRoundTrip() {
        var config = gson.fromJson("""
                {"lootshareX":31,"lootshareY":57,"lootshareScale":1.7,"lootshareHudEnabled":false,
                 "lootshareLifetime":true,"lootshareDebug":true}
                """, ObbyConfig.class);
        var restored = gson.fromJson(gson.toJson(config), ObbyConfig.class);
        assertEquals(31, restored.lootshareX);
        assertEquals(57, restored.lootshareY);
        assertEquals(1.7f, restored.lootshareScale);
        assertFalse(restored.lootshareHudEnabled);
        assertTrue(restored.lootshareLifetime);
        assertTrue(restored.lootshareDebug);
    }

    @Test
    void olderConfigsWithoutLootshareLayoutUseExistingDefaults() {
        var config = gson.fromJson("{\"lootshareExperimental\":true}", ObbyConfig.class);
        assertEquals(LootshareHudLayout.DEFAULT_X, config.lootshareX);
        assertEquals(LootshareHudLayout.DEFAULT_Y, config.lootshareY);
        assertEquals(1f, config.lootshareScale);
        assertFalse(config.lootshareLifetime);
        assertTrue(config.lootshareHudEnabled);
        assertTrue(config.lootshareExperimental);
    }

    @Test
    void offscreenOrOversizedLayoutFitsAcrossGuiResolutions() {
        var config = gson.fromJson("""
                {"lootshareX":9000,"lootshareY":-30,"lootshareScale":3.0}
                """, ObbyConfig.class);
        for (int width : List.of(320, 480, 1920)) {
            int height = width * 9 / 16;
            var bounds = LootshareHudLayout.fit(config.lootshareX, config.lootshareY, config.lootshareScale,
                    width, height, 9);
            assertTrue(bounds.x() >= 0 && bounds.x() + bounds.width() <= width);
            assertTrue(bounds.y() >= 0 && bounds.y() + bounds.height() <= height);
            assertTrue(bounds.onResizeHandle(bounds.x() + bounds.width() - 2, bounds.y() + bounds.height() - 2));
        }
        assertEquals(9000, config.lootshareX);
        assertEquals(3.0f, config.lootshareScale);
        assertEquals(1.0f, LootshareHudLayout.preferredScale(Float.NaN));
    }
}
