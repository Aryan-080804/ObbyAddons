package me.obbyaddons.client.features.dungeon.tracker

import me.obbyaddons.ObbyAddons
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

object DungeonRunTrackerHud {
    @JvmStatic
    fun init() {
        HudElementRegistry.addLast(ObbyAddons.id("dungeon_run_tracker")) { graphics, _ ->
            if (!DungeonRunTrackerSettings.enabled || !DungeonRunTrackerSettings.hudEnabled) return@addLast
            val minecraft = Minecraft.getInstance()
            if (minecraft.player == null) return@addLast

            val floor = DungeonRunStats.getLatestFloor()
            val runs = DungeonRunStats.getTotalRuns()
            val last = DungeonRunStats.formatTime(DungeonRunStats.getLastTimeMs())
            val average = DungeonRunStats.formatTime(DungeonRunStats.getAverageTimeMs())
            val best = DungeonRunStats.formatTime(DungeonRunStats.getBestTimeMs())
            val lines = arrayOf(floor, "Runs: $runs", "Last: $last", "Avg: $average", "Best: $best")
            val pose = graphics.pose()
            val scale = DungeonRunTrackerSettings.scale
            pose.pushMatrix()
            pose.translate(DungeonRunTrackerSettings.x.toFloat(), DungeonRunTrackerSettings.y.toFloat())
            pose.scale(scale, scale)
            val font = minecraft.font
            var y = 0
            for (line in lines) {
                graphics.text(font, Component.literal(line), 0, y, DungeonRunTrackerSettings.color, true)
                y += font.lineHeight + 1
            }
            pose.popMatrix()
        }
    }
}
