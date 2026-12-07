package me.obbyaddons.client.gui

import me.obbyaddons.client.features.general.breadcrumbs.Breadcrumb
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbCollection
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.UUID

internal class BreadcrumbScreen private constructor(
    private val parent: Screen?,
    private val collectionId: UUID?,
    pickerTitle: String?,
    private val pick: ((Breadcrumb) -> Unit)?,
) : Screen(Component.literal(pickerTitle ?: if (collectionId == null) "Breadcrumbs" else "Collection")) {
    constructor(parent: Screen? = null) : this(parent, null, null, null)
    constructor(parent: Screen, collectionId: UUID) : this(parent, collectionId, null, null)
    constructor(parent: Screen, pickerTitle: String, pick: (Breadcrumb) -> Unit) : this(parent, null, pickerTitle, pick)

    private var collection: BreadcrumbCollection? = null
    private var cover: BreadcrumbImage? = null
    private var coverLabel = "Default cover"
    private var collectionHeading = ""
    private var collectionCount = ""
    private var add: Button? = null
    private var manage: Button? = null
    private var entries = emptyList<Breadcrumb>()
    private var matches = emptyList<Breadcrumb>()
    private var query = ""
    private var page = 0
    private var status = "Loading breadcrumbs…"
    private val cards = mutableListOf<Card>()
    private lateinit var previous: Button
    private lateinit var next: Button
    private var loadRequest = 0

    private val columns get() = (width / 145).coerceIn(1, 3)
    private val galleryTop get() = if (collectionId == null) 52 else 79
    private val rows get() = if (height >= galleryTop + 242) 2 else 1
    private val pageSize get() = columns * rows
    private val galleryWidth get() = minOf(width - 16, 570)
    private val cardWidth get() = (galleryWidth - (columns - 1) * 8) / columns
    private val cardHeight get() = minOf(112, (height - galleryTop - 34 - (rows - 1) * 8) / rows).coerceAtLeast(55)
    private val left get() = (width - galleryWidth) / 2

    override fun init() {
        val searchWidth = minOf(if (pick == null) 160 else 240, galleryWidth)
        val searchX = if (pick == null) left else (width - searchWidth) / 2
        val searchY = if (collectionId == null) 24 else 52
        val search = EditBox(font, searchX, searchY, searchWidth, 20, Component.literal("Search notes"))
        search.setHint(Component.literal("Search notes"))
        search.setMaxLength(4096)
        search.value = query
        search.setResponder {
            query = it
            page = 0
            filter()
        }
        addRenderableWidget(search)
        val actionsX = searchX + searchWidth + 6
        if (collectionId != null) {
            val actionWidth = ((galleryWidth - searchWidth - 12) / 2).coerceAtLeast(38)
            add = action("Add", actionsX, searchY, actionWidth, ::addMember)
            manage = action("Manage", actionsX + actionWidth + 4, searchY, actionWidth) {
                val current = collection ?: return@action
                minecraft.gui.setScreen(BreadcrumbCollectionSettingsScreen(this, checkNotNull(parent), current))
            }
            updateCollectionWidgets()
        } else if (pick == null) {
            action("Collections", actionsX, searchY, 88) {
                minecraft.gui.setScreen(BreadcrumbCollectionsScreen(this))
            }
        }
        previous = footer("Previous", -116) { page--; showPage() }
        footer("Back", -36, ::onClose)
        next = footer("Next", 44) { page++; showPage() }
        previous.active = false
        next.active = false
    }

    override fun added() {
        val request = ++loadRequest
        val id = collectionId
        if (id == null) {
            BreadcrumbFeature.runTask(minecraft, { BreadcrumbFeature.storage.list() }) { result ->
                if (request == loadRequest && minecraft.gui.screen() === this) {
                    entries = result.getOrDefault(emptyList())
                    status = if (result.isSuccess) "No breadcrumbs yet" else "Could not load breadcrumbs"
                    filter()
                }
            }
        } else {
            BreadcrumbFeature.runTask(minecraft, { BreadcrumbFeature.collections.browse(id) }) { result ->
                if (request == loadRequest && minecraft.gui.screen() === this) {
                    val view = result.getOrNull()
                    val current = view?.collections?.firstOrNull { it.id == id }
                    collection = current
                    collectionHeading = current?.name.orEmpty()
                    collectionCount = current?.let { if (it.members.size == 1) "1 breadcrumb" else "${it.members.size} breadcrumbs" }.orEmpty()
                    entries = if (current == null) emptyList() else current.members.mapNotNull(view.breadcrumbs::get)
                    coverLabel = if (current?.coverId == null) "Default cover" else "Cover unavailable"
                    cover = view?.breadcrumbs?.get(current?.coverId)?.let {
                        BreadcrumbImage(minecraft, it).also { image -> image.load(thumbnail = true) }
                    }
                    status = when {
                        result.isFailure -> "Collections are unavailable"
                        current == null -> "Collection unavailable"
                        else -> "This collection is empty"
                    }
                    updateCollectionWidgets()
                    filter()
                }
            }
        }
    }

    private fun action(label: String, x: Int, y: Int, w: Int, action: () -> Unit): Button =
        addRenderableWidget(Button.builder(Component.literal(label)) { action() }.bounds(x, y, w, 20).build())

    private fun updateCollectionWidgets() {
        add?.active = collection != null
        manage?.active = collection != null
    }

    private fun addMember() {
        val id = collectionId ?: return
        minecraft.gui.setScreen(BreadcrumbScreen(this, pickerTitle = "Add an existing breadcrumb") { breadcrumb ->
            BreadcrumbFeature.runTask(minecraft, {
                BreadcrumbFeature.collections.setMember(id, breadcrumb.id, true)
            }) { result ->
                BreadcrumbFeature.notify(minecraft,
                    if (result.isSuccess) "Breadcrumb added." else "Could not add the breadcrumb.")
            }
            minecraft.gui.setScreen(this)
        })
    }

    override fun repositionElements() {
        clearCards()
        rebuildWidgets()
        showPage()
    }

    private fun filter() {
        matches = if (query.isEmpty()) entries else entries.filter { it.note.contains(query, ignoreCase = true) }
        showPage()
    }

    private fun footer(label: String, offset: Int, action: () -> Unit): Button =
        addRenderableWidget(Button.builder(Component.literal(label)) { action() }
            .bounds(width / 2 + offset, height - 25, 72, 20).build())

    private fun showPage() {
        clearCards()
        page = page.coerceIn(0, maxOf(0, (matches.size - 1) / pageSize))
        previous.active = page > 0
        next.active = (page + 1) * pageSize < matches.size
        val start = page * pageSize
        for (index in start until minOf(start + pageSize, matches.size)) {
            val entry = matches[index]
            val slot = index - start
            val x = left + slot % columns * (cardWidth + 8)
            val y = galleryTop + slot / columns * (cardHeight + 8)
            val button = addRenderableWidget(Button.builder(Component.literal(if (pick == null) "Open" else "Select")) {
                if (pick == null) minecraft.gui.setScreen(BreadcrumbDetailScreen(this, entry, collectionId))
                else pick.invoke(entry)
            }.bounds(x + 4, y + cardHeight - 23, cardWidth - 8, 20).build())
            val sharedCover = if (entry.id == collection?.coverId) cover else null
            val image = sharedCover ?: BreadcrumbImage(minecraft, entry).also { it.load(thumbnail = true) }
            val preview = entry.note.lineSequence().firstOrNull().orEmpty().ifBlank { "No note" }
            cards += Card(x, y, font.plainSubstrByWidth(entry.displayTimestamp(), cardWidth - 8),
                font.plainSubstrByWidth(preview, cardWidth - 8), button, image)
        }
    }

    private fun clearCards() {
        for (card in cards) {
            if (card.image !== cover) card.image.release()
            removeWidget(card.button)
        }
        cards.clear()
    }

    override fun removed() {
        loadRequest++
        clearCards()
        cover?.release()
        cover = null
        collection = null
        collectionHeading = ""
        collectionCount = ""
        entries = emptyList()
        matches = emptyList()
        status = "Loading breadcrumbs…"
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        if (collectionId != null && collection != null) {
            graphics.fill(left, 6, left + galleryWidth, 45, 0xF0181818.toInt())
            graphics.fill(left, 6, left + galleryWidth, 8, BREADCRUMB_ACCENT)
            drawBreadcrumbCover(graphics, font, cover, coverLabel, left + 4, 11, 96, 29)
            graphics.text(font, font.plainSubstrByWidth(collectionHeading, galleryWidth - 114), left + 108, 15, -1)
            graphics.text(font, collectionCount, left + 108, 28, 0xFFBAB0C5.toInt())
        } else graphics.centeredText(font, title, width / 2, 9, -1)
        if (cards.isEmpty()) {
            graphics.centeredText(font, if (entries.isEmpty()) status else "No matching notes", width / 2, galleryTop + 10, -1)
        }
        for (card in cards) {
            val (x, y, timestamp, preview, _, image) = card
            val imageHeight = cardHeight - 48
            graphics.fill(x, y, x + cardWidth, y + cardHeight, 0xF0181818.toInt())
            graphics.fill(x, y, x + cardWidth, y + 2, BREADCRUMB_ACCENT)
            if (!image.draw(graphics, x + 4, y + 3, cardWidth - 8, imageHeight) && imageHeight >= font.lineHeight) {
                graphics.centeredText(font, image.status, x + cardWidth / 2, y + 4, -1)
            }
            graphics.text(font, timestamp, x + 4, y + cardHeight - 43, -1)
            graphics.text(font, preview, x + 4, y + cardHeight - 33, 0xFFBAB0C5.toInt())
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }

    override fun onClose() = minecraft.gui.setScreen(parent)
    override fun isPauseScreen() = false

    private data class Card(
        val x: Int, val y: Int, val timestamp: String, val preview: String, val button: Button, val image: BreadcrumbImage,
    )
}
