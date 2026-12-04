package me.obbyaddons.client.features.dungeon.archbows;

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

class M7ArchBowsFeatureTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void labelsExactSkyblockIdsEvenWhenOtherMetadataIsPresent() {
        var stack = item();
        setId(stack, "EXPLOSIVE_BOW");
        assertEquals("E", SkyblockItemUtils.getM7ArchBowOverlay(stack));
        setId(stack, "DEATH_BOW");
        assertEquals("DB", SkyblockItemUtils.getM7ArchBowOverlay(stack));
        setId(stack, "death_bow");
        assertEquals("", SkyblockItemUtils.getM7ArchBowOverlay(stack));
    }

    @Test
    void ignoresMissingNestedAndWrongTypeIds() {
        assertEquals("", SkyblockItemUtils.getM7ArchBowOverlay(null));
        assertEquals("", SkyblockItemUtils.getM7ArchBowOverlay(ItemStack.EMPTY));
        var stack = item();
        assertEquals("", SkyblockItemUtils.getM7ArchBowOverlay(stack));
        var tag = new CompoundTag();
        tag.putInt("id", 3);
        var nested = new CompoundTag();
        nested.putString("id", "EXPLOSIVE_BOW");
        tag.put("nested", nested);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertEquals("", SkyblockItemUtils.getM7ArchBowOverlay(stack));
    }

    @Test
    void keepsItsExistingNameAndReadsTheSavedToggleOnConstruction() {
        var config = ObbyConfig.get();
        boolean enabled = config.m7ArchBowsEnabled;
        try {
            config.m7ArchBowsEnabled = false;
            var disabled = new M7ArchBowsFeature();
            assertEquals("M7 Arch Bows", disabled.getName());
            assertFalse(disabled.isEnabled());
            config.m7ArchBowsEnabled = true;
            assertTrue(new M7ArchBowsFeature().isEnabled());
        } finally {
            config.m7ArchBowsEnabled = enabled;
        }
    }

    private static ItemStack item() {
        return new ItemStack(Holder.direct(Items.BOW, DataComponentMap.EMPTY));
    }

    private static void setId(ItemStack stack, String id) {
        var tag = new CompoundTag();
        tag.putString("id", id);
        tag.putString("uuid", "test-item");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
}
