package me.obbyaddons.client.features.dungeon.explosivearrow

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.feature.Feature

class ExplosiveArrowFeature : Feature("Explosive Arrow", ObbyConfig.get().explosiveArrowEnabled) {
    override fun onEnable() {
        ExplosiveArrowSettings.enabled = true
        ObbyConfig.get().explosiveArrowEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ExplosiveArrowSettings.enabled = false
        ObbyConfig.get().explosiveArrowEnabled = false
        ObbyConfig.save()
    }
}
