package me.obbyaddons.client.gui

import me.obbyaddons.client.config.ObbyConfig
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import org.lwjgl.sdl.SDLMouse.SDL_BUTTON_LEFT

class FishingHotspotSettingsWindow(screenWidth: Int, screenHeight: Int) {
    private var x = (screenWidth - WIDTH) / 2
    private var y = (screenHeight - HEADER - ROW_HEIGHT * (rows.size + 1)) / 2
    private var dragging = false
    private var offsetX = 0.0
    private var offsetY = 0.0

    fun render(screen: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val font = screen.font
        val mx = mouseX.toDouble()
        val my = mouseY.toDouble()
        graphics.fill(x, y, x + WIDTH, y + HEADER, 0xFF222222.toInt())
        graphics.fill(x, y, x + WIDTH, y + 2, 0xFF7C3AED.toInt())
        if (isCloseButtonHovered(mx, my)) {
            graphics.fill(x + WIDTH - 18, y + 2, x + WIDTH, y + HEADER, 0xFF3A3A3A.toInt())
        }
        graphics.text(font, "FISHING HOTSPOT LOCATOR", x + 6, y + 7, -1, true)
        graphics.text(font, "X", x + WIDTH - 12, y + 7, -1, true)

        val config = ObbyConfig.get()
        for ((index, row) in rows.withIndex()) {
            val top = y + HEADER + index * ROW_HEIGHT
            val hovered = contains(mx, my, x, top, WIDTH, ROW_HEIGHT)
            graphics.fill(x, top, x + WIDTH, top + ROW_HEIGHT, if (hovered) 0xFF2A2A2A.toInt() else 0xFF1D1D1D.toInt())
            val value = row.value(config)
            val color = when (index) {
                3 -> config.fishingHotspotWaypointColor
                4 -> config.fishingHotspotGuideColor
                else -> -1
            }
            graphics.text(font, row.label, x + 6, top + 7, -1, true)
            graphics.text(font, value, x + WIDTH - 7 - font.width(value), top + 7, color, true)
        }
        val top = y + HEADER + rows.size * ROW_HEIGHT
        graphics.fill(x, top, x + WIDTH, top + ROW_HEIGHT, 0xFF1D1D1D.toInt())
        graphics.text(font, "Text size", x + 6, top + 7, -1, true)
        val value = "${config.getFishingHotspotTextSize()}%"
        graphics.text(font, value, x + WIDTH - 47 - font.width(value) / 2, top + 7, -1, true)
        drawSizeButton(font, graphics, "-", x + WIDTH - 86, top, mx, my)
        drawSizeButton(font, graphics, "+", x + WIDTH - 24, top, mx, my)
    }

    private fun drawSizeButton(
        font: Font, graphics: GuiGraphicsExtractor, label: String, left: Int, top: Int, mouseX: Double, mouseY: Double,
    ) {
        val hovered = contains(mouseX, mouseY, left, top + 3, 18, 16)
        graphics.fill(left, top + 3, left + 18, top + 19, if (hovered) 0xFF5B21B6.toInt() else 0xFF3A3A3A.toInt())
        graphics.text(font, label, left + 9 - font.width(label) / 2, top + 7, -1, true)
    }

    fun handleClick(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button != SDL_BUTTON_LEFT) return false
        val rowsTop = y + HEADER
        val sizeTop = rowsTop + ROW_HEIGHT * rows.size
        if (contains(mouseX, mouseY, x, sizeTop, WIDTH, ROW_HEIGHT)) {
            val change = when {
                contains(mouseX, mouseY, x + WIDTH - 86, sizeTop + 3, 18, 16) -> -10
                contains(mouseX, mouseY, x + WIDTH - 24, sizeTop + 3, 18, 16) -> 10
                else -> 0
            }
            if (change != 0) {
                val config = ObbyConfig.get()
                config.fishingHotspotTextSize = (config.getFishingHotspotTextSize() + change).coerceIn(50, 250)
                ObbyConfig.save()
            }
            return true
        }
        if (!contains(mouseX, mouseY, x, rowsTop, WIDTH, ROW_HEIGHT * rows.size)) return false
        rows[(mouseY - rowsTop).toInt() / ROW_HEIGHT].change(ObbyConfig.get())
        ObbyConfig.save()
        return true
    }

    fun isCloseButtonHovered(mouseX: Double, mouseY: Double): Boolean =
        contains(mouseX, mouseY, x + WIDTH - 18, y, 18, HEADER)

    fun isHeaderHovered(mouseX: Double, mouseY: Double): Boolean =
        contains(mouseX, mouseY, x, y, WIDTH - 18, HEADER)

    fun startDragging(mouseX: Double, mouseY: Double) {
        dragging = true
        offsetX = mouseX - x
        offsetY = mouseY - y
    }

    fun isDragging(): Boolean = dragging

    fun dragTo(mouseX: Double, mouseY: Double) {
        x = (mouseX - offsetX).toInt()
        y = (mouseY - offsetY).toInt()
    }

    fun stopDragging() {
        dragging = false
    }

    private data class Row(val label: String, val value: (ObbyConfig) -> String, val change: (ObbyConfig) -> Unit)

    private companion object {
        const val WIDTH = 212
        const val HEADER = 20
        const val ROW_HEIGHT = 22
        val colors = intArrayOf(0xFFF0A3FF.toInt(), 0xFF62E4F0.toInt(), 0xFFFFDE76.toInt(), 0xFF83F89F.toInt(), -1)
        val rows = listOf(
            Row("Waypoint", { onOff(it.fishingHotspotWaypoint) }, { it.fishingHotspotWaypoint = !it.fishingHotspotWaypoint }),
            Row("Distance", { onOff(it.fishingHotspotDistance) }, { it.fishingHotspotDistance = !it.fishingHotspotDistance }),
            Row("Guiding line", { onOff(it.fishingHotspotGuidingLine) }, { it.fishingHotspotGuidingLine = !it.fishingHotspotGuidingLine }),
            Row("Waypoint color", { hex(it.fishingHotspotWaypointColor) }, { it.fishingHotspotWaypointColor = nextColor(it.fishingHotspotWaypointColor) }),
            Row("Guiding line color", { hex(it.fishingHotspotGuideColor) }, { it.fishingHotspotGuideColor = nextColor(it.fishingHotspotGuideColor) }),
        )

        fun contains(mouseX: Double, mouseY: Double, x: Int, y: Int, width: Int, height: Int): Boolean =
            mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height

        fun onOff(enabled: Boolean): String = if (enabled) "On" else "Off"
        fun hex(color: Int): String = "#%06X".format(color and 0xFFFFFF)
        fun nextColor(current: Int): Int = colors[(colors.indexOf(current) + 1) % colors.size]
    }
}
