package me.obbyaddons.client.mixin;

import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature;
import me.obbyaddons.client.features.general.keybinds.CommandKeybindsFeature;
import me.obbyaddons.client.gui.CommandKeybindsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void obbyaddons$captureSideButton(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (window == 0 || window != client.getWindow().handle()) {
            return;
        }
        if (client.isWindowActive()
                && client.gui.screen() instanceof CommandKeybindsScreen screen
                && screen.captureMouse(action, CommandKeybindsFeature.mouseCode(button.button()))) {
            ci.cancel();
            return;
        }
        if (BreadcrumbFeature.onMouse(client, action, button)) {
            ci.cancel();
        }
    }

    @Inject(method = "onButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V",
            shift = At.Shift.AFTER))
    private void obbyaddons$dispatchSideButton(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        int code = CommandKeybindsFeature.mouseCode(button.button());
        if (code < 0) {
            CommandKeybindsFeature.onPress(Minecraft.getInstance(), action, code, button);
        }
    }
}
