package me.obbyaddons.client.features.dungeon.storm

import me.obbyaddons.ObbyAddons
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

object StormLastBreathTimer {
    private const val BASE_TARGET_TICK = 32 * 20
    private const val COUNTDOWN_TICKS = 5 * 20
    private const val SHOOT_BOW_DURATION_TICKS = 10
    private val countdownText = StormTimerText()
    private val shootBow = Component.literal("SHOOT BOW")

    @JvmStatic
    fun init() {
        HudElementRegistry.addLast(ObbyAddons.id("storm_last_breath_timer")) { graphics, _ ->
            val settings = StormSettings
            val text = currentLabel() ?: return@addLast
            val pose = graphics.pose()
            pose.pushMatrix()
            pose.translate(settings.stormLbX.toFloat(), settings.stormLbY.toFloat())
            pose.scale(settings.stormLbScale, settings.stormLbScale)
            graphics.text(Minecraft.getInstance().font, text, 0, 0, settings.stormLbColor, true)
            pose.popMatrix()
        }
    }

    @JvmName("currentLabel")
    internal fun currentLabel(): Component? {
        if (!StormSettings.stormLbEnabled || !StormTickTimer.isStormActive()) return null
        val ticks = StormTickTimer.getTicks()
        val target = BASE_TARGET_TICK + StormSettings.stormLbTickOffset
        if (ticks < target - COUNTDOWN_TICKS || ticks >= target + SHOOT_BOW_DURATION_TICKS) return null
        return if (ticks < target) countdownText.label(target - ticks) else shootBow
    }
}
