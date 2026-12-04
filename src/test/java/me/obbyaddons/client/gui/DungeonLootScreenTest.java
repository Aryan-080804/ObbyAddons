package me.obbyaddons.client.gui;

import com.google.gson.Gson;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import me.obbyaddons.client.features.dungeon.tracker.DungeonLootItem;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunHistory;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunRecord;
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider;
import me.obbyaddons.pricing.PriceCatalog;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DungeonLootScreenTest {
    @TempDir Path config;

    @Test
    void filtersNumbersAndSelectionFollowTheRenderedHistory() throws Exception {
        try (var fixture = new Fixture(config)) {
            fixture.draw("empty");
            assertTrue(fixture.hasText("No runs for ALL."));
            assertTrue(fixture.hasText("No opened loot yet."));
            assertFalse(fixture.screen.mouseClicked(mouse(60, 125), false));

            for (var prefix : List.of("F", "M")) {
                for (int floor = 1; floor <= 7; floor++) {
                    fixture.history.add(run(prefix + floor, prefix + floor, floor % 2 != 0));
                }
            }
            fixture.history.add(null);
            fixture.history.add(run("F7", "M7", false));
            fixture.history.add(run(null, "F7", false));
            fixture.draw("all floors");
            assertEquals("#17", fixture.firstNumber());
            fixture.pickFirstRow(fixture.history.getLast());

            for (var prefix : List.of("F", "M")) {
                for (int floor = 1; floor <= 7; floor++) {
                    String name = prefix + floor;
                    fixture.clickFilter(name);
                    fixture.draw("filter " + name);
                    var expected = fixture.history.stream().filter(run -> run != null && name.equals(run.getFloor()))
                            .reduce((first, last) -> last).orElseThrow();
                    fixture.pickFirstRow(expected);
                    if (name.equals("M7")) assertEquals("#7", fixture.firstNumber());
                }
            }
            fixture.clickFilter("ALL");
            fixture.draw("restored all");
            fixture.pickFirstRow(fixture.history.getLast());
            fixture.assertBaselineTrace("30a936551badffa3ce61de843acde325c99175fc8a66e2f00c6d99cd77859083");
        }
    }

    @Test
    void pricingAggregationTiesAndSavedIconsMatchTheLegacyDisplay() throws Exception {
        try (var fixture = new Fixture(config)) {
            var paper = Items.PAPER.builtInRegistryHolder();
            Field components = field(Holder.Reference.class, "components");
            Object original = components.get(paper);
            try {
                if (original == null) paper.bindComponents(DataComponentMap.EMPTY);
                var older = run("older", "F7", true);
                older.addLootItem(new DungeonLootItem("BONZO_SHARD", "Older name x2", 2, 100));
                older.addLootItem(new DungeonLootItem("NO_PRICE", "", 1, 400));
                var newer = run("newer", "M7", true);
                newer.addLootItem(new DungeonLootItem(" shard_bonzo ", "Newest name x2", 2, 200,
                        "{id:\"minecraft:paper\",count:1}"));
                newer.addLootItem(new DungeonLootItem("TIE", "Tie", 1, 400));
                newer.addKismet(125);
                var pending = run("pending", "F7", false);
                pending.addLootItem(new DungeonLootItem("PENDING_ONLY", "Pending only", 1, 25));
                pending.addKismet(50);
                fixture.history.addAll(List.of(older, newer, pending));

                fixture.draw("fallback prices");
                assertTrue(fixture.hasText("Waiting for API..."));
                assertTrue(fixture.hasText("Newest name"));
                assertTrue(fixture.hasText("x4"));
                assertTrue(fixture.hasText("Gross: +1.4k"), fixture.commands.toString());
                assertTrue(fixture.hasText("Chest: -40"));
                assertTrue(fixture.hasText("Kismet: -175"));
                assertTrue(fixture.hasText("Net: +1.2k"));
                assertTrue(fixture.textOrder("Tie", "No Price"));
                assertFalse(fixture.hasText("Pending only"));
                assertTrue(fixture.commands.stream().anyMatch(line -> line.startsWith("item minecraft:paper 1 ")));

                fixture.prices(Map.of("SHARD_BONZO", 500.0, "NO_PRICE", 1200.0));
                fixture.draw("refreshed prices");
                assertTrue(fixture.hasText("Live Prices"));
                assertTrue(fixture.hasText("Gross: +3.6k"));
                assertTrue(fixture.textOrder("Newest name", "No Price"));
                fixture.assertBaselineTrace("3f1c29c3abe7a4a251c50fd238171aa3a7747d1f6759b2f7e93f4dfcbb1118e2");
            } finally {
                components.set(paper, original);
            }
        }
    }

    @Test
    void largeHistoryScrollingAndHistoryChangesKeepClickTargets() throws Exception {
        try (var fixture = new Fixture(config)) {
            for (int i = 0; i < 4096; i++) {
                var run = run("run" + i, i % 2 == 0 ? "M7" : "F7", i % 5 != 0);
                if (run.isChestOpened()) run.addLootItem("REWARD_" + (i % 32), "Reward " + i % 32, 1, i % 32);
                fixture.history.add(run);
            }
            fixture.draw("large history");
            assertEquals("#4096", fixture.firstNumber());
            for (int index = 0; index < 20; index++) {
                assertTrue(fixture.screen.mouseScrolled(60, 125, 0, -1));
                assertTrue(fixture.screen.mouseScrolled(520, 125, 0, -1));
            }
            fixture.draw("scrolled");
            assertEquals("#4076", fixture.firstNumber());
            fixture.pickFirstRow(fixture.history.get(4075));

            var replacement = run("replacement", "F3", true);
            fixture.history.clear();
            fixture.history.add(replacement);
            fixture.draw("history replaced while scrolled");
            assertEquals("#1", fixture.firstNumber());
            fixture.pickFirstRow(replacement);
            fixture.history.clear();
            fixture.draw("history cleared");
            assertTrue(fixture.hasText("No runs for ALL."));
            assertTrue(fixture.hasText("No opened loot yet."));
            fixture.assertBaselineTrace("0be149ff120b0bef06858d5d05d7ef640620c06dc015459e4230fedbec70a568");
        }
    }

    @Test
    void legacyOpenedRunWithoutItemsKeepsItsSavedLootValue() throws Exception {
        try (var fixture = new Fixture(config)) {
            var run = new Gson().fromJson("""
                    {"id":"legacy","floor":"F7","chestOpened":true,"chestCostCoins":20,
                     "lootValueCoins":321,"lootItems":null}
                    """, DungeonRunRecord.class);
            fixture.history.add(run);
            fixture.draw("legacy run");
            assertTrue(fixture.hasText("No opened loot yet."));
            assertTrue(fixture.hasText("Gross: +321"));
            assertTrue(fixture.hasText("Net: +301"));
            assertTrue(new Gson().toJson(run).contains("\"lootItems\":[]"));
        }
    }

    private static DungeonRunRecord run(String id, String floor, boolean opened) {
        // Parse legacy-shaped fields directly so duplicate and missing IDs exercise the original UI rules.
        return new Gson().fromJson(new Gson().toJson(new SavedRun(id, floor, opened, opened ? 20 : 0)),
                DungeonRunRecord.class);
    }

    private record SavedRun(String id, String floor, boolean chestOpened, long chestCostCoins) {}

    private static MouseButtonEvent mouse(double x, double y) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(1, 0));
    }

    private static Field field(Class<?> type, String name) throws Exception {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static final class TestClient extends Minecraft {
        Screen opened;
        private TestClient() { super(null); }
        @Override public void setScreenAndShow(Screen screen) { opened = screen; }
    }

    private static final class Trace extends GuiGraphicsExtractor {
        List<String> commands;
        Trace() { super(null, null, 0, 0); }

        @Override public void fill(int x, int y, int right, int bottom, int color) {
            commands.add("fill " + x + " " + y + " " + right + " " + bottom + " " + color);
        }
        @Override public void text(Font font, String text, int x, int y, int color, boolean shadow) {
            commands.add("text " + x + " " + y + " " + color + " " + shadow + " " + text);
        }
        @Override public void item(ItemStack item, int x, int y) {
            commands.add("item " + item.typeHolder().unwrapKey().orElseThrow().identifier() + " "
                    + item.getCount() + " " + x + " " + y);
        }
    }

    private static final class Fixture implements AutoCloseable {
        final Locale originalLocale = Locale.getDefault();
        final Minecraft originalClient = Minecraft.getInstance();
        final FabricLoader loader = FabricLoader.getInstance();
        final Field configDir = field(loader.getClass(), "configDir");
        final Object originalDir = configDir.get(loader);
        final Field prices = field(PriceProvider.class, "catalog");
        final Object originalPrices = prices.get(null);
        final TestClient client;
        final DungeonLootScreen screen;
        final Trace graphics;
        final List<DungeonRunRecord> history;
        final List<DungeonRunRecord> originalHistory;
        final List<String> commands = new ArrayList<>();
        final StringBuilder trace = new StringBuilder();

        @SuppressWarnings("unchecked")
        Fixture(Path path) throws Exception {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            Locale.setDefault(Locale.US);
            configDir.set(loader, path);
            history = (List<DungeonRunRecord>) field(DungeonRunHistory.class, "runs").get(null);
            originalHistory = new ArrayList<>(history);
            history.clear();
            prices(Map.of());
            var unsafe = (sun.misc.Unsafe) field(sun.misc.Unsafe.class, "theUnsafe").get(null);
            client = (TestClient) unsafe.allocateInstance(TestClient.class);
            field(Minecraft.class, "instance").set(null, client);
            screen = new DungeonLootScreen();
            graphics = (Trace) unsafe.allocateInstance(Trace.class);
            graphics.commands = commands;
            field(Screen.class, "font").set(screen, new Font(null) {
                @Override public int width(String text) { return text.length() * 6; }
            });
            field(Screen.class, "width").set(screen, 960);
            field(Screen.class, "height").set(screen, 540);
        }

        void prices(Map<String, Double> marks) throws Exception {
            prices.set(null, new PriceCatalog(marks, Map.of()));
        }

        void draw(String label) {
            commands.clear();
            screen.extractRenderState(graphics, 52, 123, 0);
            trace.append(label).append('\n');
            commands.forEach(command -> trace.append(command).append('\n'));
        }

        boolean hasText(String text) { return textIndex(text) >= 0; }

        int textIndex(String text) {
            for (int i = 0; i < commands.size(); i++) {
                var tokens = commands.get(i).split(" ", 6);
                if (tokens.length == 6 && tokens[0].equals("text") && tokens[5].equals(text)) return i;
            }
            return -1;
        }

        boolean textOrder(String first, String second) {
            return textIndex(first) >= 0 && textIndex(first) < textIndex(second);
        }

        String firstNumber() {
            return commands.stream().filter(line -> line.startsWith("text ") && line.contains(" #"))
                    .findFirst().orElseThrow().split(" ", 6)[5];
        }

        void clickFilter(String filter) {
            var tokens = commands.get(textIndex(filter)).split(" ", 6);
            assertTrue(screen.mouseClicked(mouse(Integer.parseInt(tokens[1]), Integer.parseInt(tokens[2])), false));
        }

        void pickFirstRow(DungeonRunRecord expected) throws Exception {
            assertTrue(screen.mouseClicked(mouse(60, 123), false));
            assertInstanceOf(DungeonRunDetailScreen.class, client.opened);
            var actual = field(DungeonRunDetailScreen.class, "run").get(client.opened);
            assertSame(expected, actual);
            trace.append("clicked ").append(expected.getId()).append('\n');
        }

        // The baseline JAR generated the hash from every ordered command and recorded selection.
        void assertBaselineTrace(String expected) throws Exception {
            var bytes = MessageDigest.getInstance("SHA-256").digest(trace.toString().getBytes(StandardCharsets.UTF_8));
            assertEquals(expected, HexFormat.of().formatHex(bytes));
        }

        @Override public void close() throws Exception {
            history.clear();
            history.addAll(originalHistory);
            prices.set(null, originalPrices);
            configDir.set(loader, originalDir);
            field(Minecraft.class, "instance").set(null, originalClient);
            Locale.setDefault(originalLocale);
        }
    }
}
