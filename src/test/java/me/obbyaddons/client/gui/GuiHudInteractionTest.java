package me.obbyaddons.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.dungeon.storm.StormSettings;
import me.obbyaddons.client.features.general.lootshare.LootshareHud;
import me.obbyaddons.feature.Feature;
import me.obbyaddons.feature.FeatureManager;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GuiHudInteractionTest {
    @Test
    @SuppressWarnings("unchecked")
    void togglesOnlyTheRegisteredFeatureAtTheOriginalPanelRow() throws Exception {
        withHeadlessClient(font -> {
            var field = FeatureManager.class.getDeclaredField("FEATURES");
            field.setAccessible(true);
            var registered = (List<Feature>) field.get(null);
            var feature = new Feature("Chat Cleaner", false) {};
            registered.addFirst(feature);
            try {
                var screen = new ObbyAddonsScreen();
                prepare(screen, 400, 300);
                assertTrue(screen.mouseClicked(mouse(8, 26, 1), false));
                assertTrue(feature.isEnabled());
                assertFalse(screen.mouseClicked(mouse(118, 26, 1), false));
                assertTrue(feature.isEnabled());
                assertTrue(screen.mouseClicked(mouse(8, 26, 1), false));
                assertFalse(feature.isEnabled());
            } finally {
                registered.remove(feature);
            }
        });
    }

    @Test
    void draggingKeepsOffsetAndClampsToTheNewViewport() throws Exception {
        withHeadlessClient(font -> {
            int oldX = StormSettings.stormTimerX;
            int oldY = StormSettings.stormTimerY;
            float oldScale = StormSettings.stormTimerScale;
            try {
                StormSettings.stormTimerX = 20;
                StormSettings.stormTimerY = 30;
                StormSettings.stormTimerScale = 1f;
                var editor = new HudEditorScreen();
                prepare(editor, 400, 300);
                assertTrue(editor.mouseClicked(mouse(22, 33, 1), false));
                assertTrue(editor.mouseDragged(mouse(90, 80, 1), 68, 47));
                assertEquals(88, StormSettings.stormTimerX);
                assertEquals(77, StormSettings.stormTimerY);
                prepare(editor, 110, 75);
                assertTrue(editor.mouseDragged(mouse(400, 300, 1), 310, 220));
                assertEquals(80, StormSettings.stormTimerX);
                assertEquals(75 - font.lineHeight, StormSettings.stormTimerY);
            } finally {
                StormSettings.stormTimerX = oldX;
                StormSettings.stormTimerY = oldY;
                StormSettings.stormTimerScale = oldScale;
            }
        });
    }

    @Test
    void lootshareCornerResizesAndStaysInsideViewport() throws Exception {
        withHeadlessClient(font -> {
            var config = ObbyConfig.get();
            int oldX = config.lootshareX;
            int oldY = config.lootshareY;
            float oldScale = config.lootshareScale;
            try {
                config.lootshareX = 178;
                config.lootshareY = 120;
                config.lootshareScale = 1f;
                var editor = new HudEditorScreen();
                prepare(editor, 400, 300);
                var before = LootshareHud.layout(400, 300, font);
                var corner = mouse(before.x() + before.width() - 2, before.y() + before.height() - 2, 1);
                assertTrue(editor.mouseClicked(corner, false));
                assertTrue(editor.mouseDragged(mouse(corner.x() + 60, corner.y() + 30, 1), 60, 30));
                assertTrue(config.lootshareScale > 1f);
                var after = LootshareHud.layout(400, 300, font);
                assertEquals(config.lootshareX, after.x());
                assertEquals(config.lootshareY, after.y());
                assertTrue(after.x() + after.width() <= 400);
                assertTrue(after.y() + after.height() <= 300);
            } finally {
                config.lootshareX = oldX;
                config.lootshareY = oldY;
                config.lootshareScale = oldScale;
            }
        });
    }

    @Test
    void lootshareGetsTheClickBeforeAnOverlappingLegacyPreview() throws Exception {
        withHeadlessClient(font -> {
            var config = ObbyConfig.get();
            int oldX = config.lootshareX;
            int oldY = config.lootshareY;
            float oldScale = config.lootshareScale;
            int stormX = StormSettings.stormTimerX;
            int stormY = StormSettings.stormTimerY;
            try {
                config.lootshareX = StormSettings.stormTimerX = 20;
                config.lootshareY = StormSettings.stormTimerY = 30;
                config.lootshareScale = 1f;
                var editor = new HudEditorScreen();
                prepare(editor, 400, 300);
                assertTrue(editor.mouseClicked(mouse(22, 32, 1), false));
                assertTrue(editor.mouseDragged(mouse(45, 55, 1), 23, 23));
                assertEquals(43, config.lootshareX);
                assertEquals(53, config.lootshareY);
                assertEquals(20, StormSettings.stormTimerX);
                assertEquals(30, StormSettings.stormTimerY);
            } finally {
                config.lootshareX = oldX;
                config.lootshareY = oldY;
                config.lootshareScale = oldScale;
                StormSettings.stormTimerX = stormX;
                StormSettings.stormTimerY = stormY;
            }
        });
    }

    @Test
    void escapeReturnsToTheParentAndAReopenedEditorStillUsesTheSavedLayout() throws Exception {
        withHeadlessClient(font -> {
            var parent = new ObbyAddonsScreen();
            var editor = new HudEditorScreen(parent);
            prepare(editor, 400, 300);
            var original = LootshareHud.layout(400, 300, font);
            assertTrue(editor.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 27, 0)));
            assertSame(parent, ((HeadlessClient) Minecraft.getInstance()).opened);
            var reopened = new HudEditorScreen(parent);
            prepare(reopened, 400, 300);
            assertEquals(original, LootshareHud.layout(400, 300, font));
        });
    }

    private static MouseButtonEvent mouse(double x, double y, int button) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
    }

    private static void withHeadlessClient(CheckedFontAction action) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        var client = (HeadlessClient) ((sun.misc.Unsafe) field.get(null)).allocateInstance(HeadlessClient.class);
        var font = new Font(null) {
            @Override public int width(String text) { return text.length() * 6; }
        };
        set(Minecraft.class, client, "font", font);
        var original = Minecraft.getInstance();
        set(Minecraft.class, null, "instance", client);
        try {
            action.run(font);
        } finally {
            set(Minecraft.class, null, "instance", original);
        }
    }

    private static void prepare(Screen screen, int width, int height) throws Exception {
        set(Screen.class, screen, "width", width);
        set(Screen.class, screen, "height", height);
    }

    private static void set(Class<?> owner, Object instance, String key, Object value) throws Exception {
        var field = owner.getDeclaredField(key);
        field.setAccessible(true);
        field.set(instance, value);
    }

    private interface CheckedFontAction { void run(Font font) throws Exception; }

    private static final class HeadlessClient extends Minecraft {
        Screen opened;

        private HeadlessClient() { super(null); }
        @Override public void setScreenAndShow(Screen screen) { opened = screen; }
    }
}
