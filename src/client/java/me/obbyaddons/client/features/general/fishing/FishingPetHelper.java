
package me.obbyaddons.client.features.general.fishing;

import me.obbyaddons.client.config.ObbyConfig;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.regex.Pattern;

public final class FishingPetHelper {

    // =========================
    // CONSTANTS
    // =========================

    private static final int MENU_TIMEOUT = 40;
    private static final int CLICK_COOLDOWN = 10;

    /*
     * Pet menu positions based on the standard
     * Hypixel SkyBlock Pets menu layout.
     *
     * Reference:
     * https://github.com/odtheking/Odin
     */

    private static final int[] PET_SLOTS = {
            10, 11, 12, 13, 14, 15, 16, 19, 20
    };

    private static final Pattern PET_MENU_PATTERN =
            Pattern.compile(
                    "(?:\\(\\d+/\\d+\\)\\s*)?Pets"
            );

    // =========================
    // RUNTIME STATE
    // =========================

    private static boolean wasFishing = false;
    private static boolean pendingSelection = false;

    private static int timeout = 0;
    private static int cooldown = 0;

    private static Object previousLevel;

    private FishingPetHelper() {
    }

    // =========================
    // INITIALIZATION
    // =========================

    public static void init() {

        ClientTickEvents.END_CLIENT_TICK.register(
                FishingPetHelper::tick
        );
    }

    // =========================
    // CLIENT TICK
    // =========================

    private static void tick(Minecraft mc) {

        if (mc.player == null || mc.level == null) {

            reset();

            previousLevel = null;

            return;
        }

        if (previousLevel != mc.level) {

            reset();

            previousLevel = mc.level;

            wasFishing = mc.player.fishing != null;

            return;
        }

        if (cooldown > 0) {
            cooldown--;
        }

        boolean fishing =
                mc.player.fishing != null;

        boolean newCast =
                fishing && !wasFishing;

        wasFishing = fishing;

        if (!ObbyConfig.get().fishingPetHelperEnabled) {

            pendingSelection = false;

            return;
        }

        if (
                newCast
                        && mc.gui.screen() == null
                        && mc.getConnection() != null
                        && cooldown == 0
                        && !pendingSelection
        ) {

            openPetMenu(mc);
        }

        if (!pendingSelection) {
            return;
        }

        if (--timeout <= 0 || !fishing) {

            pendingSelection = false;

            return;
        }

        if (
                mc.gui.screen()
                        instanceof AbstractContainerScreen<?> screen
        ) {

            if (!isPetMenu(screen)) {

                pendingSelection = false;

                return;
            }

            handleAutomaticSelection(mc, screen);

        } else if (mc.gui.screen() != null) {

            pendingSelection = false;
        }
    }

    // =========================
    // PET MENU DETECTION
    // =========================

    public static boolean isPetMenu(
            AbstractContainerScreen<?> screen
    ) {

        String title =
                screen.getTitle()
                        .getString()
                        .trim();

        return PET_MENU_PATTERN
                .matcher(title)
                .matches();
    }

    // =========================
    // OPEN PET MENU
    // =========================

    private static void openPetMenu(Minecraft mc) {

        if (mc.getConnection() == null) {
            return;
        }

        pendingSelection = true;

        timeout = MENU_TIMEOUT;

        mc.getConnection().sendCommand("pets");
    }

    // =========================
    // AUTOMATIC SELECTION
    // =========================

    private static void handleAutomaticSelection(
            Minecraft mc,
            AbstractContainerScreen<?> screen
    ) {

        int petNumber =
                ObbyConfig.get().fishingPetSlot;

        Slot slot =
                getPetSlot(screen, petNumber);

        if (slot == null || !slot.hasItem()) {
            return;
        }

        if (!isValidPet(slot.getItem())) {
            return;
        }

        // Never unequip an already equipped pet.

        if (isPetEquipped(slot.getItem())) {

            pendingSelection = false;

            closePetMenu(mc, screen);

            return;
        }

        if (selectPet(mc, screen, slot)) {

            pendingSelection = false;
        }
    }

    // =========================
    // NUMBER KEY HANDLING
    // =========================

    public static boolean handleKeyPressed(
            AbstractContainerScreen<?> screen,
            KeyEvent event
    ) {

        if (!ObbyConfig.get().petMenuKeybindsEnabled) {
            return false;
        }

        if (!isPetMenu(screen)) {
            return false;
        }

        int petNumber =
                getPetNumber(event.key());

        if (petNumber == -1) {
            return false;
        }

        Minecraft mc =
                Minecraft.getInstance();

        Slot slot =
                getPetSlot(screen, petNumber);

        // Cancel vanilla hotbar swapping even when
        // the selected pet position is empty.

        if (slot == null || !slot.hasItem()) {
            return true;
        }

        if (!isValidPet(slot.getItem())) {
            return true;
        }

        // Manual selection takes priority.

        pendingSelection = false;

        if (isPetEquipped(slot.getItem())) {

            closePetMenu(mc, screen);

            return true;
        }

        selectPet(mc, screen, slot);

        return true;
    }

