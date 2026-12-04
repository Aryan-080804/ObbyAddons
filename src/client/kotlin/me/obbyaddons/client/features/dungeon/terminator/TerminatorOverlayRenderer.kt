package me.obbyaddons.client.features.dungeon.terminator

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.util.SkyblockItemUtils
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

object TerminatorOverlayRenderer {
    private val labels = java.util.Map.of(
        "D", Component.literal("D"),
        "SE", Component.literal("SE"),
        "FT", Component.literal("FT"),
        "R", Component.literal("R"),
        "E", Component.literal("E"),
        "DB", Component.literal("DB"),
    )

    @JvmStatic
    fun render(graphics: GuiGraphicsExtractor, stack: ItemStack?, x: Int, y: Int) {
        val config = ObbyConfig.get()
        val text = overlayLabel(stack, config.terminatorOverlayEnabled, config.m7ArchBowsEnabled) ?: return
        val font = Minecraft.getInstance().font
        val pose = graphics.pose()
        pose.pushMatrix()
        pose.translate(x.toFloat(), y.toFloat())
        pose.scale(0.9f, 0.9f)
        graphics.text(font, text, 1, 10, TerminatorOverlaySettings.color, true)
        pose.popMatrix()
    }

    @JvmName("overlayLabel")
    internal fun overlayLabel(stack: ItemStack?, terminatorEnabled: Boolean, bowEnabled: Boolean): Component? {
        val enchant = if (terminatorEnabled) TerminatorEnchantOverlay.label(stack) else ""
        val label = if (enchant.isEmpty() && bowEnabled) SkyblockItemUtils.getM7ArchBowOverlay(stack) else enchant
        if (label.isEmpty()) return null
        return labels[label] ?: Component.literal(label)
    }
}
