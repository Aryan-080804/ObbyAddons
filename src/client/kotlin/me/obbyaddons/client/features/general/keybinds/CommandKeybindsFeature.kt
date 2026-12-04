package me.obbyaddons.client.features.general.keybinds

import com.mojang.blaze3d.platform.InputConstants
import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.general.fishing.FishingPetHelper
import me.obbyaddons.feature.Feature
import me.obbyaddons.keybinds.CommandBinding
import net.minecraft.client.Minecraft
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.client.resources.language.I18n
import org.lwjgl.sdl.SDLKeyboard.SDL_GetScancodeName
import org.lwjgl.sdl.SDLMouse.SDL_BUTTON_X1
import org.lwjgl.sdl.SDLMouse.SDL_BUTTON_X2
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_COUNT
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_ESCAPE
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_LALT
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_LCTRL
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_LGUI
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RALT
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RCTRL
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RGUI

class CommandKeybindsFeature : Feature("Command Keybinds", ObbyConfig.get().commandKeybindsEnabled) {
    init {
        val config = ObbyConfig.get()
        config.commandKeybinds = CommandBinding.sanitize(config.commandKeybinds, ::validKey)
    }

    override fun onEnable() {
        ObbyConfig.get().commandKeybindsEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ObbyConfig.get().commandKeybindsEnabled = false
        ObbyConfig.save()
    }

    companion object {
        private val invalidScancodes = setOf(SDL_SCANCODE_ESCAPE, SDL_SCANCODE_LALT, SDL_SCANCODE_RALT,
            SDL_SCANCODE_LCTRL, SDL_SCANCODE_RCTRL, SDL_SCANCODE_LGUI, SDL_SCANCODE_RGUI)

        // Negative mouse codes keep stored keyboard scancodes compatible.
        @JvmStatic
        fun mouseCode(button: Int): Int = when (button) {
            SDL_BUTTON_X1, SDL_BUTTON_X2 -> -button
            else -> CommandBinding.UNBOUND
        }

        @JvmStatic
        fun validKey(code: Int): Boolean = when {
            code < 0 -> code == -SDL_BUTTON_X1 || code == -SDL_BUTTON_X2
            code <= CommandBinding.UNBOUND || code >= SDL_SCANCODE_COUNT || code in invalidScancodes -> false
            else -> !SDL_GetScancodeName(code).isNullOrEmpty()
        }

        @JvmStatic
        fun keyName(code: Int): String = when (code) {
            CommandBinding.UNBOUND -> "Unbound"
            -SDL_BUTTON_X1 -> "Mouse Back"
            -SDL_BUTTON_X2 -> "Mouse Forward"
            else -> InputConstants.Type.KEYBOARD.getOrCreate(code).displayName.string
        }

        @JvmStatic
        fun conflictingMapping(client: Minecraft, code: Int): String? {
            if (code == CommandBinding.UNBOUND) return null
            val key = if (code < 0) InputConstants.Type.MOUSE.getOrCreate(-code)
                else InputConstants.Type.KEYBOARD.getOrCreate(code)
            val petMenu = if (ObbyConfig.get().petMenuKeybindsEnabled && FishingPetHelper.usesPetMenuKey(code))
                "Pet Menu Keybinds (in the Pets menu)" else null
            val mapping = client.options.keyMappings.firstOrNull { it.matches(key) } ?: return petMenu
            val name = I18n.get(mapping.name)
            return if (petMenu == null) name else "$name, $petMenu"
        }

        @JvmStatic
        fun onPress(client: Minecraft, action: Int, code: Int, event: InputWithModifiers) {
            val config = ObbyConfig.get()
            if (action != CommandBinding.KEY_PRESS || event.hasAltDown() || event.hasControlDownWithQuirk() ||
                !config.commandKeybindsEnabled || !client.isWindowActive || client.gui.screen() != null ||
                client.player == null || client.level == null || client.gui.overlay() != null
            ) return
            val connection = client.connection ?: return
            if (!connection.isAcceptingMessages) return
            CommandBinding.commandForPress(config.commandKeybinds, action, code)?.let(connection::sendCommand)
        }
    }
}
