package me.obbyaddons.client.features.general.fishing

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.feature.Feature

class FishingPetHelperFeature : Feature("Fishing Pet Helper", ObbyConfig.get().fishingPetHelperEnabled) {
    override fun onEnable() {
        ObbyConfig.get().fishingPetHelperEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ObbyConfig.get().fishingPetHelperEnabled = false
        ObbyConfig.save()
    }
}
