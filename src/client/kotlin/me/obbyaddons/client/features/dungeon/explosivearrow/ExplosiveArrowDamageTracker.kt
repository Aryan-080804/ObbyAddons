package me.obbyaddons.client.features.dungeon.explosivearrow

import me.obbyaddons.ObbyAddons
import me.obbyaddons.client.util.ObbyChat
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.network.chat.Component
import java.text.NumberFormat
import java.util.Locale

object ExplosiveArrowDamageTracker {
    private const val PREFIX = "Your Explosive Shot hit "
    private const val PLURAL = " enemies for "
    private const val SINGULAR = " enemy for "
    private const val SUFFIX = " damage."
    private var damagePerEnemy = 0L
    private var formattedDamage: String? = null
    private var cachedHudLabel: Component? = null
    // Both the game-message callback and HUD renderer run on the Minecraft client thread.
    private val formatter by lazy(LazyThreadSafetyMode.NONE) { NumberFormat.getIntegerInstance(Locale.US) }
    private val announceInChat: () -> Unit = {
        val gui: Gui? = Minecraft.getInstance().gui
        if (gui != null) {
            val formatted = formatDamage()
            ObbyChat.send(Component.literal("§aExplosive Shot did §e$formatted §adamage per enemy."))
        }
    }

    @JvmStatic
    fun init() {
        ClientReceiveMessageEvents.GAME.register { message, _ -> onGameMessage(message, announceInChat) }
        HudElementRegistry.addLast(ObbyAddons.id("explosive_arrow_damage_tracker")) { graphics, _ ->
            val settings = ExplosiveArrowSettings
            if (!settings.enabled || !settings.damageTrackerHudEnabled) return@addLast
            val client = Minecraft.getInstance()
            if (client.player == null) return@addLast

            val pose = graphics.pose()
            pose.pushMatrix()
            pose.translate(settings.damageTrackerX.toFloat(), settings.damageTrackerY.toFloat())
            pose.scale(settings.damageTrackerScale, settings.damageTrackerScale)
            graphics.text(client.font, hudLabel(), 0, 0, settings.damageTrackerColor, true)
            pose.popMatrix()
        }
    }

    @JvmName("onGameMessage")
    internal fun onGameMessage(message: Component, announce: () -> Unit) {
        if (!ExplosiveArrowSettings.enabled) return
        val text = message.string
        try {
            val damage = parseDamage(text) ?: return
            if (damage != damagePerEnemy) {
                damagePerEnemy = damage
                formattedDamage = null
                cachedHudLabel = null
            }
            // Announce every valid hit, including repeated values.
            announce()
        } catch (exception: Exception) {
            println("[ObbyAddons] Failed to parse Explosive Shot damage.")
            exception.printStackTrace()
        }
    }

    private fun parseDamage(text: String): Long? {
        val prefixIndex = text.indexOf(PREFIX)
        if (prefixIndex < 0) return null
        val enemiesStart = prefixIndex + PREFIX.length
        var middle = PLURAL
        var middleIndex = text.indexOf(middle, enemiesStart)
        if (middleIndex < 0) {
            middle = SINGULAR
            middleIndex = text.indexOf(middle, enemiesStart)
        }
        if (middleIndex < 0) return null
        val damageStart = middleIndex + middle.length
        val damageEnd = text.indexOf(SUFFIX, damageStart)
        if (damageEnd < 0) return null

        val enemies = Integer.parseInt(text.substring(enemiesStart, middleIndex).trim { it <= ' ' })
        val total = text.substring(damageStart, damageEnd).replace(",", "").trim { it <= ' ' }.toDouble()
        return if (enemies > 0) Math.round(total / enemies) else null
    }

    private fun formatDamage(): String {
        val cached = formattedDamage
        if (cached != null) return cached
        val formatted = formatter.format(damagePerEnemy)
        formattedDamage = formatted
        return formatted
    }

    @JvmName("hudLabel")
    internal fun hudLabel(): Component {
        val cached = cachedHudLabel
        if (cached != null) return cached
        val label = Component.literal("Explosive Arrow: " + formatDamage())
        cachedHudLabel = label
        return label
    }

    @JvmStatic
    fun getDamagePerEnemy(): Long = damagePerEnemy
}
