
package me.obbyaddons.client.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.general.lootshare.LootshareTracker;
import me.obbyaddons.client.features.general.lootshare.LootshareDetection;
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider;

import me.obbyaddons.client.gui.DungeonLootScreen;
import me.obbyaddons.client.gui.HudEditorScreen;
import me.obbyaddons.client.gui.ObbyAddonsScreen;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public final class ObbyAddonsCommands {

    private ObbyAddonsCommands() {
    }

    private static final String PREFIX =
            "[ObbyAddons] ";

    // =========================
    // COMMAND ALIASES
    // =========================

    private static final List<String> ALIASES = List.of(
            "obbyaddons",
            "oa",
            "ob"
    );

    // =========================
    // COMMAND REGISTRY
    // =========================

    @FunctionalInterface
    private interface CommandFactory {

        LiteralArgumentBuilder<FabricClientCommandSource> build();
    }

    /*
     * ADD NEW COMMANDS HERE.
     *
     * Simple command:
     * () -> simpleCommand("name", ObbyAddonsCommands::method)
     *
     * Screen command:
     * () -> screenCommand("name", ExampleScreen::new)
     *
     * Command with arguments:
     * ObbyAddonsCommands::buildExampleCommand
     */

    private static final List<CommandFactory> COMMANDS = List.of(

            () -> screenCommand(
                    "hud",
                    HudEditorScreen::new
            ),

            () -> simpleCommand(
                    "loot",
                    ObbyAddonsCommands::openLootScreen
            ),

            () -> simpleCommand(
                    "test",
                    ObbyAddonsCommands::testCommand
            ),

            ObbyAddonsCommands::buildCalculatorCommand,

            ObbyAddonsCommands::buildFishingPetCommand,
            ObbyAddonsCommands::buildLootshareCommand,
            ObbyAddonsCommands::buildHotspotCommand,

            ObbyAddonsCommands::buildHelpCommand
    );

    // =========================
    // COMMAND REGISTRATION
    // =========================

    public static void register() {

        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, buildContext) -> {

                    for (String alias : ALIASES) {

                        dispatcher.register(
                                buildRootCommand(alias)
                        );
                    }
                }
        );
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource>
    buildRootCommand(String name) {

        var root = ClientCommands.literal(name)

                .executes(context ->
                        openScreen(ObbyAddonsScreen::new)
                );

        for (CommandFactory command : COMMANDS) {

            root.then(command.build());
        }

        return root;
    }

    // =========================
    // COMMAND BUILDERS
    // =========================

    private static LiteralArgumentBuilder<FabricClientCommandSource>
    simpleCommand(
            String name,
            IntSupplier action
    ) {

        return ClientCommands.literal(name)

                .executes(context ->
                        action.getAsInt()
                );
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource>
    screenCommand(
            String name,
            Supplier<? extends Screen> screen
    ) {

        return simpleCommand(
                name,
                () -> openScreen(screen)
        );
    }

    // =========================
    // SHARED SCREEN HANDLER
    // =========================

    private static int openScreen(
            Supplier<? extends Screen> screen
    ) {

        Minecraft minecraft =
                Minecraft.getInstance();

        minecraft.execute(
                () -> minecraft.setScreenAndShow(
                        screen.get()
                )
        );

        return 1;
    }

    // =========================
    // SHARED MESSAGE HANDLER
    // =========================

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildHotspotCommand() {
        return simpleCommand("hotspot", () -> {
            sendMessage("Fishing Hotspot Locator settings are under General. Use /oa hotspot debug to toggle logging.");
            return 1;
        }).then(simpleCommand("debug", () -> {
            ObbyConfig config = ObbyConfig.get();
            config.fishingHotspotDebug = !config.fishingHotspotDebug;
            ObbyConfig.save();
            sendMessage("Hotspot debug " + (config.fishingHotspotDebug ? "enabled." : "disabled."));
            return 1;
        }));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildLootshareCommand() {
        var root = ClientCommands.literal("lootshare")
                .executes(context -> {
                    sendMessage("Lootshare Tracker: /oa lootshare session, lifetime, hud, reset, or advanced.");
                    return 1;
                })
                .then(simpleCommand("status", ObbyAddonsCommands::showLootshareStatus))
                .then(lootshareSwitch("experimental", "experimental inferred tracking",
                        () -> ObbyConfig.get().lootshareExperimental,
                        enabled -> ObbyConfig.get().lootshareExperimental = enabled, true))
                .then(ClientCommands.literal("mode")
                        .then(simpleCommand("conservative", () -> setLootshareMode(false)))
                        .then(simpleCommand("balanced", () -> setLootshareMode(true))))
                .then(simpleCommand("verified", () -> {
                    ObbyConfig.get().lootshareExperimental = false;
                    LootshareDetection.reset();
                    return lootshareSetting("verified-only tracking", true);
                }))
                .then(lootshareSwitch("sacks", "sack diagnostics (requires debug logging)",
                        () -> ObbyConfig.get().lootshareSacks,
                        enabled -> ObbyConfig.get().lootshareSacks = enabled, false, false))
                .then(ClientCommands.literal("window").then(ClientCommands.argument("ticks", IntegerArgumentType.integer(1, 10))
                        .executes(context -> {
                            int ticks = IntegerArgumentType.getInteger(context, "ticks");
                            ObbyConfig.get().lootshareWindow = ticks;
                            ObbyConfig.save();
                            LootshareDetection.reset();
                            sendMessage("Lootshare correlation window set to ±" + ticks + " client ticks.");
                            return 1;
                        })))
                .then(lootshareSwitch("debug", "debug logging",
                        () -> ObbyConfig.get().lootshareDebug,
                        enabled -> ObbyConfig.get().lootshareDebug = enabled, false))
                .then(simpleCommand("hud", () -> lootshareSetting("HUD",
                        ObbyConfig.get().lootshareHudEnabled ^= true)))
                .then(simpleCommand("session", () -> {
                    ObbyConfig.get().lootshareLifetime = false;
                    return lootshareSetting("Lifetime view", false);
                }))
                .then(simpleCommand("lifetime", () -> {
                    ObbyConfig.get().lootshareLifetime = true;
                    return lootshareSetting("Lifetime view", true);
                }))
                .then(simpleCommand("values", () -> lootshareSetting("Item values",
                        ObbyConfig.get().lootshareShowValues ^= true)))
                .then(simpleCommand("rate", () -> lootshareSetting("Value per hour",
                        ObbyConfig.get().lootshareShowRate ^= true)))
                .then(simpleCommand("duration", () -> lootshareSetting("Session duration",
                        ObbyConfig.get().lootshareShowDuration ^= true)))
                .then(ClientCommands.literal("color").then(ClientCommands.argument("rgb", StringArgumentType.word())
                        .executes(context -> {
                            String rgb = StringArgumentType.getString(context, "rgb");
                            if (!rgb.matches("[0-9a-fA-F]{6}")) {
                                sendMessage("Enter six hex digits, for example FFFFFF.");
                                return 0;
                            }
                            ObbyConfig.get().lootshareColor = 0xFF000000 | Integer.parseInt(rgb, 16);
                            ObbyConfig.save();
                            sendMessage("Lootshare HUD color set.");
                            return 1;
                        })))
                .then(simpleCommand("reset", () -> {
                    LootshareTracker.resetSession();
                    sendMessage("Lootshare session reset.");
                    return 1;
                }));
        var advanced = ClientCommands.literal("advanced")
                .executes(context -> {
                    sendMessage("Advanced Lootshare: status, debug, experimental, verified, window, sacks, overlay.");
                    sendMessage("Debug logs contain structured replay events, packet diagnostics, and attribution decisions.");
                    return showLootshareStatus();
                })
                .then(simpleCommand("overlay", () -> lootshareSetting("advanced HUD",
                        ObbyConfig.get().lootshareAdvancedHud ^= true)));
        for (var node : root.getArguments()) {
            if (List.of("status", "experimental", "mode", "verified", "window", "sacks", "debug",
                    "values", "rate", "duration").contains(node.getName())) {
                advanced.then(node);
            }
        }
        return root.then(advanced);

    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> lootshareSwitch(
            String command, String label, BooleanSupplier current, Consumer<Boolean> set, boolean enableByDefault) {
        return lootshareSwitch(command, label, current, set, enableByDefault, true);
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> lootshareSwitch(
            String command, String label, BooleanSupplier current, Consumer<Boolean> set, boolean enableByDefault,
            boolean resetAttribution) {
        return simpleCommand(command, () -> setLootshareSwitch(label, current, set,
                enableByDefault || !current.getAsBoolean(), resetAttribution))
                .then(simpleCommand("enable", () -> setLootshareSwitch(label, current, set, true, resetAttribution)))
                .then(simpleCommand("disable", () -> setLootshareSwitch(label, current, set, false, resetAttribution)));
    }

    private static int setLootshareSwitch(String label, BooleanSupplier current, Consumer<Boolean> set,
                                          boolean enabled, boolean resetAttribution) {
        if (current.getAsBoolean() != enabled) {
            set.accept(enabled);
            if (resetAttribution) {
                LootshareDetection.reset();
            }
        }
        return lootshareSetting(label, enabled);
    }

    private static int setLootshareMode(boolean balanced) {
        ObbyConfig config = ObbyConfig.get();
        if (config.lootshareBalanced != balanced) {
            config.lootshareBalanced = balanced;
            ObbyConfig.save();
            LootshareDetection.reset();
        }
        sendMessage("Lootshare attribution mode set to " + (balanced ? "Balanced" : "Conservative") + ".");
        if (balanced && !config.lootshareExperimental) {
            sendMessage("Use /oa lootshare experimental enable to activate Balanced inference.");
        }
        return 1;
    }

    private static int showLootshareStatus() {
        ObbyConfig config = ObbyConfig.get();
        boolean captureReady = config.lootshareEnabled && config.lootshareExperimental
                && config.lootshareDebug;
        sendMessage("Lootshare tracker " + onOff(config.lootshareEnabled)
                + " | Experimental " + onOff(config.lootshareExperimental) + " | Sack diagnostics " + onOff(config.lootshareSacks)
                + " | Debug " + onOff(config.lootshareDebug) + " | HUD " + onOff(config.lootshareHudEnabled)
                + (config.lootshareAdvancedHud ? " (advanced)" : " (normal)"));
        sendMessage("Mode " + (config.lootshareExperimental ? "experimental" : "verified-only")
                + " | Attribution " + (config.lootshareBalanced
                        ? config.lootshareExperimental ? "Balanced" : "Balanced (inactive)"
                        : "Conservative")
                + " | Window ±" + Math.clamp(config.lootshareWindow, 1, 10) + " client ticks"
                + " | View " + (config.lootshareLifetime ? "lifetime" : "session"));
        sendMessage("New profits include inventory rewards only. Lifetime preserves historical sack rewards.");
        sendMessage("HUD values " + onOff(config.lootshareShowValues) + " | Value rate " + onOff(config.lootshareShowRate)
                + " | Duration " + onOff(config.lootshareShowDuration));
        sendMessage(captureReady ? "Inventory capture settings are ready. Test on Hypixel SkyBlock."
                : "Inventory capture needs tracker, experimental, and debug enabled.");
        sendMessage("Use /oa lootshare <experimental|sacks|debug> <enable|disable>. The tracker toggle is under General.");
        return 1;
    }

    private static String onOff(boolean enabled) {
        return enabled ? "ON" : "OFF";
    }

    private static int lootshareSetting(String name, boolean enabled) {
        ObbyConfig.save();
        sendMessage("Lootshare " + name + (enabled ? " enabled." : " disabled."));
        return 1;
    }

    private static void sendMessage(String message) {

        Minecraft minecraft =
                Minecraft.getInstance();

        minecraft.execute(
                () -> minecraft.gui
                        .hud
                        .getChat()
                        .addClientSystemMessage(
                                Component.literal(
                                        PREFIX + message
                                )
                        )
        );
    }

    private static int success(String message) {

        sendMessage(message);

        return 1;
    }

    private static int failure(String message) {

        sendMessage(message);

        return 0;
    }

    // =========================
    // DUNGEON LOOT
    // =========================

    private static int openLootScreen() {

        PriceProvider.refreshNow();

        return openScreen(
                DungeonLootScreen::new
        );
    }

    // =========================
    // TEST COMMAND
    // =========================

    private static int testCommand() {

        return success(
                "Commands are working!"
        );
    }

    // =========================
    // CALCULATOR COMMAND
    // =========================

    private static LiteralArgumentBuilder<FabricClientCommandSource>
    buildCalculatorCommand() {

        return ClientCommands.literal("calc")

                .executes(context ->
                        failure(
                                "Usage: /oa calc <expression>"
                        )
                )

                .then(
                        ClientCommands.argument(
                                "expression",
                                StringArgumentType.greedyString()
                        )

                        .executes(context ->
                                calculateCommand(
                                        StringArgumentType.getString(
                                                context,
                                                "expression"
                                        )
                                )
                        )
                );
    }

    private static int calculateCommand(
            String expression
    ) {

        try {

            double result =
                    MathExpressionParser.evaluate(
                            expression
                    );

            return success(
                    expression + " = " + formatNumber(result)
            );

        } catch (IllegalArgumentException exception) {

            return failure(
                    "Invalid calculation."
            );
        }
    }

    private static String formatNumber(double value) {

        if (Double.isFinite(value)
                && value == Math.rint(value)
                && value >= -0x1p63
                && value < 0x1p63) {

            return Long.toString(
                    (long) value
            );
        }

        return Double.toString(value);
    }

    // =========================
    // FISHING PET COMMAND
    // =========================

    private static LiteralArgumentBuilder<FabricClientCommandSource>
    buildFishingPetCommand() {

        return ClientCommands.literal("fishingpet")

                .executes(context ->
                        showFishingPetSlot()
                )

                .then(
                        ClientCommands.argument(
                                "slot",
                                IntegerArgumentType.integer(1, 9)
                        )

                        .executes(context ->
                                setFishingPetSlot(
                                        IntegerArgumentType.getInteger(
                                                context,
                                                "slot"
                                        )
                                )
                        )
                );
    }

    private static int showFishingPetSlot() {

        sendMessage(
                "Current fishing pet slot: "
                        + ObbyConfig.get().fishingPetSlot
        );

        sendMessage(
                "Usage: /oa fishingpet <1-9>"
        );

        return 1;
    }

    private static int setFishingPetSlot(int slot) {

        if (slot < 1 || slot > 9) {

            return failure(
                    "Pet slot must be between 1 and 9."
            );
        }

        ObbyConfig.get().fishingPetSlot = slot;

        ObbyConfig.save();

        return success(
                "Fishing pet set to slot " + slot + "."
        );
    }

    // =========================
    // HELP COMMAND
    // =========================

    private static LiteralArgumentBuilder<FabricClientCommandSource>
    buildHelpCommand() {

        return simpleCommand(
                "help",
                ObbyAddonsCommands::showHelp
        );
    }

    private static int showHelp() {

        sendMessage("Available commands:");

        sendMessage("/oa - Open ObbyAddons");

        sendMessage("/oa hud - Open HUD editor");

        sendMessage("/oa loot - Open dungeon loot tracker");
        sendMessage("/oa lootshare - Show Lootshare settings and attribution status");
        sendMessage("/oa hotspot debug - Toggle Fishing Hotspot Locator logging");

        sendMessage("/oa test - Test command registration");

        sendMessage("/oa calc <expression> - Calculator");

        sendMessage("/oa fishingpet - Show fishing pet slot");

        sendMessage("/oa fishingpet <1-9> - Set fishing pet");

        sendMessage("/oa help - Show available commands");

        return 1;
    }
}
