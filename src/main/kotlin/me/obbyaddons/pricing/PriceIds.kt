@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package me.obbyaddons.pricing

import java.util.Locale
import java.util.regex.Pattern

object PriceIds {
    private val bazaarEnchantment = Pattern.compile("""^ENCHANTMENT_(\D+)_(\d+)$""")

    @JvmStatic
    fun normalize(itemId: String?): String {
        val input = itemId as java.lang.String? ?: return ""
        if (input.isBlank()) return ""
        return when (val id = input.trim().uppercase(Locale.ROOT)) {
            "APEX_DRAGON_SHARD" -> "SHARD_APEX_DRAGON"
            "POWER_DRAGON_SHARD" -> "SHARD_POWER_DRAGON"
            "BONZO_SHARD" -> "SHARD_BONZO"
            "SCARF_SHARD" -> "SHARD_SCARF"
            "THORN_SHARD" -> "SHARD_THORN"
            else -> id
        }
    }

    @JvmStatic
    fun toNeuBazaarId(hypixelId: String?): String {
        val input = hypixelId as java.lang.String? ?: return ""
        if (input.isBlank()) return ""
        return normalizedToNeuBazaarId(input.trim().uppercase(Locale.ROOT))
    }

    internal fun normalizedToNeuBazaarId(id: String): String {
        if (id.startsWith("ENCHANTMENT_")) {
            val match = bazaarEnchantment.matcher(id)
            if (match.matches()) return "ENCHANTMENT_${match.group(1)};${match.group(2)}"
        }
        return id.replace(':', '-')
    }
}
