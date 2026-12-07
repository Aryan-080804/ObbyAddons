package me.obbyaddons.client.gui

import me.obbyaddons.feature.Feature
import me.obbyaddons.feature.FeatureManager
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import java.util.Locale
import java.util.function.BooleanSupplier
import java.util.function.DoubleConsumer
import java.util.function.Function

class ObbyAddonsScreen : Screen(Component.literal("ObbyAddons")) {
    private var activeWindow: SettingsWindow? = null
    private var searchBox: EditBox? = null
    private val visibleFeatures = arrayOfNulls<Feature>(panels.maxOf { it.entries.size })

    override fun init() {
        val frameX = (width - SEARCH_WIDTH) / 2
        val frameY = height - 34
        val box = EditBox(font, frameX + (SEARCH_WIDTH - 200) / 2, frameY + (SEARCH_HEIGHT - font.lineHeight) / 2,
            200, font.lineHeight, Component.literal("Search"))
        box.setHint(Component.literal("Search features..."))
        box.setMaxLength(50)
        box.setBordered(false)
        box.setTextColor(-1)
        box.setCentered(true)
        searchBox = box
        addRenderableWidget(box)
        val breadcrumbsX = if (width >= 320) maxOf(244, width - 98) else width - 98
        val breadcrumbsY = if (width >= 320) 8 else height - 57
        addRenderableWidget(Button.builder(Component.literal("Breadcrumbs")) {
            minecraft.gui.setScreen(BreadcrumbScreen(this))
        }.bounds(breadcrumbsX, breadcrumbsY, width - breadcrumbsX - 8, 20).build())
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        drawSearchBackground(graphics)
        super.extractRenderState(graphics, mouseX, mouseY, delta)
        val search = searchText()
        for (panel in panels) {
            var count = 0
            for (entry in panel.entries) {
                val feature = matchingFeature(entry, search) ?: continue
                visibleFeatures[count++] = feature
            }
            drawPanelBase(graphics, panel, HEADER_HEIGHT + count * ROW_HEIGHT)
            for (index in 0 until count) {
                val feature = checkNotNull(visibleFeatures[index])
                visibleFeatures[index] = null
                drawFeatureRow(graphics, feature, panel.x, PANEL_Y + HEADER_HEIGHT + index * ROW_HEIGHT, mouseX, mouseY)
            }
        }
        activeWindow?.render?.draw(this, graphics, mouseX, mouseY)
    }

    private fun rowAt(x: Double, y: Double): Row? {
        if (y < PANEL_Y + HEADER_HEIGHT) return null
        val search = searchText()
        for (panel in panels) {
            if (!(x >= panel.x && x < panel.x + PANEL_WIDTH)) continue
            var top = PANEL_Y + HEADER_HEIGHT
            for (entry in panel.entries) {
                val feature = matchingFeature(entry, search) ?: continue
                if (y >= top && y < top + ROW_HEIGHT) return Row(entry, feature)
                top += ROW_HEIGHT
            }
        }
        return null
    }

