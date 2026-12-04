package me.obbyaddons.client.gui

import me.obbyaddons.client.features.dungeon.tracker.DungeonChestTracker
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunHistory
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunRecord
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.TagParser
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import java.util.Formatter

private const val TARGET_PANEL_WIDTH = 900
private const val TARGET_PANEL_HEIGHT = 520
private const val PANEL_MARGIN = 6
private const val LEFT_PANEL_RATIO = 0.35
private const val TITLE_HEIGHT = 32
private const val FILTER_HEIGHT = 50
private const val SUMMARY_HEIGHT = 70
private const val CONTENT_TOP = TITLE_HEIGHT + FILTER_HEIGHT
private const val CONTENT_BOTTOM_PADDING = SUMMARY_HEIGHT + 8
private const val ROW_HEIGHT = 22
private const val CLEAR_BUTTON_WIDTH = 92
private const val CLEAR_BUTTON_HEIGHT = 18

private const val BACKGROUND = 0xEE111111.toInt()
private const val PANEL_BACKGROUND = 0xCC181818.toInt()
private const val ROW_BACKGROUND = 0x881F1F1F.toInt()
private const val HOVER_BACKGROUND = 0x553B0764
private const val BORDER = 0xFF3A3A3A.toInt()
private const val PURPLE = 0xFF7C3AED.toInt()
private const val PURPLE_DIM = 0x553B0764
private const val WHITE = -1
private const val GRAY = 0xFFAAAAAA.toInt()
private const val DARK_GRAY = 0xFF777777.toInt()
private const val GREEN = 0xFF55FF55.toInt()
private const val RED = 0xFFFF5555.toInt()
private const val YELLOW = 0xFFFFFF55.toInt()
private const val CYAN = 0xFF55FFFF.toInt()
private val FILTERS = arrayOf("ALL", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "M1", "M2", "M3", "M4", "M5", "M6", "M7")

class DungeonLootScreen : Screen(Component.literal("Dungeon Loot")) {
    private var selectedFilter = "ALL"
    private var runScrollOffset = 0
    private var lootScrollOffset = 0
    private var lastRenderedRuns: List<DungeonRunRecord> = emptyList()
    private var lastRunListTop = 0
    private var lastVisibleRunRows = 0
    private var lastPanelX = 0

