package me.obbyaddons.client.gui

import me.obbyaddons.client.features.dungeon.clickprot.TerminalClickTimerSettings
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

class TerminalClickTimerSettingsWindow(private var x: Int, private var y: Int) {
    private var dragging = false
    private var draggingDelaySlider = false
    private var dragOffsetX = 0.0
    private var dragOffsetY = 0.0

    fun render(screen: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val font = screen.font
        graphics.fill(x, y, x + WIDTH, y + HEADER_HEIGHT + 2 * ROW_HEIGHT, 0xF0181818.toInt())
        graphics.fill(x, y, x + WIDTH, y + 2, PURPLE)
        graphics.fill(x, y + 2, x + WIDTH, y + HEADER_HEIGHT, 0xF0222222.toInt())
        if (isCloseButtonHovered(mouseX.toDouble(), mouseY.toDouble())) {
            graphics.fill(x + WIDTH - 18, y + 2, x + WIDTH, y + HEADER_HEIGHT, GRAY)
        }
        graphics.text(font, "TERMINAL TIMER", x + 6, y + 7, -1, true)
        graphics.text(font, "X", x + WIDTH - 12, y + 7, -1, true)

        val settings = TerminalClickTimerSettings
        val delay = settings.clickDelayMs
        val rowY = y + HEADER_HEIGHT
        graphics.fill(x, rowY, x + WIDTH, rowY + ROW_HEIGHT, ROW_BACKGROUND)
        graphics.text(font, "First click", x + 6, rowY + 6, -1, true)
        val label = "${delay}ms"
        graphics.text(font, label, x + 88 - font.width(label), rowY + 6, PURPLE, true)
        val left = x + SLIDER_LEFT
        val top = rowY + 9
        graphics.fill(left, top, left + SLIDER_WIDTH, top + 3, GRAY)
        val progress = (delay - MIN_DELAY) / (MAX_DELAY - MIN_DELAY).toFloat()
        val knob = left + Math.round(progress * SLIDER_WIDTH)
        graphics.fill(knob - 2, top - 3, knob + 3, top + 6, PURPLE)

        val colorY = rowY + ROW_HEIGHT
        graphics.fill(x, colorY, x + WIDTH, colorY + ROW_HEIGHT, ROW_BACKGROUND)
        graphics.text(font, "Timer color", x + 6, colorY + 6, -1, true)
        val colorName = settings.getColorName()
        graphics.text(font, colorName, x + WIDTH - font.width(colorName) - 6, colorY + 6, settings.color, true)
    }

    fun handleClick(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button != 1 || mouseX < x || mouseX >= x + WIDTH || mouseY < y + HEADER_HEIGHT) return false
        when (((mouseY - (y + HEADER_HEIGHT)) / ROW_HEIGHT).toInt()) {
            0 -> {
                draggingDelaySlider = true
                updateDelay(mouseX)
            }
            1 -> TerminalClickTimerSettings.cycleColor()
            else -> return false
        }
        return true
    }

    private fun updateDelay(mouseX: Double) {
        val progress = ((mouseX - (x + SLIDER_LEFT)) / SLIDER_WIDTH).coerceIn(0.0, 1.0)
        val raw = MIN_DELAY + Math.round(progress * (MAX_DELAY - MIN_DELAY)).toInt()
        TerminalClickTimerSettings.setClickDelayMs(Math.round(raw / 10f) * 10)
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
    fun isSliderDragging(): Boolean = draggingDelaySlider

    fun dragSlider(mouseX: Double) {
        if (draggingDelaySlider) updateDelay(mouseX)
    }

    fun stopSliderDragging() {
        draggingDelaySlider = false
    }

    private companion object {
        const val WIDTH = 190
        const val HEADER_HEIGHT = 20
        const val ROW_HEIGHT = 20
        const val SLIDER_LEFT = 98
        const val SLIDER_WIDTH = 82
        const val MIN_DELAY = 300
        const val MAX_DELAY = 600
        val PURPLE = 0xFF7C3AED.toInt()
        val GRAY = 0xFF3A3A3A.toInt()
        val ROW_BACKGROUND = 0xFF1D1D1D.toInt()
    }
}
