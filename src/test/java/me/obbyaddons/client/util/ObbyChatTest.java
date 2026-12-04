package me.obbyaddons.client.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ObbyChatTest {
    @Test
    void appliesOnlyTheSharedBoldRgbPrefix() {
        var body = Component.literal("Lootshare Tracker enabled!");
        var message = ObbyChat.format(body);
        assertEquals("[OBBY] Lootshare Tracker enabled!", message.getString());
        var prefix = message.getSiblings().getFirst();
        assertEquals("[OBBY] ", prefix.getString());
        assertTrue(prefix.getStyle().isBold());
        assertEquals(0xAA55FF, prefix.getStyle().getColor().getValue());
        assertEquals(Style.EMPTY, message.getStyle());
        assertEquals(Style.EMPTY, body.getStyle());
        assertSame(body, message.getSiblings().getLast());
    }

    @Test
    void retainsTranslationColorsClicksAndHoverContent() {
        var click = new ClickEvent.RunCommand("/oa help");
        var hover = new HoverEvent.ShowText(Component.literal("Open help"));
        var style = Style.EMPTY.withColor(ChatFormatting.GREEN).withClickEvent(click).withHoverEvent(hover);
        var translated = Component.translatableWithFallback("obbyaddons.test.message", "Open %s",
                Component.literal("help").withStyle(ChatFormatting.YELLOW)).withStyle(style);
        var result = ObbyChat.format(translated);
        assertSame(translated, result.getSiblings().getLast());
        assertEquals(click, translated.getStyle().getClickEvent());
        assertEquals(hover, translated.getStyle().getHoverEvent());
        assertEquals(style.getColor(), translated.getStyle().getColor());
        assertEquals("[OBBY] Open help", result.getString());
    }

    @Test
    void replacesLegacyAndUnstyledPrefixesWithoutDuplicatingOurOwn() {
        var child = Component.literal("details").withStyle(ChatFormatting.YELLOW);
        var legacy = Component.literal("[ObbyAddons] [OBBY] Ready ").withStyle(ChatFormatting.GREEN).append(child);
        var result = ObbyChat.format(legacy);
        assertEquals("[OBBY] Ready details", result.getString());
        assertSame(child, result.getSiblings().getLast().getSiblings().getFirst());
        assertEquals(legacy.getStyle(), result.getSiblings().getLast().getStyle());
        assertEquals("[ObbyAddons] [OBBY] Ready details", legacy.getString());
        assertSame(result, ObbyChat.format(result));

        var split = Component.empty().append(Component.literal("[ObbyAddons] ").withStyle(ChatFormatting.RED))
                .append(child);
        assertEquals("[OBBY] details", ObbyChat.format(split).getString());
        assertEquals("[OBBY] A literal [ObbyAddons] reference",
                ObbyChat.format(Component.literal("A literal [ObbyAddons] reference")).getString());
    }
}
