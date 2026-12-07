package me.obbyaddons.client.gui

import it.unimi.dsi.fastutil.booleans.BooleanConsumer
import me.obbyaddons.client.features.general.breadcrumbs.Breadcrumb
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractScrollArea
import net.minecraft.client.gui.components.AbstractTextAreaWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.UUID

internal class BreadcrumbDetailScreen(
    private val parent: BreadcrumbScreen,
    private var entry: Breadcrumb,
    private val collectionId: UUID? = null,
) : Screen(Component.literal("Breadcrumb")) {
    private var image: BreadcrumbImage? = null
    private val id = entry.id
    private val timestamp = entry.displayTimestamp()
    private val noteHeight get() = minOf(67, maxOf(32, height / 4))
    private val noteTop get() = height - (if (collectionId == null) 34 else 58) - noteHeight

    override fun added() {
        image = BreadcrumbImage(minecraft, entry).also { it.load(thumbnail = false) }
    }

    override fun removed() {
        image?.release()
        image = null
    }

    override fun init() {
        val noteWidth = minOf(500, width - 24)
        addRenderableWidget(Note((width - noteWidth) / 2, noteTop, noteWidth, noteHeight))
        val w = minOf(92, (width - 16) / 4)
        val x = (width - w * 4) / 2
        footer("Back", x, w, ::onClose)
        footer("Edit note", x + w, w) {
            minecraft.gui.setScreen(BreadcrumbNoteScreen(this, entry.note, timestamp) { note, _ -> edit(note) })
        }
        footer("Collections", x + w * 2, w, ::editMemberships)
        footer("Delete", x + w * 3, w, ::confirmDelete)
        if (collectionId != null) {
            addRenderableWidget(Button.builder(Component.literal("Remove from this collection")) { removeMembership() }
                .bounds((width - 160) / 2, height - 49, 160, 20).build())
        }
    }

    override fun repositionElements() = rebuildWidgets()

    private fun footer(label: String, x: Int, w: Int, action: () -> Unit) {
        addRenderableWidget(Button.builder(Component.literal(label)) { action() }
            .bounds(x, height - 25, w - 3, 20).build())
    }

    private fun edit(note: String) {
        BreadcrumbFeature.runTask(minecraft, { BreadcrumbFeature.storage.edit(id, note) }) { result ->
            result.onSuccess {
                entry = it
                if (minecraft.gui.screen() === this) rebuildWidgets()
            }
            BreadcrumbFeature.notify(minecraft, if (result.isSuccess) "Note updated." else "Could not update the note.")
        }
    }

    private fun editMemberships() {
        minecraft.gui.setScreen(BreadcrumbMembershipScreen(this, id, emptySet()) { selected ->
            BreadcrumbFeature.runTask(minecraft, { BreadcrumbFeature.collections.setMemberships(id, selected) }) { result ->
                BreadcrumbFeature.notify(minecraft,
                    if (result.isSuccess) "Collections updated." else "Could not update collections.")
            }
        })
    }

    private fun removeMembership() {
        val collection = collectionId ?: return
        BreadcrumbFeature.runTask(minecraft, { BreadcrumbFeature.collections.setMember(collection, id, false) }) { result ->
            BreadcrumbFeature.notify(minecraft,
                if (result.isSuccess) "Removed from collection." else "Could not remove from collection.")
        }
        onClose()
    }

    private fun confirmDelete() {
        val confirm = ConfirmScreen(BooleanConsumer { confirmed ->
            if (confirmed) {
                BreadcrumbFeature.runTask(minecraft, { BreadcrumbFeature.storage.delete(id) }) { result ->
                    BreadcrumbFeature.notify(minecraft,
                        if (result.isSuccess) "Breadcrumb deleted." else "Could not delete the breadcrumb.")
                }
                minecraft.gui.setScreen(parent)
            } else {
                minecraft.gui.setScreen(this)
            }
        }, Component.literal("Delete this breadcrumb?"), Component.literal(timestamp))
        minecraft.gui.setScreen(confirm)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        graphics.centeredText(font, timestamp, width / 2, 9, -1)
        graphics.fill(12, 22, width - 12, 23, BREADCRUMB_ACCENT)
        val screenshot = image
        if (screenshot != null && !screenshot.draw(graphics, 12, 28, width - 24, (noteTop - 34).coerceAtLeast(1))) {
            graphics.centeredText(font, screenshot.status, width / 2, 38, -1)
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }

    override fun onClose() = minecraft.gui.setScreen(parent)
    override fun isPauseScreen() = false

    private inner class Note(x: Int, y: Int, width: Int, height: Int) : AbstractTextAreaWidget(
        x, y, width, height, Component.literal(entry.note.ifBlank { "No note" }),
        AbstractScrollArea.defaultSettings(width),
    ) {
        private val lines = font.split(message, width - 20)
        override fun getInnerHeight() = lines.size * font.lineHeight
        override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
            for ((index, line) in lines.withIndex()) {
                val y = innerTop + index * font.lineHeight
                if (withinContentAreaTopBottom(y, y + font.lineHeight)) graphics.text(font, line, innerLeft, y, -1)
            }
        }
        override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    }
}
