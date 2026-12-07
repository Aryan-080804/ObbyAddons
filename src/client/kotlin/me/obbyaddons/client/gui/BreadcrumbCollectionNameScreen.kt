package me.obbyaddons.client.gui

import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbCollection
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.UUID

internal class BreadcrumbCollectionNameScreen(
    private val parent: Screen,
    initialName: String,
    title: String,
    private val onCreated: (UUID) -> Unit = {},
    private val saveName: (String) -> UUID?,
) : Screen(Component.literal(title)) {
    private var draft = initialName
    private var saving = false
    private lateinit var input: EditBox

    override fun init() {
        val w = minOf(240, width - 24)
        val x = (width - w) / 2
        val y = height / 2
        input = EditBox(font, x, y - 12, w, 20, Component.literal("Collection name"))
        input.setHint(Component.literal("Collection name"))
        input.setMaxLength(BreadcrumbCollection.MAX_NAME_LENGTH)
        input.value = draft
        val save = Button.builder(Component.literal("Save")) { submit() }
            .bounds(x, y + 16, (w - 8) / 2, 20).build()
        save.active = !saving && BreadcrumbCollection.validName(draft.trim())
        input.setResponder {
            draft = it
            save.active = !saving && BreadcrumbCollection.validName(it.trim())
        }
        addRenderableWidget(input)
        addRenderableWidget(save)
        addRenderableWidget(Button.builder(Component.literal("Cancel")) { onClose() }
            .bounds(x + (w + 8) / 2, y + 16, (w - 8) / 2, 20).build())
    }

    private fun submit() {
        if (saving) return
        saving = true
        val name = draft.trim()
        rebuildWidgets()
        BreadcrumbFeature.runTask(minecraft, { saveName(name) }) { result ->
            saving = false
            if (minecraft.gui.screen() === this) {
                if (result.isSuccess) {
                    result.getOrNull()?.let(onCreated)
                    onClose()
                } else rebuildWidgets()
            }
            if (result.isFailure) BreadcrumbFeature.notify(minecraft, "Could not save the collection.")
        }
    }

    override fun setInitialFocus() = setInitialFocus(input)
    override fun repositionElements() = rebuildWidgets()
    override fun onClose() {
        if (!saving) minecraft.gui.setScreen(parent)
    }

    override fun isPauseScreen() = false

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        val w = minOf(256, width - 8)
        val x = (width - w) / 2
        val y = height / 2
        graphics.fill(x, y - 38, x + w, y + 44, 0xF0181818.toInt())
        graphics.fill(x, y - 38, x + w, y - 36, BREADCRUMB_ACCENT)
        graphics.centeredText(font, title, width / 2, y - 29, -1)
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }
}
