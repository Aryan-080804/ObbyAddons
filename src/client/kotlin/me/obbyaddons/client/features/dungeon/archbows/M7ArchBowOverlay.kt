package me.obbyaddons.client.features.dungeon.archbows

import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.ItemStack

object M7ArchBowOverlay {
    private val explosiveBow = idFilter("EXPLOSIVE_BOW")
    private val deathBow = idFilter("DEATH_BOW")

    @JvmStatic
    fun label(stack: ItemStack?): String {
        if (stack == null || stack.isEmpty) return ""
        val data = stack.get(DataComponents.CUSTOM_DATA) ?: return ""
        // Match the top-level ID without copying the item's entire custom tag.
        return when {
            data.matchedBy(explosiveBow) -> "E"
            data.matchedBy(deathBow) -> "DB"
            else -> ""
        }
    }

    private fun idFilter(id: String) = CompoundTag().apply { putString("id", id) }
}
