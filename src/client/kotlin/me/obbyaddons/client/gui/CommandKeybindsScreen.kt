package me.obbyaddons.client.gui

import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.general.keybinds.CommandKeybindsFeature
import me.obbyaddons.feature.FeatureManager
import me.obbyaddons.keybinds.CommandBinding
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_ESCAPE
import java.util.UUID

class CommandKeybindsScreen(private val parent: Screen) : Screen(Component.literal("Command Keybinds")) {
    private val bindings get() = ObbyConfig.get().commandKeybinds
    private var left = 0
    private var panelWidth = 0
    private var firstRow = 0
    private var editing = false
    private var id: String? = null
    private var bindingName = ""
    private var command = ""
    private var key = CommandBinding.UNBOUND
    private var enabled = false
    private var capturing = false
    private var error: String? = null
    private lateinit var captureButton: Button
    private var editorTop = 0

    override fun init() {
        panelWidth = minOf(470, width - 16)
        left = (width - panelWidth) / 2
        if (editing) initEditor() else initList()
    }

    private fun initList() {
        val featureEnabled = ObbyConfig.get().commandKeybindsEnabled
        button(if (featureEnabled) "Feature On" else "Feature Off", left + panelWidth - 86, 21, 86) {
            val feature = FeatureManager.getFeature("Command Keybinds")
            if (feature != null) {
                feature.toggle()
                rebuildWidgets()
            }
        }

        firstRow = firstRow.coerceIn(0, maxFirstRow())
        for (index in visibleIndices()) {
            val binding = bindings[index]
            val y = LIST_TOP + (index - firstRow) * ROW_HEIGHT + 2
            val controls = left + panelWidth - 126
            button(if (binding.enabled) "On" else "Off", controls, y, 30) { toggle(binding) }
            button("Edit", controls + 34, y, 36) { edit(binding) }
                .setTooltip(Tooltip.create(Component.literal(binding.command.orEmpty())))
            button("Delete", controls + 74, y, 50) {
                bindings.remove(binding)
                saveList()
            }
        }

        val bottom = height - 26
        val small = minOf(53, (panelWidth - 90) / 4)
        button("↑", left, bottom, small) { scroll(-visibleRows()) }.active = firstRow > 0
        button("↓", left + small + 4, bottom, small) { scroll(visibleRows()) }.active = firstRow < maxFirstRow()
        button("+ Add", left + small * 2 + 8, bottom, 62) { edit(null) }
        button("Done", left + panelWidth - 54, bottom, 54, ::onClose)
    }

    private fun toggle(binding: CommandBinding) {
        if (!binding.enabled && CommandBinding.conflicts(bindings, binding.id, binding.key)) {
            edit(binding)
            enabled = true
            error = "That key already has an enabled command."
            rebuildWidgets()
            return
        }
        bindings[bindings.indexOf(binding)] = binding.copy(enabled = !binding.enabled)
        saveList()
    }

    private fun edit(binding: CommandBinding?) {
        editing = true
        id = binding?.id
        bindingName = binding?.name.orEmpty()
        command = binding?.command.orEmpty()
        key = binding?.key ?: CommandBinding.UNBOUND
        enabled = binding?.enabled ?: true
        capturing = false
        error = null
        rebuildWidgets()
    }

    private fun initEditor() {
        editorTop = maxOf(20, (height - 144) / 2)
        val nameBox = EditBox(font, left, editorTop + 13, panelWidth, 18, Component.literal("Name (optional)"))
        nameBox.setMaxLength(64)
        nameBox.value = bindingName
        nameBox.setResponder { bindingName = it }
        addRenderableWidget(nameBox)

        val commandBox = object : EditBox(font, left, editorTop + 48, panelWidth, 18, Component.literal("Command")) {
            override fun insertText(text: String) {
                if (CommandBinding.hasUnsupportedCharacters(text)) {
                    error = "Commands must be on one line and contain no control characters."
                    return
                }
                super.insertText(text)
            }
        }
        commandBox.setMaxLength(CommandBinding.MAX_COMMAND_LENGTH + 1)
        commandBox.value = command
        commandBox.setResponder {
            command = it
            error = null
        }
        addRenderableWidget(commandBox)

        val y = editorTop + 72
        captureButton = button(captureLabel(), left, y, panelWidth - 110) {
            capturing = true
            error = null
            captureButton.message = Component.literal(captureLabel())
            setFocused(captureButton)
        }
        button("Clear", left + panelWidth - 106, y, 50) { finishCapture(CommandBinding.UNBOUND) }
        button(if (enabled) "On" else "Off", left + panelWidth - 52, y, 52) {
            enabled = !enabled
            error = null
            rebuildWidgets()
        }.setTooltip(Tooltip.create(Component.literal("Enable this shortcut")))
        button("Cancel", left + panelWidth - 116, editorTop + 119, 54, ::closeEditor)
        button("Save", left + panelWidth - 56, editorTop + 119, 56, ::saveEditor)
        setInitialFocus(if (capturing) captureButton else commandBox)
    }

    fun captureKey(action: Int, event: KeyEvent): Boolean {
        if (!capturing || (action != CommandBinding.KEY_PRESS && action != CommandBinding.KEY_REPEAT)) return false
        if (action == CommandBinding.KEY_PRESS) {
            val code = event.key()
            when {
                code == SDL_SCANCODE_ESCAPE -> finishCapture(key)
                CommandKeybindsFeature.validKey(code) -> finishCapture(code)
                else -> error = "Choose a key or mouse side button, or press Esc to cancel."
            }
        }
        return true
    }

    fun captureMouse(action: Int, code: Int): Boolean {
        if (!capturing || action != CommandBinding.KEY_PRESS || code >= 0) return false
        finishCapture(code)
        return true
    }

