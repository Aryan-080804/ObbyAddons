package me.obbyaddons.lootshare;

import me.obbyaddons.lootshare.LootshareCorrelation.Confidence;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;

import java.util.List;
import java.util.Map;

/** JVM facade retaining the binary names and canonical constructors of the history records. */
public final class LootshareStats {
    public record Drop(String itemId, String name, int quantity, long timestamp, Double unitValue, Integer color,
                       Confidence confidence, Kind destination, String variant) {
        public Drop {
            // Gson uses the canonical constructor when loading legacy records.
            if (confidence == null) confidence = Confidence.VERIFIED;
            if (destination == null) destination = Kind.INVENTORY;
        }

        public Drop(String itemId, String name, int quantity, long timestamp, Double unitValue, Integer color,
                    Confidence confidence, Kind destination) {
            this(itemId, name, quantity, timestamp, unitValue, color, confidence, destination, null);
        }

        public Drop(String itemId, String name, int quantity, long timestamp, Double unitValue, Integer color) {
            this(itemId, name, quantity, timestamp, unitValue, color, Confidence.VERIFIED, Kind.INVENTORY);
        }

        public static Drop announced(LootshareNotices.Item notice, long timestamp) {
            return LootshareStatsState.announcedDrop(notice, timestamp);
        }

        public boolean valid() {
            return LootshareStatsState.validDrop(this);
        }
    }

    public record Item(String name, long quantity, long pricedQuantity, double value, Integer color,
                       long inferredQuantity, long sackQuantity, double inferredValue) {
        public Item(String name, long quantity, long pricedQuantity, double value, Integer color) {
            this(name, quantity, pricedQuantity, value, color, 0, 0, 0);
        }
    }

    private final LootshareStatsState state;

    public LootshareStats(List<Drop> saved) {
        state = new LootshareStatsState(saved);
    }

    public static boolean tracksInventoryDecision(LootshareCorrelation.Decision decision, boolean experimental) {
        return LootshareStatsState.tracksInventoryDecision(decision, experimental);
    }

    public void record(Drop drop) { state.record(drop); }
    public void resetSession() { state.resetSession(); }
    public Map<String, Long> announced(boolean lifetime) { return state.announced(lifetime); }
    public List<Drop> history() { return state.history(); }
    public List<Item> items(boolean showLifetime, boolean verifiedOnly) { return state.items(showLifetime, verifiedOnly); }
    public List<Item> items(boolean showLifetime) { return state.items(showLifetime, false); }
    public long sessionStart() { return state.sessionStart(false); }
    public long sessionStart(boolean verifiedOnly) { return state.sessionStart(verifiedOnly); }
}
