package me.obbyaddons.client.features.general.lootshare;

import me.obbyaddons.ObbyAddons;
import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunStats;
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider;
import me.obbyaddons.client.util.SkyblockItemUtils;
import me.obbyaddons.feature.Feature;
import me.obbyaddons.lootshare.LootshareHistory;
import me.obbyaddons.lootshare.LootshareStats;
import me.obbyaddons.lootshare.LootshareStats.Drop;
import me.obbyaddons.lootshare.LootshareStats.Item;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LootshareTracker extends Feature {

    private record Line(Component text, Integer color) {
    }

    private static final Path HISTORY = FabricLoader.getInstance().getConfigDir().resolve("obbyaddons-lootshare.json");
    private static final ExecutorService historyWriter = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "ObbyAddons Lootshare History");
        thread.setDaemon(true);
        return thread;
    });
    private static LootshareStats stats;
    private static List<Line> lines = List.of();
    private static long renderedSecond = -1;
    private static boolean historyReadable = true;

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
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> historyWriter.close());
        HudElementRegistry.addLast(ObbyAddons.id("lootshare_tracker"), (graphics, delta) -> {
            Minecraft client = Minecraft.getInstance();
            ObbyConfig config = ObbyConfig.get();
            if (!config.lootshareEnabled || !config.lootshareHudEnabled || client.player == null) {
                return;
            }
            long now = System.currentTimeMillis();
            if (now / 1000 != renderedSecond) {
                renderedSecond = now / 1000;
                lines = buildLines(config, now);
            }
            int y = 0;
            graphics.pose().pushMatrix();
            graphics.pose().translate(config.lootshareX, config.lootshareY);
            graphics.pose().scale(config.lootshareScale, config.lootshareScale);
            for (Line line : lines) {
                graphics.text(client.font, line.text(), 0, y,
                        line.color() == null ? config.lootshareColor : line.color() | 0xFF000000, true);
                y += client.font.lineHeight + 1;
            }
            graphics.pose().popMatrix();
        });
    }

    public static void resetSession() {
        stats.resetSession();
        renderedSecond = -1;
    }

    // Only call with a server-verified Lootshare addition to main inventory.
    // The current diagnostic has no verified source-to-inventory link.
    static void recordConfirmed(ItemStack stack, int quantity, long timestamp) {
        if (!ObbyConfig.get().lootshareEnabled) {
            return;
        }
        String id = SkyblockItemUtils.getSkyblockId(stack);
        if (id.isEmpty() || quantity <= 0) {
            return;
        }
        double value = PriceProvider.getPrice(id);
        var name = stack.getHoverName();
        var color = name.getStyle().getColor();
        stats.record(new Drop(id, name.getString(), quantity, timestamp,
                Double.isFinite(value) && value > 0 ? value : null,
                color == null ? null : color.getValue()));
        renderedSecond = -1;
        if (historyReadable) {
            List<Drop> snapshot = stats.history();
            historyWriter.execute(() -> save(snapshot));
        }
    }

    private static void save(List<Drop> snapshot) {
        try {
            LootshareHistory.save(HISTORY, snapshot);
        } catch (IOException | RuntimeException e) {
            ObbyAddons.LOGGER.warn("Could not save Lootshare history", e);
        }
    }

    private static List<Line> buildLines(ObbyConfig config, long now) {
        List<Line> result = new ArrayList<>();
        result.add(line("Lootshare Tracker · " + (config.lootshareLifetime ? "Lifetime" : "Session")));
        List<Item> items = stats.items(config.lootshareLifetime);
        if (items.isEmpty()) {
            result.add(line("No confirmed drops"));
            return result;
        }
        items.stream().sorted(Comparator.comparingDouble(Item::value).reversed().thenComparing(Item::name))
                .limit(8).forEach(item -> {
                    String text = item.name() + " x" + item.quantity();
                    if (config.lootshareShowValues) {
                        text += item.pricedQuantity() == 0 ? " · Unpriced" : " · " + coins(item.value())
                                + (item.pricedQuantity() < item.quantity() ? " (partial)" : "");
                    }
                    result.add(new Line(Component.literal(text), item.color()));
                });
        if (items.size() > 8) {
            result.add(line("+" + (items.size() - 8) + " more item types"));
        }
        long quantity = items.stream().mapToLong(Item::quantity).sum();
        long priced = items.stream().mapToLong(Item::pricedQuantity).sum();
        double value = items.stream().mapToDouble(Item::value).sum();
        String partial = priced < quantity ? " (partial)" : "";
        if (config.lootshareShowValues) {
            result.add(line("Estimated loot value " + (priced == 0 ? "Unavailable" : coins(value) + partial)));
        }
        if (!config.lootshareLifetime && stats.sessionStart() > 0) {
            long elapsed = Math.max(0, now - stats.sessionStart());
            if (config.lootshareShowDuration) {
                result.add(line("Session " + DungeonRunStats.formatTime(elapsed)));
            }
            if (config.lootshareShowRate && priced > 0 && elapsed >= 1000) {
                result.add(line("Value/hr " + coins(value * 3_600_000 / elapsed) + partial));
            }
        }
        return result;
    }

    private static Line line(String text) {
        return new Line(Component.literal(text), null);
    }

    private static String coins(double value) {
        return switch ((int) Math.min(3, Math.log10(Math.max(1, value)) / 3)) {
            case 3 -> String.format(Locale.ROOT, "%.1fB", value / 1e9);
            case 2 -> String.format(Locale.ROOT, "%.1fM", value / 1e6);
            case 1 -> String.format(Locale.ROOT, "%.1fK", value / 1e3);
            default -> String.format(Locale.ROOT, "%.0f", value);
        };
    }
}
