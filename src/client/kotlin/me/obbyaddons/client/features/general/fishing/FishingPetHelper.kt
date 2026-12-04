package me.obbyaddons.client.features.general.fishing

import com.mojang.blaze3d.platform.InputConstants
import me.obbyaddons.client.config.ObbyConfig
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.component.DataComponents
import net.minecraft.world.InteractionResult
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.FishingRodItem
import net.minecraft.world.item.ItemStack
import java.util.concurrent.ThreadLocalRandom

object FishingPetHelper {
    private const val MENU_TIMEOUT = 40
    private const val CLICK_COOLDOWN = 10
    private const val CAST_TIMEOUT = 40
    private val petSlots = intArrayOf(10, 11, 12, 13, 14, 15, 16, 19, 20)

    private var wasFishing = false
    private var pendingSelection = false
    private var castWindow = 0
    private var timeout = 0
    private var cooldown = 0
    private var openAt = -1L
    private var selectAt = -1L
    private var selectionScreen: AbstractContainerScreen<*>? = null
    private var previousLevel: ClientLevel? = null

    @JvmStatic
    fun init() {
        UseItemCallback.EVENT.register { player, _, hand ->
            if (ObbyConfig.get().fishingPetHelperEnabled && player === Minecraft.getInstance().player &&
                !player.isSpectator && player.getItemInHand(hand).item is FishingRodItem
            ) {
                if (player.fishing != null) {
                    castWindow = 0
                    cancelPending()
                } else {
                    castWindow = CAST_TIMEOUT
                }
            }
            InteractionResult.PASS
        }
        ClientTickEvents.END_CLIENT_TICK.register(::tick)
    }

    private fun deadline(min: Int, max: Int): Long {
        val lower = min.coerceIn(0, 1000)
        val upper = max.coerceIn(lower, 1000)
        return System.nanoTime() + ThreadLocalRandom.current().nextInt(lower, upper + 1) * 1_000_000L
    }

    private fun cancelPending() {
        openAt = -1
        selectAt = -1
        selectionScreen = null
        pendingSelection = false
    }

    private fun tick(client: Minecraft) {
        val player = client.player
        val level = client.level
        if (player == null || level == null) {
            reset()
            previousLevel = null
            return
        }
        val fishing = player.fishing != null
        if (previousLevel !== level) {
            reset()
            previousLevel = level
            wasFishing = fishing
            return
        }
        if (cooldown > 0) cooldown--
        val config = ObbyConfig.get()
        if (!config.fishingPetHelperEnabled) {
            // Preserve the bobber transition and manual keybind cooldown while disabled.
            wasFishing = fishing
            castWindow = 0
            if (pendingSelection || openAt != -1L) cancelPending()
            return
        }
        val newCast = fishing && !wasFishing && castWindow > 0
        wasFishing = fishing
        if (newCast) castWindow = 0 else if (castWindow > 0) castWindow--

        if (!fishing) {
            if (pendingSelection || openAt != -1L) cancelPending()
            return
        }

        if (newCast && client.gui.screen() == null && !pendingSelection) {
            openAt = deadline(config.fishingPetOpenMinMs, config.fishingPetOpenMaxMs)
        }
        if (openAt != -1L) {
            val connection = if (client.gui.screen() == null) client.connection else null
            if (connection == null) {
                cancelPending()
            } else if (System.nanoTime() - openAt >= 0 && cooldown == 0) {
                openAt = -1
                pendingSelection = true
                timeout = MENU_TIMEOUT
                connection.sendCommand("pets")
            }
        }
        if (!pendingSelection) return
        if (--timeout <= 0) {
            cancelPending()
            return
        }

        val screen = client.gui.screen()
        if (screen is AbstractContainerScreen<*>) {
            if (selectionScreen != null && selectionScreen !== screen || !isPetMenu(screen)) {
                cancelPending()
                return
            }
            if (selectionScreen == null) {
                selectionScreen = screen
                selectAt = deadline(config.fishingPetSwapMinMs, config.fishingPetSwapMaxMs)
                timeout = MENU_TIMEOUT
            }
            if (System.nanoTime() - selectAt >= 0) handleAutomaticSelection(client, screen, config.fishingPetSlot)
        } else if (screen != null || selectionScreen != null) {
            cancelPending()
        }
    }

    @JvmStatic
    fun isPetMenu(screen: AbstractContainerScreen<*>): Boolean = matchesPetMenuTitle(screen.title.string)

