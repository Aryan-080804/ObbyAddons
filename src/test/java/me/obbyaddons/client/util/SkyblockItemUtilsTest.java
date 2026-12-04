package me.obbyaddons.client.util;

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

class SkyblockItemUtilsTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void readsOnlyCurrentTopLevelStringMetadata() {
        var stack = new ItemStack(Holder.direct(Items.BOW, DataComponentMap.EMPTY));
        assertEquals("", SkyblockItemUtils.getSkyblockId(null));
        assertEquals("", SkyblockItemUtils.getSkyblockId(ItemStack.EMPTY));
        assertEquals("", SkyblockItemUtils.getSkyblockId(stack));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        assertEquals("", SkyblockItemUtils.getSkyblockId(stack));

        var tag = new CompoundTag();
        var nested = new CompoundTag();
        nested.putString("id", "TERMINATOR");
        tag.put("extra", nested);
        tag.putInt("id", 42);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertEquals("", SkyblockItemUtils.getSkyblockId(stack));

        tag.putString("id", "DEATH_BOW");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertEquals("DEATH_BOW", SkyblockItemUtils.getSkyblockId(stack));
        assertEquals("DB", SkyblockItemUtils.getM7ArchBowOverlay(stack));
        tag.putString("id", "TERMINATOR");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        assertTrue(SkyblockItemUtils.isTerminator(stack));
        assertEquals("", SkyblockItemUtils.getM7ArchBowOverlay(stack));
        stack.remove(DataComponents.CUSTOM_DATA);
        assertEquals("", SkyblockItemUtils.getSkyblockId(stack));
    }
}
