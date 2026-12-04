package me.obbyaddons.client.features.dungeon.storm;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StormTimersTest {
    private static final String START = "[BOSS] Storm: Pathetic Maxor, just like expected.";
    private static final String END = "[BOSS] Storm: I should have known that I stood no chance.";
    private final boolean normalEnabled = StormSettings.stormTickTimer;
    private final boolean countdown = StormSettings.tickDownFrom5;
    private final boolean lastBreathEnabled = StormSettings.stormLbEnabled;
    private final int offset = StormSettings.stormLbTickOffset;

    @AfterEach
    void restore() {
        StormTickTimer.reset();
        StormSettings.stormTickTimer = normalEnabled;
        StormSettings.tickDownFrom5 = countdown;
        StormSettings.stormLbEnabled = lastBreathEnabled;
        StormSettings.stormLbTickOffset = offset;
    }

    @Test
    void followsServerTicksAndResetsOnPhaseRestartOrLossOfWorld() {
        StormTickTimer.reset();
        advanceTo(0);
        StormTickTimer.INSTANCE.advanceStormTick(true);
        assertEquals(0, StormTickTimer.getTicks());
        StormTickTimer.INSTANCE.onMessage(START + "!");
        assertFalse(StormTickTimer.isStormActive());
        StormTickTimer.INSTANCE.onMessage(START);
        advanceTo(25);
        assertEquals(1.25, StormTickTimer.getSeconds());
        StormTickTimer.INSTANCE.onMessage(END);
        assertFalse(StormTickTimer.isStormActive());
        StormTickTimer.INSTANCE.advanceStormTick(true);
        assertEquals(25, StormTickTimer.getTicks());
        StormTickTimer.INSTANCE.onMessage(START);
        assertEquals(0, StormTickTimer.getTicks());
        StormTickTimer.INSTANCE.advanceStormTick(true);
        StormTickTimer.INSTANCE.advanceStormTick(false);
        assertFalse(StormTickTimer.isStormActive());
        assertEquals(0, StormTickTimer.getTicks());
    }

    @Test
    void crushCountdownIncludesBothBoundariesAndReusesTheLabel() {
        StormSettings.stormTickTimer = true;
        StormSettings.tickDownFrom5 = true;
        StormTickTimer.INSTANCE.onMessage(START);
        advanceTo(479);
        assertNull(StormTickTimer.INSTANCE.normalLabel());
        advanceTo(480);
        var label = StormTickTimer.INSTANCE.normalLabel();
        assertEquals("5.00", label.getString());
        assertSame(label, StormTickTimer.INSTANCE.normalLabel());
        advanceTo(580);
        assertEquals("0.00", StormTickTimer.INSTANCE.normalLabel().getString());
        advanceTo(581);
        assertNull(StormTickTimer.INSTANCE.normalLabel());
        StormSettings.tickDownFrom5 = false;
        assertEquals("29.05", StormTickTimer.INSTANCE.normalLabel().getString());
    }

    @Test
    void lastBreathUsesTheExistingOffsetAndUpdatesWithTheNormalHudDisabled() {
        StormSettings.stormTickTimer = false;
        StormSettings.stormLbEnabled = true;
        StormSettings.stormLbTickOffset = 5;
        StormTickTimer.INSTANCE.onMessage(START);
        advanceTo(544);
        assertNull(StormLastBreathTimer.INSTANCE.currentLabel());
        advanceTo(545);
        assertEquals("5.00", StormLastBreathTimer.INSTANCE.currentLabel().getString());
        assertNull(StormTickTimer.INSTANCE.normalLabel());
        advanceTo(644);
        assertEquals("0.05", StormLastBreathTimer.INSTANCE.currentLabel().getString());
        advanceTo(645);
        assertEquals("SHOOT BOW", StormLastBreathTimer.INSTANCE.currentLabel().getString());
        advanceTo(654);
        assertEquals("SHOOT BOW", StormLastBreathTimer.INSTANCE.currentLabel().getString());
        advanceTo(655);
        assertNull(StormLastBreathTimer.INSTANCE.currentLabel());
        StormSettings.stormLbEnabled = false;
        StormTickTimer.INSTANCE.onMessage(START);
        advanceTo(645);
        assertNull(StormLastBreathTimer.INSTANCE.currentLabel());
    }

    private static void advanceTo(int tick) {
        for (int current = StormTickTimer.getTicks(); current < tick; current++) {
            StormTickTimer.INSTANCE.advanceStormTick(true);
        }
    }
}
