package me.obbyaddons.client.features.dungeon.clickprot

import me.obbyaddons.client.config.ObbyConfig

object TerminalClickTimerSettings {
    @JvmField var clickDelayMs = 400
    @JvmField var color = -1
    @JvmField var x = 100
    @JvmField var y = 30
    @JvmField var scale = 1f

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
        ObbyConfig.get().terminalClickTimerColor = color
        ObbyConfig.save()
    }

    @JvmStatic
    fun setClickDelayMs(value: Int) {
        clickDelayMs = value.coerceIn(300, 600)
        ObbyConfig.get().terminalClickDelayMs = clickDelayMs
        ObbyConfig.save()
    }

    @JvmStatic
    fun setPosition(newX: Int, newY: Int) {
        x = newX
        y = newY
        val config = ObbyConfig.get()
        config.terminalClickTimerX = x
        config.terminalClickTimerY = y
        ObbyConfig.save()
    }

    @JvmStatic
    fun setScale(newScale: Float) {
        scale = newScale.coerceIn(0.5f, 2f)
        ObbyConfig.get().terminalClickTimerScale = scale
        ObbyConfig.save()
    }
}
