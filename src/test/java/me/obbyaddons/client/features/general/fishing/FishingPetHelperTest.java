package me.obbyaddons.client.features.general.fishing;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static me.obbyaddons.client.features.general.fishing.FishingPetHelperKt.inspectPet;
import static me.obbyaddons.client.features.general.fishing.FishingPetHelperKt.matchesPetMenuTitle;
import static org.junit.jupiter.api.Assertions.*;

class FishingPetHelperTest {
    @BeforeAll
    static void bootstrapItems() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void recognizesOnlyTheOriginalPetMenuTitles() {
        assertTrue(matchesPetMenuTitle(" Pets "));
        assertTrue(matchesPetMenuTitle("(12/14)Pets"));
        assertTrue(matchesPetMenuTitle("(1/3)   Pets"));
        assertFalse(matchesPetMenuTitle("Pets (1/3)"));
        assertFalse(matchesPetMenuTitle("Your Pets"));
        assertFalse(matchesPetMenuTitle("pets"));
    }

    @Test
    void preservesPetClassificationAndEquippedPrecedence() {
        assertEquals(PetState.INVALID, inspectPet(ItemStack.EMPTY));
        assertEquals(PetState.INVALID, inspectPet(item("Cat", "Unrelated lore")));
        assertEquals(PetState.AVAILABLE, inspectPet(item("[Lvl 100] Cat")));
        assertEquals(PetState.AVAILABLE, inspectPet(item("Cat", "§aClick to summon!")));
        assertEquals(PetState.EQUIPPED, inspectPet(item("Cat", "Click to despawn!")));
        assertEquals(PetState.EQUIPPED, inspectPet(item("[Lvl 1] Cat", "Click to summon!", "Click to despawn!")));
    }

    @Test
    void exposesTheSamePetMenuKeyConflictsToCommandKeybinds() {
        int[] numbers = {InputConstants.KEY_1, InputConstants.KEY_2, InputConstants.KEY_3, InputConstants.KEY_4,
                InputConstants.KEY_5, InputConstants.KEY_6, InputConstants.KEY_7, InputConstants.KEY_8, InputConstants.KEY_9};
        int[] keypad = {InputConstants.KEY_NUMPAD1, InputConstants.KEY_NUMPAD2, InputConstants.KEY_NUMPAD3,
                InputConstants.KEY_NUMPAD4, InputConstants.KEY_NUMPAD5, InputConstants.KEY_NUMPAD6,
                InputConstants.KEY_NUMPAD7, InputConstants.KEY_NUMPAD8, InputConstants.KEY_NUMPAD9};
        assertTrue(Arrays.stream(numbers).allMatch(FishingPetHelper::usesPetMenuKey));
        assertTrue(Arrays.stream(keypad).allMatch(FishingPetHelper::usesPetMenuKey));
        assertFalse(FishingPetHelper.usesPetMenuKey(InputConstants.KEY_0));
        assertFalse(FishingPetHelper.usesPetMenuKey(InputConstants.KEY_NUMPAD0));
        assertFalse(FishingPetHelper.usesPetMenuKey(-4));
        assertFalse(FishingPetHelper.usesPetMenuKey(-5));
    }

    private static ItemStack item(String name, String... lore) {
        var stack = new ItemStack(Holder.direct(Items.STONE, DataComponentMap.EMPTY));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.LORE, new ItemLore(Arrays.stream(lore)
                .<Component>map(Component::literal).toList()));
        return stack;
    }
}
