package me.obbyaddons.lootshare

object InventoryDelta {
    @JvmStatic
    fun additions(previous: Map<String, Int>, current: Map<String, Int>): Map<String, Int> {
        val additions = HashMap<String, Int>()
        for ((id, count) in current) {
            val difference = count - previous.getOrDefault(id, 0)
            if (difference > 0) additions[id] = difference
        }
        return additions
    }
}
