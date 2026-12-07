package me.obbyaddons.client.gui

import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbCollection
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.UUID

internal class BreadcrumbMembershipScreen(
    private val parent: Screen,
    private val breadcrumb: UUID?,
    initial: Set<UUID>,
    private val apply: (Set<UUID>) -> Unit,
) : Screen(Component.literal("Choose collections")) {
    private var selected = BreadcrumbMembershipDraft(initial)
    private var initialized = false
    private var collections = emptyList<BreadcrumbCollection>()
    private var page = 0
    private var request = 0
    private var status = "Loading collections…"
    private var available = false
    private val rows get() = ((height - 77) / 24).coerceAtLeast(1)
    private val panelWidth get() = minOf(width - 16, 300)
    private val left get() = (width - panelWidth) / 2

    override fun added() {
        available = false
        collections = emptyList()
        status = "Loading collections…"
        val generation = ++request
        BreadcrumbFeature.runTask(minecraft, { BreadcrumbFeature.collections.choices() }) { result ->
            if (request == generation && minecraft.gui.screen() === this) {
                available = result.isSuccess
                collections = result.getOrDefault(emptyList())
                if (available && !initialized) {
                    if (breadcrumb != null) {
                        selected = BreadcrumbMembershipDraft(collections.filter { breadcrumb in it.members }.mapTo(linkedSetOf()) { it.id })
                    }
                    initialized = true
                }
                status = if (available) "No collections yet" else "Collections are unavailable"
                rebuildWidgets()
            }
        }
    }

    override fun init() {
        page = page.coerceIn(0, maxOf(0, (collections.size - 1) / rows))
        val start = page * rows
        for (index in start until minOf(start + rows, collections.size)) {
            val collection = collections[index]
            button(label(collection), left, 30 + (index - start) * 24, panelWidth) { button ->
                selected.toggle(collection.id)
                button.message = Component.literal(label(collection))
            }
        }
        val w = panelWidth / 5
        val y = height - 26
        button("Prev", left, y, w - 3) { page--; rebuildWidgets() }.active = page > 0
        button("Next", left + w, y, w - 3) { page++; rebuildWidgets() }.active = start + rows < collections.size
        button("New", left + w * 2, y, w - 3) {
            minecraft.gui.setScreen(BreadcrumbCollectionNameScreen(this, "", "New collection", { selected.select(it) }) {
                BreadcrumbFeature.collections.create(it).id
            })
        }.active = available
        button("Apply", left + w * 3, y, w - 3) {
            apply(selected.snapshot(collections))
            onClose()
        }.active = available
        button("Cancel", left + w * 4, y, w - 3) { onClose() }
    }

    private fun label(collection: BreadcrumbCollection): String {
        val state = if (collection.id in selected) "[x] " else "[ ] "
        return state + font.plainSubstrByWidth(collection.name, panelWidth - 34)
    }

    private fun button(label: String, x: Int, y: Int, w: Int, action: (Button) -> Unit) =
        addRenderableWidget(Button.builder(Component.literal(label)) { action(it) }.bounds(x, y, w, 20).build())

    override fun repositionElements() = rebuildWidgets()
    override fun removed() { request++ }
    override fun onClose() = minecraft.gui.setScreen(parent)
    override fun isPauseScreen() = false

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        graphics.centeredText(font, title, width / 2, 9, -1)
        graphics.fill(left, 22, left + panelWidth, 24, BREADCRUMB_ACCENT)
        if (collections.isEmpty()) graphics.centeredText(font, status, width / 2, 42, -1)
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }
}

internal class BreadcrumbMembershipDraft(initial: Set<UUID>) {
    private val selected = initial.toMutableSet()

    operator fun contains(id: UUID): Boolean = id in selected

    fun toggle(id: UUID) {
        if (!selected.add(id)) selected.remove(id)
    }

    fun select(id: UUID) {
        selected.add(id)
    }

    fun snapshot(available: List<BreadcrumbCollection>): Set<UUID> =
        available.mapNotNullTo(linkedSetOf()) { it.id.takeIf(selected::contains) }
}
