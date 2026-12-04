package me.obbyaddons.client.features.dungeon.tracker

import me.obbyaddons.client.config.ObbyConfig

object DungeonRunTrackerSettings {
    @JvmField var enabled = true
    @JvmField var hudEnabled = true
    @JvmField var x = 10
    @JvmField var y = 120
    @JvmField var scale = 1.0f
    @JvmField var color = -1

    @JvmStatic
    fun setPosition(newX: Int, newY: Int) {
        x = newX
        y = newY
        val config = ObbyConfig.get()
        config.dungeonRunTrackerX = x
        config.dungeonRunTrackerY = y
        ObbyConfig.save()
    }

    @JvmStatic
    fun setScale(newScale: Float) {
        scale = newScale.coerceIn(0.5f, 3.0f)
        ObbyConfig.get().dungeonRunTrackerScale = scale
        ObbyConfig.save()
    }

    @JvmStatic
    fun setHudEnabled(enabled: Boolean) {
        hudEnabled = enabled
        ObbyConfig.get().dungeonRunTrackerHudEnabled = enabled
        ObbyConfig.save()
    }
}
