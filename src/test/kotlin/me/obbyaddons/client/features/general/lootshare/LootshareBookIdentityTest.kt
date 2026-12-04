package me.obbyaddons.client.features.general.lootshare

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider
import me.obbyaddons.items.SkyblockItemResolver
import me.obbyaddons.lootshare.LootshareCorrelation
import me.obbyaddons.lootshare.LootshareCorrelation.Confidence
import me.obbyaddons.lootshare.LootshareCorrelation.Event
import me.obbyaddons.lootshare.LootshareCorrelation.Kind
import me.obbyaddons.lootshare.LootshareHistory
import me.obbyaddons.lootshare.LootshareHudSummary
import me.obbyaddons.lootshare.LootshareReplay
import me.obbyaddons.lootshare.LootshareStats
import me.obbyaddons.pricing.PriceCatalog
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.SharedConstants
import net.minecraft.core.Holder
import net.minecraft.core.HolderOwner
import net.minecraft.core.component.DataComponentMap
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.Bootstrap
import net.minecraft.world.entity.EntityEquipment
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.item.enchantment.ItemEnchantments
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class LootshareBookIdentityTest {
    @Test
    fun enchantmentAndLevelDistinguishBooks() {
        val sharpness = identity(book("sharpness" to 6))
        assertEquals(BASE_ID, sharpness.baseId)
        assertEquals("sharpness=6", sharpness.variant)
        assertNotEquals(sharpness.key, identity(book("critical" to 6)).key)
        assertNotEquals(sharpness.key, identity(book("sharpness" to 5)).key)
    }

    @Test
    fun allEnchantmentsParticipateInDeterministicOrder() {
        val first = identity(book("sharpness" to 6, "critical" to 6))
        val second = identity(book("critical" to 6, "sharpness" to 6))
        assertEquals("critical=6,sharpness=6", first.variant)
        assertEquals(first.key, second.key)
        assertNotEquals(first.key, identity(book("sharpness" to 6)).key)
    }

    @Test
    fun fallsBackToStoredEnchantmentsForTaggedBooksAndKeepsUntaggedBooksOutOfLootshare() {
        val owner = object : HolderOwner<Enchantment> {}
        val levels = ItemEnchantments.Mutable(ItemEnchantments.EMPTY)
        levels.set(Holder.Reference.createStandAlone(owner, Enchantments.SHARPNESS), 5)
        val stack = book()
        stack.set(DataComponents.STORED_ENCHANTMENTS, levels.toImmutable())
        assertEquals("minecraft:sharpness=5", identity(stack).variant)
        val skyblock = book("critical" to 6)
        skyblock.set(DataComponents.STORED_ENCHANTMENTS, levels.toImmutable())
        assertEquals("critical=6", identity(skyblock).variant)
        stack.remove(DataComponents.CUSTOM_DATA)
        assertEquals("", identity(stack).baseId)
    }

    @Test
    fun missingAndMalformedMetadataKeepBooksGeneric() {
        assertEquals(BASE_ID, identity(book()).key)
        val wrongType = CompoundTag().apply { putString("enchantments", "sharpness=6") }
        assertEquals(BASE_ID, identity(bookWithTag(wrongType)).key)
        val partial = CompoundTag().apply {
            putInt("sharpness", 6)
            putString("critical", "6")
        }
        assertEquals(BASE_ID, identity(bookWithTag(CompoundTag().apply { put("enchantments", partial) })).key)
        assertEquals(BASE_ID, identity(book("sharpness" to -1)).key)
        val fractional = CompoundTag().apply { putDouble("sharpness", 6.5) }
        assertEquals(BASE_ID, identity(bookWithTag(CompoundTag().apply { put("enchantments", fractional) })).key)
    }

    @Test
    fun oneUpdateEmitsBothBooksAndGenericNoticeLeavesBothAmbiguous() = withSnapshot { inventory, engine ->
        engine.add(notice())
        inventory.setItem(0, book("sharpness" to 6))
        inventory.setItem(1, book("critical" to 6))
        packet(0, 11)
        packet(1, 12)
        snapshot(inventory)
        val decisions = engine.advance(8)
        assertEquals(2, decisions.size)
        val rewards = decisions.associate { decision ->
            assertEquals(Confidence.AMBIGUOUS, decision.confidence)
            val reward = decision.reward!!
            assertEquals(BASE_ID, reward.itemId)
            assertEquals(1, reward.quantity)
            reward.variant to reward.detail!!.substringAfter("last packet sequence=")
        }
        assertEquals(mapOf("sharpness=6" to "11", "critical=6" to "12"), rewards)
    }

    @Test
    fun stackGrowthAndRearrangementRecordOnlyNetGrowth() = withSnapshot { inventory, engine ->
        val sharpness = book("sharpness" to 6)
        val critical = book("critical" to 6)
        inventory.setItem(0, sharpness)
        inventory.setItem(1, critical)
        snapshot(inventory)

        engine.add(notice())
        inventory.setItem(0, critical)
        inventory.setItem(1, sharpness)
        packet(0, 11)
        packet(1, 12)
        snapshot(inventory)

        sharpness.count = 2
        packet(1, 13)
        snapshot(inventory)
        val decision = engine.advance(8).single()
        assertEquals(Confidence.INFERRED, decision.confidence)
        assertEquals("sharpness=6", decision.reward!!.variant)
        assertEquals(1, decision.reward.quantity)
        assertTrue(decision.reward.detail!!.endsWith("last packet sequence=13"))
    }

    @Test
    fun aBookReplacementIsBlockedEvenWithDifferentHoverNames() = withSnapshot { inventory, engine ->
        val sharpness = book("sharpness" to 6)
        sharpness.set(DataComponents.CUSTOM_NAME, Component.literal("Old book"))
        inventory.setItem(0, sharpness)
        snapshot(inventory)

        engine.add(notice())
        inventory.setItem(0, book("critical" to 6))
        packet(0, 11)
        snapshot(inventory)
        val decision = engine.advance(8).single()
        assertEquals(Confidence.AMBIGUOUS, decision.confidence)
        assertTrue(decision.reason!!.contains("inventory loss"))
    }

    @Test
    fun trackerKeepsCatalogAndPricingOnTheBaseId(@TempDir dir: Path) {
        val identity = identity(book("sharpness" to 6))
        assertEquals(identity.baseId, SkyblockItemResolver.resolve("Enchanted Book").id)
        val catalog = PriceCatalog(mapOf(BASE_ID to 12.0, identity.key to 100.0), mapOf(BASE_ID to 15.0))
        val stats = LootshareStats(emptyList())
        val loader = FabricLoader.getInstance()
        val config = ObbyConfig.get()
        val configDir = loader.javaClass.getDeclaredField("configDir").apply { isAccessible = true }
        val previousDir = configDir.get(loader)
        val enabled = config.lootshareEnabled
        val experimental = config.lootshareExperimental

        configDir.set(loader, dir)
        try {
            val fields = mapOf(
                PriceProvider::class.java.getDeclaredField("catalog") to catalog,
                LootshareTracker::class.java.getDeclaredField("stats") to stats,
                LootshareTracker::class.java.getDeclaredField("dirty") to false,
            )
            val previous = fields.keys.associateWith { it.isAccessible = true; it.get(null) }
            try {
                fields.forEach { (field, value) -> field.set(null, value) }
                config.lootshareEnabled = true
                config.lootshareExperimental = true
                val reward = Event(Kind.INVENTORY, 2, 13, 2, 0, 100, BASE_ID, "Enchanted Book",
                    1, null, "last packet sequence=11", null, identity.variant)
                LootshareTracker.record(listOf(LootshareCorrelation.Decision(
                    reward, Confidence.INFERRED, "exact named reward and quantity", listOf(10L), listOf(-1L))))
                val drop = stats.history().single()
                assertEquals(BASE_ID, drop.itemId())
                assertEquals("sharpness=6", drop.variant())
                assertEquals(15.0, drop.unitValue())
            } finally {
                previous.forEach { (field, value) -> field.set(null, value) }
            }
        } finally {
            config.lootshareEnabled = enabled
            config.lootshareExperimental = experimental
            configDir.set(loader, previousDir)
        }
    }

    @Test
    fun enrichedReplayAndHistoryKeepDistinctBookRows(@TempDir dir: Path) {
        val gain = Event(Kind.INVENTORY, 2, 13, 2, 0, 100, "enchanted_book", "Enchanted Book", 1,
            null, "last packet sequence=11", null, "sharpness=6")
        val tick = Event(Kind.TICK, 8, 14, 8, 0, 100, "", "", 0, null, "")
        val decision = LootshareReplay.replay(listOf(notice(), gain, tick).map(LootshareReplay::encode), 3,
            resolveLegacyNames = true).single()
        assertEquals(Confidence.INFERRED, decision.confidence)
        assertEquals(gain.copy(itemId = BASE_ID), decision.reward)

        val path = dir.resolve("history.json")
        Files.writeString(path, """[{"itemId":"ENCHANTED_BOOK","name":"Enchanted Book","quantity":2,"timestamp":100}]""")
        val legacy = LootshareHistory.load(path)
        assertTrue(legacy.complete)
        assertNull(legacy.drops.single().variant())
        LootshareHistory.save(path, legacy.drops)
        assertFalse(Files.readString(path).contains("variant"))
        val drops = legacy.drops + listOf("sharpness=6", "critical=6", "sharpness=5").map {
            LootshareStats.Drop(BASE_ID, gain.name, 1, 101, 15.0, null, decision.confidence, Kind.INVENTORY, it)
        }
        LootshareHistory.save(path, drops)
        assertEquals(drops, LootshareHistory.load(path).drops)
        val stats = LootshareStats(LootshareHistory.load(path).drops)
        val summary = LootshareHudSummary.from(stats.items(true))
        assertEquals(setOf("Enchanted Book", "Sharpness 6 · Enchanted Book", "Critical 6 · Enchanted Book",
            "Sharpness 5 · Enchanted Book"), summary.topItems.map { it.name() }.toSet())
        assertEquals(5L, summary.totalQuantity)
        assertEquals(45.0, summary.totalValue)
    }

    private fun withSnapshot(test: (Inventory, LootshareCorrelation) -> Unit) {
        val engine = LootshareCorrelation(3, LootshareCorrelation.Mode.CONSERVATIVE, LootshareCorrelation.Scope.INVENTORY_ONLY)
        val inventory = Inventory::class.java.getConstructor(Player::class.java, EntityEquipment::class.java)
            .newInstance(null, EntityEquipment())
        val fields = mapOf("correlation" to engine, "tick" to 2L, "sequence" to 12L)
        val original = fields.keys.associateWith { field(it).get(null) }
        fields.forEach { (name, value) -> field(name).set(null, value) }
        try {
            snapshot(inventory)
            test(inventory, engine)
        } finally {
            LootshareDetection.reset()
            original.forEach { (name, value) -> field(name).set(null, value) }
        }
    }

    private fun snapshot(inventory: Inventory) {
        LootshareDetection::class.java.getDeclaredMethod("snapshot", Inventory::class.java, String::class.java)
            .apply { isAccessible = true }.invoke(LootshareDetection, inventory, "")
        (field("slotPacketSequences").get(null) as LongArray).fill(0)
    }

    private fun packet(slot: Int, sequence: Long) {
        (field("slotPacketSequences").get(null) as LongArray)[slot] = sequence
    }

    private fun field(name: String) = LootshareDetection::class.java.getDeclaredField(name).apply { isAccessible = true }

    private fun notice() = Event(Kind.LOOTSHARE, 1, 10, 1, 0, 100, BASE_ID, "Enchanted Book", 1, null, "system chat")

    private fun identity(stack: ItemStack) = LootshareItemIdentity.from(stack)

    private fun book(vararg levels: Pair<String, Int>) = bookWithTag(CompoundTag().apply {
        if (levels.isNotEmpty()) put("enchantments", CompoundTag().apply {
            for ((id, level) in levels) putInt(id, level)
        })
    })

    private fun bookWithTag(tag: CompoundTag): ItemStack {
        tag.putString("id", BASE_ID)
        return ItemStack(Holder.direct(Items.ENCHANTED_BOOK, DataComponentMap.EMPTY)).apply {
            set(DataComponents.CUSTOM_DATA, CustomData.of(tag))
            set(DataComponents.CUSTOM_NAME, Component.literal("Enchanted Book"))
        }
    }

    companion object {
        private const val BASE_ID = "ENCHANTED_BOOK"

        @JvmStatic
        @BeforeAll
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }
}
