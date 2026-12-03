package me.obbyaddons.lootshare

import me.obbyaddons.items.SkyblockItemResolver

internal object LootshareMobRewards {
    // Selected unambiguous IDs from Hypixel SkyBlock 0.27.3's published drop tables
    // and the November 24 Titanoboa fix. Membership supports experimental inference.
    private val rewardsByShard = mapOf(
        "titanoboa shard" to setOf("BOX_OF_JUNK", "ENCHANTED_WATER_LILY", "CONDENSED_WATER_LILY", "TITANOBOA_SHED"),
        "alligator shard" to setOf("ALLIGATOR_SKIN", "BOX_OF_JUNK", "ENCHANTED_WATER_LILY", "CONDENSED_WATER_LILY"),
        "wiki tiki shard" to setOf("TIKI_MASK", "TROUBLED_BUBBLE", "ENCHANTED_RAW_FISH", "ENCHANTED_JUNGLE_LOG"),
    )

    @JvmStatic
    fun eligible(shard: String?): Set<String> = rewardsByShard[LootshareCorrelation.itemName(shard)].orEmpty()

    @JvmStatic
    fun matches(shard: String?, itemId: String?): Boolean = itemId != null && SkyblockItemResolver.canonicalizeId(itemId) in eligible(shard)
}
