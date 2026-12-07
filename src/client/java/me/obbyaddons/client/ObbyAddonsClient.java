package me.obbyaddons.client;

import me.obbyaddons.client.command.ObbyAddonsCommands;
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature;
import me.obbyaddons.client.config.ObbyConfig;

import me.obbyaddons.client.features.general.chat.ChatCleanerFeature;
import me.obbyaddons.client.features.general.chat.ChatRules;

import me.obbyaddons.client.features.dungeon.explosivearrow.ExplosiveArrowDamageTracker;
import me.obbyaddons.client.features.dungeon.explosivearrow.ExplosiveArrowFeature;
import me.obbyaddons.client.features.dungeon.explosivearrow.ExplosiveArrowSettings;

import me.obbyaddons.client.features.dungeon.storm.StormFeatures;
import me.obbyaddons.client.features.dungeon.storm.StormLastBreathTimer;
import me.obbyaddons.client.features.dungeon.storm.StormSettings;
import me.obbyaddons.client.features.dungeon.storm.StormTickTimer;

import me.obbyaddons.client.features.dungeon.clickprot.TerminalClickTimer;
import me.obbyaddons.client.features.dungeon.clickprot.TerminalClickTimerFeature;
import me.obbyaddons.client.features.dungeon.clickprot.TerminalClickTimerSettings;

import me.obbyaddons.client.features.dungeon.terminator.TerminatorOverlayFeature;
import me.obbyaddons.client.features.dungeon.terminator.TerminatorOverlayRenderer;
import me.obbyaddons.client.features.dungeon.terminator.TerminatorOverlaySettings;
import me.obbyaddons.client.features.dungeon.archbows.M7ArchBowsFeature;

import me.obbyaddons.client.features.dungeon.tracker.PriceProvider;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunHistory;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunTracker;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunTrackerFeature;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunTrackerHud;
import me.obbyaddons.client.features.dungeon.tracker.DungeonRunTrackerSettings;

import me.obbyaddons.client.features.dungeon.shared.DungeonBossTracker;
import me.obbyaddons.client.features.dungeon.shared.DungeonLocationTracker;

import me.obbyaddons.client.features.dungeon.itemhighlight.DungeonItemHighlight;
import me.obbyaddons.client.features.dungeon.itemhighlight.DungeonItemHighlightFeature;
import me.obbyaddons.client.features.dungeon.itemhighlight.DungeonItemHighlightRenderer;
import me.obbyaddons.client.features.dungeon.itemhighlight.DungeonItemHighlightSettings;

import me.obbyaddons.client.features.general.pearltrajectory.PearlTrajectoryFeature;
import me.obbyaddons.client.features.general.pearltrajectory.PearlTrajectoryRenderer;

import me.obbyaddons.client.util.ServerTickTracker;

import me.obbyaddons.client.features.general.lootshare.LootshareDetection;
import me.obbyaddons.client.features.general.lootshare.LootshareTracker;
import me.obbyaddons.feature.FeatureManager;
import me.obbyaddons.client.features.general.keybinds.CommandKeybindsFeature;


import me.obbyaddons.client.features.general.fishing.FishingPetHelper;
import me.obbyaddons.client.features.general.fishing.hotspot.FishingHotspotLocator;
import me.obbyaddons.client.features.general.fishing.FishingPetHelperFeature;
import me.obbyaddons.client.features.general.fishing.PetMenuKeybindsFeature;


import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

public class ObbyAddonsClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {

        // =========================
        // LOAD CONFIG / HISTORY
        // =========================

        ObbyConfig.load();
        BreadcrumbFeature.registerKeybind();
        DungeonRunHistory.load();

        // =========================
        // STORM SETTINGS
        // =========================

        StormSettings.stormTimerX =
                ObbyConfig.get().stormTimerX;

        StormSettings.stormTimerY =
                ObbyConfig.get().stormTimerY;

        StormSettings.stormTimerScale =
                ObbyConfig.get().stormTimerScale;

        StormSettings.stormTimerColor =
                ObbyConfig.get().stormTimerColor;

        StormSettings.stormDeathTimerX =
                ObbyConfig.get().stormDeathTimerX;

        StormSettings.stormDeathTimerY =
                ObbyConfig.get().stormDeathTimerY;

        StormSettings.stormDeathTimerScale =
                ObbyConfig.get().stormDeathTimerScale;

        StormSettings.stormDeathTimerColor =
                ObbyConfig.get().stormDeathTimerColor;

        StormSettings.stormTickTimer =
                ObbyConfig.get().stormTickTimerEnabled;

        StormSettings.tickDownFrom5 =
                ObbyConfig.get().stormTickDownFrom5;

        StormSettings.firstDeathTime =
                ObbyConfig.get().stormFirstDeathTime;

        StormSettings.spiritMaskWarning =
                ObbyConfig.get().stormSpiritMaskWarning;

        StormSettings.stormLbEnabled =
                ObbyConfig.get().stormLbEnabled;

        StormSettings.stormLbTickOffset =
                ObbyConfig.get().stormLbTickOffset;

        StormSettings.stormLbColor =
                ObbyConfig.get().stormLbColor;

        StormSettings.stormLbX =
                ObbyConfig.get().stormLbX;

        StormSettings.stormLbY =
                ObbyConfig.get().stormLbY;

        StormSettings.stormLbScale =
                ObbyConfig.get().stormLbScale;

