package me.obbyaddons.client.gui

import me.obbyaddons.client.features.dungeon.tracker.DungeonLootItem
import me.obbyaddons.client.features.dungeon.tracker.DungeonLootItemValue
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunRecord
import java.util.Locale

internal class DungeonLootFrame(
    val runs: List<DungeonRunRecord>,
    val loot: List<LootAggregate>,
    val runProfits: LongArray,
    val visibleRunNumbers: IntArray,
    val opened: Int,
    val kismets: Int,
    val gross: Long,
    val chestCost: Long,
    val kismetCost: Long,
    val profit: Long,
)

internal class LootAggregate(val itemId: String, private val firstDisplayName: String?) {
    fun displayName(): String = lootDisplayName(firstDisplayName, itemId)

    var iconData = ""
    var quantity = 0
    var currentValueCoins = 0L
}

private val quantitySuffix = Regex("""(?i)\s+[x×]\d+$""")
private val wordSeparator = Regex("""\s+""")
private val valueOrder = compareByDescending<LootAggregate> { it.currentValueCoins }

internal fun prepareDungeonLootFrame(
    history: List<DungeonRunRecord>,
    filter: String,
    scrollOffset: Int,
    visibleRows: Int,
    marketPrice: (String?) -> Long,
): DungeonLootFrame {
    val runs = ArrayList<DungeonRunRecord>()
    val runProfits = LongArray(visibleRows)
    val valuation = LootValuation(marketPrice)
    var opened = 0
    var kismets = 0
    var gross = 0L
    var chestCost = 0L
    var kismetCost = 0L
    var profit = 0L
    for (index in history.lastIndex downTo 0) {
        val run: DungeonRunRecord? = history[index]
        if (run == null || filter != "ALL" && !filter.equals(normalizeDungeonLootFloor(run.floor), ignoreCase = true)) continue
        valuation.opened = run.isChestOpened()
        if (valuation.opened) opened++
        // The summary used getLootItems() for opened runs, including legacy null lists.
        val lootValue = run.currentLootValue(valuation.opened, valuation)
        val runProfit = lootValue - run.chestCostCoins - run.kismetCostCoins
        // Retain the requested window, or its last full page if the offset needs clamping.
        if (runs.size - scrollOffset < visibleRows) runProfits[runs.size % visibleRows] = runProfit
        runs.add(run)
        kismets += run.kismetsUsed
        gross += lootValue
        chestCost += run.chestCostCoins
        kismetCost += run.kismetCostCoins
        profit += runProfit
    }
    val start = scrollOffset.coerceIn(0, maxOf(0, runs.size - visibleRows))
    val numbers = visibleRunNumbers(history, runs, start, minOf(runs.size, start + visibleRows))
    return DungeonLootFrame(runs, valuation.sortedLoot(), runProfits, numbers, opened, kismets, gross, chestCost, kismetCost, profit)
}

private fun visibleRunNumbers(
    history: List<DungeonRunRecord>, runs: List<DungeonRunRecord>, start: Int, end: Int,
): IntArray {
    val numbers = IntArray(end - start)
    if (numbers.isEmpty()) return numbers
    // Legacy history can repeat an ID. The old display used its earliest occurrence, even on other floors.
    val firstNumbers = HashMap<Any, Int>()
    for (index in start until end) {
        val run = runs[index]
        firstNumbers[run.id ?: run] = 0
    }
    var remaining = firstNumbers.size
    for (index in history.indices) {
        val run: DungeonRunRecord? = history[index]
        if (run == null) continue
        val key = run.id ?: run
        if (firstNumbers[key] != 0) continue
        firstNumbers[key] = index + 1
        if (--remaining == 0) break
    }
    for (index in start until end) {
        val run = runs[index]
        numbers[index - start] = firstNumbers.getValue(run.id ?: run)
    }
    return numbers
}

private class LootValuation(private val marketPrice: (String?) -> Long) : DungeonLootItemValue {
    var opened = false
    private val prices = HashMap<String?, ItemPrice>()
    private val loot = ArrayList<LootAggregate>()

    override fun value(item: DungeonLootItem): Long {
        val rawId = item.itemId
        val raw = price(rawId)
        val current = valueAt(item, raw.coins)
        if (opened) {
            val id = raw.summaryId
            if (id.isNotEmpty()) {
                val summary = if (id == rawId) raw else price(id)
                val aggregate = summary.aggregate ?: LootAggregate(id, item.displayName).also {
                    summary.aggregate = it
                    loot.add(it)
                }
                if (aggregate.iconData.isEmpty() && item.hasIconData()) aggregate.iconData = item.iconData.orEmpty()
                aggregate.quantity += item.quantity
                aggregate.currentValueCoins += if (summary === raw) current else valueAt(item, summary.coins)
            }
        }
        return current
    }

    private fun price(id: String?): ItemPrice = prices.getOrPut(id) { ItemPrice(marketPrice(id), normalizeLootItemId(id)) }

    private fun valueAt(item: DungeonLootItem, price: Long): Long =
        (if (price > 0) price else item.priceAtOpenCoins) * item.quantity

    fun sortedLoot(): List<LootAggregate> = loot.apply { sortWith(valueOrder) }

    private class ItemPrice(val coins: Long, val summaryId: String) {
        var aggregate: LootAggregate? = null
    }
}

internal fun normalizeDungeonLootFloor(floor: String?): String =
    if (floor == null || floor.all(Character::isWhitespace) || floor.equals("UNKNOWN", ignoreCase = true)) "?"
    else floor.uppercase(Locale.ROOT)

private fun lootDisplayName(name: String?, id: String): String {
    if (name != null && !name.all(Character::isWhitespace)) return quantitySuffix.replaceFirst(name, "")
    val result = StringBuilder()
    val words = wordSeparator.split(id.lowercase(Locale.ROOT).replace('_', ' '))
    for (word in words) {
        if (word.all(Character::isWhitespace)) continue
        if (result.isNotEmpty()) result.append(' ')
        result.append(Character.toUpperCase(word[0]))
        if (word.length > 1) result.append(word, 1, word.length)
    }
    return result.toString()
}

private fun normalizeLootItemId(id: String?): String {
    if (id == null || id.all(Character::isWhitespace)) return ""
    return when (val normalized = id.trim { it <= ' ' }.uppercase(Locale.ROOT)) {
        "APEX_DRAGON_SHARD" -> "SHARD_APEX_DRAGON"
        "POWER_DRAGON_SHARD" -> "SHARD_POWER_DRAGON"
        "BONZO_SHARD" -> "SHARD_BONZO"
        "SCARF_SHARD" -> "SHARD_SCARF"
        "THORN_SHARD" -> "SHARD_THORN"
        else -> normalized
    }
}
