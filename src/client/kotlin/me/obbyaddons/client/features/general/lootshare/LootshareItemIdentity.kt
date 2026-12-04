package me.obbyaddons.client.features.general.lootshare

import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NumericTag
import net.minecraft.world.item.ItemStack

class LootshareItemIdentity private constructor(val baseId: String, val variant: String? = null) {
    val key = if (variant == null) baseId else "$baseId|$variant"

    companion object {
        private val unknown = LootshareItemIdentity("")
        private val enchantmentId = Regex("[a-z0-9_./-]+(?::[a-z0-9_./-]+)?")

        fun from(stack: ItemStack): LootshareItemIdentity {
            if (stack.isEmpty) return unknown
            val data = stack.get(DataComponents.CUSTOM_DATA) ?: return unknown
            if (data.isEmpty) return unknown
            val tag = data.copyTag()
            val id = tag.getStringOr("id", "")
            if (id.isEmpty()) return unknown
            if (id != "ENCHANTED_BOOK") return LootshareItemIdentity(id)

            val custom = tag.get("enchantments")
            val variant = if (custom == null) {
                storedEnchantments(stack)
            } else {
                (custom as? CompoundTag)?.let(::skyblockEnchantments)
            }
            return LootshareItemIdentity(id, variant)
        }

        private fun skyblockEnchantments(tag: CompoundTag): String? {
            if (tag.isEmpty) return null
            val levels = sortedMapOf<String, Int>()
            for ((id, value) in tag.entrySet()) {
                val number = (value as? NumericTag)?.doubleValue() ?: return null
                val level = number.toInt()
                if (level <= 0 || number != level.toDouble() || !enchantmentId.matches(id)) return null
                levels[id] = level
            }
            return signature(levels)
        }

        private fun storedEnchantments(stack: ItemStack): String? {
            val stored = stack.get(DataComponents.STORED_ENCHANTMENTS) ?: return null
            if (stored.isEmpty) return null
            val levels = sortedMapOf<String, Int>()
            for (entry in stored.entrySet()) {
                val id = entry.key.unwrapKey().orElse(null)?.identifier() ?: return null
                levels[id.toString()] = entry.intValue
            }
            return signature(levels)
        }

        private fun signature(levels: Map<String, Int>): String =
            levels.entries.joinToString(",") { (id, level) -> "$id=$level" }
    }
}
