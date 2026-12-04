package me.obbyaddons.client.features.dungeon.storm

import me.obbyaddons.client.config.ObbyConfig

object StormSettings {
    @JvmField var stormTickTimer = true
    @JvmField var stormTimerColor = 0xFF7C3AED.toInt()
    @JvmField var stormDeathTimerColor = 0xFFFFFF55.toInt()
    @JvmField var stormTimerX = 100
    @JvmField var stormTimerY = 60
    @JvmField var stormTimerScale = 1f
    @JvmField var stormDeathTimerX = 100
    @JvmField var stormDeathTimerY = 80
    @JvmField var stormDeathTimerScale = 1f
    @JvmField var tickDownFrom5 = true
    @JvmField var firstDeathTime = true
    @JvmField var spiritMaskWarning = true
    @JvmField var stormLbEnabled = true
    @JvmField var stormLbTickOffset = 0
    @JvmField var stormLbColor = 0xFF7C3AED.toInt()
    @JvmField var stormLbX = 100
    @JvmField var stormLbY = 100
    @JvmField var stormLbScale = 1f

    @JvmStatic
    fun getStormTimerColorName() = colorName(stormTimerColor)

    @JvmStatic
    fun getStormDeathTimerColorName() = colorName(stormDeathTimerColor)

    @JvmStatic
    fun getStormLbColorName() = colorName(stormLbColor)

    @JvmStatic
    fun cycleStormTimerColor() {
        stormTimerColor = nextColor(stormTimerColor)
        ObbyConfig.get().stormTimerColor = stormTimerColor
        ObbyConfig.save()
    }

    @JvmStatic
    fun cycleStormDeathTimerColor() {
        stormDeathTimerColor = nextColor(stormDeathTimerColor)
        ObbyConfig.get().stormDeathTimerColor = stormDeathTimerColor
        ObbyConfig.save()
    }

    @JvmStatic
    fun cycleStormLbColor() {
        stormLbColor = nextColor(stormLbColor)
        ObbyConfig.get().stormLbColor = stormLbColor
        ObbyConfig.save()
    }

    private fun colorName(color: Int): String = when (color) {
        0xFFFF5555.toInt() -> "Red"
        0xFF55FF55.toInt() -> "Green"
        0xFF55FFFF.toInt() -> "Cyan"
        0xFFFFFF55.toInt() -> "Yellow"
        -1 -> "White"
        else -> "Purple"
    }

    private fun nextColor(color: Int): Int = when (color) {
        0xFF7C3AED.toInt() -> 0xFFFF5555.toInt()
        0xFFFF5555.toInt() -> 0xFF55FF55.toInt()
        0xFF55FF55.toInt() -> 0xFF55FFFF.toInt()
        0xFF55FFFF.toInt() -> 0xFFFFFF55.toInt()
        0xFFFFFF55.toInt() -> -1
        else -> 0xFF7C3AED.toInt()
    }
}
