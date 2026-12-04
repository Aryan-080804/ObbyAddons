package me.obbyaddons.client.features.dungeon.terminator

import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData

object TerminatorEnchantOverlay {
    private val terminatorId = CompoundTag().apply { putString("id", "TERMINATOR") }

    @JvmStatic
    fun matches(stack: ItemStack?): Boolean = terminatorData(stack) != null

    @JvmStatic
    fun label(stack: ItemStack?): String {
        val data = terminatorData(stack) ?: return ""
        val enchantments = data.copyTag().getCompoundOrEmpty("enchantments")
        return when {
            enchantments.contains("ultimate_reiterate") -> "D"
            enchantments.contains("ultimate_soul_eater") -> "SE"
            enchantments.contains("ultimate_fatal_tempo") -> "FT"
            enchantments.contains("ultimate_rend") -> "R"
            else -> ""
        }
    }

    private fun terminatorData(stack: ItemStack?): CustomData? {
        if (stack == null || stack.isEmpty) return null
        val data = stack.get(DataComponents.CUSTOM_DATA) ?: return null
        return if (data.matchedBy(terminatorId)) data else null
    }
}
