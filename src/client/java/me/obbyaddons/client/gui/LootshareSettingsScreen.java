package me.obbyaddons.client.gui;

import me.obbyaddons.client.config.ObbyConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class LootshareSettingsScreen extends Screen {

    private final Screen parent;
    private boolean advanced;

    LootshareSettingsScreen(Screen parent) {
        super(Component.literal("Lootshare Tracker"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ObbyConfig config = ObbyConfig.get();
        int y = Math.max(25, height / 2 - 70);
        if (advanced) {
            commandButton("Experimental tracking: " + state(config.lootshareExperimental), y,
                    "experimental " + flip(config.lootshareExperimental));
            commandButton("Sack diagnostics: " + state(config.lootshareSacks), y + 23,
                    "sacks " + flip(config.lootshareSacks));
            commandButton("Debug logging: " + state(config.lootshareDebug), y + 46,
                    "debug " + flip(config.lootshareDebug));
            commandButton("Detailed HUD: " + state(config.lootshareAdvancedHud), y + 69, "advanced overlay");
            commandButton("Attribution: " + (config.lootshareBalanced ? "Balanced" : "Conservative"), y + 92,
                    "mode " + (config.lootshareBalanced ? "conservative" : "balanced"));
            button("Back", y + 124, () -> {
                advanced = false;
                rebuildWidgets();
            });
        } else {
            button("HUD: " + state(config.lootshareHudEnabled), y, () -> {
                config.lootshareHudEnabled = !config.lootshareHudEnabled;
                ObbyConfig.save();
                rebuildWidgets();
            });
            button("Display mode: " + (config.lootshareLifetime ? "Lifetime" : "Session"), y + 23, () -> {
                config.lootshareLifetime = !config.lootshareLifetime;
                ObbyConfig.save();
                rebuildWidgets();
            });
            button("Advanced", y + 46, () -> {
                advanced = true;
                rebuildWidgets();
            });
            button("Edit HUD layout", y + 69, () -> minecraft.setScreenAndShow(new HudEditorScreen(this)));
            button("Done", y + 101, this::onClose);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        String label = advanced ? "Lootshare Tracker · Advanced" : "Lootshare Tracker";
        graphics.text(font, label, (width - font.width(label)) / 2, 9, 0xFFFFFFFF, true);
        if (advanced) {
            int y = Math.max(25, height / 2 - 70);
            String hint = "/oa lootshare advanced";
            graphics.text(font, hint, (width - font.width(hint)) / 2, y + 115, 0xFFBBBBBB, true);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void commandButton(String label, int y, String command) {
        button(label, y, () -> {
            var connection = minecraft.getConnection();
            if (connection != null) {
                connection.sendCommand("oa lootshare " + command);
                rebuildWidgets();
            }
        });
    }

    private void button(String label, int y, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
                .bounds(width / 2 - 100, y, 200, 20).build());
    }

    private static String state(boolean enabled) {
        return enabled ? "On" : "Off";
    }

    private static String flip(boolean enabled) {
        return enabled ? "disable" : "enable";
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }
}