    private fun finishCapture(code: Int) {
        key = code
        error = null
        capturing = false
        captureButton.message = Component.literal(captureLabel())
    }

    private fun captureLabel(): String = when {
        capturing -> "Press a key..."
        key == CommandBinding.UNBOUND -> "Click to assign"
        else -> CommandKeybindsFeature.keyName(key)
    }

    private fun saveEditor() {
        val normalized = CommandBinding.normalize(command)
        if (normalized == null) {
            error = "Enter a valid, single-line command."
            return
        }
        if (enabled && CommandBinding.conflicts(bindings, id, key)) {
            error = "That key already has an enabled command."
            return
        }
        val currentId = id
        val replacement = CommandBinding(currentId ?: UUID.randomUUID().toString(),
            bindingName.trim(Character::isWhitespace), normalized, key, enabled)
        if (currentId == null) {
            bindings.add(replacement)
            firstRow = maxFirstRow()
        } else {
            val index = bindings.indexOfFirst { it.id == currentId }
            if (index >= 0) bindings[index] = replacement
        }
        ObbyConfig.save()
        closeEditor()
    }

    private fun saveList() {
        ObbyConfig.save()
        rebuildWidgets()
    }

    private fun closeEditor() {
        editing = false
        capturing = false
        error = null
        rebuildWidgets()
    }

    private fun button(label: String, x: Int, y: Int, buttonWidth: Int, action: () -> Unit): Button =
        addRenderableWidget(Button.builder(Component.literal(label)) { action() }.bounds(x, y, buttonWidth, 20).build())

    override fun onClose() {
        if (editing) closeEditor() else minecraft?.setScreenAndShow(parent)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val handled = super.mouseClicked(event, doubleClick)
        if (focused != null && focused !in children()) clearFocus()
        return handled
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, horizontal: Double, vertical: Double): Boolean {
        if (editing || vertical == 0.0) return super.mouseScrolled(mouseX, mouseY, horizontal, vertical)
        scroll(if (vertical > 0) -1 else 1)
        return true
    }

    private fun scroll(direction: Int) {
        val next = (firstRow + direction).coerceIn(0, maxFirstRow())
        if (next != firstRow) {
            firstRow = next
            rebuildWidgets()
        }
    }

    private fun visibleRows() = maxOf(1, (height - LIST_TOP - 32) / ROW_HEIGHT)
    private fun maxFirstRow() = maxOf(0, bindings.size - visibleRows())
    private fun visibleIndices() = firstRow until minOf(firstRow + visibleRows(), bindings.size)

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        graphics.fill(left - 4, 8, left + panelWidth + 4, height - 3, 0xF0181818.toInt())
        graphics.fill(left - 4, 8, left + panelWidth + 4, 10, PURPLE)
        if (editing) drawEditor(graphics) else drawList(graphics)
        super.extractRenderState(graphics, mouseX, mouseY, delta)
    }

    private fun drawEditor(graphics: GuiGraphicsExtractor) {
        graphics.text(font, if (id == null) "Add Command Keybind" else "Edit Command Keybind", left, 14, WHITE, true)
        graphics.text(font, "Name (optional)", left, editorTop + 1, MUTED, true)
        graphics.text(font, "Command", left, editorTop + 36, MUTED, true)
        val mapping = CommandKeybindsFeature.conflictingMapping(minecraft, key)
        val custom = CommandBinding.conflicts(bindings, id, key)
        val message = error ?: when {
            custom -> "Key already assigned to an enabled command."
            mapping != null -> "Also bound to $mapping"
            else -> ""
        }
        val color = when {
            error != null -> ERROR
            custom || mapping != null -> WARNING
            else -> MUTED
        }
        graphics.text(font, ellipsize(message, panelWidth), left, editorTop + 99, color, true)
    }

    private fun drawList(graphics: GuiGraphicsExtractor) {
        graphics.text(font, "Command Keybinds", left, 14, WHITE, true)
        if (bindings.isEmpty()) {
            graphics.text(font, "No command keybinds yet.", left, LIST_TOP + 5, MUTED, true)
            return
        }
        val clip = maxOf(30, panelWidth - 142)
        for (index in visibleIndices()) {
            val binding = bindings[index]
            val y = LIST_TOP + (index - firstRow) * ROW_HEIGHT
            graphics.fill(left, y, left + panelWidth - 1, y + ROW_HEIGHT - 1, 0xFF222222.toInt())
            val mapping = CommandKeybindsFeature.conflictingMapping(minecraft, binding.key)
            val conflict = mapping != null || CommandBinding.conflicts(bindings, binding.id, binding.key)
            val keyLabel = CommandKeybindsFeature.keyName(binding.key)
            val keyWidth = minOf(clip / 2, font.width(keyLabel) + 8)
            graphics.text(font, ellipsize(binding.label().orEmpty(), clip - keyWidth), left + 4, y + 2, WHITE, true)
            graphics.text(font, ellipsize(binding.command.orEmpty(), clip - keyWidth), left + 4, y + 12, MUTED, true)
            graphics.text(font, ellipsize(keyLabel, keyWidth), left + 4 + clip - keyWidth, y + 7,
                if (conflict) WARNING else WHITE, true)
        }
    }

    private fun ellipsize(text: String, available: Int): String =
        if (font.width(text) <= available) text
        else font.plainSubstrByWidth(text, maxOf(0, available - font.width("…"))) + "…"

    private companion object {
        const val ROW_HEIGHT = 24
        const val LIST_TOP = 50
        val WHITE = 0xFFFFFFFF.toInt()
        val MUTED = 0xFFBBBBBB.toInt()
        val WARNING = 0xFFFFD577.toInt()
        val ERROR = 0xFFFF9999.toInt()
        val PURPLE = 0xFF7C3AED.toInt()
    }
}