    // =========================
    // KEY MAPPING
    // =========================

    private static int getPetNumber(int key) {

        return switch (key) {

            case InputConstants.KEY_1,
                 InputConstants.KEY_NUMPAD1 -> 1;

            case InputConstants.KEY_2,
                 InputConstants.KEY_NUMPAD2 -> 2;

            case InputConstants.KEY_3,
                 InputConstants.KEY_NUMPAD3 -> 3;

            case InputConstants.KEY_4,
                 InputConstants.KEY_NUMPAD4 -> 4;

            case InputConstants.KEY_5,
                 InputConstants.KEY_NUMPAD5 -> 5;

            case InputConstants.KEY_6,
                 InputConstants.KEY_NUMPAD6 -> 6;

            case InputConstants.KEY_7,
                 InputConstants.KEY_NUMPAD7 -> 7;

            case InputConstants.KEY_8,
                 InputConstants.KEY_NUMPAD8 -> 8;

            case InputConstants.KEY_9,
                 InputConstants.KEY_NUMPAD9 -> 9;

            default -> -1;
        };
    }

    // =========================
    // PET SLOT MAPPING
    // =========================

    private static Slot getPetSlot(
            AbstractContainerScreen<?> screen,
            int petNumber
    ) {

        if (
                petNumber < 1
                        || petNumber > PET_SLOTS.length
        ) {
            return null;
        }

        int slotIndex =
                PET_SLOTS[petNumber - 1];

        if (slotIndex >= screen.getMenu().slots.size()) {
            return null;
        }

        Slot slot =
                screen.getMenu().slots.get(slotIndex);

        Minecraft mc =
                Minecraft.getInstance();

        if (
                mc.player != null
                        && slot.container
                        == mc.player.getInventory()
        ) {
            return null;
        }

        return slot;
    }

    // =========================
    // PET VALIDATION
    // =========================

    private static boolean isValidPet(
            ItemStack stack
    ) {

        if (stack == null || stack.isEmpty()) {
            return false;
        }

        String name =
                stack.getHoverName().getString();

        // Standard SkyBlock pet names begin
        // with a level indicator.

        return name.matches(
                ".*\\[Lvl\\s+\\d+\\].*"
        ) || hasLore(stack, "Click to summon!")
          || hasLore(stack, "Click to despawn!");
    }

    // =========================
    // EQUIPPED PET DETECTION
    // =========================

    private static boolean isPetEquipped(
            ItemStack stack
    ) {

        return hasLore(
                stack,
                "Click to despawn!"
        );
    }

    private static boolean hasLore(
            ItemStack stack,
            String text
    ) {

        if (stack == null || stack.isEmpty()) {
            return false;
        }

        ItemLore lore =
                stack.get(DataComponents.LORE);

        if (lore == null) {
            return false;
        }

        return lore.lines()
                .stream()
                .anyMatch(line ->
                        line.getString().contains(text)
                );
    }

    // =========================
    // PET SELECTION
    // =========================

    private static boolean selectPet(
            Minecraft mc,
            AbstractContainerScreen<?> screen,
            Slot slot
    ) {

        if (
                mc.player == null
                        || mc.gameMode == null
                        || cooldown > 0
        ) {
            return false;
        }

        if (mc.gui.screen() != screen) {
            return false;
        }

        if (!isValidPet(slot.getItem())) {
            return false;
        }

        if (isPetEquipped(slot.getItem())) {
            return false;
        }

        cooldown = CLICK_COOLDOWN;

        mc.gameMode.handleContainerInput(
                screen.getMenu().containerId,
                slot.index,
                0,
                ContainerInput.PICKUP,
                mc.player
        );

        return true;
    }

    // =========================
    // CLOSE PET MENU
    // =========================

    private static void closePetMenu(
            Minecraft mc,
            AbstractContainerScreen<?> screen
    ) {

        if (mc.gui.screen() != screen) {
            return;
        }

        screen.onClose();

        cooldown = CLICK_COOLDOWN;
    }

    // =========================
    // RESET
    // =========================

    private static void reset() {

        wasFishing = false;

        pendingSelection = false;

        timeout = 0;

        cooldown = 0;
    }
}
