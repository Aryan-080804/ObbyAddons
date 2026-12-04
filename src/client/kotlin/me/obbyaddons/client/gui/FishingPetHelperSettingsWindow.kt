package me.obbyaddons.client.gui

import me.obbyaddons.client.config.ObbyConfig
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import org.lwjgl.sdl.SDLMouse.SDL_BUTTON_LEFT

class FishingPetHelperSettingsWindow(private var x: Int, private var y: Int) {
    private var slider = -1
    private var dragging = false
    private var offsetX = 0.0
    private var offsetY = 0.0

    private fun value(config: ObbyConfig, row: Int): Int =
        when (row) {
            0 -> config.fishingPetSlot
            1 -> config.fishingPetOpenMinMs
            2 -> config.fishingPetOpenMaxMs
            3 -> config.fishingPetSwapMinMs
            else -> config.fishingPetSwapMaxMs
        }

    fun render(screen: Screen, graphics: GuiGraphicsExtractor, mx: Int, my: Int) {
        val font = screen.font
        graphics.fill(x, y, x + WIDTH, y + HEADER + ROW * 6, 0xF0181818.toInt())
        graphics.fill(x, y, x + WIDTH, y + 2, PURPLE)
        graphics.fill(x, y + 2, x + WIDTH, y + HEADER, 0xF0222222.toInt())
        if (isCloseButtonHovered(mx.toDouble(), my.toDouble())) {
            graphics.fill(x + WIDTH - 18, y + 2, x + WIDTH, y + HEADER, 0xFF3A3A3A.toInt())
        }
        graphics.text(font, "FISHING PET HELPER", x + 6, y + 7, -1, true)
        graphics.text(font, "X", x + WIDTH - 12, y + 7, -1, true)

        val config = ObbyConfig.get()
        for (row in labels.indices) {
            val top = y + HEADER + row * ROW
            graphics.fill(x, top, x + WIDTH, top + ROW, 0xFF1D1D1D.toInt())
            graphics.text(font, labels[row], x + 6, top + 6, -1, true)
            val value = value(config, row)
            val label = value.toString() + if (row == 0) "" else "ms"
            graphics.text(font, label, x + 122 - font.width(label), top + 6, PURPLE, true)
            val left = x + SLIDER_LEFT
            val track = top + 9
            val fraction = if (row == 0) (value - 1) / 8.0 else value / 1000.0
            val knob = left + Math.round(fraction.coerceIn(0.0, 1.0) * SLIDER_WIDTH).toInt()
            graphics.fill(left, track, left + SLIDER_WIDTH, track + 3, 0xFF3A3A3A.toInt())
            graphics.fill(knob - 2, track - 3, knob + 3, track + 6, PURPLE)
        }
        graphics.text(font, "Reset defaults", x + 6, y + HEADER + 5 * ROW + 6, -1, true)
    }

    fun handleClick(mx: Double, my: Double, button: Int): Boolean {
        if (button != SDL_BUTTON_LEFT || mx < x || mx >= x + WIDTH ||
            my < y + HEADER || my >= y + HEADER + ROW * 6
        ) return false

        val row = ((my - y - HEADER) / ROW).toInt()
        if (row == 5) {
            val config = ObbyConfig.get()
            config.fishingPetSlot = 1
            config.fishingPetOpenMinMs = 100
            config.fishingPetOpenMaxMs = 250
            config.fishingPetSwapMinMs = 100
            config.fishingPetSwapMaxMs = 300
            ObbyConfig.save()
        } else {
            slider = row
            dragSlider(mx)
        }
        return true
    }

    fun dragSlider(mx: Double) {
        if (slider < 0) return
        val fraction = ((mx - x - SLIDER_LEFT) / SLIDER_WIDTH).coerceIn(0.0, 1.0)
        val delay = Math.round(fraction * 20).toInt() * 50
        val config = ObbyConfig.get()
        when (slider) {
            0 -> config.fishingPetSlot = 1 + Math.round(fraction * 8).toInt()
            1 -> {
                config.fishingPetOpenMinMs = delay
                config.fishingPetOpenMaxMs = maxOf(delay, config.fishingPetOpenMaxMs)
            }
            2 -> {
                config.fishingPetOpenMaxMs = delay
                config.fishingPetOpenMinMs = minOf(delay, config.fishingPetOpenMinMs)
            }
            3 -> {
                config.fishingPetSwapMinMs = delay
                config.fishingPetSwapMaxMs = maxOf(delay, config.fishingPetSwapMaxMs)
            }
            4 -> {
                config.fishingPetSwapMaxMs = delay
                config.fishingPetSwapMinMs = minOf(delay, config.fishingPetSwapMinMs)
            }
        }
    }

    fun isSliderDragging(): Boolean = slider >= 0

    fun stopSliderDragging() {
        slider = -1
        ObbyConfig.save()
    }

    fun isCloseButtonHovered(mx: Double, my: Double): Boolean =
        mx >= x + WIDTH - 18 && mx < x + WIDTH && my >= y + 2 && my < y + HEADER

    fun isHeaderHovered(mx: Double, my: Double): Boolean =
        mx >= x && mx < x + WIDTH && my >= y && my < y + HEADER

    fun startDragging(mx: Double, my: Double) {
        dragging = true
        offsetX = mx - x
        offsetY = my - y
    }

    fun isDragging(): Boolean = dragging

    fun dragTo(mx: Double, my: Double) {
        if (dragging) {
            x = (mx - offsetX).toInt()
            y = (my - offsetY).toInt()
        }
    }

    fun stopDragging() {
        dragging = false
    }

    private companion object {
        const val WIDTH = 240
        const val HEADER = 20
        const val ROW = 20
        const val SLIDER_LEFT = 132
        const val SLIDER_WIDTH = 98
        val PURPLE = 0xFF7C3AED.toInt()
        val labels = arrayOf("Pet slot", "Open min", "Open max", "Swap min", "Swap max")
    }
}