    private fun getPanelWidth() = (width - PANEL_MARGIN * 2).coerceIn(1, TARGET_PANEL_WIDTH)
    private fun getPanelHeight() = (height - PANEL_MARGIN * 2).coerceIn(1, TARGET_PANEL_HEIGHT)
    private fun getLeftPanelWidth() = Math.round(getPanelWidth() * LEFT_PANEL_RATIO).toInt()
    private fun getPanelX() = (width - getPanelWidth()) / 2
    private fun getPanelY() = (height - getPanelHeight()) / 2
    private fun getDividerX(panelX: Int) = panelX + getLeftPanelWidth()

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        val x = getPanelX()
        val y = getPanelY()
        val top = y + CONTENT_TOP + 28
        val bottom = y + getPanelHeight() - CONTENT_BOTTOM_PADDING - 6
        val visible = maxOf(1, (bottom - top) / ROW_HEIGHT)
        val frame = prepareDungeonLootFrame(DungeonRunHistory.getRuns(), selectedFilter, runScrollOffset,
            visible, PriceProvider::getPriceCoins)
        drawBackground(graphics, x, y)
        drawTitle(graphics, x, y, mouseX, mouseY)
        drawFilters(graphics, x, y, mouseX, mouseY)
        drawPanels(graphics, x, y)
        val coins = LootCoinText()
        drawRunHistory(graphics, frame, coins, x, top, bottom, visible, mouseX, mouseY)
        drawLootSummary(graphics, frame.loot, coins, x, y)
        drawTotals(graphics, frame, coins, x, y)
    }

    private fun drawBackground(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        val right = x + getPanelWidth()
        val bottom = y + getPanelHeight()
        graphics.fill(x, y, right, bottom, BACKGROUND)
        graphics.fill(x, y, right, y + 2, PURPLE)
        graphics.fill(x, y, x + 1, bottom, BORDER)
        graphics.fill(right - 1, y, right, bottom, BORDER)
        graphics.fill(x, bottom - 1, right, bottom, BORDER)
    }

    private fun drawTitle(graphics: GuiGraphicsExtractor, x: Int, y: Int, mouseX: Int, mouseY: Int) {
        graphics.text(font, "Dungeon Loot", x + 14, y + 10, WHITE, true)
        val hasPrices = PriceProvider.getPriceCount() > 0
        val pricing = if (hasPrices) "Live Prices" else "Waiting for API..."
        graphics.text(font, pricing, x + getPanelWidth() - 14 - font.width(pricing), y + 10,
            if (hasPrices) CYAN else YELLOW, false)
        val clearX = getClearButtonX(x)
        val clearY = getClearButtonY(y)
        val hovered = isInside(mouseX.toDouble(), mouseY.toDouble(), clearX, clearY, CLEAR_BUTTON_WIDTH, CLEAR_BUTTON_HEIGHT)
        graphics.fill(clearX, clearY, clearX + CLEAR_BUTTON_WIDTH, clearY + CLEAR_BUTTON_HEIGHT,
            if (hovered) 0xAA772222.toInt() else 0x88441111.toInt())
        val text = "Clear History"
        graphics.text(font, text, clearX + (CLEAR_BUTTON_WIDTH - font.width(text)) / 2, clearY + 4, RED, true)
    }

    private fun getClearButtonX(panelX: Int) = panelX + getPanelWidth() - 14 - CLEAR_BUTTON_WIDTH
    private fun getClearButtonY(panelY: Int) = panelY + 30

    private fun drawFilters(graphics: GuiGraphicsExtractor, panelX: Int, panelY: Int, mouseX: Int, mouseY: Int) {
        forEachFilter(panelX, panelY) { filter, x, y, width ->
            val selected = filter == selectedFilter
            val hovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + 16
            val background = if (selected) PURPLE else if (hovered) PURPLE_DIM else PANEL_BACKGROUND
            graphics.fill(x, y, x + width, y + 16, background)
            graphics.text(font, filter, x + (width - font.width(filter)) / 2, y + 4, WHITE, selected)
        }
    }

    private inline fun forEachFilter(panelX: Int, panelY: Int, action: (String, Int, Int, Int) -> Unit) {
        val startX = panelX + 14
        val right = panelX + getPanelWidth() - 110
        var x = startX
        var y = panelY + TITLE_HEIGHT + 4
        for (filter in FILTERS) {
            val width = maxOf(28, font.width(filter) + 12)
            if (x + width > right) {
                x = startX
                y += 20
            }
            action(filter, x, y, width)
            x += width + 5
        }
    }

    private fun drawPanels(graphics: GuiGraphicsExtractor, x: Int, y: Int) {
        val top = y + CONTENT_TOP
        val bottom = y + getPanelHeight() - CONTENT_BOTTOM_PADDING
        val divider = getDividerX(x)
        graphics.fill(x + 8, top, divider - 4, bottom, PANEL_BACKGROUND)
        graphics.fill(divider + 4, top, x + getPanelWidth() - 8, bottom, PANEL_BACKGROUND)
        graphics.fill(divider, top, divider + 1, bottom, BORDER)
        graphics.text(font, "Run History", x + 16, top + 8, WHITE, true)
        graphics.text(font, "Loot Summary", divider + 12, top + 8, WHITE, true)
    }

    private fun drawRunHistory(
        graphics: GuiGraphicsExtractor, frame: DungeonLootFrame, coins: LootCoinText, x: Int, top: Int, bottom: Int, visible: Int,
        mouseX: Int, mouseY: Int,
    ) {
        val runs = frame.runs
        runScrollOffset = runScrollOffset.coerceIn(0, maxOf(0, runs.size - visible))
        lastRenderedRuns = runs
        lastRunListTop = top
        lastVisibleRunRows = visible
        lastPanelX = x
        if (runs.isEmpty()) {
            graphics.text(font, "No runs for $selectedFilter.", x + 16, top + 6, GRAY, false)
            return
        }
        val end = minOf(runs.size, runScrollOffset + visible)
        for (index in runScrollOffset until end) {
            val rowY = top + (index - runScrollOffset) * ROW_HEIGHT
            val hovered = mouseX >= x + 12 && mouseX <= x + getLeftPanelWidth() - 8 &&
                mouseY >= rowY - 2 && mouseY <= rowY + ROW_HEIGHT - 2
            drawRunRow(graphics, runs[index], index, frame.visibleRunNumbers[index - runScrollOffset],
                frame.runProfits[index % visible], coins, x, rowY, hovered)
        }
        if (runs.size > visible) {
            val text = "${runScrollOffset + 1}-$end / ${runs.size}"
            graphics.text(font, text, x + getLeftPanelWidth() - 14 - font.width(text), bottom + 2, DARK_GRAY, false)
        }
    }

    private fun drawRunRow(
        graphics: GuiGraphicsExtractor, run: DungeonRunRecord, index: Int, runNumber: Int, profitCoins: Long,
        coins: LootCoinText, panelX: Int, y: Int, hovered: Boolean,
    ) {
        if (hovered || index and 1 == 0) {
            val color = if (hovered) HOVER_BACKGROUND else ROW_BACKGROUND
            graphics.fill(panelX + 12, y - 2, panelX + getLeftPanelWidth() - 8, y + ROW_HEIGHT - 2, color)
        }
        val floor = normalizeDungeonLootFloor(run.floor)
        val chest = getChestDisplayName(run)
        val profit = coins.signed(profitCoins)
        var x = panelX + 16
        graphics.text(font, "#$runNumber", x, y, DARK_GRAY, false)
        x += 42
        graphics.text(font, floor, x, y, WHITE, true)
        x += 30
        val profitX = panelX + getLeftPanelWidth() - 12 - font.width(profit)
        val kismet = if (run.kismetsUsed > 0) " K${run.kismetsUsed}" else ""
        val kismetWidth = if (kismet.isEmpty()) 0 else font.width(kismet) + 3
        val shortened = shorten(chest, maxOf(40, profitX - x - kismetWidth - 8))
        graphics.text(font, shortened, x, y, if (run.isChestOpened()) WHITE else YELLOW, false)
        if (kismet.isNotEmpty()) graphics.text(font, kismet, x + font.width(shortened) + 3, y, CYAN, true)
        graphics.text(font, profit, profitX, y, if (profitCoins >= 0) GREEN else RED, true)
    }

    private fun drawLootSummary(graphics: GuiGraphicsExtractor, loot: List<LootAggregate>, coins: LootCoinText, x: Int, y: Int) {
        val divider = getDividerX(x)
        val top = y + CONTENT_TOP + 28
        val bottom = y + getPanelHeight() - CONTENT_BOTTOM_PADDING - 6
        val visible = maxOf(1, (bottom - top) / ROW_HEIGHT)
        lootScrollOffset = lootScrollOffset.coerceIn(0, maxOf(0, loot.size - visible))
        if (loot.isEmpty()) {
            graphics.text(font, "No opened loot yet.", divider + 12, top + 6, GRAY, false)
            return
        }
        val end = minOf(loot.size, lootScrollOffset + visible)
        for (index in lootScrollOffset until end) {
            drawLootRow(graphics, loot[index], coins, index, divider, x, top + (index - lootScrollOffset) * ROW_HEIGHT)
        }
        if (loot.size > visible) {
            val text = "${lootScrollOffset + 1}-$end / ${loot.size}"
            graphics.text(font, text, x + getPanelWidth() - 14 - font.width(text), bottom + 2, DARK_GRAY, false)
        }
    }

    private fun drawLootRow(graphics: GuiGraphicsExtractor, entry: LootAggregate, coins: LootCoinText, index: Int, divider: Int, panelX: Int, y: Int) {
        val right = panelX + getPanelWidth()
        if (index and 1 == 0) graphics.fill(divider + 8, y - 2, right - 12, y + ROW_HEIGHT - 2, ROW_BACKGROUND)
        val icon = getPersistentLootIcon(entry)
        if (!icon.isEmpty) graphics.item(icon, divider + 12, y - 4)
        val quantity = "x${entry.quantity}"
        val quantityX = right - 100 - font.width(quantity)
        val nameX = divider + 34
        val name = shorten(entry.displayName(), maxOf(60, quantityX - nameX - 12))
        graphics.text(font, name, nameX, y, WHITE, false)
        graphics.text(font, quantity, quantityX, y, GRAY, false)
        val value = coins.format(entry.currentValueCoins)
        graphics.text(font, value, right - 14 - font.width(value), y, GREEN, true)
    }

    private fun drawTotals(graphics: GuiGraphicsExtractor, frame: DungeonLootFrame, coins: LootCoinText, panelX: Int, panelY: Int) {
        val separatorY = panelY + getPanelHeight() - SUMMARY_HEIGHT
        graphics.fill(panelX + 10, separatorY, panelX + getPanelWidth() - 10, separatorY + 1, BORDER)
        graphics.text(font, "Runs: ${frame.runs.size}   Opened: ${frame.opened}   Pending: ${frame.runs.size - frame.opened}   Kismets: ${frame.kismets}",
            panelX + 14, separatorY + 9, GRAY, false)
        val y = separatorY + 27
        val grossText = "Gross: +${coins.format(frame.gross)}"
        val chestText = "Chest: -${coins.format(frame.chestCost)}"
        val kismetText = "Kismet: -${coins.format(frame.kismetCost)}"
        val profitText = "Net: ${coins.signed(frame.profit)}"
        var x = panelX + 14
        graphics.text(font, grossText, x, y, GREEN, true)
        x += font.width(grossText) + 24
        graphics.text(font, chestText, x, y, RED, true)
        x += font.width(chestText) + 24
        graphics.text(font, kismetText, x, y, YELLOW, true)
        graphics.text(font, profitText, panelX + getPanelWidth() - 14 - font.width(profitText), y,
            if (frame.profit >= 0) GREEN else RED, true)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() == 1) {
            val panelX = getPanelX()
            val panelY = getPanelY()
            val x = event.x()
            val y = event.y()
            if (isInside(x, y, getClearButtonX(panelX), getClearButtonY(panelY), CLEAR_BUTTON_WIDTH, CLEAR_BUTTON_HEIGHT)) {
                Minecraft.getInstance().setScreenAndShow(DungeonLootClearConfirmScreen(this))
                return true
            }
            forEachFilter(panelX, panelY) { filter, filterX, filterY, width ->
                if (isInside(x, y, filterX, filterY, width, 16)) {
                    selectedFilter = filter
                    runScrollOffset = 0
                    lootScrollOffset = 0
                    return true
                }
            }
            val run = getRunAt(x, y)
            if (run != null) {
                Minecraft.getInstance().setScreenAndShow(DungeonRunDetailScreen(this, run))
                return true
            }
        }
        return super.mouseClicked(event, doubleClick)
    }

    private fun getRunAt(x: Double, y: Double): DungeonRunRecord? {
        if (x < lastPanelX + 12 || x > lastPanelX + getLeftPanelWidth() - 8) return null
        if (y < lastRunListTop || lastVisibleRunRows <= 0) return null
        val row = ((y - lastRunListTop) / ROW_HEIGHT).toInt()
        if (row < 0 || row >= lastVisibleRunRows) return null
        return lastRenderedRuns.getOrNull(runScrollOffset + row)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontalAmount: Double, verticalAmount: Double): Boolean {
        val change = when {
            verticalAmount > 0 -> -1
            verticalAmount < 0 -> 1
            else -> return false
        }
        if (mouseX < getDividerX(getPanelX())) {
            runScrollOffset = maxOf(0, runScrollOffset + change)
        } else {
            lootScrollOffset = maxOf(0, lootScrollOffset + change)
        }
        return true
    }

    private fun getChestDisplayName(run: DungeonRunRecord): String {
        if (!run.isChestOpened()) return if (run.kismetsUsed > 0) "Pending + Kismet" else "Pending"
        val title = run.chestTitle
        return if (title == null || title.all(Character::isWhitespace)) "Opened Chest" else title
    }

    private fun getPersistentLootIcon(entry: LootAggregate): ItemStack {
        val cached = DungeonChestTracker.getLootIcon(entry.itemId)
        if (!cached.isEmpty) return cached
        if (entry.iconData.all(Character::isWhitespace)) return ItemStack.EMPTY
        try {
            val tag = TagParser.parseCompoundFully(entry.iconData)
            val decoded = ItemStack.CODEC.decode(NbtOps.INSTANCE, tag).result()
            if (decoded.isEmpty) return ItemStack.EMPTY
            return decoded.get().first.apply { count = 1 }
        } catch (exception: Exception) {
            System.err.println("[ObbyAddons] Failed to load saved dungeon loot icon for ${entry.itemId}")
            return ItemStack.EMPTY
        }
    }

    private fun shorten(text: String?, maxWidth: Int): String {
        if (text == null) return ""
        if (font.width(text) <= maxWidth) return text
        val suffix = "..."
        var result: String = text
        while (result.isNotEmpty() && font.width(result + suffix) > maxWidth) result = result.dropLast(1)
        return result + suffix
    }

    private fun isInside(mouseX: Double, mouseY: Double, x: Int, y: Int, width: Int, height: Int): Boolean =
        mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height

    private class LootCoinText {
        private val text = StringBuilder()
        private val formatter = Formatter(text)

        fun signed(coins: Long): String = when {
            coins > 0 -> "+${format(coins)}"
            coins < 0 -> "-${format(Math.abs(coins))}"
            else -> "0"
        }

        fun format(coins: Long): String {
            val absolute = Math.abs(coins)
            return when {
                absolute >= 1_000_000_000 -> decimal("%.2fb", absolute / 1_000_000_000.0)
                absolute >= 1_000_000 -> decimal("%.2fm", absolute / 1_000_000.0)
                absolute >= 1_000 -> decimal("%.1fk", absolute / 1_000.0)
                else -> absolute.toString()
            }
        }

        private fun decimal(pattern: String, value: Double): String {
            text.setLength(0)
            formatter.format(pattern, value)
            return text.toString()
        }
    }
}