    private fun matchingFeature(entry: Entry, search: String): Feature? {
        val feature = FeatureManager.getFeature(entry.name) ?: return null
        if (search.isEmpty() || feature.name.lowercase(Locale.ROOT).contains(search) || entry.alias.contains(search)) {
            return feature
        }
        return null
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val x = event.x()
        val y = event.y()
        val button = event.button()
        val window = activeWindow
        if (window != null) {
            if (button == 1 && window.close.test(x, y)) {
                activeWindow = null
                return true
            }
            if (window.click.click(x, y, button)) return true
            if (button == 1 && window.header.test(x, y)) {
                window.startDrag.accept(x, y)
                return true
            }
        }

        val row = rowAt(x, y)
        if (row != null) {
            if (button == 1) {
                row.feature.toggle()
                return true
            }
            if (button == 3) {
                val settingsScreen = row.entry.settingsScreen
                if (settingsScreen != null && minecraft != null) {
                    minecraft.setScreenAndShow(settingsScreen.apply(this))
                    return true
                }
                val settings = row.entry.settings
                if (settings != null) {
                    activeWindow = settings.open(width, height)
                    return true
                }
            }
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        val window = activeWindow
        if (window != null) {
            val slider = window.slider
            if (slider != null && slider.dragging.asBoolean) {
                slider.drag.accept(event.x())
                return true
            }
            if (window.dragging.asBoolean) {
                window.dragTo.accept(event.x(), event.y())
                return true
            }
        }
        return super.mouseDragged(event, dragX, dragY)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        val window = activeWindow
        if (window != null) {
            val slider = window.slider
            val sliding = slider != null && slider.dragging.asBoolean
            val dragging = window.dragging.asBoolean
            if (sliding) slider!!.stop.run()
            if (dragging) window.stopDrag.run()
            if (sliding || dragging) return true
        }
        return super.mouseReleased(event)
    }

    private fun drawSearchBackground(graphics: GuiGraphicsExtractor) {
        if (searchBox == null) return
        val frameX = (width - SEARCH_WIDTH) / 2
        val frameY = height - 34
        graphics.fill(frameX - 3, frameY, frameX + SEARCH_WIDTH + 3, frameY + SEARCH_HEIGHT, 0xF0181818.toInt())
        graphics.fill(frameX - 3, frameY, frameX + SEARCH_WIDTH + 3, frameY + 3, PURPLE)
    }

    private fun searchText(): String = searchBox?.value.orEmpty().trim { it <= ' ' }.lowercase(Locale.ROOT)

    private fun drawPanelBase(graphics: GuiGraphicsExtractor, panel: Panel, height: Int) {
        val x = panel.x
        val y = PANEL_Y
        graphics.fill(x, y, x + PANEL_WIDTH, y + height, 0xE6141414.toInt())
        graphics.fill(x, y, x + PANEL_WIDTH, y + 2, PURPLE)
        graphics.fill(x, y + 2, x + PANEL_WIDTH, y + HEADER_HEIGHT, 0xF0202020.toInt())
        graphics.text(font, panel.title, x + (PANEL_WIDTH - font.width(panel.title)) / 2, y + 6, -1, true)
    }

    private fun drawFeatureRow(graphics: GuiGraphicsExtractor, feature: Feature, x: Int, y: Int, mouseX: Int, mouseY: Int) {
        val hovered = mouseX >= x && mouseX < x + PANEL_WIDTH && mouseY >= y && mouseY < y + ROW_HEIGHT
        val color = when {
            feature.isEnabled -> 0xFF3B0764.toInt()
            hovered -> 0xE62A2A2A.toInt()
            else -> 0xE61A1A1A.toInt()
        }
        graphics.fill(x, y, x + PANEL_WIDTH, y + ROW_HEIGHT, color)
        if (feature.isEnabled) graphics.fill(x, y, x + 2, y + ROW_HEIGHT, PURPLE)
        graphics.text(font, feature.name, x + 6, y + 5, -1, true)
    }

    private fun interface WindowFactory { fun open(width: Int, height: Int): SettingsWindow }
    private fun interface RenderWindow { fun draw(screen: Screen, graphics: GuiGraphicsExtractor, x: Int, y: Int) }
    private fun interface PointTest { fun test(x: Double, y: Double): Boolean }
    private fun interface PointAction { fun accept(x: Double, y: Double) }
    private fun interface ClickAction { fun click(x: Double, y: Double, button: Int): Boolean }

    private class Entry(
        val name: String, alias: String = "", val settings: WindowFactory? = null,
        val settingsScreen: Function<Screen, Screen>? = null,
    ) {
        val alias = alias.lowercase(Locale.ROOT)
    }
    private class Panel(val title: String, val x: Int, val entries: Array<Entry>)
    private class Row(val entry: Entry, val feature: Feature)
    private class Slider(val dragging: BooleanSupplier, val drag: DoubleConsumer, val stop: Runnable)
    private class SettingsWindow(
        val render: RenderWindow, val close: PointTest, val header: PointTest, val click: ClickAction,
        val startDrag: PointAction, val dragging: BooleanSupplier, val dragTo: PointAction, val stopDrag: Runnable,
        val slider: Slider? = null,
    )

    private companion object {
        private const val PANEL_X = 8
        private const val PANEL_Y = 8
        private const val PANEL_WIDTH = 110
        private const val HEADER_HEIGHT = 18
        private const val ROW_HEIGHT = 17
        private const val SEARCH_WIDTH = 220
        private const val SEARCH_HEIGHT = 26
        private const val PURPLE = 0xFF7C3AED.toInt()

        private val panels = arrayOf(
            Panel("GENERAL", PANEL_X, arrayOf(
                Entry("Chat Cleaner", settings = { w, h -> chatWindow(w, h) }),
                Entry("Pearl Trajectory"),
                Entry("Term Ult Enchant", settings = { w, h -> terminatorWindow(w, h) }),
                Entry("Fishing Pet Helper", settings = { w, h -> fishingWindow(w, h) }),
                Entry("Pet Menu Keybinds"),
                Entry("Lootshare Tracker", settingsScreen = { parent -> LootshareSettingsScreen(parent) }),
                Entry("Fishing Hotspot Locator", settings = { w, h -> hotspotWindow(w, h) }),
                Entry("Command Keybinds", settingsScreen = { parent -> CommandKeybindsScreen(parent) }),
            )),
            Panel("DUNGEONS", PANEL_X + PANEL_WIDTH + 8, arrayOf(
                Entry("Storm Features", settings = { w, h -> stormWindow(w, h) }),
                Entry("Explosive Arrow", "damage tracker", { w, h -> arrowWindow(w, h) }),
                Entry("Click Prot Display", settings = { w, h -> terminalWindow(w, h) }),
                Entry("Dungeon Run Tracker", settings = { w, h -> trackerWindow(w, h) }),
                Entry("Item Highlight"),
                Entry("M7 Arch Bows"),
            )),
        )

        private fun chatWindow(width: Int, height: Int): SettingsWindow {
            val window = ChatCleanerSettingsWindow((width - 145) / 2, (height - 82) / 2)
            return SettingsWindow(
                { screen, graphics, x, y -> window.render(screen, graphics, x, y) },
                { x, y -> window.isCloseButtonHovered(x, y) }, { x, y -> window.isHeaderHovered(x, y) },
                { x, y, button -> window.handleClick(x, y, button) },
                { x, y -> window.startDragging(x, y) }, { window.isDragging() },
                { x, y -> window.dragTo(x, y) }, { window.stopDragging() })
        }

        private fun terminatorWindow(width: Int, height: Int): SettingsWindow {
            val window = TerminatorOverlaySettingsWindow((width - 190) / 2, (height - 40) / 2)
            return SettingsWindow(
                { screen, graphics, x, y -> window.render(screen, graphics, x, y) },
                { x, y -> window.isCloseButtonHovered(x, y) }, { x, y -> window.isHeaderHovered(x, y) },
                { x, y, button -> window.handleClick(x, y, button) },
                { x, y -> window.startDragging(x, y) }, { window.isDragging() },
                { x, y -> window.dragTo(x, y) }, { window.stopDragging() })
        }

        private fun stormWindow(width: Int, height: Int): SettingsWindow {
            val window = StormSettingsWindow((width - 190) / 2, (height - 200) / 2)
            return SettingsWindow(
                { screen, graphics, x, y -> window.render(screen, graphics, x, y) },
                { x, y -> window.isCloseButtonHovered(x, y) }, { x, y -> window.isHeaderHovered(x, y) },
                { x, y, button -> window.handleClick(x, y, button) },
                { x, y -> window.startDragging(x, y) }, { window.isDragging() },
                { x, y -> window.dragTo(x, y) }, { window.stopDragging() },
                Slider({ window.isSliderDragging() }, { x -> window.dragSlider(x) }, { window.stopSliderDragging() }))
        }

        private fun arrowWindow(width: Int, height: Int): SettingsWindow {
            val window = ExplosiveArrowSettingsWindow((width - 190) / 2, (height - 60) / 2)
            return SettingsWindow(
                { screen, graphics, x, y -> window.render(screen, graphics, x, y) },
                { x, y -> window.isCloseButtonHovered(x, y) }, { x, y -> window.isHeaderHovered(x, y) },
                { x, y, button -> window.handleClick(x, y, button) },
                { x, y -> window.startDragging(x, y) }, { window.isDragging() },
                { x, y -> window.dragTo(x, y) }, { window.stopDragging() })
        }

        private fun terminalWindow(width: Int, height: Int): SettingsWindow {
            val window = TerminalClickTimerSettingsWindow((width - 190) / 2, (height - 60) / 2)
            return SettingsWindow(
                { screen, graphics, x, y -> window.render(screen, graphics, x, y) },
                { x, y -> window.isCloseButtonHovered(x, y) }, { x, y -> window.isHeaderHovered(x, y) },
                { x, y, button -> window.handleClick(x, y, button) },
                { x, y -> window.startDragging(x, y) }, { window.isDragging() },
                { x, y -> window.dragTo(x, y) }, { window.stopDragging() },
                Slider({ window.isSliderDragging() }, { x -> window.dragSlider(x) }, { window.stopSliderDragging() }))
        }

        private fun trackerWindow(width: Int, height: Int): SettingsWindow {
            val window = DungeonRunTrackerSettingsWindow((width - 190) / 2, (height - 40) / 2)
            return SettingsWindow(
                { screen, graphics, x, y -> window.render(screen, graphics, x, y) },
                { x, y -> window.isCloseButtonHovered(x, y) }, { x, y -> window.isHeaderHovered(x, y) },
                { x, y, button -> window.handleClick(x, y, button) },
                { x, y -> window.startDragging(x, y) }, { window.isDragging() },
                { x, y -> window.dragTo(x, y) }, { window.stopDragging() })
        }

        private fun hotspotWindow(width: Int, height: Int): SettingsWindow {
            val window = FishingHotspotSettingsWindow(width, height)
            return SettingsWindow(
                { screen, graphics, x, y -> window.render(screen, graphics, x, y) },
                { x, y -> window.isCloseButtonHovered(x, y) }, { x, y -> window.isHeaderHovered(x, y) },
                { x, y, button -> window.handleClick(x, y, button) },
                { x, y -> window.startDragging(x, y) }, { window.isDragging() },
                { x, y -> window.dragTo(x, y) }, { window.stopDragging() })
        }

        private fun fishingWindow(width: Int, height: Int): SettingsWindow {
            val window = FishingPetHelperSettingsWindow((width - 240) / 2, (height - 140) / 2)
            return SettingsWindow(
                { screen, graphics, x, y -> window.render(screen, graphics, x, y) },
                { x, y -> window.isCloseButtonHovered(x, y) }, { x, y -> window.isHeaderHovered(x, y) },
                { x, y, button -> window.handleClick(x, y, button) },
                { x, y -> window.startDragging(x, y) }, { window.isDragging() },
                { x, y -> window.dragTo(x, y) }, { window.stopDragging() },
                Slider({ window.isSliderDragging() }, { x -> window.dragSlider(x) }, { window.stopSliderDragging() }))
        }
    }
}
