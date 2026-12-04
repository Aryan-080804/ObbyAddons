package me.obbyaddons.client.gui

import me.obbyaddons.client.features.dungeon.tracker.DungeonRunHistory
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

private const val PANEL_WIDTH = 360
private const val PANEL_HEIGHT = 150
private const val BUTTON_WIDTH = 120
private const val BUTTON_HEIGHT = 24
private const val BORDER = 0xFF3A3A3A.toInt()
private const val RED = 0xFFFF5555.toInt()
private const val GRAY = 0xFFAAAAAA.toInt()
private const val GREEN = 0xFF55FF55.toInt()

class DungeonLootClearConfirmScreen(private val parent: Screen) : Screen(Component.literal("Clear Dungeon History")) {
    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        val x = (width - PANEL_WIDTH) / 2
        val y = (height - PANEL_HEIGHT) / 2
        val right = x + PANEL_WIDTH
        val bottom = y + PANEL_HEIGHT
        graphics.fill(x, y, right, bottom, 0xEE111111.toInt())
        graphics.fill(x, y, right, y + 2, RED)
        graphics.fill(x, y, x + 1, bottom, BORDER)
        graphics.fill(right - 1, y, right, bottom, BORDER)
        graphics.fill(x, bottom - 1, right, bottom, BORDER)

        graphics.text(font, "Clear all dungeon run history?", x + 16, y + 18, -1, true)
        graphics.text(font, "This deletes saved runs, loot, chest costs,", x + 16, y + 42, GRAY, false)
        graphics.text(font, "Kismet history, and profit history.", x + 16, y + 56, GRAY, false)

        val clearX = x + 42
        val cancelX = x + 198
        val buttonY = y + 98
        val clearBackground = if (isInside(mouseX.toDouble(), mouseY.toDouble(), clearX, buttonY)) {
            0xAA772222.toInt()
        } else 0x88441111.toInt()
        val cancelBackground = if (isInside(mouseX.toDouble(), mouseY.toDouble(), cancelX, buttonY)) {
            0xAA227722.toInt()
        } else 0x88441111.toInt()

        graphics.fill(clearX, buttonY, clearX + BUTTON_WIDTH, buttonY + BUTTON_HEIGHT, clearBackground)
        graphics.fill(cancelX, buttonY, cancelX + BUTTON_WIDTH, buttonY + BUTTON_HEIGHT, cancelBackground)
        drawCenteredText(graphics, "Clear", clearX, buttonY, RED)
        drawCenteredText(graphics, "Cancel", cancelX, buttonY, GREEN)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() != 1) return super.mouseClicked(event, doubleClick)
        val x = (width - PANEL_WIDTH) / 2
        val y = (height - PANEL_HEIGHT) / 2 + 98
        if (isInside(event.x(), event.y(), x + 42, y)) {
            DungeonRunHistory.clear()
            onClose()
            return true
        }
        if (isInside(event.x(), event.y(), x + 198, y)) {
            onClose()
            return true
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun onClose() {
        Minecraft.getInstance().setScreenAndShow(parent)
    }

    private fun drawCenteredText(graphics: GuiGraphicsExtractor, text: String, x: Int, y: Int, color: Int) {
        graphics.text(font, text, x + (BUTTON_WIDTH - font.width(text)) / 2, y + 8, color, true)
    }

    private fun isInside(mouseX: Double, mouseY: Double, x: Int, y: Int): Boolean =
        mouseX >= x && mouseX <= x + BUTTON_WIDTH && mouseY >= y && mouseY <= y + BUTTON_HEIGHT
}
