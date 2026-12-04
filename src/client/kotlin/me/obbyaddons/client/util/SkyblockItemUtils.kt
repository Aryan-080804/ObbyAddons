package me.obbyaddons.client.util

import me.obbyaddons.client.features.dungeon.archbows.M7ArchBowOverlay
import me.obbyaddons.client.features.dungeon.terminator.TerminatorEnchantOverlay
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack

object SkyblockItemUtils {
    @JvmStatic
    fun getSkyblockId(stack: ItemStack?): String {
        if (stack == null || stack.isEmpty) return ""
        val data = stack.get(DataComponents.CUSTOM_DATA) ?: return ""
        if (data.isEmpty) return ""
        return data.copyTag().getStringOr("id", "")
    }

    @JvmStatic
    fun isTerminator(stack: ItemStack?): Boolean = TerminatorEnchantOverlay.matches(stack)

    @JvmStatic
    fun getTerminatorEnchantOverlay(stack: ItemStack?): String = TerminatorEnchantOverlay.label(stack)

    @JvmStatic
    fun getM7ArchBowOverlay(stack: ItemStack?): String = M7ArchBowOverlay.label(stack)
}
