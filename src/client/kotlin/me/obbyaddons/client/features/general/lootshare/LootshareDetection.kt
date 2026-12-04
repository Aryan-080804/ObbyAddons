package me.obbyaddons.client.features.general.lootshare

import me.obbyaddons.ObbyAddons
import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.shared.DungeonLocationTracker
import me.obbyaddons.client.util.ServerTickTracker
import me.obbyaddons.items.SkyblockItemResolver
import me.obbyaddons.lootshare.InventoryDelta
import me.obbyaddons.lootshare.LootshareCorrelation
import me.obbyaddons.lootshare.LootshareCorrelation.Event
import me.obbyaddons.lootshare.LootshareCorrelation.Kind
import me.obbyaddons.lootshare.LootshareInventorySlots
import me.obbyaddons.lootshare.LootshareNotices
import me.obbyaddons.lootshare.LootshareReplay
import me.obbyaddons.lootshare.LootshareSackSummary
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import java.util.EnumMap
import java.util.EnumSet
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

object LootshareDetection {
    enum class Update {
        PLAYER_INVENTORY, CONTAINER_SLOT, CONTAINER_CONTENT, PARTIAL_CONTENT, CURSOR, CONTAINER_CLOSED, CONTAINER_OPENED
    }

    private val purchase = Regex("""(?:\[Bazaar] (?:Bought|Claimed|Purchased) .+|You (?:purchased|bought|claimed) .+|Trade completed.*)""")
    private val updates = EnumSet.noneOf(Update::class.java)
    private val serverPings = AtomicLong()
    private const val OBSERVED_NAME_LIMIT = 256
    private val sackItemIds = HashMap<String, String>()
    private val observedNameKeys = HashMap<String, String>()
    private var previous: Array<ItemStack>? = null
    private var previousIdentities: Array<LootshareItemIdentity>? = null
    private var checkedAddress: String? = null
    private var hypixelAddress = false
    private var inventorySlots = LootshareInventorySlots()
    private var level: ClientLevel? = null
    private var correlation: LootshareCorrelation? = null
    private var warmup = 0
    private var containerActivity = false
    private val sackSummaries = HashSet<String>()
    private var previousScreen = false
    private var tick = 0L
    private var sequence = 0L
    private val slotPacketSequences = LongArray(Inventory.INVENTORY_SIZE)
    private var lastAdvancedTick = -1L
    private var lastLoggedAdvance = -1L
    private var sackBatchId = 0L

