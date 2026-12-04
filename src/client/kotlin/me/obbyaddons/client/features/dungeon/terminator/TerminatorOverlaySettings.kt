package me.obbyaddons.client.features.dungeon.terminator

import me.obbyaddons.client.config.ObbyConfig

object TerminatorOverlaySettings {
    @JvmField var color = -1

    @JvmStatic
    fun getColorName(): String = when (color) {
        0xFF7C3AED.toInt() -> "Purple"
        0xFFFF5555.toInt() -> "Red"
        0xFF55FF55.toInt() -> "Green"
        0xFF55FFFF.toInt() -> "Cyan"
        0xFFFFFF55.toInt() -> "Yellow"
        else -> "White"
    }

    @JvmStatic
    fun cycleColor() {
        color = when (color) {
            -1 -> 0xFF7C3AED.toInt()
            0xFF7C3AED.toInt() -> 0xFFFF5555.toInt()
            0xFFFF5555.toInt() -> 0xFF55FF55.toInt()
            0xFF55FF55.toInt() -> 0xFF55FFFF.toInt()
            0xFF55FFFF.toInt() -> 0xFFFFFF55.toInt()
            else -> -1
        }
        ObbyConfig.get().terminatorOverlayColor = color
        ObbyConfig.save()
    }
}
