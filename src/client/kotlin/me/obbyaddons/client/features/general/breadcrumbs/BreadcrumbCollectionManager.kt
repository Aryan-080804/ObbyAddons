package me.obbyaddons.client.features.general.breadcrumbs

import java.io.IOException
import java.nio.file.Files
import java.time.Instant
import java.util.UUID

internal class BreadcrumbCollectionManager(private val breadcrumbs: BreadcrumbStorage) {
    private val storage = breadcrumbs.collectionStorage

    class View(val collections: List<BreadcrumbCollection>, val breadcrumbs: Map<UUID, Breadcrumb>)

    @JvmOverloads
    fun browse(id: UUID? = null): View = breadcrumbs.transaction {
        val records = HashMap<UUID, Breadcrumb>()
        val missing = HashSet<UUID>()
        fun exists(id: UUID): Boolean {
            if (id in records) return true
            if (id in missing) return false
            val record = breadcrumbs.findRecord(id)
            if (record == null) missing.add(id) else records[id] = record
            return record != null
        }
        val collections = storage.read().filter { id == null || it.id == id }.map {
            it.coverId?.let(::exists)
            it.copy(members = it.members.filter(::exists))
        }
        View(collections, records)
    }

    fun choices(): List<BreadcrumbCollection> = breadcrumbs.transaction(storage::read)

    fun create(name: String): BreadcrumbCollection = breadcrumbs.transaction {
        val normalized = name.trim()
        require(BreadcrumbCollection.validName(normalized))
        val existing = storage.read()
        var id = UUID.randomUUID()
        while (existing.any { it.id == id }) id = UUID.randomUUID()
        val created = BreadcrumbCollection(id, normalized, Instant.now(), null, emptyList())
        storage.write(existing + created)
        created
    }

    fun rename(id: UUID, name: String) {
        val normalized = name.trim()
        require(BreadcrumbCollection.validName(normalized))
        update(id) { it.copy(name = normalized) }
    }

    fun delete(id: UUID) = update(id) { null }

    fun setCover(id: UUID, cover: UUID?) = update(id) {
        if (cover != null && (!breadcrumbs.hasRecord(cover) || !Files.isRegularFile(breadcrumbs.screenshot(cover)))) {
            throw IOException("Cover screenshot is missing")
        }
        it.copy(coverId = cover)
    }

    fun setMember(id: UUID, breadcrumb: UUID, included: Boolean) = update(id) {
        if (included && !breadcrumbs.hasRecord(breadcrumb)) throw IOException("Breadcrumb is missing")
        it.withMembership(breadcrumb, included)
    }

    fun setMemberships(breadcrumb: UUID, selected: Set<UUID>) = breadcrumbs.transaction {
        if (!breadcrumbs.hasRecord(breadcrumb)) throw IOException("Breadcrumb is missing")
        val existing = storage.read()
        requireSelections(existing, selected)
        val updated = existing.map { it.withMembership(breadcrumb, it.id in selected) }
        if (updated != existing) storage.write(updated)
    }

    private fun update(id: UUID, transform: (BreadcrumbCollection) -> BreadcrumbCollection?) =
        breadcrumbs.transaction {
            val existing = storage.read()
            if (existing.none { it.id == id }) throw IOException("Collection is missing")
            val updated = existing.mapNotNull { if (it.id == id) transform(it) else it }
            if (updated != existing) storage.write(updated)
        }

    private fun BreadcrumbCollection.withMembership(breadcrumb: UUID, included: Boolean): BreadcrumbCollection =
        when {
            included && breadcrumb !in members -> copy(members = members + breadcrumb)
            !included && breadcrumb in members -> copy(members = members - breadcrumb)
            else -> this
        }

    companion object {
        fun requireSelections(existing: List<BreadcrumbCollection>, selected: Set<UUID>) {
            if (selected.any { id -> existing.none { it.id == id } }) throw IOException("A selected collection is missing")
        }
    }
}
