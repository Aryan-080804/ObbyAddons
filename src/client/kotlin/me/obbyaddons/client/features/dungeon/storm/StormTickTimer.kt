package me.obbyaddons.client.features.dungeon.storm

import me.obbyaddons.ObbyAddons
import me.obbyaddons.client.util.ObbyChat
import me.obbyaddons.client.util.ServerTickTracker
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import java.util.Locale

object StormTickTimer {
    private const val STORM_START = "[BOSS] Storm: Pathetic Maxor, just like expected."
    private const val STORM_DEAD = "[BOSS] Storm: I should have known that I stood no chance."
    private const val SPIRIT_MASK_USED = "Second Wind Activated! Your Spirit Mask saved your life!"
    private const val STORM_ENRAGED = "⚠ Storm is enraged! ⚠"
    private const val DEATH_DISPLAY_DURATION = 2000L
    private const val CRUSH_TICKS = 29 * 20
    private const val COUNTDOWN_TICKS = 5 * 20

    private var ticks = 0
    private var stormActive = false
    private var deathTicks = 0
    private var deathDisplayStart = 0L
    private val timerText = StormTimerText()
    private val deathText = StormTimerText()

    @JvmStatic
    fun init() {
        ClientReceiveMessageEvents.GAME.register { message, _ -> onMessage(message.string) }
        ServerTickTracker.register {
            if (stormActive) {
                val client = Minecraft.getInstance()
                advanceStormTick(client.level != null && client.player != null)
            }
        }
        HudElementRegistry.addLast(ObbyAddons.id("storm_tick_timer")) { graphics, _ -> render(graphics) }
    }

    @JvmName("advanceStormTick")
    internal fun advanceStormTick(inWorld: Boolean) {
        if (!stormActive) return
        if (inWorld) ticks++ else reset()
    }

    @JvmName("onMessage")
    internal fun onMessage(text: String) {
        when (text) {
            SPIRIT_MASK_USED -> if (StormSettings.spiritMaskWarning && stormActive) {
                ObbyChat.send(Component.literal("§c⚠ Spirit Mask used during Storm! ⚠"))
                println("[ObbyAddons] Spirit Mask used during Storm.")
            }
            STORM_START -> {
                ticks = 0
                stormActive = true
                deathTicks = 0
                deathDisplayStart = 0L
                println("[ObbyAddons] Storm timer started.")
            }
            STORM_ENRAGED -> if (StormSettings.firstDeathTime && stormActive) {
                deathTicks = ticks
                deathDisplayStart = System.currentTimeMillis()
                val seconds = deathText.label(deathTicks).string
                ObbyChat.send(Component.literal("§aStorm died at: §e${seconds}s"))
                println("[ObbyAddons] Storm died at: ${seconds}s")
            }
            STORM_DEAD -> {
                stormActive = false
                println("[ObbyAddons] Storm timer stopped at ${getSeconds()}s.")
            }
        }
    }

    private fun render(graphics: GuiGraphicsExtractor) {
        val settings = StormSettings
        val x: Int
        val y: Int
        val scale: Float
        val color: Int
        val text: Component
        // The first-death display takes priority over the normal timer.
        if (shouldRenderDeathTime()) {
            x = settings.stormDeathTimerX
            y = settings.stormDeathTimerY
            scale = settings.stormDeathTimerScale
            color = settings.stormDeathTimerColor
            text = deathText.label(deathTicks)
        } else {
            text = normalLabel() ?: return
            x = settings.stormTimerX
            y = settings.stormTimerY
            scale = settings.stormTimerScale
            color = settings.stormTimerColor
        }
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        pose.scale(scale, scale)
        graphics.text(Minecraft.getInstance().font, text, 0, 0, color, true)
        pose.popMatrix()
    }

    @JvmName("normalLabel")
    internal fun normalLabel(): Component? {
        if (!stormActive || !StormSettings.stormTickTimer) return null
        if (!StormSettings.tickDownFrom5) return timerText.label(ticks)
        val remaining = CRUSH_TICKS - ticks
        return if (remaining in 0..COUNTDOWN_TICKS) timerText.label(remaining) else null
    }

    private fun shouldRenderDeathTime(): Boolean =
        StormSettings.firstDeathTime && deathTicks > 0 &&
            System.currentTimeMillis() - deathDisplayStart <= DEATH_DISPLAY_DURATION

    @JvmStatic
    fun getSeconds(): Double = ticks / 20.0

    @JvmStatic
    fun getTicks(): Int = ticks

    @JvmStatic
    fun isStormActive(): Boolean = stormActive

    @JvmStatic
    fun reset() {
        ticks = 0
        stormActive = false
        deathTicks = 0
        deathDisplayStart = 0L
    }
}

/** Each HUD keeps one label, keyed by the exact tick value printed to the player. */
internal class StormTimerText {
    private var ticks = 0
    private var label: Component? = null

    fun label(displayTicks: Int): Component {
        val cached = label
        if (cached != null && ticks == displayTicks) return cached
        val formatted = Component.literal(String.format(Locale.US, "%.2f", displayTicks / 20.0))
        ticks = displayTicks
        label = formatted
        return formatted
    }
}
