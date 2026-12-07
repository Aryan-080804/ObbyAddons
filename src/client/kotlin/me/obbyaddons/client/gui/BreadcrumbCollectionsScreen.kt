package me.obbyaddons.client.gui

import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbCollectionManager
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.UUID

internal class BreadcrumbCollectionsScreen(private val parent: BreadcrumbScreen) :
    Screen(Component.literal("Breadcrumb Collections")) {
    private var view: BreadcrumbCollectionManager.View? = null
    private var query = ""
    private var page = 0
    private var generation = 0
    private var status = "Loading collections…"
    private val cards = mutableListOf<Card>()
    private lateinit var previous: Button
    private lateinit var next: Button
    private lateinit var create: Button

    private val contentWidth get() = minOf(width - 16, 560)
    private val left get() = (width - contentWidth) / 2
    private val columns get() = (contentWidth / 124).coerceIn(1, 3)
    private val rows get() = if (height >= 294) 2 else 1
    private val cardWidth get() = (contentWidth - (columns - 1) * 8) / columns
    private val cardHeight get() = minOf(109, (height - 90 - (rows - 1) * 8) / rows).coerceAtLeast(56)

    override fun added() {
        val request = ++generation
        BreadcrumbFeature.runTask(minecraft, { BreadcrumbFeature.collections.browse() }) { result ->
            if (request == generation && minecraft.gui.screen() === this) {
                view = result.getOrNull()
                status = if (result.isSuccess) "No collections yet" else "Collections are unavailable"
                showPage()
            }
        }
    }

    override fun init() {
        val searchWidth = minOf(240, contentWidth)
        val search = EditBox(font, (width - searchWidth) / 2, 24, searchWidth, 20, Component.literal("Search collections"))
        search.setHint(Component.literal("Search collections"))
        search.setMaxLength(64)
        search.value = query
        search.setResponder { query = it; page = 0; showPage() }
        addRenderableWidget(search)
        val w = minOf(106, contentWidth / 4)
        val x = (width - w * 4) / 2
        val y = height - 26
        previous = addButton("Previous", x, y, w - 3) { page--; showPage() }
        addButton("All Breadcrumbs", x + w, y, w - 3, ::onClose)
        create = addButton("New collection", x + w * 2, y, w - 3) {
            minecraft.gui.setScreen(BreadcrumbCollectionNameScreen(this, "", "New collection") {
                BreadcrumbFeature.collections.create(it).id
            })
        }
        next = addButton("Next", x + w * 3, y, w - 3) { page++; showPage() }
        showPage()
    }

    private fun addButton(label: String, x: Int, y: Int, w: Int, action: () -> Unit) =
        addRenderableWidget(Button.builder(Component.literal(label)) { action() }.bounds(x, y, w, 20).build())

    private fun showPage() {
        clearCards()
        val loaded = view
        val matches = loaded?.collections.orEmpty().filter { it.name.contains(query, ignoreCase = true) }
        val pageSize = columns * rows
        page = page.coerceIn(0, maxOf(0, (matches.size - 1) / pageSize))
        previous.active = page > 0
        next.active = (page + 1) * pageSize < matches.size
        create.active = loaded != null
        val covers = HashMap<UUID, BreadcrumbImage>()
        val start = page * pageSize
        for (index in start until minOf(start + pageSize, matches.size)) {
            val entry = matches[index]
            val slot = index - start
            val x = left + slot % columns * (cardWidth + 8)
            val y = 52 + slot / columns * (cardHeight + 8)
            val image = loaded?.breadcrumbs?.get(entry.coverId)?.let {
                covers.getOrPut(it.id) { BreadcrumbImage(minecraft, it).also { image -> image.load(thumbnail = true) } }
            }
            val name = font.plainSubstrByWidth(entry.name, cardWidth - 14)
            val button = addButton(name, x + 4, y + cardHeight - 24, cardWidth - 8) {
                minecraft.gui.setScreen(BreadcrumbScreen(this, collectionId = entry.id))
            }
            cards += Card(x, y, "${entry.members.size} saved", image,
                if (entry.coverId == null) "Default cover" else "Cover unavailable", button)
        }
    }

    private fun clearCards() {
        for (card in cards) {
            card.image?.release()
            removeWidget(card.button)
        }
        cards.clear()
    }

    override fun repositionElements() {
        clearCards()
        rebuildWidgets()
    }

    override fun removed() {
        generation++
        clearCards()
        view = null
        status = "Loading collections…"
    }

    override fun onClose() = minecraft.gui.setScreen(parent)
    override fun isPauseScreen() = false

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        graphics.centeredText(font, title, width / 2, 9, -1)
        if (cards.isEmpty()) {
            graphics.centeredText(font, if (view?.collections.isNullOrEmpty()) status else "No matching collections",
                width / 2, 62, -1)
        }
        for (card in cards) {
            graphics.fill(card.x, card.y, card.x + cardWidth, card.y + cardHeight, 0xF0181818.toInt())
            graphics.fill(card.x, card.y, card.x + cardWidth, card.y + 2, BREADCRUMB_ACCENT)
            val coverHeight = cardHeight - 42
            drawBreadcrumbCover(graphics, font, card.image, card.fallback, card.x + 4, card.y + 4,
                cardWidth - 8, coverHeight)
            graphics.centeredText(font, card.count, card.x + cardWidth / 2, card.y + cardHeight - 35, -1)
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }

    private class Card(
        val x: Int, val y: Int, val count: String, val image: BreadcrumbImage?,
        val fallback: String, val button: Button,
    )
}
