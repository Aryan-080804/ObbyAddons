package me.obbyaddons.lootshare

import com.google.gson.Gson
import com.google.gson.JsonParser
import me.obbyaddons.lootshare.LootshareStats.Drop
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

object LootshareHistory {
    @JvmRecord
    data class Loaded(val drops: List<Drop>, val complete: Boolean)

    private val gson = Gson()

    @JvmStatic
    @Throws(IOException::class)
    fun load(path: Path): Loaded {
        if (Files.notExists(path)) return Loaded(emptyList(), true)
        val drops = ArrayList<Drop>()
        var complete = true
        Files.newBufferedReader(path).use { reader ->
            val root = JsonParser.parseReader(reader)
            if (root.isJsonNull) return Loaded(emptyList(), true)
            for (element in root.asJsonArray) {
                val drop = try {
                    gson.fromJson(element, Drop::class.java)
                } catch (_: RuntimeException) {
                    null
                }
                if (drop != null && drop.valid()) drops.add(drop) else complete = false
            }
        }
        return Loaded(java.util.List.copyOf(drops), complete)
    }

    @JvmStatic
    @Throws(IOException::class)
    fun save(path: Path, drops: List<Drop>) {
        Files.createDirectories(path.parent)
        val temporary = Files.createTempFile(path.parent, "lootshare-", ".tmp")
        try {
            Files.newBufferedWriter(temporary).use { gson.toJson(drops, it) }
            Files.move(temporary, path, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
}
