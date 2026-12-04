package me.obbyaddons.pricing

/** Immutable Elite lowest-BIN and Hypixel instant-buy prices, with Bazaar taking precedence. */
class PriceCatalog(auctionHouse: Map<String, Double>?, bazaar: Map<String, Double>?) {
    private val auctionHouse = if (auctionHouse == null) java.util.Map.of() else java.util.Map.copyOf(auctionHouse)
    private val bazaar = if (bazaar == null) java.util.Map.of() else java.util.Map.copyOf(bazaar)

    // Compute on demand so replacing one price source does not scan both maps.
    @Volatile private var distinctCount = -1
    val priceCount: Int
        get() {
            val count = distinctCount
            if (count >= 0) return count
            return countDistinctIds().also { distinctCount = it }
        }

    fun withAuctionHouse(prices: Map<String, Double>?): PriceCatalog = PriceCatalog(prices, bazaar)
    fun withBazaar(prices: Map<String, Double>?): PriceCatalog = PriceCatalog(auctionHouse, prices)
    fun isEmpty(): Boolean = auctionHouse.isEmpty() && bazaar.isEmpty()
    val auctionHouseCount: Int get() = auctionHouse.size
    val bazaarCount: Int get() = bazaar.size

    fun getPriceCoins(itemId: String?): Long {
        val price = getPrice(itemId)
        return if (price <= 0) 0 else Math.round(price).coerceAtLeast(0)
    }

    fun getPrice(itemId: String?): Double = findPrice(itemId) ?: 0.0

    fun getSource(itemId: String?): String {
        if (isEmpty()) return ""
        val id = PriceIds.normalize(itemId)
        if (id.all(Character::isWhitespace)) return ""
        return when {
            findIn(bazaar, id) != null -> SOURCE_BAZAAR
            findIn(auctionHouse, id) != null -> SOURCE_AUCTION_HOUSE
            else -> ""
        }
    }

    fun hasPrice(itemId: String?): Boolean = findPrice(itemId) != null

    private fun countDistinctIds(): Int {
        val smaller = if (auctionHouse.size <= bazaar.size) auctionHouse else bazaar
        val larger = if (smaller === auctionHouse) bazaar else auctionHouse
        var distinct = larger.size
        for (id in smaller.keys) if (!larger.containsKey(id)) distinct++
        return distinct
    }

    private fun findPrice(itemId: String?): Double? {
        if (isEmpty()) return null
        val id = PriceIds.normalize(itemId)
        if (id.all(Character::isWhitespace)) return null
        return findIn(bazaar, id) ?: findIn(auctionHouse, id)
    }

    private fun findIn(prices: Map<String, Double>, id: String): Double? {
        if (prices.isEmpty()) return null
        prices[id]?.let { return it }
        val neuId = PriceIds.normalizedToNeuBazaarId(id)
        if (neuId != id) {
            prices[neuId]?.let { return it }
        }
        if (':' in id) {
            val hyphenId = id.replace(':', '-')
            if (hyphenId != neuId) prices[hyphenId]?.let { return it }
        }
        return if ('-' in id) prices[id.replace('-', ':')] else null
    }

    companion object {
        const val SOURCE_AUCTION_HOUSE = "auction_house"
        const val SOURCE_BAZAAR = "bazaar"
        @JvmField val EMPTY = PriceCatalog(null, null)
    }
}
