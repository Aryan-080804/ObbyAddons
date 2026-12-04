package me.obbyaddons.client.features.dungeon.terminator;

import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.util.SkyblockItemUtils;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TerminatorOverlayTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void acceptsOnlyTheExactTopLevelTerminatorId() {
        assertFalse(SkyblockItemUtils.isTerminator(null));
        assertFalse(SkyblockItemUtils.isTerminator(ItemStack.EMPTY));
        assertFalse(SkyblockItemUtils.isTerminator(stack("terminator", "ultimate_rend")));
        assertFalse(SkyblockItemUtils.isTerminator(stack("DEATH_BOW", "ultimate_rend")));
        assertTrue(SkyblockItemUtils.isTerminator(stack("TERMINATOR")));
        assertEquals("", SkyblockItemUtils.getTerminatorEnchantOverlay(stack("TERMINATOR")));
    }

    @Test
    void preservesUltimateOrderAndReadsReplacementComponentsImmediately() {
        var item = stack("TERMINATOR", "ultimate_reiterate", "ultimate_soul_eater", "ultimate_fatal_tempo", "ultimate_rend");
        assertEquals("D", SkyblockItemUtils.getTerminatorEnchantOverlay(item));
        replaceData(item, "TERMINATOR", "ultimate_soul_eater", "ultimate_fatal_tempo", "ultimate_rend");
        assertEquals("SE", SkyblockItemUtils.getTerminatorEnchantOverlay(item));
        replaceData(item, "TERMINATOR", "ultimate_fatal_tempo", "ultimate_rend");
        assertEquals("FT", SkyblockItemUtils.getTerminatorEnchantOverlay(item));
        replaceData(item, "TERMINATOR", "ultimate_rend");
        assertEquals("R", SkyblockItemUtils.getTerminatorEnchantOverlay(item));
        item.remove(DataComponents.CUSTOM_DATA);
        assertEquals("", SkyblockItemUtils.getTerminatorEnchantOverlay(item));
    }

    @Test
    void selectsAtMostOneLabelAndKeepsTheOverlayTogglesIndependent() {
        var renderer = TerminatorOverlayRenderer.INSTANCE;
        var term = stack("TERMINATOR", "ultimate_soul_eater");
        var bow = stack("EXPLOSIVE_BOW", "ultimate_reiterate");
        var label = renderer.overlayLabel(term, true, true);
        assertEquals("SE", label.getString());
        assertSame(label, renderer.overlayLabel(term, true, false));
        assertNull(renderer.overlayLabel(term, false, true));
        assertEquals("E", renderer.overlayLabel(bow, true, true).getString());
        assertEquals("DB", renderer.overlayLabel(stack("DEATH_BOW"), false, true).getString());
        assertNull(renderer.overlayLabel(bow, true, false));
        assertNull(renderer.overlayLabel(bow, false, false));
        assertNull(renderer.overlayLabel(ItemStack.EMPTY, true, true));
        assertNull(renderer.overlayLabel(stack("TERMINATOR"), true, true));
        assertNull(renderer.overlayLabel(stack("UNKNOWN"), true, true));
    }

    @Test
    void keepsTheOriginalFeatureNameAndReadsItsSavedToggle() {
        var config = ObbyConfig.get();
        boolean before = config.terminatorOverlayEnabled;
        try {
            config.terminatorOverlayEnabled = false;
            var feature = new TerminatorOverlayFeature();
            assertEquals("Term Ult Enchant", feature.getName());
            assertFalse(feature.isEnabled());
            config.terminatorOverlayEnabled = true;
            assertTrue(new TerminatorOverlayFeature().isEnabled());
        } finally {
            config.terminatorOverlayEnabled = before;
        }
    }

    private static ItemStack stack(String id, String... enchantments) {
        var stack = new ItemStack(Holder.direct(Items.BOW, DataComponentMap.EMPTY));
        replaceData(stack, id, enchantments);
        return stack;
    }

    private static void replaceData(ItemStack stack, String id, String... names) {
        var tag = new CompoundTag();
        var enchantments = new CompoundTag();
        // Legacy detection tests enchantment key presence, even when its level is zero.
        for (String name : names) enchantments.putInt(name, 0);
        tag.putString("id", id);
        tag.put("enchantments", enchantments);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
}
