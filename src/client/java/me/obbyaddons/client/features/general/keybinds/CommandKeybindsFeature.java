package me.obbyaddons.client.features.general.keybinds;

import com.mojang.blaze3d.platform.InputConstants;
import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.general.fishing.FishingPetHelper;
import me.obbyaddons.feature.Feature;
import me.obbyaddons.keybinds.CommandBinding;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.resources.language.I18n;

import static org.lwjgl.sdl.SDLKeyboard.SDL_GetScancodeName;
import static org.lwjgl.sdl.SDLMouse.SDL_BUTTON_X1;
import static org.lwjgl.sdl.SDLMouse.SDL_BUTTON_X2;
import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_COUNT;
import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_ESCAPE;
import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_LALT;
import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_LCTRL;
import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_LGUI;
import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RALT;
import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RCTRL;
import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RGUI;

public final class CommandKeybindsFeature extends Feature {

    public CommandKeybindsFeature() {
        super("Command Keybinds", ObbyConfig.get().commandKeybindsEnabled);
        ObbyConfig config = ObbyConfig.get();
        config.commandKeybinds = CommandBinding.sanitize(config.commandKeybinds, CommandKeybindsFeature::validKey);
    }

    // Mouse side buttons use negative codes so existing keyboard scancodes stay compatible.
    public static int mouseCode(int button) {
        return button == SDL_BUTTON_X1 || button == SDL_BUTTON_X2 ? -button : CommandBinding.UNBOUND;
    }

    public static boolean validKey(int code) {
        if (code < 0) {
            return code == -SDL_BUTTON_X1 || code == -SDL_BUTTON_X2;
        }
        if (code <= CommandBinding.UNBOUND || code >= SDL_SCANCODE_COUNT || code == SDL_SCANCODE_ESCAPE
                || code == SDL_SCANCODE_LALT || code == SDL_SCANCODE_RALT || code == SDL_SCANCODE_LCTRL
                || code == SDL_SCANCODE_RCTRL || code == SDL_SCANCODE_LGUI || code == SDL_SCANCODE_RGUI) {
            return false;
        }
        String name = SDL_GetScancodeName(code);
        return name != null && !name.isEmpty();
    }

    public static String keyName(int code) {
        return switch (code) {
            case CommandBinding.UNBOUND -> "Unbound";
            case -SDL_BUTTON_X1 -> "Mouse Back";
            case -SDL_BUTTON_X2 -> "Mouse Forward";
            default -> InputConstants.Type.KEYBOARD.getOrCreate(code).getDisplayName().getString();
        };
    }

    public static String conflictingMapping(Minecraft client, int code) {
        if (code == CommandBinding.UNBOUND) {
            return null;
        }
        var key = code < 0 ? InputConstants.Type.MOUSE.getOrCreate(-code)
                : InputConstants.Type.KEYBOARD.getOrCreate(code);
        String petMenu = ObbyConfig.get().petMenuKeybindsEnabled && FishingPetHelper.usesPetMenuKey(code)
                ? "Pet Menu Keybinds (in the Pets menu)" : null;
        for (KeyMapping mapping : client.options.keyMappings) {
            if (mapping.matches(key)) {
                String name = I18n.get(mapping.getName());
                return petMenu == null ? name : name + ", " + petMenu;
            }
        }
        return petMenu;
    }

    public static void onPress(Minecraft client, int action, int code, InputWithModifiers event) {
        ObbyConfig config = ObbyConfig.get();
        if (action != CommandBinding.KEY_PRESS || event.hasAltDown() || event.hasControlDownWithQuirk()
                || !config.commandKeybindsEnabled || !client.isWindowActive()
                || client.gui.screen() != null || client.player == null || client.level == null
                || client.gui.overlay() != null) {
            return;
        }
        var connection = client.getConnection();
        if (connection == null || !connection.isAcceptingMessages()) {
            return;
        }
        String command = CommandBinding.commandForPress(config.commandKeybinds, action, code);
        if (command != null) {
            connection.sendCommand(command);
        }
    }

    @Override
    protected void onEnable() {
        ObbyConfig.get().commandKeybindsEnabled = true;
        ObbyConfig.save();
    }

    @Override
    protected void onDisable() {
        ObbyConfig.get().commandKeybindsEnabled = false;
        ObbyConfig.save();
    }
}
