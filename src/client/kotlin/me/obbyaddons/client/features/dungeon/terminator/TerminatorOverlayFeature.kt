package me.obbyaddons.client.features.dungeon.terminator

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.feature.Feature

class TerminatorOverlayFeature : Feature("Term Ult Enchant", ObbyConfig.get().terminatorOverlayEnabled) {
    override fun onEnable() {
        ObbyConfig.get().terminatorOverlayEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ObbyConfig.get().terminatorOverlayEnabled = false
        ObbyConfig.save()
    }
}
