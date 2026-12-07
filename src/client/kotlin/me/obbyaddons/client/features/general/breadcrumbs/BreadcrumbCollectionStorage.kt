package me.obbyaddons.client.features.general.breadcrumbs

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonIOException
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID

/** Called while the shared breadcrumb directory lock is held. */
internal class BreadcrumbCollectionStorage(root: Path) {
    private val file = root.resolve("collections.json")
    private val staging = root.resolve(".collections.tmp")

    fun read(): List<BreadcrumbCollection> {
        Files.deleteIfExists(staging)
        val json = try {
            Files.readString(file)
        } catch (_: NoSuchFileException) {
            return emptyList()
        }
        try {
            val ids = HashSet<UUID>()
            return JsonParser.parseString(json).asJsonArray.map { value ->
                val record = value.asJsonObject
                val id = record.get("id").uuid()
                require(ids.add(id))
                val name = record.get("name").text()
                require(BreadcrumbCollection.validName(name))
                val createdAt = Instant.parse(record.get("createdAt").text())
                val cover = record.get("coverId")?.takeUnless { it.isJsonNull }?.uuid()
                val members = record.getAsJsonArray("members") ?: throw IllegalArgumentException("Missing members")
                BreadcrumbCollection(id, name, createdAt, cover, members.map { it.uuid() }.distinct())
            }
        } catch (exception: RuntimeException) {
            if (exception is JsonParseException || exception is IllegalArgumentException ||
                exception is IllegalStateException || exception is DateTimeParseException ||
                exception is ClassCastException
            ) throw IOException("Invalid Breadcrumbs collection metadata", exception)
            throw exception
        }
    }

    fun write(collections: List<BreadcrumbCollection>) {
        val records = JsonArray()
        for (collection in collections) {
            records.add(JsonObject().apply {
                addProperty("id", collection.id.toString())
                addProperty("name", collection.name)
                addProperty("createdAt", collection.createdAt.toString())
                collection.coverId?.let { addProperty("coverId", it.toString()) }
                add("members", JsonArray().apply {
                    for (member in collection.members) add(member.toString())
                })
            })
        }
        try {
            Files.newBufferedWriter(staging).use { gson.toJson(records, it) }
            Files.move(staging, file, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (exception: JsonIOException) {
            throw IOException("Could not write Breadcrumbs collection metadata", exception)
        } finally {
            Files.deleteIfExists(staging)
        }
    }

    private fun JsonElement?.text(): String {
        require(this != null && isJsonPrimitive && asJsonPrimitive.isString)
        return asString
    }

    private fun JsonElement?.uuid(): UUID {
        val value = text()
        return UUID.fromString(value).also { require(it.toString() == value) }
    }

    private companion object {
        val gson = Gson()
    }
}
