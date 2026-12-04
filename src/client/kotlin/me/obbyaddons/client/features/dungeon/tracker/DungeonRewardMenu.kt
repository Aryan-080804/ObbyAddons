package me.obbyaddons.client.features.dungeon.tracker

import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack

/** Slot contents for one scan. Render and click callers each read the current menu. */
internal class DungeonRewardSlot(
    val index: Int,
    val stack: ItemStack,
    val playerInventory: Boolean,
) {
    private var name: String? = null
    private val lore = stack.get(DataComponents.LORE)?.lines()
    private var loreText: List<String>? = null

    fun name(): String = name ?: stack.hoverName.string.also { name = it }

    fun lore(): List<String>? {
        val components = lore ?: return null
        return loreText ?: components.map(Component::getString).also { loreText = it }
    }
}

internal fun readRewardMenu(menu: AbstractContainerMenu, includePlayerInventory: Boolean = true): List<DungeonRewardSlot> {
    val inventory = Minecraft.getInstance().player?.inventory
    val slots = ArrayList<DungeonRewardSlot>()
    for (slot in menu.slots) {
        val stack = slot?.item ?: continue
        val playerInventory = slot.container === inventory
        if ((!includePlayerInventory && playerInventory) || stack.isEmpty) continue
        slots.add(DungeonRewardSlot(slot.index, stack, playerInventory))
    }
    return slots
}
