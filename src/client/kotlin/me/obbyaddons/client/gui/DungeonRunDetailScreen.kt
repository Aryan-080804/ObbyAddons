package me.obbyaddons.client.gui

import me.obbyaddons.client.features.dungeon.tracker.DungeonRunRecord
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunStats
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

private const val PANEL_WIDTH = 500
private const val PANEL_HEIGHT = 330
private const val BORDER = 0xFF3A3A3A.toInt()
private const val GRAY = 0xFFAAAAAA.toInt()
private const val GREEN = 0xFF55FF55.toInt()
private const val RED = 0xFFFF5555.toInt()
private const val YELLOW = 0xFFFFFF55.toInt()
private const val CYAN = 0xFF55FFFF.toInt()

class DungeonRunDetailScreen(private val parent: Screen, private val run: DungeonRunRecord) :
    Screen(Component.literal("Dungeon Run Details")) {

    private var scrollOffset = 0

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        val x = maxOf(10, (width - PANEL_WIDTH) / 2)
        val y = maxOf(10, (height - PANEL_HEIGHT) / 2)
        val right = x + PANEL_WIDTH
        val bottom = y + PANEL_HEIGHT
        graphics.fill(x, y, right, bottom, 0xEE111111.toInt())
        graphics.fill(x, y, right, y + 2, 0xFF7C3AED.toInt())
        graphics.fill(x, y, x + 1, bottom, BORDER)
        graphics.fill(right - 1, y, right, bottom, BORDER)
        graphics.fill(x, bottom - 1, right, bottom, BORDER)
        drawRunInfo(graphics, x, y)
        drawLoot(graphics, x, y)
    }

    private fun drawRunInfo(graphics: GuiGraphicsExtractor, panelX: Int, panelY: Int) {
        val x = panelX + 14
        var y = panelY + 12
        graphics.text(font, "${run.floor ?: "?"} Run Details", x, y, -1, true)
        y += 20
        graphics.text(font, "Time: ${DungeonRunStats.formatTime(run.durationMs)}", x, y, GRAY, false)
        y += 14
        graphics.text(font, "Chest: ${getChestName()}", x, y, if (run.isChestOpened()) -1 else YELLOW, false)
        y += 14
        graphics.text(font, "Kismets Used: ${run.kismetsUsed}", x, y, if (run.kismetsUsed > 0) CYAN else GRAY, false)
        y += 14
        graphics.text(font, "Gross Loot: +${formatCoins(run.getCurrentLootValueCoins())}", x, y, GREEN, false)
        y += 14
        graphics.text(font, "Chest Cost: -${formatCoins(run.chestCostCoins)}", x, y, RED, false)
        y += 14
        graphics.text(font, "Kismet Cost: -${formatCoins(run.kismetCostCoins)}", x, y, YELLOW, false)
        y += 14
        val profit = run.getCurrentProfitCoins()
        graphics.text(font, "Net Profit: ${formatSignedCoins(profit)}", x, y, if (profit >= 0) GREEN else RED, true)
        graphics.fill(panelX + 12, panelY + 132, panelX + PANEL_WIDTH - 12, panelY + 133, BORDER)
        graphics.text(font, "Loot", x, panelY + 142, -1, true)
    }

    private fun drawLoot(graphics: GuiGraphicsExtractor, panelX: Int, panelY: Int) {
        val items = run.getLootItems()
        val top = panelY + 164
        val bottom = panelY + PANEL_HEIGHT - 20
        val rowHeight = 18
        val visible = maxOf(1, (bottom - top) / rowHeight)
        scrollOffset = scrollOffset.coerceIn(0, maxOf(0, items.size - visible))

        if (items.isEmpty()) {
            val message = if (run.isChestOpened()) "No loot items recorded." else "Chest not opened yet."
            graphics.text(font, message, panelX + 14, top + 4, GRAY, false)
            return
        }

        val end = minOf(items.size, scrollOffset + visible)
        for (index in scrollOffset until end) {
            val item = items[index] ?: continue
            val y = top + (index - scrollOffset) * rowHeight
            val displayName = item.displayName
            val name = if (displayName == null || displayName.all(Character::isWhitespace)) item.itemId else displayName
            graphics.text(font, name, panelX + 14, y, -1, false)
            graphics.text(font, "x${item.quantity}", panelX + 300, y, GRAY, false)
            val price = PriceProvider.getPriceCoins(item.itemId)
            val value = formatCoins((if (price > 0) price else item.priceAtOpenCoins) * item.quantity)
            graphics.text(font, value, panelX + PANEL_WIDTH - 14 - font.width(value), y, GREEN, true)
        }
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontalAmount: Double, verticalAmount: Double): Boolean {
        if (verticalAmount > 0) {
            scrollOffset = maxOf(0, scrollOffset - 1)
            return true
        }
        if (verticalAmount < 0) {
            scrollOffset++
            return true
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)
    }

    override fun onClose() {
        Minecraft.getInstance().setScreenAndShow(parent)
    }

    private fun getChestName(): String {
        if (!run.isChestOpened()) return "Pending"
        val title = run.chestTitle
        return if (title == null || title.all(Character::isWhitespace)) "Opened Chest" else title
    }

    private fun formatSignedCoins(coins: Long): String = when {
        coins > 0 -> "+${formatCoins(coins)}"
        coins < 0 -> "-${formatCoins(Math.abs(coins))}"
        else -> "0"
    }

    private fun formatCoins(coins: Long): String {
        val absolute = Math.abs(coins)
        return when {
            absolute >= 1_000_000_000 -> String.format("%.2fb", absolute / 1_000_000_000.0)
            absolute >= 1_000_000 -> String.format("%.2fm", absolute / 1_000_000.0)
            absolute >= 1_000 -> String.format("%.1fk", absolute / 1_000.0)
            else -> absolute.toString()
        }
    }
}
