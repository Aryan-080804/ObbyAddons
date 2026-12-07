package me.obbyaddons.client.command

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.tracker.PriceProvider
import me.obbyaddons.client.features.general.lootshare.LootshareDetection
import me.obbyaddons.client.features.general.lootshare.LootshareTracker
import me.obbyaddons.client.gui.BreadcrumbScreen
import me.obbyaddons.client.gui.DungeonLootScreen
import me.obbyaddons.client.gui.HudEditorScreen
import me.obbyaddons.client.gui.ObbyAddonsScreen
import me.obbyaddons.client.util.ObbyChat
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import java.util.function.IntSupplier
import java.util.function.Supplier

internal object ClientCommandTree {
    private val aliases = arrayOf("obbyaddons", "oa", "ob")
    private val advancedCommands = setOf(
        "status", "experimental", "mode", "verified", "window", "sacks", "debug", "values", "rate", "duration",
    )

    @JvmStatic
    fun registerRoots(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        for (alias in aliases) {
            dispatcher.register(simpleCommand(alias) { openScreen { ObbyAddonsScreen() } }
                .then(simpleCommand("hud") { openScreen { HudEditorScreen() } })
                .then(simpleCommand("loot") {
                    PriceProvider.refreshNow()
                    openScreen { DungeonLootScreen() }
                })
                .then(simpleCommand("breadcrumbs") { openScreen { BreadcrumbScreen() } })
                .then(simpleCommand("test") { success("Commands are working!") })
                .then(calculatorCommand())
                .then(fishingPetCommand())
                .then(lootshareCommand())
                .then(hotspotCommand())
                .then(simpleCommand("help", ::showHelp)))
        }
    }

    private fun simpleCommand(name: String, action: IntSupplier): LiteralArgumentBuilder<FabricClientCommandSource> =
        ClientCommands.literal(name).executes { action.asInt }

    private fun openScreen(screen: Supplier<out Screen>): Int {
        val minecraft = Minecraft.getInstance()
        minecraft.execute { minecraft.setScreenAndShow(screen.get()) }
        return 1
    }

    private fun hotspotCommand() =
        simpleCommand("hotspot") {
            success("Fishing Hotspot Locator settings are under General. Use /oa hotspot debug to toggle logging.")
        }.then(simpleCommand("debug") {
            val config = ObbyConfig.get()
            config.fishingHotspotDebug = !config.fishingHotspotDebug
            ObbyConfig.save()
            success("Hotspot debug ${if (config.fishingHotspotDebug) "enabled." else "disabled."}")
        })

