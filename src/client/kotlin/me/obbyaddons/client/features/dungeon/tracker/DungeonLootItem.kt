package me.obbyaddons.client.features.dungeon.tracker

class DungeonLootItem() {
    var itemId: String? = null
        private set
    var displayName: String? = null
        private set
    var quantity: Int = 0
        private set
    var priceAtOpenCoins: Long = 0
        private set

    // Legacy history can omit the serialized icon.
    var iconData: String? = null
        get() = field.orEmpty()
        private set

    constructor(itemId: String?, displayName: String?, quantity: Int, priceAtOpenCoins: Long) :
        this(itemId, displayName, quantity, priceAtOpenCoins, "")

    constructor(itemId: String?, displayName: String?, quantity: Int, priceAtOpenCoins: Long, iconData: String?) : this() {
        this.itemId = itemId.orEmpty()
        this.displayName = displayName.orEmpty()
        this.quantity = quantity.coerceAtLeast(1)
        this.priceAtOpenCoins = priceAtOpenCoins.coerceAtLeast(0)
        this.iconData = iconData.orEmpty()
    }

    fun hasIconData(): Boolean = iconData?.all(Character::isWhitespace) == false
    fun getHistoricalValueCoins(): Long = priceAtOpenCoins * quantity
}
