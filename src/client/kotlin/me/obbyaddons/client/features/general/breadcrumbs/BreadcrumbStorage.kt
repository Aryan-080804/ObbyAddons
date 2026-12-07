package me.obbyaddons.client.features.general.breadcrumbs

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID

internal class BreadcrumbStorage @JvmOverloads constructor(
    private val root: Path,
    private val limit: Long = 1_000_000_000L,
    private val writeScreenshot: (Path, ByteArray) -> Unit = { path, bytes -> Files.write(path, bytes) },
) {
    class LimitReached : IOException("Breadcrumb screenshot storage is full")

    internal val collectionStorage = BreadcrumbCollectionStorage(root)

    @JvmOverloads
    fun save(note: String, timestamp: Instant, jpeg: ByteArray, selected: Set<UUID> = emptySet()): Breadcrumb = transaction {
        require(jpeg.isNotEmpty())
        if (jpeg.size > limit - usage()) throw LimitReached()
        val existing = if (selected.isEmpty()) emptyList() else collectionStorage.read()
        if (selected.isNotEmpty()) BreadcrumbCollectionManager.requireSelections(existing, selected)
        val breadcrumb = Breadcrumb(UUID.randomUUID(), note, timestamp)
        val staging = root.resolve(".pending-${breadcrumb.id}")
        Files.createDirectory(staging)
        try {
            writeScreenshot(staging.resolve(SCREENSHOT), jpeg)
            writeMetadata(staging.resolve(METADATA), breadcrumb)
            if (selected.isNotEmpty()) {
                // Until the directory is published these references are invisible to collection readers.
                collectionStorage.write(existing.map {
                    if (it.id in selected) it.copy(members = it.members + breadcrumb.id) else it
                })
            }
            try {
                Files.move(staging, directory(breadcrumb.id), ATOMIC_MOVE)
            } catch (exception: IOException) {
                if (selected.isNotEmpty()) {
                    try {
                        collectionStorage.write(existing)
                    } catch (rollback: IOException) {
                        exception.addSuppressed(rollback)
                    }
                }
                throw exception
            }
        } finally {
            removeStaging(staging)
        }
        breadcrumb
    }

    fun list(): List<Breadcrumb> = transaction(::readHistory)

    private fun readHistory(): List<Breadcrumb> =
        Files.list(root).use { entries ->
            entries.filter { Files.isDirectory(it, NOFOLLOW_LINKS) }
                .map { readMetadata(it) }
                .filter { it != null }
                .map { checkNotNull(it) }
                .sorted(compareByDescending<Breadcrumb> { it.timestamp }.thenBy { it.id })
                .toList()
        }

    fun edit(id: UUID, note: String): Breadcrumb = transaction {
        val entry = directory(id)
        val updated = (readMetadata(entry) ?: throw IOException("Breadcrumb is missing")).copy(note = note)
        val staging = entry.resolve(".note.tmp")
        try {
            writeMetadata(staging, updated)
            Files.move(staging, entry.resolve(METADATA), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(staging)
        }
        updated
    }

    fun delete(id: UUID) = transaction {
        val staging = root.resolve(".deleted-$id")
        Files.move(directory(id), staging, ATOMIC_MOVE)
        forgetCollectionReferences(id)
        removeStaging(staging)
    }

    private fun forgetCollectionReferences(id: UUID) {
        try {
            val existing = collectionStorage.read()
            val updated = existing.map { it.without(id) }
            if (updated != existing) collectionStorage.write(updated)
        } catch (exception: IOException) {
            // Collection readers hide dangling references even if this cleanup cannot be written.
            collectionLogger.warn("Could not clean collection references for deleted breadcrumb {}", id, exception)
        }
    }

    internal fun findRecord(id: UUID): Breadcrumb? = readMetadata(directory(id))

    internal fun hasRecord(id: UUID): Boolean = findRecord(id) != null

    fun screenshot(id: UUID): Path = directory(id).resolve(SCREENSHOT)

    private fun directory(id: UUID): Path = root.resolve(id.toString())

    private fun usage(): Long = Files.list(root).use { entries ->
        entries.filter { Files.isDirectory(it, NOFOLLOW_LINKS) }.mapToLong { entry ->
            try {
                Files.size(entry.resolve(SCREENSHOT))
            } catch (_: NoSuchFileException) {
                0L
            }
        }.sum()
    }

    private fun readMetadata(entry: Path): Breadcrumb? {
        val id = parseId(entry.fileName.toString()) ?: return null
        val metadata = entry.resolve(METADATA)
        return try {
            val record = JsonParser.parseString(Files.readString(metadata)).asJsonObject
            if (record.string("id") != id.toString() || record.string("screenshot") != SCREENSHOT) return null
            val note = record.string("note") ?: return null
            val timestamp = record.string("timestamp") ?: return null
            Breadcrumb(id, note, Instant.parse(timestamp))
        } catch (_: NoSuchFileException) {
            null
        } catch (_: JsonParseException) {
            null
        } catch (_: IllegalStateException) {
            null
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun JsonObject.string(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

    private fun writeMetadata(path: Path, breadcrumb: Breadcrumb) {
        val metadata = JsonObject().apply {
            addProperty("id", breadcrumb.id.toString())
            addProperty("note", breadcrumb.note)
            addProperty("timestamp", breadcrumb.timestamp.toString())
            addProperty("screenshot", SCREENSHOT)
        }
        Files.newBufferedWriter(path).use { gson.toJson(metadata, it) }
    }

    @Synchronized
    internal fun <T> transaction(action: () -> T): T {
        Files.createDirectories(root)
        return FileChannel.open(root.resolve(".lock"), CREATE, WRITE).use { channel ->
            channel.lock().use {
                recover()
                action()
            }
        }
    }

    private fun recover() {
        Files.newDirectoryStream(root, ".*").use { entries ->
            for (entry in entries) {
                val name = entry.fileName.toString()
                if (name.startsWith(".pending-") || name.startsWith(".deleted-")) {
                    val id = parseId(name.substringAfter('-')) ?: continue
                    if (!Files.isDirectory(entry, NOFOLLOW_LINKS)) continue
                    if (!hasRecord(id)) forgetCollectionReferences(id)
                    removeStaging(entry)
                }
            }
        }
    }

    private fun removeStaging(directory: Path) {
        if (!Files.isDirectory(directory, NOFOLLOW_LINKS)) return
        Files.deleteIfExists(directory.resolve(SCREENSHOT))
        Files.deleteIfExists(directory.resolve(METADATA))
        Files.deleteIfExists(directory.resolve(".note.tmp"))
        Files.delete(directory)
    }

    private fun parseId(name: String): UUID? = try {
        UUID.fromString(name).takeIf { it.toString() == name }
    } catch (_: IllegalArgumentException) {
        null
    }

    private companion object {
        const val SCREENSHOT = "screenshot.jpg"
        const val METADATA = "breadcrumb.json"
        val gson = Gson()
        val collectionLogger = org.slf4j.LoggerFactory.getLogger("ObbyAddons/Breadcrumbs")
    }
}
