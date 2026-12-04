package me.obbyaddons.client.features.general.chat

import me.obbyaddons.feature.Feature
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.chat.GuiMessage

class ChatCleanerFeature : Feature("Chat Cleaner", true) {
    override fun initialize() {
        Minecraft.getInstance().gui.hud.chat.setVisibleMessageFilter(::shouldShowMessage)
        println("[ObbyAddons] Chat Cleaner initialized.")
    }

    private fun shouldShowMessage(message: GuiMessage): Boolean {
        if (!isEnabled) return true
        val text = message.content().string
        if (!ChatRules.shouldHide(text)) return true
        println("[ObbyAddons] Hiding chat message: $text")
        return false
    }
}
