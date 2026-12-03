package me.obbyaddons.lootshare;

import me.obbyaddons.items.SkyblockItemResolver;
import me.obbyaddons.lootshare.LootshareCorrelation.Confidence;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LootshareStats {

    public record Drop(String itemId, String name, int quantity, long timestamp, Double unitValue, Integer color,
                       Confidence confidence, Kind destination) {

        public Drop {
            // Older history used the verified recording path and only supported inventory.
            if (confidence == null) {
                confidence = Confidence.VERIFIED;
            }
            if (destination == null) {
                destination = Kind.INVENTORY;
            }
        }

        public Drop(String itemId, String name, int quantity, long timestamp, Double unitValue, Integer color) {
            this(itemId, name, quantity, timestamp, unitValue, color, Confidence.VERIFIED, Kind.INVENTORY);
        }

        public static Drop announced(LootshareNotices.Item notice, long timestamp) {
            String id = SkyblockItemResolver.resolve(notice.name()).id();
            return new Drop(id.isEmpty() ? null : id, notice.name(), notice.quantity(), timestamp, null, null, Confidence.VERIFIED, Kind.ANNOUNCED);
        }

        public boolean valid() {
            if (destination == Kind.ANNOUNCED) {
                return name != null && !name.isBlank() && quantity > 0 && timestamp > 0
                        && unitValue == null && confidence == Confidence.VERIFIED;
            }
            return itemId != null && !itemId.isBlank() && name != null && !name.isBlank()
                    && quantity > 0 && timestamp > 0
                    && (unitValue == null || Double.isFinite(unitValue) && unitValue > 0)
                    && (confidence == Confidence.VERIFIED || confidence == Confidence.INFERRED)
                    && (destination == Kind.INVENTORY || destination == Kind.SACK);
        }
    }

    public record Item(String name, long quantity, long pricedQuantity, double value, Integer color,
                       long inferredQuantity, long sackQuantity, double inferredValue) {

        public Item(String name, long quantity, long pricedQuantity, double value, Integer color) {
            this(name, quantity, pricedQuantity, value, color, 0, 0, 0);
        }
    }

    private final List<Drop> lifetime = new ArrayList<>();
    private final Map<String, Item> lifetimeItems = new HashMap<>();
    private final Map<String, Item> sessionItems = new HashMap<>();
    private final Map<String, Item> lifetimeVerified = new HashMap<>();
    private final Map<String, Item> sessionVerified = new HashMap<>();
    private final Map<String, Long> lifetimeAnnounced = new HashMap<>();
    private final Map<String, Long> sessionAnnounced = new HashMap<>();
    private long sessionStart;
    private long verifiedSessionStart;

    public LootshareStats(List<Drop> saved) {
        for (Drop drop : saved) {
            if (drop != null && drop.valid()) {
                lifetime.add(drop);
                if (drop.destination() == Kind.ANNOUNCED) {
                    addAnnouncement(lifetimeAnnounced, drop);
                    continue;
                }
                add(lifetimeItems, drop);
                if (drop.confidence() == Confidence.VERIFIED) {
                    add(lifetimeVerified, drop);
                }
            }
        }
    }

    public static boolean tracksInventoryDecision(LootshareCorrelation.Decision decision, boolean experimental) {
        return decision.reward().kind() == Kind.INVENTORY
                && (decision.confidence() == Confidence.VERIFIED
                    || experimental && decision.confidence() == Confidence.INFERRED);
    }

    public void record(Drop drop) {
        if (!drop.valid()) {
            throw new IllegalArgumentException("Invalid Lootshare drop");
        }
        lifetime.add(drop);
        if (drop.destination() == Kind.ANNOUNCED) {
            addAnnouncement(lifetimeAnnounced, drop);
            addAnnouncement(sessionAnnounced, drop);
            return;
        }
        sessionStart = sessionStart == 0 ? drop.timestamp() : Math.min(sessionStart, drop.timestamp());
        add(lifetimeItems, drop);
        add(sessionItems, drop);
        if (drop.confidence() == Confidence.VERIFIED) {
            verifiedSessionStart = verifiedSessionStart == 0 ? drop.timestamp() : Math.min(verifiedSessionStart, drop.timestamp());
            add(lifetimeVerified, drop);
            add(sessionVerified, drop);
        }
    }

    public void resetSession() {
        sessionItems.clear();
        sessionVerified.clear();
        sessionAnnounced.clear();
        sessionStart = 0;
        verifiedSessionStart = 0;
    }

    public Map<String, Long> announced(boolean lifetime) {
        return Map.copyOf(lifetime ? lifetimeAnnounced : sessionAnnounced);
    }

    private static void addAnnouncement(Map<String, Long> totals, Drop drop) {
        String id = drop.itemId() == null ? SkyblockItemResolver.resolve(drop.name()).id() : drop.itemId();
        String display = id.isEmpty() ? null : SkyblockItemResolver.displayName(id);
        String name = display == null ? drop.name() : display;
        if (name.endsWith(" Shards")) {
            name = name.substring(0, name.length() - 1);
        }
        totals.merge(name, (long) drop.quantity(), Long::sum);
    }

    public List<Drop> history() {
        return List.copyOf(lifetime);
    }

    public List<Item> items(boolean showLifetime, boolean verifiedOnly) {
        if (verifiedOnly) {
            return List.copyOf((showLifetime ? lifetimeVerified : sessionVerified).values());
        }
        return items(showLifetime);
    }

    public List<Item> items(boolean showLifetime) {
        return List.copyOf((showLifetime ? lifetimeItems : sessionItems).values());
    }

    public long sessionStart() {
        return sessionStart;
    }

    public long sessionStart(boolean verifiedOnly) {
        return verifiedOnly ? verifiedSessionStart : sessionStart;
    }

    private static void add(Map<String, Item> items, Drop drop) {
        long priced = drop.unitValue() == null ? 0 : drop.quantity();
        double value = priced == 0 ? 0 : priced * drop.unitValue();
        boolean inferred = drop.confidence() == Confidence.INFERRED;
        long sackQuantity = drop.destination() == Kind.SACK ? drop.quantity() : 0;
        items.merge(SkyblockItemResolver.canonicalizeId(drop.itemId()), new Item(drop.name(), drop.quantity(), priced, value, drop.color(),
                        inferred ? drop.quantity() : 0, sackQuantity, inferred ? value : 0),
                (old, update) -> new Item(update.name(), old.quantity() + update.quantity(),
                        old.pricedQuantity() + update.pricedQuantity(), old.value() + update.value(),
                        update.color() == null ? old.color() : update.color(),
                        old.inferredQuantity() + update.inferredQuantity(), old.sackQuantity() + update.sackQuantity(),
                        old.inferredValue() + update.inferredValue()));
    }
}
