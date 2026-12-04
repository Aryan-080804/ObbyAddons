package me.obbyaddons.client.util

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.contents.PlainTextContents

object ObbyChat {
    private const val BRAND = "[OBBY]"
    private const val LEGACY_BRAND = "[ObbyAddons]"
    private val prefix = Component.literal("$BRAND ").withStyle(Style.EMPTY.withColor(0xAA55FF).withBold(true))

    @JvmStatic
    fun send(message: Component) {
        val gui: Gui? = Minecraft.getInstance().gui
        gui?.hud?.chat?.addClientSystemMessage(format(message))
    }

    @JvmStatic
    fun format(message: Component): Component {
        val siblings = message.siblings
        // A wrapper made by this formatter already has a correctly styled prefix.
        val alreadyWrapped = message.contents == PlainTextContents.EMPTY && message.style == Style.EMPTY &&
            siblings.size == 2 && siblings[0] == prefix
        val body = if (alreadyWrapped) siblings[1] else message
        val unprefixed = stripBrand(body)
        if (alreadyWrapped && unprefixed === body) return message

        // An empty root keeps the prefix style from flowing into the message body.
        return Component.empty().append(prefix.copy()).append(unprefixed)
    }

    private fun stripBrand(message: Component): Component {
        val literal = message.contents as? PlainTextContents ?: return message
        val text = literal.text()
        var start = 0
        while (true) {
            val length = when {
                text.startsWith(BRAND, start) -> BRAND.length
                text.startsWith(LEGACY_BRAND, start) -> LEGACY_BRAND.length
                else -> break
            }
            start += length
            if (start < text.length && text[start] == ' ') start++
        }
        if (start != 0) {
            return Component.literal(text.substring(start)).withStyle(message.style).also {
                message.siblings.forEach(it::append)
            }
        }
        // A pre-existing prefix can be the first styled sibling of an empty root.
        if (text.isNotEmpty()) return message
        val first = message.siblings.firstOrNull() ?: return message
        val replacement = stripBrand(first)
        if (replacement === first) return message
        return Component.empty().withStyle(message.style).append(replacement).also {
            for (index in 1 until message.siblings.size) it.append(message.siblings[index])
        }
    }
}
