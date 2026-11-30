package me.obbyaddons.lootshare;

import java.util.HashMap;
import java.util.Map;

public final class InventoryDelta {

    private InventoryDelta() {
    }

    public static Map<String, Integer> additions(Map<String, Integer> previous, Map<String, Integer> current) {
        Map<String, Integer> additions = new HashMap<>();
        current.forEach((id, count) -> {
            int difference = count - previous.getOrDefault(id, 0);
            if (difference > 0) {
                additions.put(id, difference);
            }
        });
        return additions;
    }
}
