package me.obbyaddons.client.features.general.lootshare

import me.obbyaddons.ObbyAddons
import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunStats
import me.obbyaddons.client.gui.HudEditorScreen
import me.obbyaddons.lootshare.LootshareHudLayout
import me.obbyaddons.lootshare.LootshareHudSummary
import me.obbyaddons.lootshare.LootshareStats
import me.obbyaddons.lootshare.LootshareStats.Item
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import java.util.Locale

object LootshareHud {
    private data class Line(val text: Component, val color: Int? = null)
    private data class DisplayRow(val item: Item, val quantity: String, val value: String)

    private val title = Component.literal("Lootshare Tracker").withStyle(ChatFormatting.BOLD)
    private val totalLabel = Component.literal("Total Value").withStyle(ChatFormatting.BOLD)
    private var advancedLines = emptyList<Line>()
    private val previewRows = listOf(
        previewRow("Box of Junk", 6, 720_000.0),
        previewRow("Titanoboa Shed", 1, 520_000.0),
        previewRow("Blue Ring", 4, 280_000.0),
        previewRow("Alligator Skin", 3, 180_000.0),
        previewRow("Ink Splat", 2, 95_000.0),
        previewRow("Bronze Bowl", 4, 62_000.0),
        previewRow("Enchanted Lily Pad", 24, 48_000.0),
    )

    private var renderedSecond = -1L
    private var summary: LootshareHudSummary? = null
    private var rows = emptyList<DisplayRow>()
    private var total = ""
    private var lifetime = false
    private var verifiedOnly = false

    @JvmStatic
    fun invalidate() {
        summary = null
        renderedSecond = -1
    }

    @JvmStatic
    fun init(stats: LootshareStats) {
        HudElementRegistry.addLast(ObbyAddons.id("lootshare_tracker")) { graphics, _ ->
            val client = Minecraft.getInstance()
            val config = ObbyConfig.get()
            if (!config.lootshareEnabled || !config.lootshareHudEnabled || client.player == null ||
                client.gui.screen() is HudEditorScreen
            ) return@addLast

            graphics.pose().pushMatrix()
            if (config.lootshareAdvancedHud) {
                graphics.pose().translate(config.lootshareX.toFloat(), config.lootshareY.toFloat())
                graphics.pose().scale(config.lootshareScale, config.lootshareScale)
                val now = System.currentTimeMillis()
                if (now / 1000 != renderedSecond) {
                    renderedSecond = now / 1000
                    advancedLines = buildAdvancedLines(stats, config, now)
                }
                var y = 0
                for (line in advancedLines) {
                    graphics.text(client.font, line.text, 0, y, line.color?.or(0xFF000000.toInt())
                        ?: config.lootshareColor, true)
                    y += client.font.lineHeight + 1
                }
            } else {
                if (summary == null || lifetime != config.lootshareLifetime ||
                    verifiedOnly != !config.lootshareExperimental
                ) {
                    lifetime = config.lootshareLifetime
                    verifiedOnly = !config.lootshareExperimental
                    val updated = LootshareHudSummary.from(stats.items(lifetime, verifiedOnly))
                    summary = updated
                    rows = updated.topItems.map { item ->
                        DisplayRow(item, "x${item.quantity()}", value(item.value(), item.pricedQuantity(),
                            item.quantity(), "Unpriced"))
                    }
                    total = if (updated.totalQuantity == 0L) "0" else
                        value(updated.totalValue, updated.pricedQuantity, updated.totalQuantity, "Unavailable")
                }
                val window = client.window
                applyLayout(graphics, layout(window.guiScaledWidth, window.guiScaledHeight, client.font))
                renderSummary(graphics, client.font, config.lootshareColor, rows, total, lifetime)
            }
            graphics.pose().popMatrix()
        }
    }

    @JvmStatic
    fun layout(screenWidth: Int, screenHeight: Int, font: Font): LootshareHudLayout {
        val config = ObbyConfig.get()
        return LootshareHudLayout.fit(config.lootshareX, config.lootshareY, config.lootshareScale,
            screenWidth, screenHeight, font.lineHeight)
    }

    @JvmStatic
    fun renderPreview(graphics: GuiGraphicsExtractor, font: Font, layout: LootshareHudLayout) {
        val config = ObbyConfig.get()
        graphics.pose().pushMatrix()
        applyLayout(graphics, layout)
        renderSummary(graphics, font, config.lootshareColor, previewRows, "1.9M", config.lootshareLifetime)
        graphics.pose().popMatrix()
    }

    private fun applyLayout(graphics: GuiGraphicsExtractor, layout: LootshareHudLayout) {
        graphics.pose().translate(layout.x.toFloat(), layout.y.toFloat())
        graphics.pose().scale(layout.scale, layout.scale)
    }

    private fun previewRow(name: String, quantity: Long, value: Double): DisplayRow =
        DisplayRow(Item(name, quantity, quantity, value, null), "x$quantity", coins(value))

