package me.obbyaddons.lootshare;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LootshareStats {

    public record Drop(String itemId, String name, int quantity, long timestamp, Double unitValue, Integer color) {
        public boolean valid() {
            return itemId != null && !itemId.isBlank() && name != null && !name.isBlank()
                    && quantity > 0 && timestamp > 0
                    && (unitValue == null || Double.isFinite(unitValue) && unitValue > 0);
        }
    }

    public record Item(String name, long quantity, long pricedQuantity, double value, Integer color) {
    }

    private final List<Drop> lifetime = new ArrayList<>();
    private final Map<String, Item> lifetimeItems = new HashMap<>();
    private final Map<String, Item> sessionItems = new HashMap<>();
    private long sessionStart;

    public LootshareStats(List<Drop> saved) {
        for (Drop drop : saved) {
            if (drop != null && drop.valid()) {
                lifetime.add(drop);
                add(lifetimeItems, drop);
            }
        }
    }

    public void record(Drop drop) {
        if (!drop.valid()) {
            throw new IllegalArgumentException("Invalid Lootshare drop");
        }
        if (sessionStart == 0) {
            sessionStart = drop.timestamp();
        }
        lifetime.add(drop);
        add(lifetimeItems, drop);
        add(sessionItems, drop);
    }

    public void resetSession() {
        sessionItems.clear();
        sessionStart = 0;
    }

    public List<Drop> history() {
        return List.copyOf(lifetime);
    }

    public List<Item> items(boolean showLifetime) {
        return List.copyOf((showLifetime ? lifetimeItems : sessionItems).values());
    }

    public long sessionStart() {
        return sessionStart;
    }

    private static void add(Map<String, Item> items, Drop drop) {
        long priced = drop.unitValue() == null ? 0 : drop.quantity();
        double value = priced == 0 ? 0 : priced * drop.unitValue();
        items.merge(drop.itemId(), new Item(drop.name(), drop.quantity(), priced, value, drop.color()),
                (old, update) -> new Item(update.name(), old.quantity() + update.quantity(),
                        old.pricedQuantity() + update.pricedQuantity(), old.value() + update.value(), update.color()));
    }
}
