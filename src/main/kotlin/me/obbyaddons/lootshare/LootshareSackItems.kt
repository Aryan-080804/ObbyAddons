package me.obbyaddons.lootshare

import me.obbyaddons.items.SkyblockItemResolver

object LootshareSackItems {
    @JvmStatic
    fun resolve(name: String, observed: Map<String, String>): String =
        SkyblockItemResolver.resolve(name, observed).id
}
