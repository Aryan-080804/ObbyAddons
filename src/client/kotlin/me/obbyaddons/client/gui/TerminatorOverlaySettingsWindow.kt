package me.obbyaddons.client.gui

import me.obbyaddons.client.features.dungeon.terminator.TerminatorOverlaySettings
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

private const val WIDTH = 190
private const val HEADER_HEIGHT = 20
private const val ROW_HEIGHT = 20

class TerminatorOverlaySettingsWindow(private var x: Int, private var y: Int) {
    private var dragging = false
    private var dragOffsetX = 0.0
    private var dragOffsetY = 0.0

    fun render(screen: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val font = screen.font
        graphics.fill(x, y, x + WIDTH, y + HEADER_HEIGHT + ROW_HEIGHT, 0xF0181818.toInt())
        graphics.fill(x, y, x + WIDTH, y + 2, 0xFF7C3AED.toInt())
        graphics.fill(x, y + 2, x + WIDTH, y + HEADER_HEIGHT, 0xF0222222.toInt())
        if (isCloseButtonHovered(mouseX.toDouble(), mouseY.toDouble())) {
            graphics.fill(x + WIDTH - 18, y + 2, x + WIDTH, y + HEADER_HEIGHT, 0xFF3A3A3A.toInt())
        }
        graphics.text(font, "TERMINATOR OVERLAY", x + 6, y + 7, -1, true)
        graphics.text(font, "X", x + WIDTH - 12, y + 7, -1, true)

        val rowY = y + HEADER_HEIGHT
        graphics.fill(x, rowY, x + WIDTH, rowY + ROW_HEIGHT, 0xFF1D1D1D.toInt())
        graphics.text(font, "Overlay color", x + 6, rowY + 6, -1, true)
        val colorName = TerminatorOverlaySettings.getColorName()
        graphics.text(font, colorName, x + WIDTH - font.width(colorName) - 6, rowY + 6, TerminatorOverlaySettings.color, true)
    }

    fun handleClick(mouseX: Double, mouseY: Double, button: Int): Boolean {
        val rowY = y + HEADER_HEIGHT
        if (!(button == 1 && mouseX >= x && mouseX < x + WIDTH && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT)) {
            return false
        }
        TerminatorOverlaySettings.cycleColor()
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
        if (dragging) {
            x = (mouseX - dragOffsetX).toInt()
            y = (mouseY - dragOffsetY).toInt()
        }
    }

    fun stopDragging() {
        dragging = false
    }

    fun isDragging(): Boolean = dragging
}
