package me.obbyaddons.client.gui

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.clickprot.TerminalClickTimerSettings
import me.obbyaddons.client.features.dungeon.explosivearrow.ExplosiveArrowSettings
import me.obbyaddons.client.features.dungeon.storm.StormSettings
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunTrackerSettings
import me.obbyaddons.client.features.general.lootshare.LootshareHud
import me.obbyaddons.lootshare.LootshareHudLayout
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

class HudEditorScreen(private val parent: Screen?) : Screen(Component.literal("ObbyAddons HUD Editor")) {
    constructor() : this(null)

    private var draggedPreviews = 0
    private var draggingLootshare = false
    private var resizingLootshare = false
    private var resizeStartX = 0.0
    private var resizeStartY = 0.0
    private var resizeStartScale = 0f
    private var dragOffsetX = 0.0
    private var dragOffsetY = 0.0

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        drawSingleLinePreview(graphics, Preview.STORM.lines[0], StormSettings.stormTimerX, StormSettings.stormTimerY,
            StormSettings.stormTimerScale, StormSettings.stormTimerColor, mouseX, mouseY, isDragging(Preview.STORM))
        drawSingleLinePreview(graphics, Preview.DEATH.lines[0], StormSettings.stormDeathTimerX, StormSettings.stormDeathTimerY,
            StormSettings.stormDeathTimerScale, StormSettings.stormDeathTimerColor, mouseX, mouseY, isDragging(Preview.DEATH))
        drawSingleLinePreview(graphics, Preview.LAST_BREATH.lines[0], StormSettings.stormLbX, StormSettings.stormLbY,
            StormSettings.stormLbScale, StormSettings.stormLbColor, mouseX, mouseY, isDragging(Preview.LAST_BREATH))
        drawSingleLinePreview(graphics, Preview.EXPLOSIVE_ARROW.lines[0], ExplosiveArrowSettings.damageTrackerX,
            ExplosiveArrowSettings.damageTrackerY, ExplosiveArrowSettings.damageTrackerScale,
            ExplosiveArrowSettings.damageTrackerColor, mouseX, mouseY, isDragging(Preview.EXPLOSIVE_ARROW))
        drawSingleLinePreview(graphics, Preview.TERMINAL.lines[0], TerminalClickTimerSettings.x, TerminalClickTimerSettings.y,
            TerminalClickTimerSettings.scale, TerminalClickTimerSettings.color, mouseX, mouseY, isDragging(Preview.TERMINAL))
        drawMultiLinePreview(graphics, Preview.DUNGEON_RUN.lines, DungeonRunTrackerSettings.x, DungeonRunTrackerSettings.y,
            DungeonRunTrackerSettings.scale, DungeonRunTrackerSettings.color, mouseX, mouseY, isDragging(Preview.DUNGEON_RUN))