        // =========================
        // TERMINATOR OVERLAY
        // =========================

        TerminatorOverlaySettings.color =
                ObbyConfig.get().terminatorOverlayColor;

        // =========================
        // EXPLOSIVE ARROW SETTINGS
        // =========================

        ExplosiveArrowSettings.enabled =
                ObbyConfig.get().explosiveArrowEnabled;

        ExplosiveArrowSettings.damageTrackerHudEnabled =
                ObbyConfig.get().explosiveArrowDamageTrackerHudEnabled;

        ExplosiveArrowSettings.damageTrackerColor =
                ObbyConfig.get().explosiveArrowDamageTrackerColor;

        ExplosiveArrowSettings.damageTrackerX =
                ObbyConfig.get().explosiveArrowDamageTrackerX;

        ExplosiveArrowSettings.damageTrackerY =
                ObbyConfig.get().explosiveArrowDamageTrackerY;

        ExplosiveArrowSettings.damageTrackerScale =
                ObbyConfig.get().explosiveArrowDamageTrackerScale;

        // =========================
        // CLICK PROT DISPLAY
        // =========================

        TerminalClickTimerSettings.clickDelayMs =
                ObbyConfig.get().terminalClickDelayMs;

        TerminalClickTimerSettings.color =
                ObbyConfig.get().terminalClickTimerColor;

        TerminalClickTimerSettings.x =
                ObbyConfig.get().terminalClickTimerX;

        TerminalClickTimerSettings.y =
                ObbyConfig.get().terminalClickTimerY;

        TerminalClickTimerSettings.scale =
                ObbyConfig.get().terminalClickTimerScale;

        // =========================
        // DUNGEON RUN TRACKER
        // =========================

        DungeonRunTrackerSettings.enabled =
                ObbyConfig.get().dungeonRunTrackerEnabled;
        
        DungeonRunTrackerSettings.hudEnabled =
                ObbyConfig.get().dungeonRunTrackerHudEnabled;

        DungeonRunTrackerSettings.x =
                ObbyConfig.get().dungeonRunTrackerX;

        DungeonRunTrackerSettings.y =
                ObbyConfig.get().dungeonRunTrackerY;

        DungeonRunTrackerSettings.scale =
                ObbyConfig.get().dungeonRunTrackerScale;

        DungeonRunTrackerSettings.color =
                ObbyConfig.get().dungeonRunTrackerColor;

        // =========================
        // ITEM HIGHLIGHT
        // =========================

        DungeonItemHighlightSettings.enabled =
                ObbyConfig.get().dungeonItemHighlightEnabled;

        // =========================
        // CHAT CLEANER
        // =========================

        ChatRules.loadConfig();

        // =========================
        // COMMANDS
        // =========================

        ObbyAddonsCommands.register();

        // =========================
        // RUNTIME / HUD SYSTEMS
        // =========================

        ServerTickTracker.init();

        StormTickTimer.init();
        StormLastBreathTimer.init();

        ExplosiveArrowDamageTracker.init();

        DungeonLocationTracker.init();
        DungeonBossTracker.init();
        DungeonItemHighlight.init();
        DungeonItemHighlightRenderer.init();

        PearlTrajectoryRenderer.init();

        FishingPetHelper.init();
        FishingHotspotLocator.init();

        /*
         * Run tracking stays active even if the HUD
         * is toggled off.
         *
         * We still need this data for:
         * - Croesus
         * - Kismets
         * - chest history
         * - /oa loot
         */
        DungeonRunTracker.init();
        DungeonRunTrackerHud.init();
        LootshareDetection.init();
        LootshareTracker.init();

        /*
         * Start the live market price cache.
         *
         * It fetches Elite lowest-BIN and Hypixel
         * Bazaar prices immediately, then refreshes
         * both about every 2 minutes.
         */
        PriceProvider.start();

        // =========================
        // FEATURES
        // =========================

        ClientLifecycleEvents.CLIENT_STARTED.register(
                client -> {

                    ChatCleanerFeature chatCleaner =
                            new ChatCleanerFeature();

                    FeatureManager.register(
                            new PearlTrajectoryFeature()
                    );

                    FeatureManager.register(
                            chatCleaner
                    );

                    FeatureManager.register(
                            new StormFeatures()
                    );

                    FeatureManager.register(
                            new ExplosiveArrowFeature()
                    );

                    FeatureManager.register(
                            new TerminatorOverlayFeature()
                    );

                    FeatureManager.register(
                            new M7ArchBowsFeature()
                    );

                    FeatureManager.register(
                            new TerminalClickTimerFeature()
                    );

                    FeatureManager.register(new LootshareTracker());
                    FeatureManager.register(new FishingHotspotLocator());
                    FeatureManager.register(new CommandKeybindsFeature());

                    FeatureManager.register(
                            new DungeonRunTrackerFeature()
                    );

                    FeatureManager.register(
                            new DungeonItemHighlightFeature()
                    );

                    FeatureManager.register(
                            new FishingPetHelperFeature()
                    );

                    FeatureManager.register(
                            new PetMenuKeybindsFeature()
                    );

                    // Apply saved Chat Cleaner state
                    chatCleaner.setEnabled(
                            ObbyConfig.get().chatCleanerEnabled
                    );

                    System.out.println(
                            "[ObbyAddons] Client initialized."
                    );
                }
        );
    }
}