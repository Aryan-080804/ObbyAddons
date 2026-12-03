
package me.obbyaddons.client.gui;

import me.obbyaddons.feature.Feature;
import me.obbyaddons.feature.FeatureManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.Function;

public final class ObbyAddonsScreen extends Screen {

    // =========================
    // GUI CONSTANTS
    // =========================

    private static final int PANEL_X = 8;
    private static final int PANEL_Y = 8;
    private static final int PANEL_WIDTH = 110;

    private static final int HEADER_HEIGHT = 18;
    private static final int ROW_HEIGHT = 17;
    private static final int PANEL_GAP = 8;

    private static final int DUNGEON_X =
            PANEL_X + PANEL_WIDTH + PANEL_GAP;

    private static final int PURPLE = 0xFF7C3AED;
    private static final int PURPLE_DARK = 0xFF3B0764;

    private static final int PANEL_BACKGROUND = 0xE6141414;
    private static final int HEADER_BACKGROUND = 0xF0202020;
    private static final int ROW_BACKGROUND = 0xE61A1A1A;
    private static final int ROW_HOVER = 0xE62A2A2A;

    private static final int TEXT = 0xFFFFFFFF;

    // =========================
    // FEATURE REGISTRY
    // =========================

    private record Entry(
            String name,
            String alias,
            WindowFactory settings,
            Function<Screen, Screen> settingsScreen
    ) {
        private Entry(String name, String alias, WindowFactory settings) {
            this(name, alias, settings, null);
        }
    }

    @FunctionalInterface
    private interface WindowFactory {
        SettingsWindow open(int screenWidth, int screenHeight);
    }

    private record Panel(
            String title,
            int x,
            List<Entry> entries
    ) {}

    private static Entry feature(String name) {
        return new Entry(name, "", null);
    }

    private static Entry feature(
            String name,
            WindowFactory settings
    ) {
        return new Entry(name, "", settings);
    }

    /*
     * ADD NEW FEATURES HERE.
     *
     * Basic feature:
     * feature("Feature Name")
     *
     * Feature with settings:
     * feature("Feature Name", ObbyAddonsScreen::settingsWindow)
     *
     * Feature names must match FeatureManager.
     */

    private static final List<Panel> PANELS = List.of(

            new Panel("GENERAL", PANEL_X, List.of(

                    feature(
                            "Chat Cleaner",
                            ObbyAddonsScreen::chatWindow
                    ),

                    feature("Pearl Trajectory"),

                    feature(
                            "Term Ult Enchant",
                            ObbyAddonsScreen::terminatorWindow
                    ),

                    feature(
                            "Fishing Pet Helper",
                            ObbyAddonsScreen::fishingWindow
                     ),

                    feature("Pet Menu Keybinds"),

                    new Entry("Lootshare Tracker", "", null, LootshareSettingsScreen::new),

                    feature("Fishing Hotspot Locator", ObbyAddonsScreen::hotspotWindow),

                    new Entry("Command Keybinds", "", null, CommandKeybindsScreen::new)

            )),

            new Panel("DUNGEONS", DUNGEON_X, List.of(

                    feature(
                            "Storm Features",
                            ObbyAddonsScreen::stormWindow
                    ),

                    new Entry(
                            "Explosive Arrow",
                            "damage tracker",
                            ObbyAddonsScreen::arrowWindow
                    ),

                    feature(
                            "Click Prot Display",
                            ObbyAddonsScreen::terminalWindow
                    ),

                    feature(
                            "Dungeon Run Tracker",
                            ObbyAddonsScreen::trackerWindow
                    ),

                    feature("Item Highlight"),

                    feature("M7 Arch Bows")

            ))
    );

    private record Row(
            Entry entry,
            Feature feature,
            int x,
            int y
    ) {}

    private SettingsWindow activeWindow;

    private EditBox searchBox;

    // =========================
    // SCREEN INITIALIZATION
    // =========================

    public ObbyAddonsScreen() {
        super(Component.literal("ObbyAddons"));
    }

