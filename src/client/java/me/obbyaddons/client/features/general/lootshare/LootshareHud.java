package me.obbyaddons.client.features.general.lootshare;

import me.obbyaddons.ObbyAddons;
import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.gui.HudEditorScreen;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunStats;
import me.obbyaddons.lootshare.LootshareHudSummary;
import me.obbyaddons.lootshare.LootshareHudLayout;
import me.obbyaddons.lootshare.LootshareStats;
import me.obbyaddons.lootshare.LootshareStats.Item;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LootshareHud {

    private record Line(Component text, Integer color) {
    }

    private record DisplayRow(Item item, String quantity, String value) {
    }

    private static final Component TITLE = Component.literal("Lootshare Tracker").withStyle(ChatFormatting.BOLD);
    private static final Component TOTAL_LABEL = Component.literal("Total Value").withStyle(ChatFormatting.BOLD);

    private static List<Line> advancedLines = List.of();
    private static final List<DisplayRow> PREVIEW_ROWS = List.of(
            previewRow("Box of Junk", 6, 720_000),
            previewRow("Titanoboa Shed", 1, 520_000),
            previewRow("Blue Ring", 4, 280_000),
            previewRow("Alligator Skin", 3, 180_000),
            previewRow("Ink Splat", 2, 95_000),
            previewRow("Bronze Bowl", 4, 62_000),
            previewRow("Enchanted Lily Pad", 24, 48_000));

    private static long renderedSecond = -1;
    private static LootshareHudSummary summary;
    private static List<DisplayRow> rows = List.of();
    private static String total;
    private static boolean lifetime;
    private static boolean verifiedOnly;

    private LootshareHud() {
    }

    static void invalidate() {
        summary = null;
        renderedSecond = -1;
    }

    static void init(LootshareStats stats) {
        HudElementRegistry.addLast(ObbyAddons.id("lootshare_tracker"), (graphics, delta) -> {
            Minecraft client = Minecraft.getInstance();
            ObbyConfig config = ObbyConfig.get();
            if (!config.lootshareEnabled || !config.lootshareHudEnabled || client.player == null || client.gui.screen() instanceof HudEditorScreen) {
                return;
            }

            graphics.pose().pushMatrix();
            if (config.lootshareAdvancedHud) {
                graphics.pose().translate(config.lootshareX, config.lootshareY);
                graphics.pose().scale(config.lootshareScale, config.lootshareScale);
                long now = System.currentTimeMillis();
                if (now / 1000 != renderedSecond) {
                    renderedSecond = now / 1000;
                    advancedLines = buildAdvancedLines(stats, config, now);
                }
                int y = 0;
                for (Line line : advancedLines) {
                    graphics.text(client.font, line.text(), 0, y,
                            line.color() == null ? config.lootshareColor : line.color() | 0xFF000000, true);
                    y += client.font.lineHeight + 1;
                }
            } else {
                if (summary == null || lifetime != config.lootshareLifetime
                        || verifiedOnly != !config.lootshareExperimental) {
                    lifetime = config.lootshareLifetime;
                    verifiedOnly = !config.lootshareExperimental;
                    summary = LootshareHudSummary.from(stats.items(lifetime, verifiedOnly));
                    rows = summary.topItems().stream().map(item -> new DisplayRow(item, "x" + item.quantity(),
                            value(item.value(), item.pricedQuantity(), item.quantity(), "Unpriced"))).toList();
                    total = summary.totalQuantity() == 0 ? "0"
                            : value(summary.totalValue(), summary.pricedQuantity(), summary.totalQuantity(), "Unavailable");
                }
                var window = client.getWindow();
                applyLayout(graphics, layout(window.getGuiScaledWidth(), window.getGuiScaledHeight(), client.font));
                renderSummary(graphics, client.font, config.lootshareColor, rows, total, lifetime);
            }
            graphics.pose().popMatrix();
        });
    }

    public static LootshareHudLayout layout(int screenWidth, int screenHeight, Font font) {
        ObbyConfig config = ObbyConfig.get();
        return LootshareHudLayout.fit(config.lootshareX, config.lootshareY, config.lootshareScale,
                screenWidth, screenHeight, font.lineHeight);
    }

    public static void renderPreview(GuiGraphicsExtractor graphics, Font font, LootshareHudLayout layout) {
        ObbyConfig config = ObbyConfig.get();
        graphics.pose().pushMatrix();
        applyLayout(graphics, layout);
        renderSummary(graphics, font, config.lootshareColor, PREVIEW_ROWS, "1.9M", config.lootshareLifetime);
        graphics.pose().popMatrix();
    }

    private static void applyLayout(GuiGraphicsExtractor graphics, LootshareHudLayout layout) {
        graphics.pose().translate(layout.x(), layout.y());
        graphics.pose().scale(layout.scale(), layout.scale());
    }

    private static DisplayRow previewRow(String name, int quantity, double value) {
        return new DisplayRow(new Item(name, quantity, quantity, value, null), "x" + quantity, coins(value));
    }

    private static void renderSummary(GuiGraphicsExtractor graphics, Font font, int color,
                                      List<DisplayRow> rows, String total, boolean lifetime) {
        int stride = font.lineHeight + 3;
        int y = stride + 3;
        int right = LootshareHudLayout.CONTENT_WIDTH;
        int quantityColumn = 164;
        graphics.text(font, TITLE, 0, 0, color, true);
        graphics.fill(0, stride - 1, right, stride, 0xAA7C3AED);
        rightAlign(graphics, font, lifetime ? "Lifetime" : "Session · Inventory", right, 0, 0xFFBBBBBB);
        if (rows.isEmpty()) {
            graphics.text(font, "No recorded rewards", 0, y, 0xFFB0B0B0, true);
            y += stride;
        }
        for (DisplayRow row : rows) {
            Item item = row.item();
            String name = item.name();
            if (font.width(name) > 116) {
                name = font.plainSubstrByWidth(name, 116 - font.width("…")) + "…";
            }
            int nameColor = item.color() == null ? color : item.color() | 0xFF000000;
            graphics.text(font, name, 0, y, nameColor, true);
            rightAlign(graphics, font, row.quantity(), quantityColumn, y, color);
            rightAlign(graphics, font, row.value(), right, y, color);
            y += stride;
        }
        graphics.fill(0, y, right, y + 1, 0xAA7C3AED);
        graphics.text(font, TOTAL_LABEL, 0, y + 4, color, true);
        rightAlign(graphics, font, total, right, y + 4, 0xFFFFD278);
    }

    private static String value(double coins, long priced, long quantity, String fallback) {
        return priced == 0 ? fallback : coins(coins) + (priced < quantity ? "+" : "");
    }

    private static void rightAlign(GuiGraphicsExtractor graphics, Font font, String value, int x, int y, int color) {
        graphics.text(font, value, x - font.width(value), y, color, true);
    }

    private static List<Line> buildAdvancedLines(LootshareStats stats, ObbyConfig config, long now) {
        List<Line> result = new ArrayList<>();
        result.add(line("Lootshare Tracker · " + (config.lootshareLifetime ? "Lifetime" : "Session · Inventory")));
        boolean verifiedOnly = !config.lootshareExperimental;
        result.add(line(verifiedOnly ? "Verified only" : "Experimental · includes inferred rewards"));
        List<Item> items = stats.items(config.lootshareLifetime, verifiedOnly);
        var announced = stats.announced(config.lootshareLifetime);
        if (!announced.isEmpty()) {
            result.add(line("Announced shards · destination unknown"));
            announced.entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(8)
                    .forEach(entry -> result.add(line(entry.getKey() + " x" + entry.getValue())));
            if (announced.size() > 8) {
                result.add(line("+" + (announced.size() - 8) + " more announced shard types"));
            }
        }
        if (items.isEmpty()) {
            result.add(line(verifiedOnly ? "No verified drops" : "No attributed drops"));
            return result;
        }
        items.stream().sorted(Comparator.comparingDouble(Item::value).reversed().thenComparing(Item::name))
                .limit(8).forEach(item -> {
                    String text = item.name() + " x" + item.quantity();
                    if (config.lootshareShowValues) {
                        text += item.pricedQuantity() == 0 ? " · Unpriced" : " · " + coins(item.value())
                                + (item.pricedQuantity() < item.quantity() ? " (partial)" : "");
                    }
                    if (item.inferredQuantity() > 0) {
                        text += " · " + item.inferredQuantity() + " inferred";
                    }
                    if (item.sackQuantity() > 0) {
                        text += " · " + item.sackQuantity() + " sack";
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
        if (!verifiedOnly && items.stream().anyMatch(item -> item.inferredQuantity() > 0)) {
            long inferred = items.stream().mapToLong(Item::inferredQuantity).sum();
            double inferredValue = items.stream().mapToDouble(Item::inferredValue).sum();
            result.add(line("Verified x" + (quantity - inferred) + " · Inferred x" + inferred));
            if (config.lootshareShowValues && items.stream().anyMatch(item -> item.inferredValue() > 0)) {
                result.add(line("Priced inferred loot " + coins(inferredValue)));
            }
        }
        long sessionStart = stats.sessionStart(verifiedOnly);
        if (!config.lootshareLifetime && sessionStart > 0) {
            long elapsed = Math.max(0, now - sessionStart);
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