    private fun lootshareCommand(): LiteralArgumentBuilder<FabricClientCommandSource> {
        val root = simpleCommand("lootshare") {
            success("Lootshare Tracker: /oa lootshare session, lifetime, hud, reset, or advanced.")
        }
            .then(simpleCommand("status", ::showLootshareStatus))
            .then(lootshareSwitch("experimental", "experimental inferred tracking",
                { it.lootshareExperimental }, { config, enabled -> config.lootshareExperimental = enabled },
                enableByDefault = true))
            .then(ClientCommands.literal("mode")
                .then(simpleCommand("conservative") { setLootshareMode(false) })
                .then(simpleCommand("balanced") { setLootshareMode(true) }))
            .then(simpleCommand("verified") {
                ObbyConfig.get().lootshareExperimental = false
                LootshareDetection.reset()
                lootshareSetting("verified-only tracking", true)
            })
            .then(lootshareSwitch("sacks", "sack diagnostics (requires debug logging)",
                { it.lootshareSacks }, { config, enabled -> config.lootshareSacks = enabled }, resetAttribution = false))
            .then(ClientCommands.literal("window").then(ClientCommands.argument("ticks", IntegerArgumentType.integer(1, 10))
                .executes { context ->
                    val ticks = IntegerArgumentType.getInteger(context, "ticks")
                    ObbyConfig.get().lootshareWindow = ticks
                    ObbyConfig.save()
                    LootshareDetection.reset()
                    success("Lootshare correlation window set to ±$ticks client ticks.")
                }))
            .then(lootshareSwitch("debug", "debug logging",
                { it.lootshareDebug }, { config, enabled -> config.lootshareDebug = enabled }))
            .then(simpleCommand("hud") {
                val config = ObbyConfig.get()
                config.lootshareHudEnabled = !config.lootshareHudEnabled
                lootshareSetting("HUD", config.lootshareHudEnabled)
            })
            .then(simpleCommand("session") { setLootshareView(false) })
            .then(simpleCommand("lifetime") { setLootshareView(true) })
            .then(simpleCommand("values") {
                val config = ObbyConfig.get()
                config.lootshareShowValues = !config.lootshareShowValues
                lootshareSetting("Item values", config.lootshareShowValues)
            })
            .then(simpleCommand("rate") {
                val config = ObbyConfig.get()
                config.lootshareShowRate = !config.lootshareShowRate
                lootshareSetting("Value per hour", config.lootshareShowRate)
            })
            .then(simpleCommand("duration") {
                val config = ObbyConfig.get()
                config.lootshareShowDuration = !config.lootshareShowDuration
                lootshareSetting("Session duration", config.lootshareShowDuration)
            })
            .then(ClientCommands.literal("color").then(ClientCommands.argument("rgb", StringArgumentType.word())
                .executes { context ->
                    val rgb = StringArgumentType.getString(context, "rgb")
                    if (rgb.length != 6 || !rgb.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                        failure("Enter six hex digits, for example FFFFFF.")
                    } else {
                        ObbyConfig.get().lootshareColor = 0xFF000000.toInt() or Integer.parseInt(rgb, 16)
                        ObbyConfig.save()
                        success("Lootshare HUD color set.")
                    }
                }))
            .then(simpleCommand("reset") {
                LootshareTracker.resetSession()
                success("Lootshare session reset.")
            })

        val advanced = simpleCommand("advanced") {
            sendMessage("Advanced Lootshare: status, debug, experimental, verified, window, sacks, overlay.")
            sendMessage("Debug logs contain structured replay events, packet diagnostics, and attribution decisions.")
            showLootshareStatus()
        }.then(simpleCommand("overlay") {
            val config = ObbyConfig.get()
            config.lootshareAdvancedHud = !config.lootshareAdvancedHud
            lootshareSetting("advanced HUD", config.lootshareAdvancedHud)
        })
        for (node in root.arguments) {
            if (node.name in advancedCommands) advanced.then(node)
        }
        return root.then(advanced)
    }

    private fun lootshareSwitch(
        command: String,
        label: String,
        current: (ObbyConfig) -> Boolean,
        set: (ObbyConfig, Boolean) -> Unit,
        enableByDefault: Boolean = false,
        resetAttribution: Boolean = true,
    ): LiteralArgumentBuilder<FabricClientCommandSource> {
        fun apply(requested: Boolean?): Int {
            val config = ObbyConfig.get()
            val previous = current(config)
            val enabled = requested ?: (enableByDefault || !previous)
            if (previous != enabled) {
                set(config, enabled)
                if (resetAttribution) LootshareDetection.reset()
            }
            return lootshareSetting(label, enabled)
        }

        return simpleCommand(command) { apply(null) }
            .then(simpleCommand("enable") { apply(true) })
            .then(simpleCommand("disable") { apply(false) })
    }

    private fun setLootshareMode(balanced: Boolean): Int {
        val config = ObbyConfig.get()
        if (config.lootshareBalanced != balanced) {
            config.lootshareBalanced = balanced
            ObbyConfig.save()
            LootshareDetection.reset()
        }
        sendMessage("Lootshare attribution mode set to ${if (balanced) "Balanced" else "Conservative"}.")
        if (balanced && !config.lootshareExperimental) {
            sendMessage("Use /oa lootshare experimental enable to activate Balanced inference.")
        }
        return 1
    }

    private fun setLootshareView(lifetime: Boolean): Int {
        ObbyConfig.get().lootshareLifetime = lifetime
        return lootshareSetting("Lifetime view", lifetime)
    }