    @Override
    protected void init() {

        int frameWidth = 220;
        int frameHeight = 26;

        int frameX = (this.width - frameWidth) / 2;
        int frameY = this.height - 34;

        int textBoxWidth = 200;
        int textBoxHeight = this.font.lineHeight;

        int textX =
                frameX + (frameWidth - textBoxWidth) / 2;

        int textY =
                frameY + (frameHeight - textBoxHeight) / 2;

        searchBox = new EditBox(
                this.font,
                textX,
                textY,
                textBoxWidth,
                textBoxHeight,
                Component.literal("Search")
        );

        searchBox.setHint(
                Component.literal("Search features...")
        );

        searchBox.setMaxLength(50);
        searchBox.setBordered(false);
        searchBox.setTextColor(0xFFFFFFFF);
        searchBox.setCentered(true);

        this.addRenderableWidget(searchBox);
    }

    // =========================
    // SCREEN RENDERING
    // =========================

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float delta
    ) {

        drawSearchBackground(graphics);

        super.extractRenderState(
                graphics,
                mouseX,
                mouseY,
                delta
        );

        for (Panel panel : PANELS) {

            List<Row> rows = visibleRows(panel);

            int panelHeight =
                    HEADER_HEIGHT + rows.size() * ROW_HEIGHT;

            drawPanelBase(
                    graphics,
                    panel.x(),
                    PANEL_Y,
                    PANEL_WIDTH,
                    panelHeight,
                    panel.title()
            );

            for (Row row : rows) {

                drawFeatureRow(
                        graphics,
                        row.feature(),
                        row.x(),
                        row.y(),
                        mouseX,
                        mouseY
                );
            }
        }

        if (activeWindow != null) {

            activeWindow.render().draw(
                    this,
                    graphics,
                    mouseX,
                    mouseY
            );
        }
    }

    // =========================
    // FEATURE FILTERING
    // =========================

    private List<Row> visibleRows(Panel panel) {

        List<Row> rows = new ArrayList<>();

        String search = getSearchText();

        int y = PANEL_Y + HEADER_HEIGHT;

        for (Entry entry : panel.entries()) {

            Feature feature =
                    FeatureManager.getFeature(entry.name());

            if (feature == null) {
                continue;
            }

            boolean matchesName =
                    feature.getName()
                            .toLowerCase(Locale.ROOT)
                            .contains(search);

            boolean matchesAlias =
                    entry.alias()
                            .toLowerCase(Locale.ROOT)
                            .contains(search);

            if (!matchesName && !matchesAlias) {
                continue;
            }

            rows.add(
                    new Row(
                            entry,
                            feature,
                            panel.x(),
                            y
                    )
            );

            y += ROW_HEIGHT;
        }

        return rows;
    }

    private Row rowAt(double x, double y) {

        for (Panel panel : PANELS) {

            for (Row row : visibleRows(panel)) {

                if (
                        x >= row.x()
                        && x < row.x() + PANEL_WIDTH
                        && y >= row.y()
                        && y < row.y() + ROW_HEIGHT
                ) {
                    return row;
                }
            }
        }

        return null;
    }

    // =========================
    // MOUSE INPUT
    // =========================

    @Override
    public boolean mouseClicked(
            MouseButtonEvent event,
            boolean doubleClick
    ) {

        double x = event.x();
        double y = event.y();

        int button = event.button();

        // Handle the active settings window first.

        if (activeWindow != null) {

            SettingsWindow window = activeWindow;

            if (
                    button == 1
                    && window.close().test(x, y)
            ) {
                activeWindow = null;
                return true;
            }

            if (window.click().click(x, y, button)) {
                return true;
            }

            if (
                    button == 1
                    && window.header().test(x, y)
            ) {
                window.startDrag().accept(x, y);
                return true;
            }
        }

        // Handle feature clicks.

        Row row = rowAt(x, y);

        if (row != null) {

            // Left click: toggle feature.

            if (button == 1) {

                row.feature().toggle();

                return true;
            }

            // Right click: open settings.

            if (button == 3 && row.entry().settingsScreen() != null && minecraft != null) {
                minecraft.setScreenAndShow(row.entry().settingsScreen().apply(this));
                return true;
            }

            if (
                    button == 3
                    && row.entry().settings() != null
            ) {

                activeWindow =
                        row.entry()
                                .settings()
                                .open(width, height);

                return true;
            }
        }

        return super.mouseClicked(
                event,
                doubleClick
        );
    }

    @Override
    public boolean mouseDragged(
            MouseButtonEvent event,
            double dragX,
            double dragY
    ) {

        if (activeWindow != null) {

            if (
                    activeWindow
                            .sliderDragging()
                            .getAsBoolean()
            ) {

                activeWindow.dragSlider().accept(
                        event.x()
                );

                return true;
            }

            if (
                    activeWindow
                            .dragging()
                            .getAsBoolean()
            ) {

                activeWindow.dragTo().accept(
                        event.x(),
                        event.y()
                );

                return true;
            }
        }

        return super.mouseDragged(
                event,
                dragX,
                dragY
        );
    }

    @Override
    public boolean mouseReleased(
            MouseButtonEvent event
    ) {

        if (activeWindow != null) {

            boolean slider =
                    activeWindow
                            .sliderDragging()
                            .getAsBoolean();

            boolean dragging =
                    activeWindow
                            .dragging()
                            .getAsBoolean();

            if (slider) {
                activeWindow.stopSlider().run();
            }

            if (dragging) {
                activeWindow.stopDrag().run();
            }

            if (slider || dragging) {
                return true;
            }
        }

        return super.mouseReleased(event);
    }

    // =========================
    // SETTINGS WINDOW ADAPTER
    // =========================

    @FunctionalInterface
    private interface RenderWindow {

        void draw(
                ObbyAddonsScreen screen,
                GuiGraphicsExtractor graphics,
                int x,
                int y
        );
    }

    @FunctionalInterface
    private interface PointTest {

        boolean test(double x, double y);
    }

    @FunctionalInterface
    private interface PointAction {

        void accept(double x, double y);
    }

    @FunctionalInterface
    private interface ClickAction {

        boolean click(double x, double y, int button);
    }

    /*
     * Shared adapter for existing settings windows.
     * Supports dragging, clicking, closing and sliders.
     */

    private record SettingsWindow(

            RenderWindow render,

            PointTest close,

            PointTest header,

            ClickAction click,

            PointAction startDrag,

            BooleanSupplier dragging,

            PointAction dragTo,

            Runnable stopDrag,

            BooleanSupplier sliderDragging,

            DoubleConsumer dragSlider,

            Runnable stopSlider

    ) {

        // Constructor for windows without sliders.

        SettingsWindow(
                RenderWindow render,
                PointTest close,
                PointTest header,
                ClickAction click,
                PointAction startDrag,
                BooleanSupplier dragging,
                PointAction dragTo,
                Runnable stopDrag
        ) {

            this(
                    render,
                    close,
                    header,
                    click,
                    startDrag,
                    dragging,
                    dragTo,
                    stopDrag,
                    () -> false,
                    x -> {},
                    () -> {}
            );
        }
    }

    // =========================
    // SEARCH BAR
    // =========================

    private void drawSearchBackground(
            GuiGraphicsExtractor graphics
    ) {

        if (searchBox == null) {
            return;
        }

        int frameWidth = 220;
        int frameHeight = 26;

        int frameX =
                (this.width - frameWidth) / 2;

        int frameY =
                this.height - 34;

        graphics.fill(
                frameX - 3,
                frameY,
                frameX + frameWidth + 3,
                frameY + frameHeight,
                0xF0181818
        );

        graphics.fill(
                frameX - 3,
                frameY,
                frameX + frameWidth + 3,
                frameY + 3,
                PURPLE
        );
    }

    private String getSearchText() {

        if (searchBox == null) {
            return "";
        }

        return searchBox
                .getValue()
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    // =========================
    // PANEL RENDERER
    // =========================

    private void drawPanelBase(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            String title
    ) {

        graphics.fill(
                x,
                y,
                x + width,
                y + height,
                PANEL_BACKGROUND
        );

        graphics.fill(
                x,
                y,
                x + width,
                y + 2,
                PURPLE
        );

        graphics.fill(
                x,
                y + 2,
                x + width,
                y + HEADER_HEIGHT,
                HEADER_BACKGROUND
        );

        graphics.text(
                this.font,
                title,
                x + (width - this.font.width(title)) / 2,
                y + 6,
                TEXT,
                true
        );
    }

    // =========================
    // FEATURE ROW RENDERER
    // =========================

    private void drawFeatureRow(
            GuiGraphicsExtractor graphics,
            Feature feature,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {

        if (feature == null) {
            return;
        }

        boolean hovered =
                mouseX >= x
                && mouseX < x + PANEL_WIDTH
                && mouseY >= y
                && mouseY < y + ROW_HEIGHT;

        int background;

        if (feature.isEnabled()) {

            background = PURPLE_DARK;

        } else if (hovered) {

            background = ROW_HOVER;

        } else {

            background = ROW_BACKGROUND;
        }

        graphics.fill(
                x,
                y,
                x + PANEL_WIDTH,
                y + ROW_HEIGHT,
                background
        );

        if (feature.isEnabled()) {

            graphics.fill(
                    x,
                    y,
                    x + 2,
                    y + ROW_HEIGHT,
                    PURPLE
            );
        }

        graphics.text(
                this.font,
                feature.getName(),
                x + 6,
                y + 5,
                TEXT,
                true
        );
    }

    // =========================
    // SETTINGS WINDOW FACTORIES
    // =========================

    private static SettingsWindow chatWindow(
            int width,
            int height
    ) {

        var window = new ChatCleanerSettingsWindow(
                (width - 145) / 2,
                (height - 82) / 2
        );

        return new SettingsWindow(
                window::render,
                window::isCloseButtonHovered,
                window::isHeaderHovered,
                window::handleClick,
                window::startDragging,
                window::isDragging,
                window::dragTo,
                window::stopDragging
        );
    }

    private static SettingsWindow terminatorWindow(
            int width,
            int height
    ) {

        var window = new TerminatorOverlaySettingsWindow(
                (width - 190) / 2,
                (height - 40) / 2
        );

        return new SettingsWindow(
                window::render,
                window::isCloseButtonHovered,
                window::isHeaderHovered,
                window::handleClick,
                window::startDragging,
                window::isDragging,
                window::dragTo,
                window::stopDragging
        );
    }

    private static SettingsWindow stormWindow(
            int width,
            int height
    ) {

        var window = new StormSettingsWindow(
                (width - 190) / 2,
                (height - 200) / 2
        );

        return new SettingsWindow(
                window::render,
                window::isCloseButtonHovered,
                window::isHeaderHovered,
                window::handleClick,
                window::startDragging,
                window::isDragging,
                window::dragTo,
                window::stopDragging,
                window::isSliderDragging,
                window::dragSlider,
                window::stopSliderDragging
        );
    }

    private static SettingsWindow arrowWindow(
            int width,
            int height
    ) {

        var window = new ExplosiveArrowSettingsWindow(
                (width - 190) / 2,
                (height - 60) / 2
        );

        return new SettingsWindow(
                window::render,
                window::isCloseButtonHovered,
                window::isHeaderHovered,
                window::handleClick,
                window::startDragging,
                window::isDragging,
                window::dragTo,
                window::stopDragging
        );
    }

    private static SettingsWindow terminalWindow(
            int width,
            int height
    ) {

        var window = new TerminalClickTimerSettingsWindow(
                (width - 190) / 2,
                (height - 60) / 2
        );

        return new SettingsWindow(
                window::render,
                window::isCloseButtonHovered,
                window::isHeaderHovered,
                window::handleClick,
                window::startDragging,
                window::isDragging,
                window::dragTo,
                window::stopDragging,
                window::isSliderDragging,
                window::dragSlider,
                window::stopSliderDragging
        );
    }

    private static SettingsWindow trackerWindow(
            int width,
            int height
    ) {

        var window = new DungeonRunTrackerSettingsWindow(
                (width - 190) / 2,
                (height - 40) / 2
        );

        return new SettingsWindow(
                window::render,
                window::isCloseButtonHovered,
                window::isHeaderHovered,
                window::handleClick,
                window::startDragging,
                window::isDragging,
                window::dragTo,
                window::stopDragging
        );
    }
    private static SettingsWindow hotspotWindow(int width, int height) {
        var window = new FishingHotspotSettingsWindow(width, height);
        return new SettingsWindow(window::render, window::isCloseButtonHovered, window::isHeaderHovered,
                window::handleClick, window::startDragging, window::isDragging, window::dragTo, window::stopDragging);
    }

    private static SettingsWindow fishingWindow(
            int width,
            int height
    ) {

        var window = new FishingPetHelperSettingsWindow(
                (width - 240) / 2,
                (height - 140) / 2
        );

        return new SettingsWindow(
                window::render,
                window::isCloseButtonHovered,
                window::isHeaderHovered,
                window::handleClick,
                window::startDragging,
                window::isDragging,
                window::dragTo,
                window::stopDragging,
                window::isSliderDragging,
                window::dragSlider,
                window::stopSliderDragging
        );
    }
}