        val lootshare = LootshareHud.layout(width, height, font)
        val selected = lootshare.contains(mouseX.toDouble(), mouseY.toDouble()) || draggingLootshare || resizingLootshare
        drawSelectionBackground(graphics, lootshare.x, lootshare.y, lootshare.width, lootshare.height, selected)
        LootshareHud.renderPreview(graphics, font, lootshare)
        val right = lootshare.x + lootshare.width
        val bottom = lootshare.y + lootshare.height
        graphics.fill(right - 8, bottom - 3, right - 1, bottom - 1, PURPLE)
        graphics.fill(right - 3, bottom - 8, right - 1, bottom - 1, PURPLE)
        graphics.text(font, HELP, (width - font.width(HELP)) / 2, height - 20, -1, true)
    }

    private fun drawSingleLinePreview(
        graphics: GuiGraphicsExtractor, text: String, x: Int, y: Int, scale: Float, color: Int,
        mouseX: Int, mouseY: Int, dragging: Boolean,
    ) {
        val previewHeight = Math.round(font.lineHeight * scale)
        val canSelect = dragging || mouseX >= x && mouseY >= y && mouseY <= y + previewHeight
        val previewWidth = if (canSelect) Math.round(font.width(text) * scale) else 0
        val selected = dragging || canSelect && mouseX <= x + previewWidth
        drawSelectionBackground(graphics, x, y, previewWidth, previewHeight, selected)
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        pose.scale(scale, scale)
        graphics.text(font, text, 0, 0, color, true)
        pose.popMatrix()
        if (selected) graphics.fill(x - 3, y - 3, x + previewWidth + 3, y - 2, PURPLE)
    }

    private fun drawMultiLinePreview(
        graphics: GuiGraphicsExtractor, lines: Array<out String>, x: Int, y: Int, scale: Float, color: Int,
        mouseX: Int, mouseY: Int, dragging: Boolean,
    ) {
        val stride = font.lineHeight + 1
        val previewHeight = Math.round(lines.size * stride * scale)
        val canSelect = dragging || mouseX >= x && mouseY >= y && mouseY <= y + previewHeight
        var textWidth = 0
        if (canSelect) {
            for (line in lines) textWidth = maxOf(textWidth, font.width(line))
        }
        val previewWidth = Math.round(textWidth * scale)
        val selected = dragging || canSelect && mouseX <= x + previewWidth
        drawSelectionBackground(graphics, x, y, previewWidth, previewHeight, selected)
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        pose.scale(scale, scale)
        for (index in lines.indices) graphics.text(font, lines[index], 0, index * stride, color, true)
        pose.popMatrix()
        if (selected) graphics.fill(x - 3, y - 3, x + previewWidth + 3, y - 2, PURPLE)
    }

    private fun drawSelectionBackground(
        graphics: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int, selected: Boolean,
    ) {
        if (selected) graphics.fill(x - 3, y - 3, x + width + 3, y + height + 3, SELECTED_BACKGROUND)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() != 1) return super.mouseClicked(event, doubleClick)
        val layout = LootshareHud.layout(width, height, font)
        if (layout.contains(event.x(), event.y())) {
            if (layout.onResizeHandle(event.x(), event.y())) {
                resizingLootshare = true
                resizeStartScale = layout.scale
                resizeStartX = event.x()
                resizeStartY = event.y()
            } else {
                draggingLootshare = true
                setDragOffset(event, layout.x, layout.y)
            }
            return true
        }

        val preview = hoveredPreview(event.x(), event.y()) ?: return super.mouseClicked(event, doubleClick)
        draggedPreviews = draggedPreviews or preview.mask
        setDragOffset(event, preview.x(), preview.y())
        return true
    }

    private fun setDragOffset(event: MouseButtonEvent, x: Int, y: Int) {
        dragOffsetX = event.x() - x
        dragOffsetY = event.y() - y
    }

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        if (draggedPreviews == 0 && !draggingLootshare && !resizingLootshare) {
            return super.mouseDragged(event, dragX, dragY)
        }
        if (resizingLootshare) {
            val contentWidth = LootshareHudLayout.CONTENT_WIDTH
            val contentHeight = LootshareHudLayout.contentHeight(font.lineHeight)
            val dx = event.x() - resizeStartX
            val dy = event.y() - resizeStartY
            val change = (dx * contentWidth + dy * contentHeight) /
                (contentWidth * contentWidth + contentHeight * contentHeight)
            ObbyConfig.get().lootshareScale = LootshareHudLayout.preferredScale(resizeStartScale + change.toFloat())
            clampLootsharePosition()
            return true
        }

        val x = (event.x() - dragOffsetX).toInt()
        val y = (event.y() - dragOffsetY).toInt()
        for (preview in previews) {
            if (isDragging(preview)) {
                clampPreviewPosition(preview, x, y)
                return true
            }
        }
        if (draggingLootshare) {
            val config = ObbyConfig.get()
            config.lootshareX = x
            config.lootshareY = y
            clampLootsharePosition()
            return true
        }
        return super.mouseDragged(event, dragX, dragY)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        for (preview in previews) {
            if (isDragging(preview)) {
                draggedPreviews = draggedPreviews and preview.mask.inv()
                savePreview(preview)
                return true
            }
        }
        if (draggingLootshare || resizingLootshare) {
            draggingLootshare = false
            resizingLootshare = false
            ObbyConfig.save()
            return true
        }
        return super.mouseReleased(event)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontalAmount: Double, verticalAmount: Double): Boolean {
        val change = if (verticalAmount > 0) 0.1f else -0.1f
        if (verticalAmount != 0.0 && LootshareHud.layout(width, height, font).contains(mouseX, mouseY)) {
            val config = ObbyConfig.get()
            config.lootshareScale = LootshareHudLayout.preferredScale(config.lootshareScale + change)
            clampLootsharePosition()
            ObbyConfig.save()
            return true
        }
        val preview = hoveredPreview(mouseX, mouseY)
            ?: return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)
        preview.setScale(Math.max(0.5f, Math.min(3.0f, preview.scale() + change)))
        clampPreviewPosition(preview, preview.x(), preview.y())
        savePreview(preview)
        return true
    }

    override fun onClose() {
        if (draggingLootshare || resizingLootshare) ObbyConfig.save()
        if (parent == null) super.onClose() else minecraft.setScreenAndShow(parent)
    }

    private fun isDragging(preview: Preview): Boolean = draggedPreviews and preview.mask != 0

    private fun hoveredPreview(x: Double, y: Double): Preview? {
        for (preview in previews) {
            val left = preview.x()
            val top = preview.y()
            if (x < left || y < top) continue
            val scale = preview.scale()
            if (contains(x, y, left, top, scaledWidth(preview, scale), scaledHeight(preview, scale))) {
                return preview
            }
        }
        return null
    }

    private fun contains(x: Double, y: Double, left: Int, top: Int, width: Int, height: Int): Boolean =
        x >= left && x <= left + width && y >= top && y <= top + height

    private fun clampLootsharePosition() {
        val layout = LootshareHud.layout(width, height, font)
        val config = ObbyConfig.get()
        config.lootshareX = layout.x
        config.lootshareY = layout.y
    }

    private fun clampPreviewPosition(preview: Preview, x: Int, y: Int) {
        val scale = preview.scale()
        val newX = maxOf(0, minOf(x, width - scaledWidth(preview, scale)))
        val newY = maxOf(0, minOf(y, height - scaledHeight(preview, scale)))
        preview.setPosition(newX, newY)
    }

    private fun scaledWidth(preview: Preview, scale: Float): Int {
        if (preview.lines.size == 1) return Math.round(font.width(preview.lines[0]) * scale)
        var width = 0
        for (line in preview.lines) width = maxOf(width, font.width(line))
        return Math.round(width * scale)
    }

    private fun scaledHeight(preview: Preview, scale: Float): Int {
        val height = if (preview.lines.size == 1) font.lineHeight else preview.lines.size * (font.lineHeight + 1)
        return Math.round(height * scale)
    }

    private fun savePreview(preview: Preview) {
        preview.copyLayoutTo(ObbyConfig.get())
        ObbyConfig.save()
    }

    private enum class Preview(vararg val lines: String) {
        STORM("25.35"),
        DEATH("35.15"),
        LAST_BREATH("5.00"),
        EXPLOSIVE_ARROW("Explosive Arrow: 74,586,293"),
        TERMINAL("400ms"),
        DUNGEON_RUN("M7", "Runs: 8", "Last: 5:12", "Avg: 5:21", "Best: 4:48");

        val mask: Int get() = 1 shl ordinal

        fun x(): Int = when (this) {
            STORM -> StormSettings.stormTimerX
            DEATH -> StormSettings.stormDeathTimerX
            LAST_BREATH -> StormSettings.stormLbX
            EXPLOSIVE_ARROW -> ExplosiveArrowSettings.damageTrackerX
            TERMINAL -> TerminalClickTimerSettings.x
            DUNGEON_RUN -> DungeonRunTrackerSettings.x
        }

        fun y(): Int = when (this) {
            STORM -> StormSettings.stormTimerY
            DEATH -> StormSettings.stormDeathTimerY
            LAST_BREATH -> StormSettings.stormLbY
            EXPLOSIVE_ARROW -> ExplosiveArrowSettings.damageTrackerY
            TERMINAL -> TerminalClickTimerSettings.y
            DUNGEON_RUN -> DungeonRunTrackerSettings.y
        }

        fun scale(): Float = when (this) {
            STORM -> StormSettings.stormTimerScale
            DEATH -> StormSettings.stormDeathTimerScale
            LAST_BREATH -> StormSettings.stormLbScale
            EXPLOSIVE_ARROW -> ExplosiveArrowSettings.damageTrackerScale
            TERMINAL -> TerminalClickTimerSettings.scale
            DUNGEON_RUN -> DungeonRunTrackerSettings.scale
        }

        fun setScale(scale: Float) {
            when (this) {
                STORM -> StormSettings.stormTimerScale = scale
                DEATH -> StormSettings.stormDeathTimerScale = scale
                LAST_BREATH -> StormSettings.stormLbScale = scale
                EXPLOSIVE_ARROW -> ExplosiveArrowSettings.damageTrackerScale = scale
                TERMINAL -> TerminalClickTimerSettings.scale = scale
                DUNGEON_RUN -> DungeonRunTrackerSettings.scale = scale
            }
        }

        fun setPosition(x: Int, y: Int) {
            when (this) {
                STORM -> {
                    StormSettings.stormTimerX = x
                    StormSettings.stormTimerY = y
                }
                DEATH -> {
                    StormSettings.stormDeathTimerX = x
                    StormSettings.stormDeathTimerY = y
                }
                LAST_BREATH -> {
                    StormSettings.stormLbX = x
                    StormSettings.stormLbY = y
                }
                EXPLOSIVE_ARROW -> {
                    ExplosiveArrowSettings.damageTrackerX = x
                    ExplosiveArrowSettings.damageTrackerY = y
                }
                TERMINAL -> {
                    TerminalClickTimerSettings.x = x
                    TerminalClickTimerSettings.y = y
                }
                DUNGEON_RUN -> {
                    DungeonRunTrackerSettings.x = x
                    DungeonRunTrackerSettings.y = y
                }
            }
        }

        fun copyLayoutTo(config: ObbyConfig) {
            val x = x()
            val y = y()
            val scale = scale()
            when (this) {
                STORM -> {
                    config.stormTimerX = x
                    config.stormTimerY = y
                    config.stormTimerScale = scale
                }
                DEATH -> {
                    config.stormDeathTimerX = x
                    config.stormDeathTimerY = y
                    config.stormDeathTimerScale = scale
                }
                LAST_BREATH -> {
                    config.stormLbX = x
                    config.stormLbY = y
                    config.stormLbScale = scale
                }
                EXPLOSIVE_ARROW -> {
                    config.explosiveArrowDamageTrackerX = x
                    config.explosiveArrowDamageTrackerY = y
                    config.explosiveArrowDamageTrackerScale = scale
                }
                TERMINAL -> {
                    config.terminalClickTimerX = x
                    config.terminalClickTimerY = y
                    config.terminalClickTimerScale = scale
                }
                DUNGEON_RUN -> {
                    config.dungeonRunTrackerX = x
                    config.dungeonRunTrackerY = y
                    config.dungeonRunTrackerScale = scale
                }
            }
        }
    }

    private companion object {
        private const val PURPLE = 0xFF7C3AED.toInt()
        private const val SELECTED_BACKGROUND = 0x553B0764
        private const val HELP = "Drag to move • Scroll or drag the Lootshare corner to resize"

        private val previews = Preview.values()
    }
}