    private fun showLootshareStatus(): Int {
        val config = ObbyConfig.get()
        val captureReady = config.lootshareEnabled && config.lootshareExperimental && config.lootshareDebug
        val hud = if (config.lootshareAdvancedHud) "advanced" else "normal"
        sendMessage("Lootshare tracker ${onOff(config.lootshareEnabled)} | Experimental ${onOff(config.lootshareExperimental)}" +
            " | Sack diagnostics ${onOff(config.lootshareSacks)} | Debug ${onOff(config.lootshareDebug)}" +
            " | HUD ${onOff(config.lootshareHudEnabled)} ($hud)")
        val attribution = when {
            !config.lootshareBalanced -> "Conservative"
            config.lootshareExperimental -> "Balanced"
            else -> "Balanced (inactive)"
        }
        val mode = if (config.lootshareExperimental) "experimental" else "verified-only"
        val view = if (config.lootshareLifetime) "lifetime" else "session"
        sendMessage("Mode $mode | Attribution $attribution | Window ±${config.lootshareWindow.coerceIn(1, 10)} client ticks | View $view")
        sendMessage("New profits include inventory rewards only. Lifetime preserves historical sack rewards.")
        sendMessage("HUD values ${onOff(config.lootshareShowValues)} | Value rate ${onOff(config.lootshareShowRate)}" +
            " | Duration ${onOff(config.lootshareShowDuration)}")
        sendMessage(if (captureReady) "Inventory capture settings are ready. Test on Hypixel SkyBlock."
            else "Inventory capture needs tracker, experimental, and debug enabled.")
        sendMessage("Use /oa lootshare <experimental|sacks|debug> <enable|disable>. The tracker toggle is under General.")
        return 1
    }

    private fun onOff(enabled: Boolean) = if (enabled) "ON" else "OFF"

    private fun lootshareSetting(name: String, enabled: Boolean): Int {
        ObbyConfig.save()
        return success("Lootshare $name${if (enabled) " enabled." else " disabled."}")
    }

    private fun sendMessage(message: String) {
        Minecraft.getInstance().execute { ObbyChat.send(Component.literal(message)) }
    }

    private fun success(message: String): Int {
        sendMessage(message)
        return 1
    }

    private fun failure(message: String): Int {
        sendMessage(message)
        return 0
    }

    private fun calculatorCommand() = simpleCommand("calc") { failure("Usage: /oa calc <expression>") }
        .then(ClientCommands.argument("expression", StringArgumentType.greedyString()).executes { context ->
            calculate(StringArgumentType.getString(context, "expression"))
        })

    private fun calculate(expression: String): Int {
        try {
            val result = MathExpressionParser.evaluate(expression)
            return success("$expression = ${formatNumber(result)}")
        } catch (_: IllegalArgumentException) {
            return failure("Invalid calculation.")
        }
    }

    private fun formatNumber(value: Double): String {
        val longLimit = -Long.MIN_VALUE.toDouble()
        return if (value.isFinite() && value == Math.rint(value) && value >= -longLimit && value < longLimit) {
            value.toLong().toString()
        } else {
            value.toString()
        }
    }

    private fun fishingPetCommand() = simpleCommand("fishingpet") {
        sendMessage("Current fishing pet slot: ${ObbyConfig.get().fishingPetSlot}")
        success("Usage: /oa fishingpet <1-9>")
    }.then(ClientCommands.argument("slot", IntegerArgumentType.integer(1, 9)).executes { context ->
        val slot = IntegerArgumentType.getInteger(context, "slot")
        if (slot !in 1..9) {
            failure("Pet slot must be between 1 and 9.")
        } else {
            ObbyConfig.get().fishingPetSlot = slot
            ObbyConfig.save()
            success("Fishing pet set to slot $slot.")
        }
    })

    private fun showHelp(): Int {
        sendMessage("Available commands:")
        sendMessage("/oa - Open ObbyAddons")
        sendMessage("/oa hud - Open HUD editor")
        sendMessage("/oa loot - Open dungeon loot tracker")
        sendMessage("/oa breadcrumbs - Browse saved screenshots and notes")
        sendMessage("/oa lootshare - Show Lootshare settings and attribution status")
        sendMessage("/oa hotspot debug - Toggle Fishing Hotspot Locator logging")
        sendMessage("/oa test - Test command registration")
        sendMessage("/oa calc <expression> - Calculator")
        sendMessage("/oa fishingpet - Show fishing pet slot")
        sendMessage("/oa fishingpet <1-9> - Set fishing pet")
        return success("/oa help - Show available commands")
    }
}
