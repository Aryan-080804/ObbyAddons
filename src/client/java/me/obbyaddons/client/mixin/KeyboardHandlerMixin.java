package me.obbyaddons.client.mixin;

import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature;
import me.obbyaddons.client.features.general.keybinds.CommandKeybindsFeature;
import me.obbyaddons.client.gui.CommandKeybindsScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

    @Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At("HEAD"), cancellable = true)
    private void obbyaddons$captureCommandKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (window == 0 || window != client.getWindow().handle()) {
            return;
        }
        if (client.isWindowActive() && client.gui.screen() instanceof CommandKeybindsScreen screen
                && screen.captureKey(action, event)) {
            ci.cancel();
            return;
        }
        if (BreadcrumbFeature.onKey(client, action, event)) {
            ci.cancel();
        }
    }

    @Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V",
            shift = At.Shift.AFTER))
    private void obbyaddons$dispatchCommandKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        CommandKeybindsFeature.onPress(Minecraft.getInstance(), action, event.key(), event);
    }
}