    private fun renderSummary(
        graphics: GuiGraphicsExtractor, font: Font, color: Int, rows: List<DisplayRow>, total: String, lifetime: Boolean,
    ) {
        val stride = font.lineHeight + 3
        var y = stride + 3
        val right = LootshareHudLayout.CONTENT_WIDTH
        graphics.text(font, title, 0, 0, color, true)
        graphics.fill(0, stride - 1, right, stride, 0xAA7C3AED.toInt())
        rightAlign(graphics, font, if (lifetime) "Lifetime" else "Session · Inventory", right, 0, 0xFFBBBBBB.toInt())
        if (rows.isEmpty()) {
            graphics.text(font, "No recorded rewards", 0, y, 0xFFB0B0B0.toInt(), true)
            y += stride
        }
        for (row in rows) {
            val item = row.item
            val name = item.name()
            val displayName = if (font.width(name) > 116) font.plainSubstrByWidth(name, 116 - font.width("…")) + "…" else name
            val nameColor = item.color()?.or(0xFF000000.toInt()) ?: color
            graphics.text(font, displayName, 0, y, nameColor, true)
            rightAlign(graphics, font, row.quantity, 164, y, color)
            rightAlign(graphics, font, row.value, right, y, color)
            y += stride
        }
        graphics.fill(0, y, right, y + 1, 0xAA7C3AED.toInt())
        graphics.text(font, totalLabel, 0, y + 4, color, true)
        rightAlign(graphics, font, total, right, y + 4, 0xFFFFD278.toInt())
    }

    private fun value(coins: Double, priced: Long, quantity: Long, fallback: String): String =
        if (priced == 0L) fallback else coins(coins) + if (priced < quantity) "+" else ""

    private fun rightAlign(graphics: GuiGraphicsExtractor, font: Font, value: String, x: Int, y: Int, color: Int) {
        graphics.text(font, value, x - font.width(value), y, color, true)
    }

    private fun buildAdvancedLines(stats: LootshareStats, config: ObbyConfig, now: Long): List<Line> {
        val result = ArrayList<Line>()
        result.add(line("Lootshare Tracker · " + if (config.lootshareLifetime) "Lifetime" else "Session · Inventory"))
        val verifiedOnly = !config.lootshareExperimental
        result.add(line(if (verifiedOnly) "Verified only" else "Experimental · includes inferred rewards"))
        val items = stats.items(config.lootshareLifetime, verifiedOnly)
        val announced = stats.announced(config.lootshareLifetime)
        if (announced.isNotEmpty()) {
            result.add(line("Announced shards · destination unknown"))
            announced.entries.stream().sorted(compareBy { it.key }).limit(8)
                .forEach { result.add(line("${it.key} x${it.value}")) }
            if (announced.size > 8) result.add(line("+${announced.size - 8} more announced shard types"))
        }
        if (items.isEmpty()) {
            result.add(line(if (verifiedOnly) "No verified drops" else "No attributed drops"))
            return result
        }
        items.stream().sorted(compareByDescending<Item> { it.value() }.thenBy { it.name() }).limit(8).forEach { item ->
            var text = "${item.name()} x${item.quantity()}"
            if (config.lootshareShowValues) {
                text += if (item.pricedQuantity() == 0L) " · Unpriced" else " · " + coins(item.value()) +
                    if (item.pricedQuantity() < item.quantity()) " (partial)" else ""
            }
            if (item.inferredQuantity() > 0) text += " · ${item.inferredQuantity()} inferred"
            if (item.sackQuantity() > 0) text += " · ${item.sackQuantity()} sack"
            result.add(Line(Component.literal(text), item.color()))
        }
        if (items.size > 8) result.add(line("+${items.size - 8} more item types"))
        val quantity = items.sumOf { it.quantity() }
        val priced = items.sumOf { it.pricedQuantity() }
        val value = items.stream().mapToDouble { it.value() }.sum()
        val partial = if (priced < quantity) " (partial)" else ""
        if (config.lootshareShowValues) {
            result.add(line("Estimated loot value " + if (priced == 0L) "Unavailable" else coins(value) + partial))
        }
        if (!verifiedOnly && items.any { it.inferredQuantity() > 0 }) {
            val inferred = items.sumOf { it.inferredQuantity() }
            val inferredValue = items.stream().mapToDouble { it.inferredValue() }.sum()
            result.add(line("Verified x${quantity - inferred} · Inferred x$inferred"))
            if (config.lootshareShowValues && items.any { it.inferredValue() > 0 }) {
                result.add(line("Priced inferred loot " + coins(inferredValue)))
            }
        }
        val sessionStart = stats.sessionStart(verifiedOnly)
        if (!config.lootshareLifetime && sessionStart > 0) {
            val elapsed = maxOf(0, now - sessionStart)
            if (config.lootshareShowDuration) result.add(line("Session " + DungeonRunStats.formatTime(elapsed)))
            if (config.lootshareShowRate && priced > 0 && elapsed >= 1000) {
                result.add(line("Value/hr " + coins(value * 3_600_000 / elapsed) + partial))
            }
        }
        return result
    }

    private fun line(text: String) = Line(Component.literal(text))

    private fun coins(value: Double): String = when ((minOf(3.0, Math.log10(maxOf(1.0, value)) / 3)).toInt()) {
        3 -> String.format(Locale.ROOT, "%.1fB", value / 1e9)
        2 -> String.format(Locale.ROOT, "%.1fM", value / 1e6)
        1 -> String.format(Locale.ROOT, "%.1fK", value / 1e3)
        else -> String.format(Locale.ROOT, "%.0f", value)
    }
}