    @JvmStatic
    fun init() {
        ServerTickTracker.register { serverPings.incrementAndGet() }
        ClientTickEvents.END_CLIENT_TICK.register(::endTick)
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> reset() }
    }

    @JvmStatic
    fun reset() {
        if (correlation != null) emit(Kind.RESET, "", "", 0, null, "reset")
        correlation = null
        previous = null
        previousIdentities = null
        inventorySlots = LootshareInventorySlots()
        level = null
        warmup = 0
        updates.clear()
        slotPacketSequences.fill(0)
        sackItemIds.clear()
        observedNameKeys.clear()
        sackSummaries.clear()
        containerActivity = false
        previousScreen = false
    }

    private fun canObserve(client: Minecraft): Boolean {
        val config = ObbyConfig.get()
        if ((!config.lootshareEnabled && !config.lootshareDebug) || client.player == null || client.level == null ||
            (!DungeonLocationTracker.inSkyblock() && !config.lootshareDebug)
        ) return false
        val address = client.currentServer?.ip ?: return false
        if (address != checkedAddress) {
            val host = address.lowercase(Locale.ROOT).substringBefore(':')
            hypixelAddress = host == "hypixel.net" || host.endsWith(".hypixel.net")
            checkedAddress = address
        }
        return hypixelAddress
    }

    private fun prepare(client: Minecraft): Boolean {
        if (!canObserve(client)) return false
        val config = ObbyConfig.get()
        if (level !== client.level || correlation == null) {
            reset()
            level = client.level
            val mode = if (config.lootshareExperimental && config.lootshareBalanced) LootshareCorrelation.Mode.BALANCED
                else LootshareCorrelation.Mode.CONSERVATIVE
            correlation = LootshareCorrelation(config.lootshareWindow, mode, LootshareCorrelation.Scope.INVENTORY_ONLY)
            emit(Kind.RESET, "", "", 0, null, "new inventory baseline")
        }
        return true
    }

    @JvmStatic
    fun inventoryDebugActive(client: Minecraft): Boolean = ObbyConfig.get().lootshareDebug && canObserve(client)

    @JvmStatic
    fun clientTick(): Long = tick

    @JvmStatic
    fun currentSequence(): Long = sequence

    @JvmStatic
    fun menuSubstitution(slot: Int, before: String, after: String): Boolean {
        val wasMenu = before == LootshareInventorySlots.MENU_ITEM_ID
        val isMenu = after == LootshareInventorySlots.MENU_ITEM_ID
        return slot < Inventory.getSelectionSize() && (wasMenu != isMenu || !isMenu && !inventorySlots.eligible(slot, after))
    }

    @JvmStatic
    fun menuSlot(containerId: Int, slotIndex: Int) {
        val client = Minecraft.getInstance()
        if (!prepare(client)) return
        val player = checkNotNull(client.player)
        val menu = if (containerId == 0) player.inventoryMenu else player.containerMenu
        if (menu.containerId != containerId || slotIndex !in menu.slots.indices) return
        val slot = menu.getSlot(slotIndex)
        if (slot.container === player.inventory && isMainSlot(slot.containerSlot)) {
            recordPacket(Update.CONTAINER_SLOT, containerId, slot.containerSlot)
        }
    }

    @JvmStatic
    fun fullInventory(containerId: Int, size: Int) {
        val client = Minecraft.getInstance()
        if (!prepare(client)) return
        val player = checkNotNull(client.player)
        val menu = if (containerId == 0) player.inventoryMenu else player.containerMenu
        if (menu.containerId == containerId) {
            recordPacket(if (size == menu.slots.size) Update.CONTAINER_CONTENT else Update.PARTIAL_CONTENT, containerId, -1)
        }
    }

    @JvmStatic
    fun playerSlot(slot: Int) {
        if (isMainSlot(slot)) packet(Update.PLAYER_INVENTORY, 0, slot)
    }

    private fun isMainSlot(slot: Int) = slot in 0 until Inventory.INVENTORY_SIZE

    @JvmStatic
    fun packet(update: Update, containerId: Int) = packet(update, containerId, -1)

    private fun packet(update: Update, containerId: Int, slot: Int) {
        val client = Minecraft.getInstance()
        if (!prepare(client)) return
        if (update == Update.CURSOR) {
            val player = checkNotNull(client.player)
            val inMenu = player.containerMenu !== player.inventoryMenu || client.gui.screen() is AbstractContainerScreen<*>
            // Cursor resyncs have no inventory effect outside an inventory menu.
            if (!inMenu && !previousScreen && Update.CONTAINER_OPENED !in updates) return
        } else if (containerId != 0 && (update == Update.CONTAINER_SLOT || update == Update.CONTAINER_CONTENT) &&
            containerId != checkNotNull(client.player).containerMenu.containerId
        ) return
        recordPacket(update, containerId, slot)
    }

    private fun recordPacket(update: Update, containerId: Int, slot: Int) {
        if (update == Update.CONTAINER_CONTENT) {
            val packetSequence = ++sequence
            for (index in slotPacketSequences.indices) {
                if (slotPacketSequences[index] == 0L) slotPacketSequences[index] = packetSequence
            }
        } else if (slot >= 0) {
            val packetSequence = ++sequence
            if (slotPacketSequences[slot] == 0L) slotPacketSequences[slot] = packetSequence
        }
        updates.add(update)
        containerActivity = containerActivity || containerId != 0 || update == Update.CURSOR ||
            update == Update.CONTAINER_CLOSED || update == Update.CONTAINER_OPENED
    }

    @JvmStatic
    fun pickup(playerId: Int) {
        val client = Minecraft.getInstance()
        if (client.player?.id == playerId && prepare(client)) {
            emit(Kind.BLOCK, "", "", 0, null, "local ground pickup")
        }
    }

    @JvmStatic
    fun serverSystemChat(message: Component) {
        if (!prepare(Minecraft.getInstance())) return
        val text = LootshareNotices.plainText(message.string)
        val lootshare = text.startsWith("LOOT SHARE")
        val parsed = if (lootshare) LootshareNotices.lootshareNotice(text) else null
        val notice = parsed?.reward
        // Announcements do not depend on an inventory baseline.
        if (notice != null && notice.name.isNotEmpty() && DungeonLocationTracker.inSkyblock()) {
            LootshareTracker.recordAnnouncement(notice, System.currentTimeMillis())
        }
        if (warmup < 40) return
        when {
            text == "SLAYER QUEST COMPLETE!" -> emit(Kind.BLOCK, "", "", 0, null, "local Slayer quest completed")
            purchase.matches(text) -> emit(Kind.BLOCK, "", "", 0, null, "purchase or trade notice")
            lootshare -> {
                if (parsed != null) {
                    val reward = parsed.reward
                    val id = if (reward.name.isEmpty()) "" else SkyblockItemResolver.resolve(reward.name).id
                    emit(Kind.LOOTSHARE, id, reward.name, reward.quantity, null,
                        if (parsed.critterCapture) "critter capture" else "system chat", parsed.assistedPlayer)
                } else {
                    emit(Kind.BLOCK, "", "", 0, null, "unsupported Lootshare notice format")
                }
            }
            "RARE DROP!" in text -> LootshareNotices.rare(text)?.let { rare ->
                emit(Kind.RARE_DROP, SkyblockItemResolver.resolve(rare.name, sackItemIds).id,
                    rare.name, rare.quantity, null, "system chat")
            }
            ObbyConfig.get().lootshareDebug && ObbyConfig.get().lootshareSacks &&
                text.startsWith("[Sacks]") && ('+' in text || '-' in text) -> sackSummary(message, text)
        }
    }

    private fun sackSummary(message: Component, text: String) {
        if (sackSummaries.size >= 16) return
        val tooltips = LinkedHashSet<String>()
        collectSackTooltips(message, tooltips, 0)
        if (!sackSummaries.add(text + tooltips)) return
        val summary = LootshareSackSummary.parse(text, tooltips)
        val batch = ++sackBatchId
        ObbyAddons.LOGGER.info("[Lootshare sack] tick={} batch={} headline={} complete={} issues={} additions={} withdrawals={}",
            tick, batch, text, summary.complete(), summary.issues, summary.additions, summary.withdrawals)
        for (item in summary.withdrawals) {
            emit(Kind.BLOCK, "", item.name, -item.quantity, null, "sack withdrawal")
            ObbyAddons.LOGGER.info("[Lootshare sack] batch={} withdrawalSeq={} name={} quantity={}",
                batch, sequence, item.name, -item.quantity)
        }
        if ('+' in text && (!summary.complete() || summary.additions.isEmpty())) {
            emit(Kind.BLOCK, "", "", 0, null, "incomplete sack summary")
        }
        val detail = when {
            summary.isolatedAddition() -> "isolated"
            summary.complete() -> "complete mixed"
            else -> "mixed"
        }
        val sources = EnumMap<SkyblockItemResolver.Source, Int>(SkyblockItemResolver.Source::class.java)
        for (item in summary.additions) {
            val resolution = SkyblockItemResolver.resolve(item.name, sackItemIds)
            emit(Kind.SACK, resolution.id, item.name, item.quantity, null, detail)
            sources.merge(resolution.source, 1, Int::plus)
            ObbyAddons.LOGGER.info("[Lootshare sack] batch={} rewardSeq={} name={} normalized={} itemId={} quantity={} resolution={} candidates={}",
                batch, sequence, resolution.original, resolution.normalized, resolution.id, item.quantity,
                resolution.source, resolution.candidates)
        }
        ObbyAddons.LOGGER.info("[Lootshare sack] batch={} itemResolution={}", batch, sources)
    }

    private fun collectSackTooltips(part: Component, tooltips: MutableSet<String>, depth: Int) {
        if (depth > 8 || tooltips.size >= 8) return
        val hover = part.style.hoverEvent
        if (hover is HoverEvent.ShowText) {
            val tooltip = hover.value().string.lineSequence().take(35)
                .joinToString("\n", transform = LootshareNotices::plainText).trim(Character::isWhitespace)
            if (tooltip.startsWith("Added") || tooltip.startsWith("Removed")) tooltips.add(tooltip)
        }
        for (child in part.siblings) collectSackTooltips(child, tooltips, depth + 1)
    }

    private fun endTick(client: Minecraft) {
        LootshareInventoryDiagnostics.flushExcluded()
        if (!prepare(client)) {
            if (level != null) reset()
            return
        }
        val player = checkNotNull(client.player)
        val screen = player.containerMenu !== player.inventoryMenu || client.gui.screen() is AbstractContainerScreen<*>
        val blocked = screen || previousScreen || containerActivity || Update.PARTIAL_CONTENT in updates
        if (blocked) {
            val cause = when {
                Update.PARTIAL_CONTENT in updates -> "incomplete inventory sync"
                containerActivity -> "container packet $updates"
                else -> "inventory menu open or closing"
            }
            emit(Kind.BLOCK, "", "", 0, null, cause)
        }
        if (previous == null || screen != previousScreen || updates.isNotEmpty()) {
            val exclusion = when {
                blocked -> "container activity or incomplete sync"
                previous == null || warmup < 40 -> "initial inventory baseline"
                else -> ""
            }
            snapshot(player.inventory, exclusion)
        }
        sackSummaries.clear()
        previousScreen = screen
        warmup = minOf(40, warmup + 1)
        if (updates.isNotEmpty()) {
            updates.clear()
            slotPacketSequences.fill(0)
            containerActivity = false
        }

        val engine = checkNotNull(correlation)
        val decisions = engine.advance(tick)
        lastAdvancedTick = tick
        if (decisions.isNotEmpty()) logAdvance()
        for (decision in decisions) {
            val reward = decision.reward!!
            if (ObbyConfig.get().lootshareDebug) {
                ObbyAddons.LOGGER.info("[Lootshare debug] seq={} item={} x{} {} evidence={} tickOffsets={} reason={}",
                    reward.sequence, reward.name, reward.quantity, decision.confidence,
                    decision.evidence, decision.tickOffsets, decision.reason)
                val context = engine.mobContext(reward)
                if (context.isNotEmpty()) {
                    ObbyAddons.LOGGER.info("[Lootshare mob] rewardSeq={} itemId={} contexts={}",
                        reward.sequence, reward.itemId, context)
                }
            }
        }
        if (decisions.isNotEmpty() && DungeonLocationTracker.inSkyblock()) LootshareTracker.record(decisions)
        tick++
    }

    private fun snapshot(inventory: Inventory, exclusion: String) {
        val eligible = exclusion.isEmpty()
        val debug = ObbyConfig.get().lootshareDebug
        val old = previous
        val oldIdentities = previousIdentities
        val compare = old != null && (eligible || debug)
        val counts = if (compare) HashMap<String, Int>() else null
        val representatives = if (compare && eligible) HashMap<String, Int>() else null
        val gainPackets = if (compare && eligible) HashMap<String, Long>() else null
        val current = Array(Inventory.INVENTORY_SIZE, inventory::getItem)
        val identities = Array(current.size) { slot ->
            val previousStack = old?.get(slot)
            val stack = current[slot]
            val sameComponents = previousStack != null && ItemStack.isSameItemSameComponents(previousStack, stack)
            current[slot] = if (sameComponents && previousStack.count == stack.count) previousStack else stack.copy()
            if (sameComponents) checkNotNull(oldIdentities)[slot] else LootshareItemIdentity.from(stack)
        }
        for (slot in 0 until Inventory.getSelectionSize()) {
            inventorySlots.observe(slot, identities[slot].baseId)
        }
        for (slot in current.indices) {
            val stack = current[slot]
            val previousStack = old?.get(slot)
            val identity = identities[slot]
            val id = identity.baseId
            val key = identity.key
            if (id.isNotEmpty() && inventorySlots.eligible(slot, id)) {
                if (gainPackets != null && slotPacketSequences[slot] > 0 && stack !== previousStack) {
                    val prior = checkNotNull(previousStack)
                    if (key != checkNotNull(oldIdentities)[slot].key || stack.count > prior.count) {
                        gainPackets.merge(key, slotPacketSequences[slot], ::minOf)
                    }
                }
                counts?.merge(key, stack.count, Int::plus)
                representatives?.putIfAbsent(key, slot)
                observeItemName(stack.hoverName.string, id)
            }
        }
        if (old != null && oldIdentities != null && counts != null) {
            val before = HashMap<String, Int>()
            for (slot in old.indices) {
                val identity = oldIdentities[slot]
                if (identity.baseId.isNotEmpty() && inventorySlots.eligible(slot, identity.baseId)) {
                    before.merge(identity.key, old[slot].count, Int::plus)
                }
            }
            val gains = InventoryDelta.additions(before, counts)
            if (debug && Update.CONTAINER_CONTENT in updates && gains.isNotEmpty()) {
                ObbyAddons.LOGGER.info("[Lootshare inventory] tick={} updates={} netGains={} baselineExclusion={}",
                    tick, updates, gains, exclusion)
            }
            if (representatives != null && gainPackets != null) {
                val losses = HashSet<String>()
                for (slot in old.indices) {
                    val identity = oldIdentities[slot]
                    if (!inventorySlots.eligible(slot, identity.baseId)) continue
                    val prior = before[identity.key] ?: continue
                    if (counts.getOrDefault(identity.key, 0) < prior && losses.add(identity.key)) {
                        emit(Kind.BLOCK, identity.baseId, old[slot].hoverName.string, 0, null, "inventory loss or rearrangement")
                    }
                }
                for ((key, quantity) in gains) {
                    val packetSequence = gainPackets[key]
                    if (packetSequence == null) {
                        if (debug) logExcludedGains(mapOf(key to quantity), "no matching player inventory slot packet")
                        continue
                    }
                    val slot = representatives.getValue(key)
                    val identity = identities[slot]
                    val name = current[slot].hoverName
                    emit(Kind.INVENTORY, SkyblockItemResolver.canonicalizeId(identity.baseId), name.string, quantity,
                        name.style.color?.value, "$updates, last packet sequence=$packetSequence", variant = identity.variant)
                }
            } else if (gains.isNotEmpty()) {
                logExcludedGains(gains, exclusion)
            }
        }
        previous = current
        previousIdentities = identities
    }

    private fun observeItemName(rawName: String, id: String) {
        val name = observedNameKeys[rawName] ?: LootshareCorrelation.itemName(rawName).also {
            if (observedNameKeys.size < OBSERVED_NAME_LIMIT) observedNameKeys[rawName] = it
        }
        if (sackItemIds.size < OBSERVED_NAME_LIMIT || name in sackItemIds) {
            sackItemIds.merge(name, id) { existing, incoming -> if (existing == incoming) existing else "" }
        }
    }

    private fun emit(kind: Kind, id: String, name: String, quantity: Int, color: Int?, detail: String, assistedPlayer: String? = null, variant: String? = null) {
        logAdvance()
        val event = Event(kind, tick, ++sequence, System.nanoTime(), serverPings.get(),
            System.currentTimeMillis(), id, name, quantity, color, detail, assistedPlayer, variant)
        checkNotNull(correlation).add(event)
        if (ObbyConfig.get().lootshareDebug) debug(event)
    }

    private fun logExcludedGains(gains: Map<String, Int>, reason: String) {
        ObbyAddons.LOGGER.info("[Lootshare inventory] tick={} excludedGains={} reason={}", tick, gains, reason)
    }

    private fun logAdvance() {
        // A single watermark advances the replay across idle ticks.
        if (ObbyConfig.get().lootshareDebug && lastAdvancedTick > lastLoggedAdvance) {
            lastLoggedAdvance = lastAdvancedTick
            debug(Event(Kind.TICK, lastAdvancedTick, ++sequence, System.nanoTime(), serverPings.get(),
                System.currentTimeMillis(), "", "", 0, null, ""))
        }
    }

    private fun debug(event: Event) {
        ObbyAddons.LOGGER.info("{}", LootshareReplay.encode(event))
    }
}
