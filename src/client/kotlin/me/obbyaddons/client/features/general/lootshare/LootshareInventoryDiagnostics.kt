package me.obbyaddons.client.features.general.lootshare

import me.obbyaddons.ObbyAddons
import me.obbyaddons.client.util.SkyblockItemUtils
import me.obbyaddons.lootshare.LootshareInventorySlots
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import java.util.IntSummaryStatistics

object LootshareInventoryDiagnostics {
    private data class Stack(val id: String, val count: Int) {
        override fun toString() = "${id}x$count"
    }

    private data class SlotState(
        val packetSlot: Int, val inventorySlot: Int, val playerInventory: Boolean, val before: Stack?, val incoming: Stack,
    )

    private data class PacketState(val type: String, val container: Int, val slots: List<SlotState>)
    private data class Excluded(val type: String, val container: Int, val reason: String) {
        override fun toString() = "Excluded[type=$type, container=$container, reason=$reason]"
    }

    private val excluded = LinkedHashMap<Excluded, IntSummaryStatistics>()
    private var pending: PacketState? = null

    @JvmStatic
    fun flushExcluded() {
        if (excluded.isEmpty()) return
        ObbyAddons.LOGGER.info("[Lootshare packet] tick={} excludedNonPlayerOrUnmapped={}",
            LootshareDetection.clientTick(), excluded.map { (key, stats) ->
                "$key count=${stats.count} slotRange=${stats.min}..${stats.max}"
            })
        excluded.clear()
    }

    @JvmStatic
    fun beforeMenuSlot(container: Int, slot: Int, incoming: ItemStack) {
        if (LootshareDetection.inventoryDebugActive(Minecraft.getInstance())) {
            beforeMenu("ContainerSetSlot", container, slot, listOf(incoming))
        }
    }

    @JvmStatic
    fun beforeContent(container: Int, incoming: List<ItemStack>) {
        if (LootshareDetection.inventoryDebugActive(Minecraft.getInstance())) {
            beforeMenu("ContainerSetContent", container, 0, incoming)
        }
    }

    private fun beforeMenu(type: String, container: Int, firstSlot: Int, incoming: List<ItemStack>) {
        pending = null
        val player = checkNotNull(Minecraft.getInstance().player)
        val inventory = player.inventory
        val menu = if (container == 0) player.inventoryMenu else player.containerMenu
        val active = menu.containerId == container
        val slots = ArrayList<SlotState>()
        for (i in incoming.indices) {
            val index = firstSlot + i
            val slot = if (active && index in menu.slots.indices) menu.getSlot(index) else null
            val inventoryIndex = if (slot != null && slot.container === inventory) slot.containerSlot else -1
            slots.add(SlotState(index, inventoryIndex, slot != null && slot.container === inventory,
                slot?.let { stack(it.item) }, stack(incoming[i])))
        }
        pending = PacketState(type, container, slots)
    }

    @JvmStatic
    fun beforePlayer(index: Int, incoming: ItemStack) {
        pending = null
        val client = Minecraft.getInstance()
        if (!LootshareDetection.inventoryDebugActive(client)) return
        val inventory = checkNotNull(client.player).inventory
        val valid = index in 0 until inventory.containerSize
        val before = if (valid) stack(inventory.getItem(index)) else null
        pending = PacketState("SetPlayerInventory", 0, listOf(SlotState(index, index, valid, before, stack(incoming))))
    }

    @JvmStatic
    fun afterPacket() {
        val packet = pending ?: return
        pending = null
        val player = Minecraft.getInstance().player ?: return
        val inventory = player.inventory
        val menu = if (packet.container == 0) player.inventoryMenu else player.containerMenu
        val changes = ArrayList<String>()
        val balance = HashMap<String, Int>()
        for (slot in packet.slots) {
            val before = slot.before
            val after = when {
                slot.playerInventory -> stack(inventory.getItem(slot.inventorySlot))
                before == null || menu.containerId != packet.container -> null
                else -> stack(menu.getSlot(slot.packetSlot).item)
            }
            var substitution = false
            var relevant = false
            if (slot.playerInventory) {
                val oldStack = checkNotNull(before)
                val newStack = checkNotNull(after)
                substitution = LootshareDetection.menuSubstitution(slot.inventorySlot, oldStack.id, newStack.id)
                relevant = slot.inventorySlot < Inventory.INVENTORY_SIZE && !substitution &&
                    oldStack.id != LootshareInventorySlots.MENU_ITEM_ID && newStack.id != LootshareInventorySlots.MENU_ITEM_ID
                if (relevant) {
                    balance.merge(oldStack.id, -oldStack.count, Int::plus)
                    balance.merge(newStack.id, newStack.count, Int::plus)
                }
            }
            val appliedChange = before != after
            val unmatchedPacket = before == null || slot.incoming != after
            if (!appliedChange && !(packet.slots.size == 1 && unmatchedPacket)) continue
            if (!slot.playerInventory) {
                val key = Excluded(packet.type, packet.container, if (before == null) "inactive or unmapped" else "non-player slot")
                if (excluded.size >= 32 && key !in excluded) flushExcluded()
                excluded.getOrPut(key, ::IntSummaryStatistics).accept(slot.packetSlot)
                continue
            }
            val exclusion = when {
                substitution -> " excluded=SkyBlock-Menu-substitution"
                !relevant -> " excluded=outside-main-inventory-or-menu-item"
                else -> ""
            }
            changes.add("packetSlot=${slot.packetSlot} inventorySlot=${slot.inventorySlot}" +
                " playerInventory=${slot.playerInventory} before=$before after=$after incoming=${slot.incoming}" +
                " menuSubstitution=$substitution$exclusion")
        }
        balance.remove("empty")
        balance.remove("no-skyblock-id")
        balance.values.removeIf { it <= 0 }
        if (changes.isNotEmpty() || balance.isNotEmpty()) {
            ObbyAddons.LOGGER.info("[Lootshare packet] tick={} seq={} type={} containerId={} slotCount={} changes={}{}",
                LootshareDetection.clientTick(), LootshareDetection.currentSequence(), packet.type, packet.container,
                packet.slots.size, changes, if (packet.type == "ContainerSetContent") " netPlayerGains=$balance" else "")
        }
    }

    private fun stack(stack: ItemStack): Stack {
        val id = SkyblockItemUtils.getSkyblockId(stack).ifEmpty { if (stack.isEmpty) "empty" else "no-skyblock-id" }
        return Stack(id, stack.count)
    }
}
