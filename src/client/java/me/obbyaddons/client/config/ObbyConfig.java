package me.obbyaddons.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.JsonAdapter;
import me.obbyaddons.keybinds.CommandBinding;
import me.obbyaddons.lootshare.LootshareHudLayout;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ObbyConfig {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .create();

    private static final class ConfigFile {
        private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("obbyaddons.json");
    }

    private static ObbyConfig instance = new ObbyConfig();

    // =========================
    // CHAT CLEANER
    // =========================

    public boolean chatCleanerEnabled = true;
    public boolean dungeonSpamEnabled = true;
    public boolean m7BossSpamEnabled = true;

    // =========================
    // STORM TIMER
    // =========================

    public int stormTimerX = 100;
    public int stormTimerY = 60;
    public float stormTimerScale = 1.0f;

    public int stormTimerColor = 0xFF7C3AED;

    public boolean stormTickTimerEnabled = true;
    public boolean stormTickDownFrom5 = true;

    // =========================
    // FIRST DEATH TIMER
    // =========================

    public boolean stormFirstDeathTime = true;

    public int stormDeathTimerX = 100;
    public int stormDeathTimerY = 80;
    public float stormDeathTimerScale = 1.0f;

    public int stormDeathTimerColor = 0xFFFFFF55;

    // =========================
    // SPIRIT MASK
    // =========================

    public boolean stormSpiritMaskWarning = true;

    // =========================
    // STORM LAST BREATH
    // =========================

    public boolean stormLbEnabled = true;

    public int stormLbTickOffset = 0;
    public int stormLbColor = 0xFF7C3AED;

    public int stormLbX = 100;
    public int stormLbY = 100;
    public float stormLbScale = 1.0f;

    // =========================
    // EXPLOSIVE ARROW
    // =========================

    // Main feature toggle
    public boolean explosiveArrowEnabled = true;

    // Only controls whether the HUD is visible
    public boolean explosiveArrowDamageTrackerHudEnabled = true;

    // HUD color
    public int explosiveArrowDamageTrackerColor = 0xFF7C3AED;

    public int explosiveArrowDamageTrackerX = 10;
    public int explosiveArrowDamageTrackerY = 10;
    public float explosiveArrowDamageTrackerScale = 1.0f;

    // =========================
    // TERMINATOR OVERLAY
    // =========================

    public boolean terminatorOverlayEnabled = true;
    public int terminatorOverlayColor = 0xFFFFFFFF;

    // =========================
    // M7 ARCH BOWS
    // =========================

    public boolean m7ArchBowsEnabled = true;

    // =========================
    // CLICK PROT DISPLAY
    // =========================

    public boolean terminalClickTimerEnabled = true;

    public int terminalClickDelayMs = 400;

    public int terminalClickTimerColor = 0xFFFFFFFF;

    public int terminalClickTimerX = 100;
    public int terminalClickTimerY = 30;

    public float terminalClickTimerScale = 1.0f;

    // =========================
    // DUNGEON RUN TRACKER
    // =========================

    public boolean commandKeybindsEnabled = false;
    @JsonAdapter(CommandBinding.ListReader.class)
    public List<CommandBinding> commandKeybinds = new ArrayList<>();

    public boolean fishingHotspotEnabled = false;
    public boolean fishingHotspotWaypoint = true;
    public boolean fishingHotspotDistance = true;
    public int fishingHotspotTextSize = 120;

    public int getFishingHotspotTextSize() {
        return Math.clamp(fishingHotspotTextSize, 50, 250);
    }

    public boolean fishingHotspotGuidingLine = false;
    public boolean fishingHotspotDebug = false;
    public int fishingHotspotWaypointColor = 0xFFF0A3FF;
    public int fishingHotspotGuideColor = 0xFFF0A3FF;

    public boolean lootshareEnabled = false;
    public boolean lootshareDebug = false;
    public boolean lootshareExperimental = false;
    public boolean lootshareBalanced = false;
    public boolean lootshareSacks = false;
    public int lootshareWindow = 3;
    public boolean lootshareAdvancedHud = false;
    public boolean lootshareHudEnabled = true;
    public boolean lootshareLifetime = false;
    public boolean lootshareShowValues = true;
    public boolean lootshareShowRate = true;
    public boolean lootshareShowDuration = true;
    public int lootshareX = LootshareHudLayout.DEFAULT_X;
    public int lootshareY = LootshareHudLayout.DEFAULT_Y;
    public float lootshareScale = LootshareHudLayout.DEFAULT_SCALE;
    public int lootshareColor = 0xFFFFFFFF;

    public boolean dungeonRunTrackerEnabled = true;
    public boolean dungeonRunTrackerHudEnabled = true;

    public int dungeonRunTrackerX = 10;
    public int dungeonRunTrackerY = 120;

    public float dungeonRunTrackerScale = 1.0f;

    public int dungeonRunTrackerColor = 0xFFFFFFFF;

    // =========================
    // ITEM HIGHLIGHT
    // =========================

    public boolean dungeonItemHighlightEnabled = false;

    // =========================
    // PEARL TRAJECTORY
    // =========================

    public boolean pearlTrajectoryEnabled =
            false;

    public int pearlTrajectoryColor =
            0xFF7C3AED;

    
    // =========================
    // FISHING PET HELPER
    // =========================

    public boolean fishingPetHelperEnabled = false;

    public int fishingPetSlot = 1;

    public boolean petMenuKeybindsEnabled = false;

    public int fishingPetOpenMinMs = 100;
    public int fishingPetOpenMaxMs = 250;

    public int fishingPetSwapMinMs = 100;
    public int fishingPetSwapMaxMs = 300;


    private ObbyConfig() {
    }

    public static ObbyConfig get() {
        return instance;
    }

    public static void load() {
        if (!Files.exists(ConfigFile.PATH)) {
            save();
            return;
        }

        try (Reader reader = Files.newBufferedReader(ConfigFile.PATH)) {
            ObbyConfig loaded =
                    GSON.fromJson(reader, ObbyConfig.class);

            if (loaded != null) {
                instance = loaded;
            }

        } catch (IOException exception) {
            System.err.println(
                    "[ObbyAddons] Failed to load config."
            );

            exception.printStackTrace();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(
                    ConfigFile.PATH.getParent()
            );

            try (Writer writer =
                         Files.newBufferedWriter(ConfigFile.PATH)) {

                GSON.toJson(
                        instance,
                        writer
                );
            }

        } catch (IOException exception) {
            System.err.println(
                    "[ObbyAddons] Failed to save config."
            );

            exception.printStackTrace();
        }
    }
}