    private fun handleAutomaticSelection(client: Minecraft, screen: AbstractContainerScreen<*>, petNumber: Int) {
        val slot = petSlot(client, screen, petNumber) ?: return
        when (inspectPet(slot.item)) {
            PetState.INVALID -> return
            PetState.EQUIPPED -> {
                cancelPending()
                closePetMenu(client, screen)
            }
            PetState.AVAILABLE -> if (selectPet(client, screen, slot)) cancelPending()
        }
    }

    @JvmStatic
    fun handleKeyPressed(screen: AbstractContainerScreen<*>, event: KeyEvent): Boolean {
        if (!ObbyConfig.get().petMenuKeybindsEnabled) return false
        val petNumber = getPetNumber(event.key())
        if (petNumber == -1 || !isPetMenu(screen)) return false

        val client = Minecraft.getInstance()
        val slot = petSlot(client, screen, petNumber) ?: return true
        val state = inspectPet(slot.item)
        if (state == PetState.INVALID) return true

        // Manual selection takes priority only when the key points at a valid pet.
        cancelPending()
        if (state == PetState.EQUIPPED) closePetMenu(client, screen) else selectPet(client, screen, slot)
        return true
    }

    @JvmStatic
    fun usesPetMenuKey(key: Int): Boolean = getPetNumber(key) != -1

    private fun getPetNumber(key: Int): Int = when (key) {
        InputConstants.KEY_1, InputConstants.KEY_NUMPAD1 -> 1
        InputConstants.KEY_2, InputConstants.KEY_NUMPAD2 -> 2
        InputConstants.KEY_3, InputConstants.KEY_NUMPAD3 -> 3
        InputConstants.KEY_4, InputConstants.KEY_NUMPAD4 -> 4
        InputConstants.KEY_5, InputConstants.KEY_NUMPAD5 -> 5
        InputConstants.KEY_6, InputConstants.KEY_NUMPAD6 -> 6
        InputConstants.KEY_7, InputConstants.KEY_NUMPAD7 -> 7
        InputConstants.KEY_8, InputConstants.KEY_NUMPAD8 -> 8
        InputConstants.KEY_9, InputConstants.KEY_NUMPAD9 -> 9
        else -> -1
    }

    private fun petSlot(client: Minecraft, screen: AbstractContainerScreen<*>, petNumber: Int): Slot? {
        val index = petSlots.getOrNull(petNumber - 1) ?: return null
        val slot = screen.menu.slots.getOrNull(index) ?: return null
        if (slot.container === client.player?.inventory) return null
        return slot
    }

    private fun selectPet(client: Minecraft, screen: AbstractContainerScreen<*>, slot: Slot): Boolean {
        val player = client.player ?: return false
        val gameMode = client.gameMode ?: return false
        if (cooldown > 0 || client.gui.screen() !== screen) return false
        cooldown = CLICK_COOLDOWN
        gameMode.handleContainerInput(screen.menu.containerId, slot.index, 0, ContainerInput.PICKUP, player)
        return true
    }

    private fun closePetMenu(client: Minecraft, screen: AbstractContainerScreen<*>) {
        if (client.gui.screen() !== screen) return
        screen.onClose()
        cooldown = CLICK_COOLDOWN
    }

    private fun reset() {
        wasFishing = false
        cancelPending()
        castWindow = 0
        timeout = 0
        cooldown = 0
    }
}

internal enum class PetState { INVALID, AVAILABLE, EQUIPPED }

private val petMenuPattern = Regex("""(?:\(\d+/\d+\)\s*)?Pets""")
private val petNamePattern = Regex(""".*\[Lvl\s+\d+\].*""")

internal fun matchesPetMenuTitle(text: String): Boolean {
    val title = text.trim { it <= ' ' }
    return title == "Pets" || title.startsWith('(') && petMenuPattern.matches(title)
}

internal fun inspectPet(stack: ItemStack): PetState {
    if (stack.isEmpty) return PetState.INVALID
    var summonable = false
    val lore = stack.get(DataComponents.LORE)
    if (lore != null) {
        for (line in lore.lines()) {
            val text = line.string
            if ("Click to despawn!" in text) return PetState.EQUIPPED
            if ("Click to summon!" in text) summonable = true
        }
    }
    return if (summonable || petNamePattern.matches(stack.hoverName.string)) PetState.AVAILABLE else PetState.INVALID
}
