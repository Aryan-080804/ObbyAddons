package me.obbyaddons.client.features.dungeon.clickprot

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.feature.Feature

class TerminalClickTimerFeature : Feature("Click Prot Display", ObbyConfig.get().terminalClickTimerEnabled) {
    override fun onEnable() {
        ObbyConfig.get().terminalClickTimerEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ObbyConfig.get().terminalClickTimerEnabled = false
        ObbyConfig.save()
        TerminalClickTimer.reset()
    }
}
