package me.obbyaddons.client.features.dungeon.explosivearrow

import me.obbyaddons.client.config.ObbyConfig

object ExplosiveArrowSettings {
    @JvmField var enabled = true
    @JvmField var damageTrackerHudEnabled = true
    @JvmField var damageTrackerColor = 0xFF7C3AED.toInt()
    @JvmField var damageTrackerX = 10
    @JvmField var damageTrackerY = 10
    @JvmField var damageTrackerScale = 1f

    @JvmStatic
    fun getDamageTrackerColorName(): String = when (damageTrackerColor) {
        0xFFFF5555.toInt() -> "Red"
        0xFF55FF55.toInt() -> "Green"
        0xFF55FFFF.toInt() -> "Cyan"
        0xFFFFFF55.toInt() -> "Yellow"
        -1 -> "White"
        else -> "Purple"
    }

    @JvmStatic
    fun cycleDamageTrackerColor() {
        damageTrackerColor = when (damageTrackerColor) {
            0xFF7C3AED.toInt() -> 0xFFFF5555.toInt()
            0xFFFF5555.toInt() -> 0xFF55FF55.toInt()
            0xFF55FF55.toInt() -> 0xFF55FFFF.toInt()
            0xFF55FFFF.toInt() -> 0xFFFFFF55.toInt()
            0xFFFFFF55.toInt() -> -1
            else -> 0xFF7C3AED.toInt()
        }
        ObbyConfig.get().explosiveArrowDamageTrackerColor = damageTrackerColor
        ObbyConfig.save()
    }
}
