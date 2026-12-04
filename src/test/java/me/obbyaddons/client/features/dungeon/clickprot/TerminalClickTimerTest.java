package me.obbyaddons.client.features.dungeon.clickprot;

import me.obbyaddons.client.config.ObbyConfig;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static me.obbyaddons.client.features.dungeon.clickprot.TerminalClickTimerKt.terminalRemainingMillis;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TerminalClickTimerTest {
    @Test
    void retainsWholeMillisecondTimingAndExactExpiry() {
        assertEquals(400, terminalRemainingMillis(400, 999_999));
        assertEquals(1, terminalRemainingMillis(400, 399_999_999));
        assertEquals(0, terminalRemainingMillis(400, 400_000_000));
        assertEquals(-1, terminalRemainingMillis(400, 401_000_000));
    }

    @Test
    void disabledRenderSkipsTheTitleAndClearsScreenTracking() {
        var config = ObbyConfig.get();
        var screen = new CountingScreen();
        boolean enabled = config.terminalClickTimerEnabled;
        TerminalClickTimer.reset();
        try {
            config.terminalClickTimerEnabled = false;
            assertEquals(0, TerminalClickTimer.INSTANCE.update(screen));
            assertEquals(0, screen.titleReads);
            config.terminalClickTimerEnabled = true;
            assertEquals(0, TerminalClickTimer.INSTANCE.update(screen));
            assertEquals(0, TerminalClickTimer.INSTANCE.update(screen));
            assertEquals(1, screen.titleReads);
            config.terminalClickTimerEnabled = false;
            assertEquals(0, TerminalClickTimer.INSTANCE.update(screen));
            config.terminalClickTimerEnabled = true;
            assertEquals(0, TerminalClickTimer.INSTANCE.update(screen));
            assertEquals(2, screen.titleReads);
        } finally {
            config.terminalClickTimerEnabled = enabled;
            TerminalClickTimer.reset();
        }
    }

    private static final class CountingScreen extends Screen {
        int titleReads;

        CountingScreen() {
            super(null, null, Component.literal("Inventory"));
        }

        @Override
        public Component getTitle() {
            titleReads++;
            return super.getTitle();
        }
    }
}
