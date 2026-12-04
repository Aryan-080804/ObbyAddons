package me.obbyaddons.client.features.general.pearltrajectory;

import me.obbyaddons.client.config.ObbyConfig;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.*;

class PearlTrajectoryFeatureTest {
    @Test
    void readsSavedToggleAndColorWithOriginalJavaFields() {
        var config = ObbyConfig.get();
        boolean enabled = config.pearlTrajectoryEnabled;
        int color = config.pearlTrajectoryColor;
        boolean previousSetting = PearlTrajectorySettings.enabled;
        int previousColor = PearlTrajectorySettings.color;
        try {
            config.pearlTrajectoryEnabled = true;
            config.pearlTrajectoryColor = 0xFF112233;
            var feature = new PearlTrajectoryFeature();
            assertEquals("Pearl Trajectory", feature.getName());
            assertTrue(feature.isEnabled());
            assertTrue(PearlTrajectorySettings.enabled);
            assertEquals(0xFF112233, PearlTrajectorySettings.color);
        } finally {
            config.pearlTrajectoryEnabled = enabled;
            config.pearlTrajectoryColor = color;
            PearlTrajectorySettings.enabled = previousSetting;
            PearlTrajectorySettings.color = previousColor;
        }
    }

    @Test
    void disabledCallbackNeedsNoClientOrRenderContext() throws Exception {
        var method = PearlTrajectoryRenderer.class.getDeclaredMethod("render", LevelRenderContext.class);
        method.setAccessible(true);
        var receiver = Modifier.isStatic(method.getModifiers())
                ? null : PearlTrajectoryRenderer.class.getField("INSTANCE").get(null);
        boolean enabled = PearlTrajectorySettings.enabled;
        try {
            PearlTrajectorySettings.enabled = false;
            assertDoesNotThrow(() -> method.invoke(receiver, (Object) null));
        } finally {
            PearlTrajectorySettings.enabled = enabled;
        }
    }
}
