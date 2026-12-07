package me.obbyaddons.client.gui

import it.unimi.dsi.fastutil.booleans.BooleanConsumer
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbCollection
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

internal class BreadcrumbCollectionSettingsScreen(
    private val detail: BreadcrumbScreen,
    private val browser: Screen,
    private val collection: BreadcrumbCollection,
) : Screen(Component.literal("Manage collection")) {

    override fun init() {
        val y = (height - 152) / 2 + 32
        button("Rename", y) {
            minecraft.gui.setScreen(BreadcrumbCollectionNameScreen(detail, collection.name, "Rename collection") {
                BreadcrumbFeature.collections.rename(collection.id, it)
                null
            })
        }
        button("Choose cover", y + 24) {
            minecraft.gui.setScreen(BreadcrumbScreen(this, pickerTitle = "Choose a cover screenshot") { breadcrumb ->
                change("Cover updated.") { BreadcrumbFeature.collections.setCover(collection.id, breadcrumb.id) }
            })
        }
        button("Clear custom cover", y + 48) {
            change("Custom cover cleared.") { BreadcrumbFeature.collections.setCover(collection.id, null) }
        }.active = collection.coverId != null
        button("Delete collection", y + 72, ::confirmDelete)
        button("Back", y + 96, ::onClose)
    }

    private fun change(message: String, destination: Screen = detail, work: () -> Unit) {
        BreadcrumbFeature.runTask(minecraft, work) { result ->
            BreadcrumbFeature.notify(minecraft, if (result.isSuccess) message else "Could not update the collection.")
        }
        minecraft.gui.setScreen(destination)
    }

    private fun confirmDelete() {
        minecraft.gui.setScreen(ConfirmScreen(BooleanConsumer { confirmed ->
            if (confirmed) {
                change("Collection deleted.", browser) { BreadcrumbFeature.collections.delete(collection.id) }
            } else minecraft.gui.setScreen(this)
        }, Component.literal("Delete this collection?"),
            Component.literal("Its breadcrumbs and screenshots will stay in All Breadcrumbs.")))
    }

    private fun button(label: String, y: Int, action: () -> Unit): Button =
        addRenderableWidget(Button.builder(Component.literal(label)) { action() }
            .bounds((width - 184) / 2, y, 184, 20).build())

    override fun repositionElements() = rebuildWidgets()
    override fun onClose() = minecraft.gui.setScreen(detail)
    override fun isPauseScreen() = false

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        val y = (height - 152) / 2
        graphics.fill(width / 2 - 102, y, width / 2 + 102, y + 153, 0xF0181818.toInt())
        graphics.fill(width / 2 - 102, y, width / 2 + 102, y + 2, BREADCRUMB_ACCENT)
        graphics.centeredText(font, font.plainSubstrByWidth(collection.name, 184), width / 2, y + 13, -1)
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }
}
