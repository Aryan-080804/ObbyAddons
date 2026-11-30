package me.obbyaddons.client.features.general.fishing;

import me.obbyaddons.client.config.ObbyConfig;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.regex.Pattern;
import java.util.concurrent.ThreadLocalRandom;

public final class FishingPetHelper {

    // =========================
    // CONSTANTS
    // =========================

    private static final int MENU_TIMEOUT = 40;
    private static final int CLICK_COOLDOWN = 10;
    private static final int CAST_TIMEOUT = 40;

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

    private static int castWindow = 0;
    private static int timeout = 0;
    private static int cooldown = 0;

    private static long openAt = -1;
    private static long selectAt = -1;

    private static AbstractContainerScreen<?> selectionScreen;

    private static Object previousLevel;

    private FishingPetHelper() {
    }

    // =========================
    // DELAY MANAGEMENT
    // =========================

    private static long deadline(int min, int max) {

        int lo = Math.max(0, Math.min(1000, min));
        int hi = Math.max(lo, Math.min(1000, max));

        return System.nanoTime()
                + ThreadLocalRandom.current()
                .nextInt(lo, hi + 1) * 1_000_000L;
    }

    private static void cancelPending() {

        openAt = -1;
        selectAt = -1;

        selectionScreen = null;
        pendingSelection = false;
    }

    // =========================
    // INITIALIZATION
    // =========================

    public static void init() {

        UseItemCallback.EVENT.register((player, level, hand) -> {

            Minecraft mc = Minecraft.getInstance();

            if (player != mc.player
                    || player.isSpectator()
                    || !ObbyConfig.get().fishingPetHelperEnabled) {

                return InteractionResult.PASS;
            }

            if (!(player.getItemInHand(hand).getItem()
                    instanceof FishingRodItem)) {

                return InteractionResult.PASS;
            }

            // Existing bobber means the player is reeling.

            if (mc.player.fishing != null) {

                castWindow = 0;

                cancelPending();

            } else {

                // Wait for confirmation of a new cast.

                castWindow = CAST_TIMEOUT;
            }

            return InteractionResult.PASS;
        });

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
                fishing
                        && !wasFishing
                        && castWindow > 0;

        wasFishing = fishing;

        if (newCast) {

            castWindow = 0;

        } else if (castWindow > 0) {

            castWindow--;
        }

        if (!ObbyConfig.get().fishingPetHelperEnabled) {

            castWindow = 0;

            cancelPending();

            return;
        }

        if (!fishing) {

            cancelPending();

            return;
        }

        ObbyConfig config = ObbyConfig.get();

        // Schedule the menu opening once per cast.

        if (newCast
                && mc.gui.screen() == null
                && !pendingSelection) {

            openAt = deadline(
                    config.fishingPetOpenMinMs,
                    config.fishingPetOpenMaxMs
            );
        }

        // Wait for the configured opening delay.

        if (openAt != -1) {

            if (mc.gui.screen() != null
                    || mc.getConnection() == null) {

                cancelPending();

            } else if (System.nanoTime() - openAt >= 0
                    && cooldown == 0) {

                openAt = -1;

                openPetMenu(mc);
            }
        }

        if (!pendingSelection) {
            return;
        }

        if (--timeout <= 0) {

            cancelPending();

            return;
        }

        if (mc.gui.screen()
                instanceof AbstractContainerScreen<?> screen) {

            if (!isPetMenu(screen)
                    || (selectionScreen != null
                    && selectionScreen != screen)) {

                cancelPending();

                return;
            }

            // Schedule the selection once the menu opens.

            if (selectionScreen == null) {

                selectionScreen = screen;

                selectAt = deadline(
                        config.fishingPetSwapMinMs,
                        config.fishingPetSwapMaxMs
                );

                timeout = MENU_TIMEOUT;
            }

            // Wait for the configured selection delay.

            if (System.nanoTime() - selectAt >= 0) {

                handleAutomaticSelection(mc, screen);
            }

        } else if (mc.gui.screen() != null
                || selectionScreen != null) {

            cancelPending();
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

            cancelPending();

            closePetMenu(mc, screen);

            return;
        }

        if (selectPet(mc, screen, slot)) {

            cancelPending();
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

        if (slot == null || !slot.hasItem()) {
            return true;
        }

        if (!isValidPet(slot.getItem())) {
            return true;
        }

        // Manual selection takes priority.

        cancelPending();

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

    public static boolean usesPetMenuKey(int key) {
        return getPetNumber(key) != -1;
    }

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

        if (petNumber < 1
                || petNumber > PET_SLOTS.length) {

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

        if (mc.player != null
                && slot.container
                == mc.player.getInventory()) {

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

        if (mc.player == null
                || mc.gameMode == null
                || cooldown > 0) {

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

        cancelPending();

        castWindow = 0;

        timeout = 0;

        cooldown = 0;
    }
}