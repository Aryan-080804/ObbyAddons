package me.obbyaddons.client.features.general.lootshare

import me.obbyaddons.ObbyAddons
import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider
import me.obbyaddons.feature.Feature
import me.obbyaddons.items.SkyblockItemResolver
import me.obbyaddons.lootshare.LootshareCorrelation.Decision
import me.obbyaddons.lootshare.LootshareHistory
import me.obbyaddons.lootshare.LootshareNotices
import me.obbyaddons.lootshare.LootshareStats
import me.obbyaddons.lootshare.LootshareStats.Drop
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.loader.api.FabricLoader
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.Future

class LootshareTracker : Feature("Lootshare Tracker", ObbyConfig.get().lootshareEnabled) {
    override fun onEnable() {
        ObbyConfig.get().lootshareEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ObbyConfig.get().lootshareEnabled = false
        LootshareDetection.reset()
        ObbyConfig.save()
    }

    companion object {
        private val historyPath = FabricLoader.getInstance().configDir.resolve("obbyaddons-lootshare.json")
        private val historyWriter = Executors.newSingleThreadExecutor { task ->
            Thread(task, "ObbyAddons Lootshare History").apply { isDaemon = true }
        }
        private lateinit var stats: LootshareStats
        private var historyReadable = true
        private var dirty = false
        private var pendingSave: Future<Boolean>? = null
        private var lastSave = 0L

        @JvmStatic
        fun init() {
            try {
                val history = LootshareHistory.load(historyPath)
                stats = LootshareStats(history.drops)
                historyReadable = history.complete
                if (!historyReadable) {
                    ObbyAddons.LOGGER.warn("Lootshare history contains malformed entries. Its file will be preserved.")
                }
            } catch (error: IOException) {
                historyLoadFailed(error)
            } catch (error: RuntimeException) {
                historyLoadFailed(error)
            }
            ClientTickEvents.END_CLIENT_TICK.register { flush(false) }
            ClientLifecycleEvents.CLIENT_STOPPING.register {
                flush(true)
                historyWriter.close()
            }
            LootshareHud.init(stats)
        }

        private fun historyLoadFailed(error: Exception) {
            stats = LootshareStats(emptyList())
            historyReadable = false
            ObbyAddons.LOGGER.warn("Could not load Lootshare history", error)
        }

        @JvmStatic
        fun resetSession() {
            LootshareDetection.reset()
            stats.resetSession()
            LootshareHud.invalidate()
        }

        @JvmStatic
        fun recordAnnouncement(notice: LootshareNotices.Item, timestamp: Long) {
            if (ObbyConfig.get().lootshareEnabled) recordDrop(Drop.announced(notice, timestamp))
        }

        @JvmStatic
        fun record(decisions: List<Decision>) {
            val config = ObbyConfig.get()
            if (!config.lootshareEnabled) return
            for (decision in decisions) {
                if (!LootshareStats.tracksInventoryDecision(decision, config.lootshareExperimental)) continue
                val reward = decision.reward!!
                val id = SkyblockItemResolver.canonicalizeId(reward.itemId!!)
                val value = PriceProvider.getPrice(id)
                recordDrop(Drop(id, reward.name, reward.quantity, reward.timestamp,
                    value.takeIf { it.isFinite() && it > 0 }, reward.color, decision.confidence, reward.kind, reward.variant))
            }
        }

        private fun recordDrop(drop: Drop) {
            stats.record(drop)
            dirty = true
            LootshareHud.invalidate()
        }

        private fun flush(stopping: Boolean) {
            if (!historyReadable || !dirty && pendingSave == null) return
            val now = System.nanoTime()
            val pending = pendingSave
            if (pending != null) {
                if (!pending.isDone && !stopping) return
                if (pending.isDone && !pending.resultNow()) dirty = true
                // The shutdown snapshot is safe to write after an in-flight save fails.
                if (stopping && !pending.isDone) dirty = true
                pendingSave = null
            }
            if (dirty && (stopping || now - lastSave >= 2_000_000_000L)) {
                dirty = false
                lastSave = now
                val snapshot = stats.history()
                pendingSave = historyWriter.submit<Boolean> { save(snapshot) }
            }
        }

        private fun save(snapshot: List<Drop>): Boolean {
            try {
                LootshareHistory.save(historyPath, snapshot)
                return true
            } catch (error: IOException) {
                ObbyAddons.LOGGER.warn("Could not save Lootshare history", error)
            } catch (error: RuntimeException) {
                ObbyAddons.LOGGER.warn("Could not save Lootshare history", error)
            }
            return false
        }
    }
}
