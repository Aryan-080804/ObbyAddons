package me.obbyaddons.client.features.general.fishing

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.feature.Feature

class PetMenuKeybindsFeature : Feature("Pet Menu Keybinds", ObbyConfig.get().petMenuKeybindsEnabled) {
    override fun onEnable() {
        ObbyConfig.get().petMenuKeybindsEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ObbyConfig.get().petMenuKeybindsEnabled = false
        ObbyConfig.save()
    }
}
