package me.obbyaddons.client.features.general.lootshare;

import me.obbyaddons.ObbyAddons;
import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider;
import me.obbyaddons.lootshare.LootshareCorrelation.Decision;
import me.obbyaddons.feature.Feature;
import me.obbyaddons.lootshare.LootshareHistory;
import me.obbyaddons.lootshare.LootshareStats;
import me.obbyaddons.items.SkyblockItemResolver;
import me.obbyaddons.lootshare.LootshareNotices;
import me.obbyaddons.lootshare.LootshareStats.Drop;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;


import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class LootshareTracker extends Feature {

    private static final Path HISTORY = FabricLoader.getInstance().getConfigDir().resolve("obbyaddons-lootshare.json");
    private static final ExecutorService historyWriter = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "ObbyAddons Lootshare History");
        thread.setDaemon(true);
        return thread;
    });
    private static LootshareStats stats;
    private static boolean historyReadable = true;
    private static boolean dirty;
    private static Future<Boolean> pendingSave;
    private static long lastSave;

    public LootshareTracker() {
        super("Lootshare Tracker", ObbyConfig.get().lootshareEnabled);
    }

    @Override
    protected void onEnable() {
        ObbyConfig.get().lootshareEnabled = true;
        ObbyConfig.save();
    }

    @Override
    protected void onDisable() {
        ObbyConfig.get().lootshareEnabled = false;
        LootshareDetection.reset();
        ObbyConfig.save();
    }

    public static void init() {
        try {
            LootshareHistory.Loaded history = LootshareHistory.load(HISTORY);
            stats = new LootshareStats(history.drops());
            historyReadable = history.complete();
            if (!historyReadable) {
                ObbyAddons.LOGGER.warn("Lootshare history contains malformed entries. Its file will be preserved.");
            }
        } catch (IOException | RuntimeException e) {
            stats = new LootshareStats(List.of());
            historyReadable = false;
            ObbyAddons.LOGGER.warn("Could not load Lootshare history", e);
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> flush(false));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            flush(true);
            historyWriter.close();
        });
        LootshareHud.init(stats);
    }

    public static void resetSession() {
        LootshareDetection.reset();
        stats.resetSession();
        LootshareHud.invalidate();
    }

    static void recordAnnouncement(LootshareNotices.Item notice, long timestamp) {
        if (ObbyConfig.get().lootshareEnabled) {
            stats.record(Drop.announced(notice, timestamp));
            dirty = true;
            LootshareHud.invalidate();
        }
    }

    static void record(List<Decision> decisions) {
        ObbyConfig config = ObbyConfig.get();
        if (!config.lootshareEnabled) {
            return;
        }
        for (Decision decision : decisions) {
            var reward = decision.reward();
            if (!LootshareStats.tracksInventoryDecision(decision, config.lootshareExperimental)) {
                continue;
            }
            String id = SkyblockItemResolver.canonicalizeId(reward.itemId());
            double value = PriceProvider.getPrice(id);
            stats.record(new Drop(id, reward.name(), reward.quantity(), reward.timestamp(),
                    Double.isFinite(value) && value > 0 ? value : null, reward.color(),
                    decision.confidence(), reward.kind()));
            dirty = true;
            LootshareHud.invalidate();
        }
    }

    private static void flush(boolean stopping) {
        if (!historyReadable) {
            return;
        }
        long now = System.nanoTime();
        if (pendingSave != null) {
            if (!pendingSave.isDone() && !stopping) {
                return;
            }
            if (pendingSave.isDone() && !pendingSave.resultNow()) {
                dirty = true;
            }
            // The shutdown snapshot is also safe to write after an in-flight snapshot fails.
            dirty |= stopping && !pendingSave.isDone();
            pendingSave = null;
        }
        if (dirty && (stopping || now - lastSave >= 2_000_000_000L)) {
            dirty = false;
            lastSave = now;
            List<Drop> snapshot = stats.history();
            pendingSave = historyWriter.submit(() -> save(snapshot));
        }
    }

    private static boolean save(List<Drop> snapshot) {
        try {
            LootshareHistory.save(HISTORY, snapshot);
            return true;
        } catch (IOException | RuntimeException e) {
            ObbyAddons.LOGGER.warn("Could not save Lootshare history", e);
            return false;
        }
    }

}
