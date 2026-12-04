package me.obbyaddons.client.gui

import me.obbyaddons.client.features.dungeon.tracker.DungeonRunTrackerSettings
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

private const val WIDTH = 190
private const val HEADER_HEIGHT = 20
private const val ROW_HEIGHT = 20

class DungeonRunTrackerSettingsWindow(private var x: Int, private var y: Int) {
    private var dragging = false
    private var dragOffsetX = 0.0
    private var dragOffsetY = 0.0

    fun render(screen: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val right = x + WIDTH
        val rowY = y + HEADER_HEIGHT
        val font = screen.font
        graphics.fill(x, y, right, rowY + ROW_HEIGHT, 0xF0181818.toInt())
        graphics.fill(x, y, right, y + 2, 0xFF7C3AED.toInt())
        graphics.fill(x, y + 2, right, rowY, 0xF0222222.toInt())
        if (isCloseButtonHovered(mouseX.toDouble(), mouseY.toDouble())) {
            graphics.fill(right - 18, y + 2, right, rowY, 0xFF3A3A3A.toInt())
        }
        graphics.text(font, "DUNGEON RUN TRACKER", x + 6, y + 7, -1, true)
        graphics.text(font, "X", right - 12, y + 7, -1, true)
        val hovered = mouseX >= x && mouseX < right && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT
        graphics.fill(x, rowY, right, rowY + ROW_HEIGHT, if (hovered) 0xFF2A2A2A.toInt() else 0xFF1D1D1D.toInt())
        graphics.text(font, "HUD Toggle", x + 6, rowY + 6, -1, true)

        val enabled = DungeonRunTrackerSettings.hudEnabled
        val toggleWidth = 24
        val toggleHeight = 10
        val toggleX = right - toggleWidth - 7
        val toggleY = rowY + (ROW_HEIGHT - toggleHeight) / 2
        graphics.fill(toggleX, toggleY, toggleX + toggleWidth, toggleY + toggleHeight,
            if (enabled) 0xFF3B0764.toInt() else 0xFF3A3A3A.toInt())
        val knobSize = 8
        val knobX = if (enabled) toggleX + toggleWidth - knobSize - 1 else toggleX + 1
        graphics.fill(knobX, toggleY + 1, knobX + knobSize, toggleY + 1 + knobSize, -1)
    }

    fun handleClick(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val rowY = y + HEADER_HEIGHT
        if (button != 1 || mouseX < x || mouseX >= x + WIDTH || mouseY < rowY) return false
        if (((mouseY - rowY) / ROW_HEIGHT).toInt() != 0) return false
        DungeonRunTrackerSettings.setHudEnabled(!DungeonRunTrackerSettings.hudEnabled)
        return true
    }

    fun isCloseButtonHovered(mouseX: Double, mouseY: Double): Boolean =
        mouseX >= x + WIDTH - 18 && mouseX < x + WIDTH && mouseY >= y + 2 && mouseY < y + HEADER_HEIGHT

    fun isHeaderHovered(mouseX: Double, mouseY: Double): Boolean =
        mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEADER_HEIGHT

    fun startDragging(mouseX: Double, mouseY: Double) {
        dragging = true
        dragOffsetX = mouseX - x
        dragOffsetY = mouseY - y
    }

    fun dragTo(mouseX: Double, mouseY: Double) {
        if (!dragging) return
        x = (mouseX - dragOffsetX).toInt()
        y = (mouseY - dragOffsetY).toInt()
    }

    fun stopDragging() { dragging = false }
    fun isDragging(): Boolean = dragging
}
