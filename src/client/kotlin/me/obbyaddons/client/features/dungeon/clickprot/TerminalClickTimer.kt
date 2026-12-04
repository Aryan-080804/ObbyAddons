package me.obbyaddons.client.features.dungeon.clickprot

import me.obbyaddons.client.config.ObbyConfig
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.Locale

object TerminalClickTimer {
    private var startTimeNanos = 0L
    private var active = false
    private var lastScreen: Screen? = null

    @JvmStatic
    fun render(screen: Screen?, graphics: GuiGraphicsExtractor) {
        val remainingMs = update(screen)
        if (remainingMs <= 0) return

        val settings = TerminalClickTimerSettings
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate(settings.x.toFloat(), settings.y.toFloat())
        pose.scale(settings.scale, settings.scale)
        graphics.text(Minecraft.getInstance().font, Component.literal("${remainingMs}ms"), 0, 0, settings.color, true)
        pose.popMatrix()
    }

    @JvmName("update")
    internal fun update(screen: Screen?): Long {
        if (!ObbyConfig.get().terminalClickTimerEnabled) {
            if (lastScreen != null || startTimeNanos != 0L) reset()
            return 0
        }
        // An inactive screen cannot restart the timer until a different screen renders.
        if (screen === lastScreen && !active) return 0
        if (screen == null || !isTerminalScreen(screen)) {
            active = false
            lastScreen = screen
            return 0
        }
        // A new terminal screen starts the display again.
        if (screen !== lastScreen) {
            startTimeNanos = System.nanoTime()
            active = true
        }
        lastScreen = screen
        if (!active) return 0

        val remainingMs = terminalRemainingMillis(TerminalClickTimerSettings.clickDelayMs, System.nanoTime() - startTimeNanos)
        if (remainingMs <= 0) {
            active = false
            return 0
        }
        return remainingMs
    }

    private fun isTerminalScreen(screen: Screen): Boolean {
        val title = screen.title.string.trim { it <= ' ' }.lowercase(Locale.ROOT)
        when (title) {
            "correct all the panes!", "click in order!", "change all to same color!", "click the button on time!" -> return true
        }
        if (title.startsWith("what starts with:") || title.startsWith("select all the ")) return true
        val className = screen.javaClass.name.lowercase(Locale.ROOT)
        return "com.odtheking.odin" in className && "termsimgui" in className
    }

    @JvmStatic
    fun reset() {
        startTimeNanos = 0
        active = false
        lastScreen = null
    }
}

internal fun terminalRemainingMillis(delay: Int, elapsedNanos: Long): Long =
    delay - elapsedNanos / 1_000_000L
