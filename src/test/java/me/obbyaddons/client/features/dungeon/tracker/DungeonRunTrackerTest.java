package me.obbyaddons.client.features.dungeon.tracker;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DungeonRunTrackerTest {
    @Test
    @SuppressWarnings("unchecked")
    void timingsRefreshWhenRunsAreAppended() throws Exception {
        var field = DungeonRunTracker.class.getDeclaredField("sessionRuns");
        field.setAccessible(true);
        var runs = (List<DungeonRunRecord>) field.get(null);
        var original = List.copyOf(runs);
        try {
            runs.clear();
            assertEquals(0, DungeonRunStats.getAverageTimeMs());
            runs.add(new DungeonRunRecord("F6", 100_000, 1));
            runs.add(new DungeonRunRecord("F6", 0, 2));
            assertEquals(100_000, DungeonRunStats.getBestTimeMs());
            assertEquals(100_000, DungeonRunStats.getAverageTimeMs());
            assertEquals(0, DungeonRunStats.getLastTimeMs());
            runs.add(new DungeonRunRecord("M7", 80_000, 3));
            assertEquals(80_000, DungeonRunStats.getBestTimeMs());
            assertEquals(90_000, DungeonRunStats.getAverageTimeMs());
        } finally {
            runs.clear();
            runs.addAll(original);
            DungeonRunStats.getAverageTimeMs();
        }
    }

    @Test
    void distinguishesFallbackFloorFromActualRunEntry() throws Exception {
        var onMessage = DungeonRunTracker.class.getDeclaredMethod("onMessage", Component.class);
        onMessage.setAccessible(true);
        var active = DungeonRunTracker.class.getDeclaredField("active");
        var floor = DungeonRunTracker.class.getDeclaredField("currentFloor");
        active.setAccessible(true);
        floor.setAccessible(true);
        var receiver = java.lang.reflect.Modifier.isStatic(onMessage.getModifiers())
                ? null : DungeonRunTracker.class.getField("INSTANCE").get(null);
        boolean oldEnabled = DungeonRunTrackerSettings.enabled;
        try {
            DungeonRunTrackerSettings.enabled = false;
            onMessage.invoke(receiver, Component.literal("The Catacombs (F6)"));
            assertEquals("F6", DungeonRunTracker.getCurrentFloor());
            assertFalse(DungeonRunTracker.isActive());
            onMessage.invoke(receiver, Component.literal("Defeated Sadan in 5m 14s"));
            assertEquals(0, DungeonRunTracker.getSessionRuns());

            onMessage.invoke(receiver, Component.literal("[MVP++] Player entered MM The Catacombs, Floor VII!"));
            assertEquals("M7", DungeonRunTracker.getCurrentFloor());
            assertTrue(DungeonRunTracker.isActive());
        } finally {
            DungeonRunTrackerSettings.enabled = oldEnabled;
            active.setBoolean(null, false);
            floor.set(null, "");
        }
    }
}
