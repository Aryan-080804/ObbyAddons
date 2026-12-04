package me.obbyaddons.client.features.dungeon.tracker

import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import net.fabricmc.loader.api.FabricLoader
import java.io.IOException
import java.nio.file.Files
import java.util.Collections

object DungeonRunHistory {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val listType = TypeToken.getParameterized(List::class.java, DungeonRunRecord::class.java).type
    private val file = FabricLoader.getInstance().configDir.resolve("obbyaddons").resolve("dungeon_runs.json")
    private val runs = ArrayList<DungeonRunRecord>()
    private var newestFirst: List<DungeonRunRecord>? = null

    @JvmStatic
    fun load() {
        runs.clear()
        newestFirst = null
        if (!Files.exists(file)) return
        try {
            val loaded = gson.fromJson<List<DungeonRunRecord>>(Files.readString(file), listType)
            if (loaded != null) runs.addAll(loaded)
        } catch (exception: Exception) {
            System.err.println("[ObbyAddons] Failed to load dungeon run history.")
            exception.printStackTrace()
        }
    }

    @JvmStatic
    fun save() {
        try {
            Files.createDirectories(file.parent)
            Files.writeString(file, gson.toJson(runs, listType))
        } catch (exception: IOException) {
            System.err.println("[ObbyAddons] Failed to save dungeon run history.")
            exception.printStackTrace()
        }
    }

    @JvmStatic
    fun addRun(run: DungeonRunRecord?) {
        if (run == null) return
        runs.add(run)
        newestFirst = null
        save()
    }

    @JvmStatic
    fun getRuns(): List<DungeonRunRecord> = Collections.unmodifiableList(runs)

    // Completed timestamps are immutable. Open state is read from the live records when mapping a page.
    internal fun runsNewestFirst(): List<DungeonRunRecord> {
        newestFirst?.let { return it }
        val ordered = ArrayList<DungeonRunRecord>(runs.size)
        for (run: DungeonRunRecord? in runs) if (run != null) ordered.add(run)
        ordered.sortWith(compareByDescending { it.completedAt })
        return ordered.also { newestFirst = it }
    }

    @JvmStatic
    fun getById(id: String?): DungeonRunRecord? = if (id == null) null else runs.firstOrNull { id == it.id }

    @JvmStatic
    fun getLatestRun(): DungeonRunRecord? = runs.lastOrNull()

    @JvmStatic
    fun getTotalRuns(): Int = runs.size

    @JvmStatic
    fun clear() {
        runs.clear()
        newestFirst = null
        save()
    }
}
