package me.obbyaddons.client.gui;

import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.general.keybinds.CommandKeybindsFeature;
import me.obbyaddons.feature.FeatureManager;
import me.obbyaddons.keybinds.CommandBinding;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

import static org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_ESCAPE;

public final class CommandKeybindsScreen extends Screen {

    private static final int ROW_HEIGHT = 24;
    private static final int LIST_TOP = 50;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFFBBBBBB;
    private static final int WARNING = 0xFFFFD577;
    private static final int ERROR = 0xFFFF9999;
    private static final int PURPLE = 0xFF7C3AED;

    private final Screen parent;
    private int left;
    private int panelWidth;
    private int firstRow;
    private boolean editing;
    private String id;
    private String name;
    private String command;
    private int key;
    private boolean enabled;
    private boolean capturing;
    private String error;
    private Button captureButton;
    private int editorTop;

    public CommandKeybindsScreen(Screen parent) {
        super(Component.literal("Command Keybinds"));
        this.parent = parent;
    }

    private static List<CommandBinding> bindings() {
        return ObbyConfig.get().commandKeybinds;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(470, width - 16);
        left = (width - panelWidth) / 2;
        if (editing) {
            initEditor();
        } else {
            initList();
        }
    }

    private void initList() {
        boolean featureEnabled = ObbyConfig.get().commandKeybindsEnabled;
        button(featureEnabled ? "Feature On" : "Feature Off", left + panelWidth - 86, 21, 86, () -> {
            var feature = FeatureManager.getFeature("Command Keybinds");
            if (feature != null) {
                feature.toggle();
                rebuildWidgets();
            }
        });

        firstRow = Math.clamp(firstRow, 0, maxFirstRow());
        int end = Math.min(firstRow + visibleRows(), bindings().size());
        for (int index = firstRow; index < end; index++) {
            CommandBinding binding = bindings().get(index);
            int y = LIST_TOP + (index - firstRow) * ROW_HEIGHT + 2;
            int controls = left + panelWidth - 126;
            button(binding.enabled() ? "On" : "Off", controls, y, 30, () -> toggle(binding));
            button("Edit", controls + 34, y, 36, () -> edit(binding))
                    .setTooltip(Tooltip.create(Component.literal(binding.command())));
            button("Delete", controls + 74, y, 50, () -> {
                bindings().remove(binding);
                saveList();
            });
        }

        int bottom = height - 26;
        int small = Math.min(53, (panelWidth - 90) / 4);
        button("↑", left, bottom, small, () -> scroll(-visibleRows())).active = firstRow > 0;
        button("↓", left + small + 4, bottom, small, () -> scroll(visibleRows())).active = firstRow < maxFirstRow();
        button("+ Add", left + small * 2 + 8, bottom, 62, () -> edit(null));
        button("Done", left + panelWidth - 54, bottom, 54, this::onClose);
    }

    private void toggle(CommandBinding binding) {
        if (!binding.enabled() && CommandBinding.conflicts(bindings(), binding.id(), binding.key())) {
            edit(binding);
            enabled = true;
            error = "That key already has an enabled command.";
            rebuildWidgets();
            return;
        }
        int index = bindings().indexOf(binding);
        bindings().set(index, new CommandBinding(binding.id(), binding.name(), binding.command(),
                binding.key(), !binding.enabled()));
        saveList();
    }

    private void edit(CommandBinding binding) {
        editing = true;
        id = binding == null ? null : binding.id();
        name = binding == null ? "" : binding.name();
        command = binding == null ? "" : binding.command();
        key = binding == null ? CommandBinding.UNBOUND : binding.key();
        enabled = binding == null || binding.enabled();
        capturing = false;
        error = null;
        rebuildWidgets();
    }

    private void initEditor() {
        editorTop = Math.max(20, (height - 144) / 2);
        EditBox nameBox = new EditBox(font, left, editorTop + 13, panelWidth, 18, Component.literal("Name (optional)"));
        nameBox.setMaxLength(64);
        nameBox.setValue(name);
        nameBox.setResponder(value -> name = value);
        addRenderableWidget(nameBox);

        EditBox commandBox = new EditBox(font, left, editorTop + 48, panelWidth, 18, Component.literal("Command")) {
            @Override
            public void insertText(String text) {
                if (CommandBinding.hasUnsupportedCharacters(text)) {
                    error = "Commands must be on one line and contain no control characters.";
                    return;
                }
                super.insertText(text);
            }
        };
        commandBox.setMaxLength(CommandBinding.MAX_COMMAND_LENGTH + 1);
        commandBox.setValue(command);
        commandBox.setResponder(value -> {
            command = value;
            error = null;
        });
        addRenderableWidget(commandBox);

        int y = editorTop + 72;
        captureButton = button(captureLabel(), left, y, panelWidth - 110, () -> {
            capturing = true;
            error = null;
            captureButton.setMessage(Component.literal(captureLabel()));
            setFocused(captureButton);
        });
        button("Clear", left + panelWidth - 106, y, 50, () -> {
            key = CommandBinding.UNBOUND;
            capturing = false;
            error = null;
            captureButton.setMessage(Component.literal(captureLabel()));
        });
        Button status = button(enabled ? "On" : "Off", left + panelWidth - 52, y, 52, () -> {
            enabled = !enabled;
            error = null;
            rebuildWidgets();
        });
        status.setTooltip(Tooltip.create(Component.literal("Enable this shortcut")));
        button("Cancel", left + panelWidth - 116, editorTop + 119, 54, this::closeEditor);
        button("Save", left + panelWidth - 56, editorTop + 119, 56, this::saveEditor);
        setInitialFocus(capturing ? captureButton : commandBox);
    }

