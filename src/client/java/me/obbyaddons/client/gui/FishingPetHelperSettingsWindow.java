package me.obbyaddons.client.gui;

import me.obbyaddons.client.config.ObbyConfig;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

public final class FishingPetHelperSettingsWindow {

    // =========================
    // GUI CONSTANTS
    // =========================

    private static final int WIDTH = 240;
    private static final int HEADER = 20;
    private static final int ROW = 20;

    private static final int PURPLE = 0xFF7C3AED;
    private static final int TEXT = 0xFFFFFFFF;

    private static final String[] LABELS = {
            "Pet slot",
            "Open min",
            "Open max",
            "Swap min",
            "Swap max"
    };

    private int x;
    private int y;

    private int slider = -1;

    private boolean dragging;

    private double offsetX;
    private double offsetY;

    public FishingPetHelperSettingsWindow(int x, int y) {

        this.x = x;
        this.y = y;
    }

    // =========================
    // CONFIG VALUES
    // =========================

    private int value(int row) {

        ObbyConfig c = ObbyConfig.get();

        return switch (row) {

            case 0 -> c.fishingPetSlot;

            case 1 -> c.fishingPetOpenMinMs;

            case 2 -> c.fishingPetOpenMaxMs;

            case 3 -> c.fishingPetSwapMinMs;

            default -> c.fishingPetSwapMaxMs;
        };
    }

    // =========================
    // RENDER WINDOW
    // =========================

    public void render(
            Screen screen,
            GuiGraphicsExtractor g,
            int mx,
            int my
    ) {

        g.fill(
                x, y,
                x + WIDTH,
                y + HEADER + ROW * 6,
                0xF0181818
        );

        g.fill(
                x, y,
                x + WIDTH,
                y + 2,
                PURPLE
        );

        g.fill(
                x, y + 2,
                x + WIDTH,
                y + HEADER,
                0xF0222222
        );

        if (isCloseButtonHovered(mx, my)) {

            g.fill(
                    x + WIDTH - 18,
                    y + 2,
                    x + WIDTH,
                    y + HEADER,
                    0xFF3A3A3A
            );
        }

        g.text(
                screen.getFont(),
                "FISHING PET HELPER",
                x + 6,
                y + 7,
                TEXT,
                true
        );

        g.text(
                screen.getFont(),
                "X",
                x + WIDTH - 12,
                y + 7,
                TEXT,
                true
        );

        // Render all five sliders.

        for (int i = 0; i < LABELS.length; i++) {

            int ry = y + HEADER + i * ROW;

            g.fill(
                    x,
                    ry,
                    x + WIDTH,
                    ry + ROW,
                    0xFF1D1D1D
            );

            g.text(
                    screen.getFont(),
                    LABELS[i],
                    x + 6,
                    ry + 6,
                    TEXT,
                    true
            );

            String label =
                    value(i) + (i == 0 ? "" : "ms");

            g.text(
                    screen.getFont(),
                    label,
                    x + 122 - screen.getFont().width(label),
                    ry + 6,
                    PURPLE,
                    true
            );

            int sx = x + 132;
            int sy = ry + 9;
            int sw = 98;

            double fraction =
                    i == 0
                            ? (value(i) - 1) / 8.0
                            : value(i) / 1000.0;

            int knob =
                    sx + (int) Math.round(
                            Math.max(
                                    0,
                                    Math.min(1, fraction)
                            ) * sw
                    );

            g.fill(
                    sx,
                    sy,
                    sx + sw,
                    sy + 3,
                    0xFF3A3A3A
            );

            g.fill(
                    knob - 2,
                    sy - 3,
                    knob + 3,
                    sy + 6,
                    PURPLE
            );
        }

        // Reset defaults button.

        g.text(
                screen.getFont(),
                "Reset defaults",
                x + 6,
                y + HEADER + 5 * ROW + 6,
                TEXT,
                true
        );
    }

    // =========================
    // HANDLE CLICKS
    // =========================

    public boolean handleClick(
            double mx,
            double my,
            int button
    ) {

        if (button != 1
                || mx < x
                || mx >= x + WIDTH
                || my < y + HEADER
                || my >= y + HEADER + ROW * 6) {

            return false;
        }

        int row =
                (int) ((my - y - HEADER) / ROW);

        if (row == 5) {

            ObbyConfig c = ObbyConfig.get();

            c.fishingPetSlot = 1;

            c.fishingPetOpenMinMs = 100;
            c.fishingPetOpenMaxMs = 250;

            c.fishingPetSwapMinMs = 100;
            c.fishingPetSwapMaxMs = 300;

            ObbyConfig.save();

        } else {

            slider = row;

            dragSlider(mx);
        }

        return true;
    }

    // =========================
    // SLIDER HANDLING
    // =========================

    public void dragSlider(double mx) {

        if (slider < 0) {
            return;
        }

        double f =
                Math.max(
                        0,
                        Math.min(
                                1,
                                (mx - x - 132) / 98.0
                        )
                );

        int v =
                (int) Math.round(f * 20) * 50;

        ObbyConfig c = ObbyConfig.get();

        switch (slider) {

            case 0 -> {

                c.fishingPetSlot =
                        1 + (int) Math.round(f * 8);
            }

            case 1 -> {

                c.fishingPetOpenMinMs = v;

                c.fishingPetOpenMaxMs =
                        Math.max(v, c.fishingPetOpenMaxMs);
            }

            case 2 -> {

                c.fishingPetOpenMaxMs = v;

                c.fishingPetOpenMinMs =
                        Math.min(v, c.fishingPetOpenMinMs);
            }

            case 3 -> {

                c.fishingPetSwapMinMs = v;

                c.fishingPetSwapMaxMs =
                        Math.max(v, c.fishingPetSwapMaxMs);
            }

            case 4 -> {

                c.fishingPetSwapMaxMs = v;

                c.fishingPetSwapMinMs =
                        Math.min(v, c.fishingPetSwapMinMs);
            }
        }
    }

    public boolean isSliderDragging() {

        return slider >= 0;
    }

    public void stopSliderDragging() {

        slider = -1;

        ObbyConfig.save();
    }

    // =========================
    // WINDOW HITBOXES
    // =========================

    public boolean isCloseButtonHovered(
            double mx,
            double my
    ) {

        return mx >= x + WIDTH - 18
                && mx < x + WIDTH
                && my >= y + 2
                && my < y + HEADER;
    }

    public boolean isHeaderHovered(
            double mx,
            double my
    ) {

        return mx >= x
                && mx < x + WIDTH
                && my >= y
                && my < y + HEADER;
    }

    // =========================
    // WINDOW DRAGGING
    // =========================

    public void startDragging(
            double mx,
            double my
    ) {

        dragging = true;

        offsetX = mx - x;
        offsetY = my - y;
    }

    public boolean isDragging() {

        return dragging;
    }

    public void dragTo(
            double mx,
            double my
    ) {

        if (dragging) {

            x = (int) (mx - offsetX);

            y = (int) (my - offsetY);
        }
    }

    public void stopDragging() {

        dragging = false;
    }
}