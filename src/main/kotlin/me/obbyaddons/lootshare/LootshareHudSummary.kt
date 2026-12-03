package me.obbyaddons.lootshare

import me.obbyaddons.lootshare.LootshareStats.Item

@JvmRecord
data class LootshareHudSummary(
    val topItems: List<Item>,
    val totalValue: Double,
    val totalQuantity: Long,
    val pricedQuantity: Long,
) {
    companion object {
        const val ITEM_LIMIT = 7

        private val ranking = compareByDescending<Item> { it.value() }
            .thenBy { it.name() }
            .thenByDescending { it.quantity() }

        @JvmStatic
        fun from(items: List<Item>): LootshareHudSummary {
            var value = 0.0
            var quantity = 0L
            var priced = 0L
            for (item in items) {
                value += item.value()
                quantity += item.quantity()
                priced += item.pricedQuantity()
            }
            val ranked = items.stream().sorted(ranking).limit(ITEM_LIMIT.toLong()).toList()
            return LootshareHudSummary(ranked, value, quantity, priced)
        }
    }
}
