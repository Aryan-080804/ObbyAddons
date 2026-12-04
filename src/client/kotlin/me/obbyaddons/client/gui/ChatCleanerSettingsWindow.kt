package me.obbyaddons.client.gui

import me.obbyaddons.client.features.general.chat.ChatRules
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

class ChatCleanerSettingsWindow(private var x: Int, private var y: Int) {
    private var dragging = false
    private var dragOffsetX = 0.0
    private var dragOffsetY = 0.0

    fun render(screen: Screen, graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, 0xF0181818.toInt())
        graphics.fill(x, y, x + WIDTH, y + 2, PURPLE)
        graphics.fill(x, y + 2, x + WIDTH, y + HEADER_HEIGHT, 0xF0222222.toInt())
        if (isCloseButtonHovered(mouseX.toDouble(), mouseY.toDouble())) {
            graphics.fill(x + WIDTH - 18, y + 2, x + WIDTH, y + HEADER_HEIGHT, 0xFF3A3A3A.toInt())
        }
        graphics.text(screen.font, "CHAT CLEANER", x + 6, y + 7, WHITE, true)
        graphics.text(screen.font, "X", x + WIDTH - 12, y + 7, WHITE, true)
        drawRow(screen, graphics, "Dungeon Spam", ChatRules.isDungeonSpamEnabled(), y + HEADER_HEIGHT, mouseX, mouseY)
        drawRow(screen, graphics, "M7 Boss Spam", ChatRules.isM7BossSpamEnabled(),
            y + HEADER_HEIGHT + ROW_HEIGHT, mouseX, mouseY)
    }

    private fun drawRow(
        screen: Screen, graphics: GuiGraphicsExtractor, label: String, enabled: Boolean,
        rowY: Int, mouseX: Int, mouseY: Int,
    ) {
        val hovered = contains(mouseX.toDouble(), mouseY.toDouble(), x, rowY, WIDTH, ROW_HEIGHT)
        val background = if (hovered) 0xFF2A2A2A.toInt() else 0xFF1D1D1D.toInt()
        graphics.fill(x, rowY, x + WIDTH, rowY + ROW_HEIGHT, background)
        graphics.text(screen.font, label, x + 6, rowY + 7, WHITE, true)
        val toggleX = x + WIDTH - 31
        val toggleY = rowY + (ROW_HEIGHT - 10) / 2
        val track = if (enabled) 0xFF5B21B6.toInt() else 0xFF3A3A3A.toInt()
        graphics.fill(toggleX, toggleY, toggleX + 24, toggleY + 10, track)
        if (enabled) graphics.fill(toggleX, toggleY, toggleX + 24, toggleY + 2, PURPLE)
        val knobX = toggleX + if (enabled) 15 else 1
        graphics.fill(knobX, toggleY + 1, knobX + 8, toggleY + 9, WHITE)
    }

    fun handleClick(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button != 1) return false
        val rowY = y + HEADER_HEIGHT
        return when {
            contains(mouseX, mouseY, x, rowY, WIDTH, ROW_HEIGHT) -> {
                ChatRules.setDungeonSpamEnabled(!ChatRules.isDungeonSpamEnabled())
                true
            }
            contains(mouseX, mouseY, x, rowY + ROW_HEIGHT, WIDTH, ROW_HEIGHT) -> {
                ChatRules.setM7BossSpamEnabled(!ChatRules.isM7BossSpamEnabled())
                true
            }
            else -> false
        }
    }

    fun isCloseButtonHovered(mouseX: Double, mouseY: Double): Boolean =
        contains(mouseX, mouseY, x + WIDTH - 18, y + 2, 18, HEADER_HEIGHT - 2)

    fun isHeaderHovered(mouseX: Double, mouseY: Double): Boolean =
        contains(mouseX, mouseY, x, y, WIDTH, HEADER_HEIGHT)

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

    fun stopDragging() {
        dragging = false
    }

    fun isDragging(): Boolean = dragging

    private fun contains(mouseX: Double, mouseY: Double, left: Int, top: Int, width: Int, height: Int): Boolean =
        mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + height

    private companion object {
        const val WIDTH = 145
        const val HEIGHT = 82
        const val HEADER_HEIGHT = 20
        const val ROW_HEIGHT = 22
        val PURPLE = 0xFF7C3AED.toInt()
        val WHITE = 0xFFFFFFFF.toInt()
    }
}
