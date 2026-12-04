package me.obbyaddons.client.features.dungeon.archbows

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.feature.Feature

class M7ArchBowsFeature : Feature("M7 Arch Bows", ObbyConfig.get().m7ArchBowsEnabled) {
    override fun onEnable() {
        ObbyConfig.get().m7ArchBowsEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ObbyConfig.get().m7ArchBowsEnabled = false
        ObbyConfig.save()
    }
}
