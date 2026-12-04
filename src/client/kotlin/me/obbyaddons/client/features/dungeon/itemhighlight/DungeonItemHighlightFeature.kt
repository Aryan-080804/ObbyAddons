package me.obbyaddons.client.features.dungeon.itemhighlight

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.feature.Feature

class DungeonItemHighlightFeature : Feature("Item Highlight", ObbyConfig.get().dungeonItemHighlightEnabled) {
    init {
        DungeonItemHighlightSettings.enabled = ObbyConfig.get().dungeonItemHighlightEnabled
    }

    override fun onEnable() {
        DungeonItemHighlightSettings.enabled = true
        ObbyConfig.get().dungeonItemHighlightEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        DungeonItemHighlightSettings.enabled = false
        ObbyConfig.get().dungeonItemHighlightEnabled = false
        ObbyConfig.save()
    }
}
