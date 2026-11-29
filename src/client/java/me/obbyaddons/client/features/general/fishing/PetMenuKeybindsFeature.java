
package me.obbyaddons.client.features.general.fishing;

import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.feature.Feature;

public final class PetMenuKeybindsFeature extends Feature {

    public PetMenuKeybindsFeature() {

        super(
                "Pet Menu Keybinds",
                ObbyConfig.get().petMenuKeybindsEnabled
        );
    }

    @Override
    protected void onEnable() {

        ObbyConfig.get().petMenuKeybindsEnabled = true;

        ObbyConfig.save();
    }

    @Override
    protected void onDisable() {

        ObbyConfig.get().petMenuKeybindsEnabled = false;

        ObbyConfig.save();
    }
}
