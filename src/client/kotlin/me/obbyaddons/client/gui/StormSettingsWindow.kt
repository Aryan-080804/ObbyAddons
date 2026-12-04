package me.obbyaddons.client.gui

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.storm.StormSettings
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

class StormSettingsWindow(private var x: Int, private var y: Int) {
    private var dragging = false
    private var dragOffsetX = 0.0
    private var dragOffsetY = 0.0
    private var draggingSlider = false

    fun render(screen: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val font = screen.font
        graphics.fill(x, y, x + WIDTH, y + HEADER_HEIGHT + ROW_HEIGHT * 9, 0xF0181818.toInt())
        graphics.fill(x, y, x + WIDTH, y + 2, PURPLE)
        graphics.fill(x, y + 2, x + WIDTH, y + HEADER_HEIGHT, 0xF0222222.toInt())
        if (isCloseButtonHovered(mouseX.toDouble(), mouseY.toDouble())) {
            graphics.fill(x + WIDTH - 18, y + 2, x + WIDTH, y + HEADER_HEIGHT, GRAY)
        }
        graphics.text(font, "STORM", x + 6, y + 7, -1, true)
        graphics.text(font, "X", x + WIDTH - 12, y + 7, -1, true)

        val settings = StormSettings
        drawToggleRow(font, graphics, "Storm tick timer", settings.stormTickTimer, rowTop(0), mouseX, mouseY)
        drawButtonRow(font, graphics, "Timer color", settings.getStormTimerColorName(), rowTop(1))
        drawToggleRow(font, graphics, "Tick down from 5", settings.tickDownFrom5, rowTop(2), mouseX, mouseY)
        drawToggleRow(font, graphics, "First Death time", settings.firstDeathTime, rowTop(3), mouseX, mouseY)
        drawButtonRow(font, graphics, "Death timer color", settings.getStormDeathTimerColorName(), rowTop(4))
        drawToggleRow(font, graphics, "Warn if spirit mask is used", settings.spiritMaskWarning, rowTop(5), mouseX, mouseY)
        drawToggleRow(font, graphics, "Storm LB", settings.stormLbEnabled, rowTop(6), mouseX, mouseY)
        drawButtonRow(font, graphics, "LB timer color", settings.getStormLbColorName(), rowTop(7))
        drawSliderRow(font, graphics, settings.stormLbTickOffset, rowTop(8))
    }

    private fun rowTop(index: Int) = y + HEADER_HEIGHT + ROW_HEIGHT * index

    private fun drawToggleRow(
        font: Font, graphics: GuiGraphicsExtractor, label: String, enabled: Boolean,
        rowY: Int, mouseX: Int, mouseY: Int,
    ) {
        val hovered = mouseX in x until x + WIDTH && mouseY in rowY until rowY + ROW_HEIGHT
        graphics.fill(x, rowY, x + WIDTH, rowY + ROW_HEIGHT, if (hovered) 0xFF2A2A2A.toInt() else ROW_BACKGROUND)
        graphics.text(font, label, x + 6, rowY + 6, -1, true)
        val left = x + WIDTH - 31
        val top = rowY + (ROW_HEIGHT - 10) / 2
        graphics.fill(left, top, left + 24, top + 10, if (enabled) 0xFF3B0764.toInt() else GRAY)
        val knob = left + if (enabled) 15 else 1
        graphics.fill(knob, top + 1, knob + 8, top + 9, -1)
    }

    private fun drawButtonRow(font: Font, graphics: GuiGraphicsExtractor, label: String, value: String, rowY: Int) {
        graphics.fill(x, rowY, x + WIDTH, rowY + ROW_HEIGHT, ROW_BACKGROUND)
        graphics.text(font, label, x + 6, rowY + 6, -1, true)
        if (value.isNotEmpty()) {
            graphics.text(font, value, x + WIDTH - font.width(value) - 6, rowY + 6, PURPLE, true)
        }
    }

    private fun drawSliderRow(font: Font, graphics: GuiGraphicsExtractor, value: Int, rowY: Int) {
        graphics.fill(x, rowY, x + WIDTH, rowY + ROW_HEIGHT, ROW_BACKGROUND)
        graphics.text(font, "Tick offset", x + 6, rowY + 6, -1, true)
        val text = value.toString()
        graphics.text(font, text, x + 92 - font.width(text), rowY + 6, PURPLE, true)
        val left = x + SLIDER_LEFT
        val top = rowY + 9
        graphics.fill(left, top, left + SLIDER_WIDTH, top + 3, GRAY)
        val knob = left + Math.round(value / OFFSET_MAX.toFloat() * SLIDER_WIDTH)
        graphics.fill(knob - 2, top - 3, knob + 3, top + 6, PURPLE)
    }

    fun handleClick(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button != 1 || mouseX < x || mouseX >= x + WIDTH || mouseY < y + HEADER_HEIGHT) return false
        val settings = StormSettings
        when (((mouseY - (y + HEADER_HEIGHT)) / ROW_HEIGHT).toInt()) {
            0 -> {
                settings.stormTickTimer = !settings.stormTickTimer
                ObbyConfig.get().stormTickTimerEnabled = settings.stormTickTimer
            }
            1 -> {
                settings.cycleStormTimerColor()
                return true
            }
            2 -> {
                settings.tickDownFrom5 = !settings.tickDownFrom5
                ObbyConfig.get().stormTickDownFrom5 = settings.tickDownFrom5
            }
            3 -> {
                settings.firstDeathTime = !settings.firstDeathTime
                ObbyConfig.get().stormFirstDeathTime = settings.firstDeathTime
            }
            4 -> {
                settings.cycleStormDeathTimerColor()
                return true
            }
            5 -> {
                settings.spiritMaskWarning = !settings.spiritMaskWarning
                ObbyConfig.get().stormSpiritMaskWarning = settings.spiritMaskWarning
            }
            6 -> {
                settings.stormLbEnabled = !settings.stormLbEnabled
                ObbyConfig.get().stormLbEnabled = settings.stormLbEnabled
            }
            7 -> {
                settings.cycleStormLbColor()
                return true
            }
            8 -> {
                draggingSlider = true
                updateStormLbOffset(mouseX)
                return true
            }
            else -> return false
        }
        ObbyConfig.save()
        return true
    }

    private fun updateStormLbOffset(mouseX: Double) {
        val progress = ((mouseX - (x + SLIDER_LEFT)) / SLIDER_WIDTH).coerceIn(0.0, 1.0)
        StormSettings.stormLbTickOffset = Math.round(progress * OFFSET_MAX).toInt()
        ObbyConfig.get().stormLbTickOffset = StormSettings.stormLbTickOffset
        ObbyConfig.save()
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
    fun isSliderDragging(): Boolean = draggingSlider

    fun dragSlider(mouseX: Double) {
        if (draggingSlider) updateStormLbOffset(mouseX)
    }

    fun stopSliderDragging() {
        draggingSlider = false
    }

    private companion object {
        const val WIDTH = 190
        const val HEADER_HEIGHT = 20
        const val ROW_HEIGHT = 20
        const val SLIDER_LEFT = 100
        const val SLIDER_WIDTH = 80
        const val OFFSET_MAX = 20
        val PURPLE = 0xFF7C3AED.toInt()
        val GRAY = 0xFF3A3A3A.toInt()
        val ROW_BACKGROUND = 0xFF1D1D1D.toInt()
    }
}
