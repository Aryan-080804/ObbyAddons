package me.obbyaddons.client.gui

import me.obbyaddons.client.config.ObbyConfig
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

internal class LootshareSettingsScreen(private val parent: Screen) : Screen(Component.literal("Lootshare Tracker")) {
    private var advanced = false

    override fun init() {
        val config = ObbyConfig.get()
        val y = maxOf(25, height / 2 - 70)
        if (advanced) {
            commandButton("Experimental tracking: ${state(config.lootshareExperimental)}", y,
                "experimental ${flip(config.lootshareExperimental)}")
            commandButton("Sack diagnostics: ${state(config.lootshareSacks)}", y + 23, "sacks ${flip(config.lootshareSacks)}")
            commandButton("Debug logging: ${state(config.lootshareDebug)}", y + 46, "debug ${flip(config.lootshareDebug)}")
            commandButton("Detailed HUD: ${state(config.lootshareAdvancedHud)}", y + 69, "advanced overlay")
            commandButton("Attribution: " + if (config.lootshareBalanced) "Balanced" else "Conservative", y + 92,
                "mode " + if (config.lootshareBalanced) "conservative" else "balanced")
            button("Back", y + 124) {
                advanced = false
                rebuildWidgets()
            }
        } else {
            button("HUD: ${state(config.lootshareHudEnabled)}", y) {
                config.lootshareHudEnabled = !config.lootshareHudEnabled
                ObbyConfig.save()
                rebuildWidgets()
            }
            button("Display mode: " + if (config.lootshareLifetime) "Lifetime" else "Session", y + 23) {
                config.lootshareLifetime = !config.lootshareLifetime
                ObbyConfig.save()
                rebuildWidgets()
            }
            button("Advanced", y + 46) {
                advanced = true
                rebuildWidgets()
            }
            button("Edit HUD layout", y + 69) { minecraft.setScreenAndShow(HudEditorScreen(this)) }
            button("Done", y + 101, ::onClose)
        }
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        val label = if (advanced) "Lootshare Tracker · Advanced" else "Lootshare Tracker"
        graphics.text(font, label, (width - font.width(label)) / 2, 9, -1, true)
        if (advanced) {
            val hint = "/oa lootshare advanced"
            graphics.text(font, hint, (width - font.width(hint)) / 2, maxOf(25, height / 2 - 70) + 115,
                0xFFBBBBBB.toInt(), true)
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }

    private fun commandButton(label: String, y: Int, command: String) {
        button(label, y) {
            val connection = minecraft.connection
            if (connection != null) {
                connection.sendCommand("oa lootshare $command")
                rebuildWidgets()
            }
        }
    }

    private fun button(label: String, y: Int, action: () -> Unit) {
        addRenderableWidget(Button.builder(Component.literal(label)) { action() }
            .bounds(width / 2 - 100, y, 200, 20).build())
    }

    private fun state(enabled: Boolean) = if (enabled) "On" else "Off"
    private fun flip(enabled: Boolean) = if (enabled) "disable" else "enable"

    override fun onClose() {
        minecraft.setScreenAndShow(parent)
    }
}