    public boolean captureKey(int action, KeyEvent event) {
        if (!capturing || (action != CommandBinding.KEY_PRESS && action != CommandBinding.KEY_REPEAT)) {
            return false;
        }
        if (action == CommandBinding.KEY_PRESS) {
            if (event.key() != SDL_SCANCODE_ESCAPE && !CommandKeybindsFeature.validKey(event.key())) {
                error = "Choose a key or mouse side button, or press Esc to cancel.";
                return true;
            }
            finishCapture(event.key() == SDL_SCANCODE_ESCAPE ? key : event.key());
        }
        return true;
    }

    public boolean captureMouse(int action, int code) {
        if (!capturing || action != CommandBinding.KEY_PRESS || code >= 0) {
            return false;
        }
        finishCapture(code);
        return true;
    }

    private void finishCapture(int code) {
        key = code;
        error = null;
        capturing = false;
        captureButton.setMessage(Component.literal(captureLabel()));
    }

    private String captureLabel() {
        return capturing ? "Press a key..." : key == CommandBinding.UNBOUND
                ? "Click to assign" : CommandKeybindsFeature.keyName(key);
    }

    private void saveEditor() {
        String normalized = CommandBinding.normalize(command);
        if (normalized == null) {
            error = "Enter a valid, single-line command.";
            return;
        }
        if (enabled && CommandBinding.conflicts(bindings(), id, key)) {
            error = "That key already has an enabled command.";
            return;
        }
        var replacement = new CommandBinding(id == null ? UUID.randomUUID().toString() : id,
                name.strip(), normalized, key, enabled);
        if (id == null) {
            bindings().add(replacement);
            firstRow = maxFirstRow();
        } else {
            for (int index = 0; index < bindings().size(); index++) {
                if (bindings().get(index).id().equals(id)) {
                    bindings().set(index, replacement);
                    break;
                }
            }
        }
        ObbyConfig.save();
        closeEditor();
    }

    private void saveList() {
        ObbyConfig.save();
        rebuildWidgets();
    }

    private void closeEditor() {
        editing = false;
        capturing = false;
        error = null;
        rebuildWidgets();
    }

    private Button button(String label, int x, int y, int buttonWidth, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), button -> action.run())
                .bounds(x, y, buttonWidth, 20).build());
    }

    @Override
    public void onClose() {
        if (editing) {
            closeEditor();
        } else if (minecraft != null) {
            minecraft.setScreenAndShow(parent);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        if (getFocused() != null && !children().contains(getFocused())) {
            clearFocus();
        }
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (!editing && vertical != 0) {
            scroll(vertical > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private void scroll(int direction) {
        int next = Math.clamp(firstRow + direction, 0, maxFirstRow());
        if (next != firstRow) {
            firstRow = next;
            rebuildWidgets();
        }
    }

    private int visibleRows() {
        return Math.max(1, (height - LIST_TOP - 32) / ROW_HEIGHT);
    }

    private int maxFirstRow() {
        return Math.max(0, bindings().size() - visibleRows());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(left - 4, 8, left + panelWidth + 4, height - 3, 0xF0181818);
        graphics.fill(left - 4, 8, left + panelWidth + 4, 10, PURPLE);
        if (editing) {
            drawEditor(graphics);
        } else {
            drawList(graphics);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void drawEditor(GuiGraphicsExtractor graphics) {
        graphics.text(font, id == null ? "Add Command Keybind" : "Edit Command Keybind", left, 14, WHITE, true);
        graphics.text(font, "Name (optional)", left, editorTop + 1, MUTED, true);
        graphics.text(font, "Command", left, editorTop + 36, MUTED, true);
        String mapping = CommandKeybindsFeature.conflictingMapping(minecraft, key);
        boolean custom = CommandBinding.conflicts(bindings(), id, key);
        String message = error != null ? error : custom ? "Key already assigned to an enabled command."
                : mapping == null ? "" : "Also bound to " + mapping;
        graphics.text(font, ellipsize(message, panelWidth), left, editorTop + 99,
                error != null ? ERROR : custom || mapping != null ? WARNING : MUTED, true);
    }

    private void drawList(GuiGraphicsExtractor graphics) {
        graphics.text(font, "Command Keybinds", left, 14, WHITE, true);
        if (bindings().isEmpty()) {
            graphics.text(font, "No command keybinds yet.", left, LIST_TOP + 5, MUTED, true);
            return;
        }
        int clip = Math.max(30, panelWidth - 142);
        int end = Math.min(firstRow + visibleRows(), bindings().size());
        for (int index = firstRow; index < end; index++) {
            CommandBinding binding = bindings().get(index);
            int y = LIST_TOP + (index - firstRow) * ROW_HEIGHT;
            graphics.fill(left, y, left + panelWidth - 1, y + ROW_HEIGHT - 1, 0xFF222222);
            String mapping = CommandKeybindsFeature.conflictingMapping(minecraft, binding.key());
            boolean conflict = mapping != null || CommandBinding.conflicts(bindings(), binding.id(), binding.key());
            String keyLabel = CommandKeybindsFeature.keyName(binding.key());
            int keyWidth = Math.min(clip / 2, font.width(keyLabel) + 8);
            graphics.text(font, ellipsize(binding.label(), clip - keyWidth), left + 4, y + 2, WHITE, true);
            graphics.text(font, ellipsize(binding.command(), clip - keyWidth), left + 4, y + 12, MUTED, true);
            graphics.text(font, ellipsize(keyLabel, keyWidth), left + 4 + clip - keyWidth, y + 7,
                    conflict ? WARNING : WHITE, true);
        }
    }

    private String ellipsize(String text, int available) {
        return font.width(text) <= available ? text
                : font.plainSubstrByWidth(text, Math.max(0, available - font.width("…"))) + "…";
    }
}
