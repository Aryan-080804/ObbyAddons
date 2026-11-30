package me.obbyaddons.client.gui;

import me.obbyaddons.client.config.ObbyConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.util.function.Consumer;
import java.util.function.Function;

import static org.lwjgl.sdl.SDLMouse.SDL_BUTTON_LEFT;

public final class FishingHotspotSettingsWindow {

    private record Row(String label, Function<ObbyConfig, String> value, Consumer<ObbyConfig> change) {
    }

    private static final int WIDTH = 212;
    private static final int HEADER = 20;
    private static final int ROW_HEIGHT = 22;
    private static final int[] COLORS = {0xFFF0A3FF, 0xFF62E4F0, 0xFFFFDE76, 0xFF83F89F, 0xFFFFFFFF};
    private static final Row[] ROWS = {
            new Row("Waypoint", config -> onOff(config.fishingHotspotWaypoint),
                    config -> config.fishingHotspotWaypoint = !config.fishingHotspotWaypoint),
            new Row("Distance", config -> onOff(config.fishingHotspotDistance),
                    config -> config.fishingHotspotDistance = !config.fishingHotspotDistance),
            new Row("Guiding line", config -> onOff(config.fishingHotspotGuidingLine),
                    config -> config.fishingHotspotGuidingLine = !config.fishingHotspotGuidingLine),
            new Row("Waypoint color", config -> hex(config.fishingHotspotWaypointColor),
                    config -> config.fishingHotspotWaypointColor = nextColor(config.fishingHotspotWaypointColor)),
            new Row("Guiding line color", config -> hex(config.fishingHotspotGuideColor),
                    config -> config.fishingHotspotGuideColor = nextColor(config.fishingHotspotGuideColor))
    };

    private int x;
    private int y;
    private boolean dragging;
    private double offsetX;
    private double offsetY;

    public FishingHotspotSettingsWindow(int screenWidth, int screenHeight) {
        x = (screenWidth - WIDTH) / 2;
        y = (screenHeight - HEADER - ROW_HEIGHT * (ROWS.length + 1)) / 2;
    }

    public void render(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.fill(x, y, x + WIDTH, y + HEADER, 0xFF222222);
        graphics.fill(x, y, x + WIDTH, y + 2, 0xFF7C3AED);
        if (isCloseButtonHovered(mouseX, mouseY)) {
            graphics.fill(x + WIDTH - 18, y + 2, x + WIDTH, y + HEADER, 0xFF3A3A3A);
        }
        graphics.text(screen.getFont(), "FISHING HOTSPOT LOCATOR", x + 6, y + 7, 0xFFFFFFFF, true);
        graphics.text(screen.getFont(), "X", x + WIDTH - 12, y + 7, 0xFFFFFFFF, true);

        ObbyConfig config = ObbyConfig.get();
        for (int index = 0; index < ROWS.length; index++) {
            Row row = ROWS[index];
            int top = y + HEADER + index * ROW_HEIGHT;
            boolean hovered = contains(mouseX, mouseY, x, top, WIDTH, ROW_HEIGHT);
            graphics.fill(x, top, x + WIDTH, top + ROW_HEIGHT, hovered ? 0xFF2A2A2A : 0xFF1D1D1D);
            String value = row.value().apply(config);
            int color = switch (index) {
                case 3 -> config.fishingHotspotWaypointColor;
                case 4 -> config.fishingHotspotGuideColor;
                default -> 0xFFFFFFFF;
            };
            graphics.text(screen.getFont(), row.label(), x + 6, top + 7, 0xFFFFFFFF, true);
            graphics.text(screen.getFont(), value, x + WIDTH - 7 - screen.getFont().width(value), top + 7, color, true);
        }

        int top = y + HEADER + ROWS.length * ROW_HEIGHT;
        graphics.fill(x, top, x + WIDTH, top + ROW_HEIGHT, 0xFF1D1D1D);
        graphics.text(screen.getFont(), "Text size", x + 6, top + 7, 0xFFFFFFFF, true);
        String value = config.getFishingHotspotTextSize() + "%";
        graphics.text(screen.getFont(), value,
                x + WIDTH - 47 - screen.getFont().width(value) / 2, top + 7, 0xFFFFFFFF, true);
        drawSizeButton(screen, graphics, "-", x + WIDTH - 86, top, mouseX, mouseY);
        drawSizeButton(screen, graphics, "+", x + WIDTH - 24, top, mouseX, mouseY);

    }

    private static void drawSizeButton(Screen screen, GuiGraphicsExtractor graphics,
                                       String label, int left, int top, int mouseX, int mouseY) {
        boolean hovered = contains(mouseX, mouseY, left, top + 3, 18, 16);
        graphics.fill(left, top + 3, left + 18, top + 19, hovered ? 0xFF5B21B6 : 0xFF3A3A3A);
        graphics.text(screen.getFont(), label, left + 9 - screen.getFont().width(label) / 2,
                top + 7, 0xFFFFFFFF, true);
    }

    public boolean handleClick(double mouseX, double mouseY, int button) {
        int rowsTop = y + HEADER;
        if (button != SDL_BUTTON_LEFT) {
            return false;
        }
        int sizeTop = rowsTop + ROW_HEIGHT * ROWS.length;
        if (contains(mouseX, mouseY, x, sizeTop, WIDTH, ROW_HEIGHT)) {
            int change = 0;
            if (contains(mouseX, mouseY, x + WIDTH - 86, sizeTop + 3, 18, 16)) {
                change = -10;
            } else if (contains(mouseX, mouseY, x + WIDTH - 24, sizeTop + 3, 18, 16)) {
                change = 10;
            }
            if (change != 0) {
                ObbyConfig config = ObbyConfig.get();
                config.fishingHotspotTextSize = Math.clamp(config.getFishingHotspotTextSize() + change, 50, 250);
                ObbyConfig.save();
            }
            return true;
        }
        if (!contains(mouseX, mouseY, x, rowsTop, WIDTH, ROW_HEIGHT * ROWS.length)) {
            return false;
        }
        ROWS[(int) (mouseY - rowsTop) / ROW_HEIGHT].change().accept(ObbyConfig.get());
        ObbyConfig.save();
        return true;
    }

    public boolean isCloseButtonHovered(double mouseX, double mouseY) {
        return contains(mouseX, mouseY, x + WIDTH - 18, y, 18, HEADER);
    }

    public boolean isHeaderHovered(double mouseX, double mouseY) {
        return contains(mouseX, mouseY, x, y, WIDTH - 18, HEADER);
    }

    public void startDragging(double mouseX, double mouseY) {
        dragging = true;
        offsetX = mouseX - x;
        offsetY = mouseY - y;
    }

    public boolean isDragging() {
        return dragging;
    }

    public void dragTo(double mouseX, double mouseY) {
        x = (int) (mouseX - offsetX);
        y = (int) (mouseY - offsetY);
    }

    public void stopDragging() {
        dragging = false;
    }

    private static boolean contains(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static String onOff(boolean enabled) {
        return enabled ? "On" : "Off";
    }

    private static String hex(int color) {
        return "#%06X".formatted(color & 0xFFFFFF);
    }

    private static int nextColor(int current) {
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i] == current) {
                return COLORS[(i + 1) % COLORS.length];
            }
        }
        return COLORS[0];
    }
}
