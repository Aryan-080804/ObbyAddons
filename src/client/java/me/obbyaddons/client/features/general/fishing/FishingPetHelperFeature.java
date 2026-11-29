
package me.obbyaddons.client.features.general.fishing;

import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.feature.Feature;

public final class FishingPetHelperFeature extends Feature {

    public FishingPetHelperFeature() {

        super(
                "Fishing Pet Helper",
                ObbyConfig.get().fishingPetHelperEnabled
        );
    }

    @Override
    protected void onEnable() {

        ObbyConfig.get().fishingPetHelperEnabled = true;

        ObbyConfig.save();
    }

    @Override
    protected void onDisable() {

        ObbyConfig.get().fishingPetHelperEnabled = false;

        ObbyConfig.save();
    }
}
