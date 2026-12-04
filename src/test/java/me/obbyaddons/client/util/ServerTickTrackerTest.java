package me.obbyaddons.client.util;

import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ServerTickTrackerTest {
    @Test
    void dispatchesRegisteredAndDuplicateCallbacksInOrder() throws Exception {
        var listeners = listeners();
        var original = new ArrayList<>(listeners);
        try {
            listeners.clear();
            assertDoesNotThrow(ServerTickTracker::fireServerTick);
            var calls = new ArrayList<Integer>();
            Runnable repeated = () -> calls.add(1);
            ServerTickTracker.register(repeated);
            ServerTickTracker.register(() -> calls.add(2));
            ServerTickTracker.register(repeated);
            ServerTickTracker.fireServerTick();
            ServerTickTracker.fireServerTick();
            assertEquals(List.of(1, 2, 1, 1, 2, 1), calls);
        } finally {
            listeners.clear();
            listeners.addAll(original);
        }
    }

    @Test
    void registrationDuringDispatchRetainsFailFastBehavior() throws Exception {
        var listeners = listeners();
        var original = new ArrayList<>(listeners);
        try {
            listeners.clear();
            ServerTickTracker.register(() -> ServerTickTracker.register(() -> {}));
            assertThrows(ConcurrentModificationException.class, ServerTickTracker::fireServerTick);
        } finally {
            listeners.clear();
            listeners.addAll(original);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Runnable> listeners() throws Exception {
        var field = ServerTickTracker.class.getDeclaredField("LISTENERS");
        field.setAccessible(true);
        return (List<Runnable>) field.get(null);
    }
}
