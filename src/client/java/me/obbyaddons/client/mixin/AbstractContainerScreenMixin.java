
package me.obbyaddons.client.mixin;

import me.obbyaddons.client.features.dungeon.tracker.DungeonCroesusTracker;
import me.obbyaddons.client.features.general.fishing.FishingPetHelper;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    // =========================
    // DUNGEON CROESUS TRACKER
    // =========================

    @Inject(
            method = "slotClicked(Lnet/minecraft/world/inventory/Slot;ILnet/minecraft/client/input/MouseButtonEvent;Lnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD")
    )
    private void obbyaddons$trackCroesusClick(
            Slot slot,
            int slotId,
            MouseButtonEvent mouseEvent,
            ContainerInput containerInput,
            CallbackInfo ci
    ) {

        if (slot == null) {
            return;
        }

        DungeonCroesusTracker.selectRunForSlot(
                (AbstractContainerScreen<?>) (Object) this,
                slotId
        );
    }

    // =========================
    // PET MENU KEYBINDS
    // =========================

    @Inject(
            method = "keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void obbyaddons$handlePetMenuKeys(
            KeyEvent event,
            CallbackInfoReturnable<Boolean> cir
    ) {

        AbstractContainerScreen<?> screen =
                (AbstractContainerScreen<?>) (Object) this;

        boolean handled =
                FishingPetHelper.handleKeyPressed(
                        screen,
                        event
                );

        if (handled) {

            cir.setReturnValue(true);
        }
    }
}
