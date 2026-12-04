package me.obbyaddons.client.features.general.pearltrajectory

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.feature.Feature

class PearlTrajectoryFeature : Feature("Pearl Trajectory", ObbyConfig.get().pearlTrajectoryEnabled) {
    init {
        val config = ObbyConfig.get()
        PearlTrajectorySettings.enabled = config.pearlTrajectoryEnabled
        PearlTrajectorySettings.color = config.pearlTrajectoryColor
    }

    override fun onEnable() {
        PearlTrajectorySettings.enabled = true
        ObbyConfig.get().pearlTrajectoryEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        PearlTrajectorySettings.enabled = false
        ObbyConfig.get().pearlTrajectoryEnabled = false
        ObbyConfig.save()
    }
}
