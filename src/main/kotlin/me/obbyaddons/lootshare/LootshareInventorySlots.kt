package me.obbyaddons.lootshare

class LootshareInventorySlots {
    companion object {
        const val MENU_ITEM_ID = "SKYBLOCK_MENU"
        private const val HOTBAR_SIZE = 9
    }

    private var menuSlot = -1

    // An observed hotbar menu position is reserved for server UI in this world.
    fun observe(slot: Int, id: String?) {
        if (slot < HOTBAR_SIZE && id == MENU_ITEM_ID) menuSlot = slot
    }

    fun eligible(slot: Int, id: String?): Boolean = slot != menuSlot && id != MENU_ITEM_ID
}
