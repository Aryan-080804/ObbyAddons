package me.obbyaddons.client.gui

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.explosivearrow.ExplosiveArrowSettings
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

class ExplosiveArrowSettingsWindow(private var x: Int, private var y: Int) {
    private var dragging = false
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
        graphics.text(font, "EXPLOSIVE ARROW", x + 6, y + 7, -1, true)
        graphics.text(font, "X", x + WIDTH - 12, y + 7, -1, true)

        val rowY = y + HEADER_HEIGHT
        val hovered = mouseX in x until x + WIDTH && mouseY in rowY until rowY + ROW_HEIGHT
        graphics.fill(x, rowY, x + WIDTH, rowY + ROW_HEIGHT, if (hovered) 0xFF2A2A2A.toInt() else ROW_BACKGROUND)
        graphics.text(font, "Hud Toggle", x + 6, rowY + 6, -1, true)
        val toggleX = x + WIDTH - 31
        val toggleY = rowY + (ROW_HEIGHT - 10) / 2
        val enabled = ExplosiveArrowSettings.damageTrackerHudEnabled
        graphics.fill(toggleX, toggleY, toggleX + 24, toggleY + 10, if (enabled) 0xFF3B0764.toInt() else GRAY)
        val knob = toggleX + if (enabled) 15 else 1
        graphics.fill(knob, toggleY + 1, knob + 8, toggleY + 9, -1)

        val colorY = rowY + ROW_HEIGHT
        graphics.fill(x, colorY, x + WIDTH, colorY + ROW_HEIGHT, ROW_BACKGROUND)
        graphics.text(font, "HUD color", x + 6, colorY + 6, -1, true)
        val colorName = ExplosiveArrowSettings.getDamageTrackerColorName()
        graphics.text(font, colorName, x + WIDTH - font.width(colorName) - 6, colorY + 6, PURPLE, true)
    }

    fun handleClick(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button != 1 || mouseX < x || mouseX >= x + WIDTH || mouseY < y + HEADER_HEIGHT) return false
        when (((mouseY - (y + HEADER_HEIGHT)) / ROW_HEIGHT).toInt()) {
            0 -> {
                val settings = ExplosiveArrowSettings
                settings.damageTrackerHudEnabled = !settings.damageTrackerHudEnabled
                ObbyConfig.get().explosiveArrowDamageTrackerHudEnabled = settings.damageTrackerHudEnabled
                ObbyConfig.save()
            }
            1 -> ExplosiveArrowSettings.cycleDamageTrackerColor()
            else -> return false
        }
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

    private companion object {
        const val WIDTH = 190
        const val HEADER_HEIGHT = 20
        const val ROW_HEIGHT = 20
        val PURPLE = 0xFF7C3AED.toInt()
        val GRAY = 0xFF3A3A3A.toInt()
        val ROW_BACKGROUND = 0xFF1D1D1D.toInt()
    }
}
