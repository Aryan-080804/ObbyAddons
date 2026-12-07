package me.obbyaddons.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.MultiLineEditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.UUID

internal class BreadcrumbNoteScreen(
    private val parent: Screen?,
    initialNote: String,
    private val subtitle: String,
    private val allowCollections: Boolean = false,
    private val save: (String, Set<UUID>) -> Unit,
) : Screen(Component.literal("Breadcrumb note")) {
    private var draft = initialNote
    private var collections = emptySet<UUID>()
    private var box: MultiLineEditBox? = null
    private val panelWidth get() = minOf(width - 16, 320)
    private val panelHeight get() = minOf(height - 16, 142)
    private val left get() = (width - panelWidth) / 2
    private val top get() = (height - panelHeight) / 2

    override fun init() {
        val input = MultiLineEditBox.builder()
            .setX(left + 12).setY(top + 37)
            .setPlaceholder(Component.literal("Optional note"))
            .build(font, panelWidth - 24, (panelHeight - 73).coerceAtLeast(16), title)
        input.setCharacterLimit(4096)
        input.value = draft
        input.setValueListener { draft = it }
        box = addRenderableWidget(input)
        val count = if (allowCollections) 3 else 2
        val w = minOf(95, (panelWidth - 16) / count)
        val x = (width - count * w) / 2
        val y = top + panelHeight - 28
        addRenderableWidget(Button.builder(Component.literal("Save")) {
            save(draft, collections)
            onClose()
        }.bounds(x, y, w - 4, 20).build())
        if (allowCollections) {
            val label = if (collections.isEmpty()) "Collections" else "Collections (${collections.size})"
            addRenderableWidget(Button.builder(Component.literal(label)) {
                minecraft.gui.setScreen(BreadcrumbMembershipScreen(this, null, collections) {
                    collections = it
                })
            }.bounds(x + w, y, w - 4, 20).build())
        }
        addRenderableWidget(Button.builder(Component.literal("Cancel")) { onClose() }
            .bounds(x + (count - 1) * w, y, w - 4, 20).build())
    }

    override fun setInitialFocus() {
        box?.let { setInitialFocus(it) }
    }

    override fun repositionElements() = rebuildWidgets()

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xF0181818.toInt())
        graphics.fill(left, top, left + panelWidth, top + 2, BREADCRUMB_ACCENT)
        graphics.centeredText(font, title, width / 2, top + 9, -1)
        graphics.centeredText(font, subtitle, width / 2, top + 22, 0xFFBAB0C5.toInt())
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }

    override fun onClose() = minecraft.gui.setScreen(parent)
    override fun isPauseScreen() = false
}

internal const val BREADCRUMB_ACCENT = 0xFF7C3AED.toInt()
