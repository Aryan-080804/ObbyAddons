package me.obbyaddons.client.features.dungeon.tracker

import java.util.Collections
import java.util.UUID

internal fun interface DungeonLootItemValue {
    fun value(item: DungeonLootItem): Long
}

class DungeonRunRecord() {
    var id: String? = null
        private set
    var floor: String? = null
        private set
    var durationMs: Long = 0
        private set
    var completedAt: Long = 0
        private set

    private var chestOpened = false
    var chestTitle: String? = ""
        private set
    var chestCostCoins: Long = 0
        private set
    var lootValueCoins: Long = 0
        private set
    private var lootItems: MutableList<DungeonLootItem?>? = ArrayList()

    var kismetsUsed: Int = 0
        private set
    var kismetCostCoins: Long = 0
        private set

    constructor(floor: String?, durationMs: Long, completedAt: Long) : this() {
        id = UUID.randomUUID().toString()
        this.floor = floor
        this.durationMs = durationMs
        this.completedAt = completedAt
    }

    fun isChestOpened(): Boolean = chestOpened
    fun hasPendingLoot(): Boolean = !chestOpened

    fun getLootItems(): List<DungeonLootItem?> = Collections.unmodifiableList(mutableLootItems())

    private fun mutableLootItems(): MutableList<DungeonLootItem?> =
        lootItems ?: ArrayList<DungeonLootItem?>().also { lootItems = it }

    fun addKismet(priceCoins: Long) {
        kismetsUsed++
        kismetCostCoins += priceCoins.coerceAtLeast(0)
    }

    fun addLootItem(item: DungeonLootItem?) {
        if (item == null) return
        val items = mutableLootItems()
        items.add(item)
        lootValueCoins = items.sumOf { it?.getHistoricalValueCoins() ?: 0 }.coerceAtLeast(0)
    }

    fun addLootItem(itemId: String?, displayName: String?, quantity: Int, priceAtOpenCoins: Long) {
        addLootItem(DungeonLootItem(itemId, displayName, quantity, priceAtOpenCoins))
    }

    fun clearLootItems() {
        mutableLootItems().clear()
        lootValueCoins = 0
    }

    fun getCurrentLootValueCoins(): Long = currentLootValue(false) { item ->
        val price = PriceProvider.getPriceCoins(item.itemId)
        (if (price > 0) price else item.priceAtOpenCoins) * item.quantity
    }

    internal fun currentLootValue(materializeLoot: Boolean, valuation: DungeonLootItemValue): Long {
        val items = if (materializeLoot) mutableLootItems() else lootItems
        if (items.isNullOrEmpty()) return lootValueCoins

        var total = 0L
        for (item in items) {
            if (item == null) continue
            total += valuation.value(item)
        }
        return total.coerceAtLeast(0)
    }

    fun getCurrentProfitCoins(): Long = getCurrentLootValueCoins() - chestCostCoins - kismetCostCoins

    fun setOpenedChest(chestTitle: String?, chestCostCoins: Long, lootValueCoins: Long) {
        chestOpened = true
        this.chestTitle = chestTitle.orEmpty()
        this.chestCostCoins = chestCostCoins.coerceAtLeast(0)
        this.lootValueCoins = lootValueCoins.coerceAtLeast(0)
    }

    fun getProfitCoins(): Long = lootValueCoins - chestCostCoins - kismetCostCoins
}
