package me.obbyaddons.client.features.general.lootshare;

import me.obbyaddons.ObbyAddons;
import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.dungeon.shared.DungeonLocationTracker;
import me.obbyaddons.client.util.ServerTickTracker;
import me.obbyaddons.client.util.SkyblockItemUtils;
import me.obbyaddons.lootshare.InventoryDelta;
import me.obbyaddons.lootshare.LootshareCorrelation;
import me.obbyaddons.lootshare.LootshareInventorySlots;
import me.obbyaddons.lootshare.LootshareCorrelation.Event;
import me.obbyaddons.lootshare.LootshareCorrelation.Kind;
import me.obbyaddons.lootshare.LootshareNotices;
import me.obbyaddons.lootshare.LootshareNotices.Item;
import me.obbyaddons.lootshare.LootshareReplay;
import me.obbyaddons.items.SkyblockItemResolver;
import me.obbyaddons.lootshare.LootshareSackSummary;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

public final class LootshareDetection {

    public enum Update {
        PLAYER_INVENTORY, CONTAINER_SLOT, CONTAINER_CONTENT, PARTIAL_CONTENT, CURSOR, CONTAINER_CLOSED, CONTAINER_OPENED
    }

    private static final Pattern PURCHASE = Pattern.compile(
            "(?:\\[Bazaar] (?:Bought|Claimed|Purchased) .+|You (?:purchased|bought|claimed) .+|Trade completed.*)");
    private static final EnumSet<Update> updates = EnumSet.noneOf(Update.class);
    private static final AtomicLong serverPings = new AtomicLong();
    private static final Map<String, String> sackItemIds = new HashMap<>();
    private static ItemStack[] previous;
    private static LootshareInventorySlots inventorySlots = new LootshareInventorySlots();
    private static ClientLevel level;
    private static LootshareCorrelation correlation;
    private static int warmup;
    private static boolean containerActivity;
    private static final Set<String> sackSummaries = new HashSet<>();
    private static boolean previousScreen;
    private static long tick;
    private static long sequence;
    private static final long[] slotPacketSequences = new long[Inventory.INVENTORY_SIZE];
    private static long lastAdvancedTick = -1;
    private static long lastLoggedAdvance = -1;
    private static long sackBatchId;

    private LootshareDetection() {
    }

    public static void init() {
        ServerTickTracker.register(serverPings::incrementAndGet);
        ClientTickEvents.END_CLIENT_TICK.register(LootshareDetection::endTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
    }

    public static void reset() {
        if (correlation != null) {
            emit(Kind.RESET, "", "", 0, null, "reset");
        }
        correlation = null;
        previous = null;
        inventorySlots = new LootshareInventorySlots();
        level = null;
        warmup = 0;
        updates.clear();
        Arrays.fill(slotPacketSequences, 0);
        sackItemIds.clear();
        sackSummaries.clear();
        containerActivity = false;
        previousScreen = false;
    }

    private static boolean canObserve(Minecraft client) {
        ObbyConfig config = ObbyConfig.get();
        if ((!config.lootshareEnabled && !config.lootshareDebug) || client.player == null || client.level == null
                || (!DungeonLocationTracker.inSkyblock() && !config.lootshareDebug)
                || client.getCurrentServer() == null) {
            return false;
        }
        String host = client.getCurrentServer().ip.toLowerCase(Locale.ROOT);
        int port = host.indexOf(':');
        if (port >= 0) {
            host = host.substring(0, port);
        }
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
    }

    private static boolean prepare(Minecraft client) {
        if (!canObserve(client)) {
            return false;
        }
        ObbyConfig config = ObbyConfig.get();
        if (level != client.level || correlation == null) {
            reset();
            level = client.level;
            correlation = new LootshareCorrelation(config.lootshareWindow,
                    config.lootshareExperimental && config.lootshareBalanced
                            ? LootshareCorrelation.Mode.BALANCED : LootshareCorrelation.Mode.CONSERVATIVE,
                    LootshareCorrelation.Scope.INVENTORY_ONLY);
            emit(Kind.RESET, "", "", 0, null, "new inventory baseline");
        }
        return true;
    }

    static boolean inventoryDebugActive(Minecraft client) {
        return ObbyConfig.get().lootshareDebug && canObserve(client);
    }

    static long clientTick() {
        return tick;
    }

    static long currentSequence() {
        return sequence;
    }

    static boolean menuSubstitution(int slot, String before, String after) {
        boolean wasMenu = LootshareInventorySlots.MENU_ITEM_ID.equals(before);
        boolean isMenu = LootshareInventorySlots.MENU_ITEM_ID.equals(after);
        return slot < Inventory.getSelectionSize() && (wasMenu != isMenu
                || !isMenu && !inventorySlots.eligible(slot, after));
    }

    public static void menuSlot(int containerId, int slotIndex) {
        Minecraft client = Minecraft.getInstance();
        if (!prepare(client)) {
            return;
        }
        var player = client.player;
        var menu = containerId == 0 ? player.inventoryMenu : player.containerMenu;
        if (menu.containerId != containerId || slotIndex < 0 || slotIndex >= menu.slots.size()) {
            return;
        }
        var slot = menu.getSlot(slotIndex);
        if (slot.container == player.getInventory() && isMainSlot(slot.getContainerSlot())) {
            packet(Update.CONTAINER_SLOT, containerId, slot.getContainerSlot());
        }
    }

    public static void fullInventory(int containerId, int size) {
        Minecraft client = Minecraft.getInstance();
        if (!prepare(client)) {
            return;
        }
        var player = client.player;
        var menu = containerId == 0 ? player.inventoryMenu : player.containerMenu;
        if (menu.containerId == containerId) {
            packet(size == menu.slots.size() ? Update.CONTAINER_CONTENT : Update.PARTIAL_CONTENT, containerId);
        }
    }

    public static void playerSlot(int slot) {
        if (isMainSlot(slot)) {
            packet(Update.PLAYER_INVENTORY, 0, slot);
        }
    }

    private static boolean isMainSlot(int slot) {
        return slot >= 0 && slot < Inventory.INVENTORY_SIZE;
    }

    public static void packet(Update update, int containerId) {
        packet(update, containerId, -1);
    }

    private static void packet(Update update, int containerId, int slot) {
        Minecraft client = Minecraft.getInstance();
        if (!prepare(client)) {
            return;
        }
        boolean menuPacket = update == Update.CONTAINER_SLOT || update == Update.CONTAINER_CONTENT;
        if (menuPacket && containerId != 0 && containerId != client.player.containerMenu.containerId) {
            return;
        }
        boolean inMenu = client.player.containerMenu != client.player.inventoryMenu
                || client.gui.screen() instanceof AbstractContainerScreen<?>;
        // Cursor resyncs have no inventory effect unless an actual inventory menu is in use.
        if (update == Update.CURSOR && !inMenu && !previousScreen && !updates.contains(Update.CONTAINER_OPENED)) {
            return;
        }
        if (update == Update.CONTAINER_CONTENT) {
            long packetSequence = ++sequence;
            for (int i = 0; i < slotPacketSequences.length; i++) {
                if (slotPacketSequences[i] == 0) {
                    slotPacketSequences[i] = packetSequence;
                }
            }
        } else if (slot >= 0) {
            long packetSequence = ++sequence;
            if (slotPacketSequences[slot] == 0) {
                slotPacketSequences[slot] = packetSequence;
            }
        }
        updates.add(update);
        containerActivity |= containerId != 0 || update == Update.CURSOR
                || update == Update.CONTAINER_CLOSED || update == Update.CONTAINER_OPENED;
    }

    public static void pickup(int playerId) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.player.getId() == playerId && prepare(client)) {
            emit(Kind.BLOCK, "", "", 0, null, "local ground pickup");
        }
    }

    public static void serverSystemChat(Component message) {
        Minecraft client = Minecraft.getInstance();
        if (!prepare(client)) {
            return;
        }
        String text = LootshareNotices.plainText(message.getString());
        var parsedNotice = text.startsWith("LOOT SHARE") ? LootshareNotices.lootshareNotice(text) : null;
        Item notice = parsedNotice == null ? null : parsedNotice.reward();
        if (notice != null && !notice.name().isEmpty() && DungeonLocationTracker.inSkyblock()) {
            LootshareTracker.recordAnnouncement(notice, System.currentTimeMillis());
        }
        // Announcements have their own totals and do not depend on an inventory baseline.
        if (warmup < 40) {
            return;
        }
        if (text.equals("SLAYER QUEST COMPLETE!") || PURCHASE.matcher(text).matches()) {
            emit(Kind.BLOCK, "", "", 0, null,
                    text.equals("SLAYER QUEST COMPLETE!") ? "local Slayer quest completed" : "purchase or trade notice");
        } else if (text.startsWith("LOOT SHARE")) {
            if (notice != null) {
                emit(Kind.LOOTSHARE, notice.name().isEmpty() ? "" : SkyblockItemResolver.resolve(notice.name()).id(), notice.name(), notice.quantity(), null,
                        parsedNotice.critterCapture() ? "critter capture" : "system chat", parsedNotice.assistedPlayer());
            } else {
                emit(Kind.BLOCK, "", "", 0, null, "unsupported Lootshare notice format");
            }
        } else if (text.contains("RARE DROP!")) {
            Item rare = LootshareNotices.rare(text);
            if (rare != null) {
                emit(Kind.RARE_DROP, SkyblockItemResolver.resolve(rare.name(), sackItemIds).id(), rare.name(), rare.quantity(), null, "system chat");
            }
        } else if (ObbyConfig.get().lootshareDebug && ObbyConfig.get().lootshareSacks
                && text.startsWith("[Sacks]") && (text.contains("+") || text.contains("-"))) {
            sackSummary(message, text);
        }
    }

    private static void sackSummary(Component message, String text) {
        Set<String> tooltips = new LinkedHashSet<>();
        collectSackTooltips(message, tooltips, 0);
        if (sackSummaries.size() >= 16 || !sackSummaries.add(text + tooltips)) {
            return;
        }
        var summary = LootshareSackSummary.parse(text, tooltips);
        long batch = ++sackBatchId;
        if (ObbyConfig.get().lootshareDebug) {
            ObbyAddons.LOGGER.info("[Lootshare sack] tick={} batch={} headline={} complete={} issues={} additions={} withdrawals={}",
                    tick, batch, text, summary.complete(), summary.issues(), summary.additions(), summary.withdrawals());
        }
        for (Item item : summary.withdrawals()) {
            emit(Kind.BLOCK, "", item.name(), -item.quantity(), null, "sack withdrawal");
            if (ObbyConfig.get().lootshareDebug) {
                ObbyAddons.LOGGER.info("[Lootshare sack] batch={} withdrawalSeq={} name={} quantity={}",
                        batch, sequence, item.name(), -item.quantity());
            }
        }
        if (text.contains("+") && (!summary.complete() || summary.additions().isEmpty())) {
            emit(Kind.BLOCK, "", "", 0, null, "incomplete sack summary");
        }
        boolean debug = ObbyConfig.get().lootshareDebug;
        var sources = debug ? new java.util.EnumMap<SkyblockItemResolver.Source, Integer>(SkyblockItemResolver.Source.class) : null;
        for (Item item : summary.additions()) {
            var resolution = SkyblockItemResolver.resolve(item.name(), sackItemIds);
            String id = resolution.id();
            emit(Kind.SACK, id, item.name(), item.quantity(), null,
                    summary.isolatedAddition() ? "isolated" : summary.complete() ? "complete mixed" : "mixed");
            if (debug) {
                sources.merge(resolution.source(), 1, Integer::sum);
                ObbyAddons.LOGGER.info("[Lootshare sack] batch={} rewardSeq={} name={} normalized={} itemId={} quantity={} resolution={} candidates={}",
                        batch, sequence, resolution.original(), resolution.normalized(), id, item.quantity(),
                        resolution.source(), resolution.candidates());
            }
        }
        if (debug) {
            ObbyAddons.LOGGER.info("[Lootshare sack] batch={} itemResolution={}", batch, sources);
        }
    }

    private static void collectSackTooltips(Component part, Set<String> tooltips, int depth) {
        if (depth > 8 || tooltips.size() >= 8) {
            return;
        }
        if (part.getStyle().getHoverEvent() instanceof HoverEvent.ShowText hover) {
            String tooltip = hover.value().getString().lines().limit(35)
                    .map(LootshareNotices::plainText).collect(java.util.stream.Collectors.joining("\n")).strip();
            if (tooltip.startsWith("Added") || tooltip.startsWith("Removed")) {
                tooltips.add(tooltip);
            }
        }
        for (Component child : part.getSiblings()) {
            collectSackTooltips(child, tooltips, depth + 1);
        }
    }

    private static void endTick(Minecraft client) {
        LootshareInventoryDiagnostics.flushExcluded();
        if (!prepare(client)) {
            if (level != null) {
                reset();
            }
            return;
        }

        boolean screen = client.player.containerMenu != client.player.inventoryMenu || client.gui.screen() instanceof AbstractContainerScreen<?>;
        boolean blocked = screen || previousScreen || containerActivity || updates.contains(Update.PARTIAL_CONTENT);
        if (blocked) {
            String cause = updates.contains(Update.PARTIAL_CONTENT) ? "incomplete inventory sync"
                    : containerActivity ? "container packet " + updates : "inventory menu open or closing";
            emit(Kind.BLOCK, "", "", 0, null, cause);
        }

        if (previous == null || screen != previousScreen || !updates.isEmpty()) {
            String exclusion = blocked ? "container activity or incomplete sync"
                    : previous == null || warmup < 40 ? "initial inventory baseline" : "";
            snapshot(client, exclusion);
        }
        sackSummaries.clear();
        previousScreen = screen;
        warmup = Math.min(40, warmup + 1);
        updates.clear();
        Arrays.fill(slotPacketSequences, 0);
        containerActivity = false;

        var decisions = correlation.advance(tick);
        lastAdvancedTick = tick;
        if (!decisions.isEmpty()) {
            logAdvance();
        }
        for (var decision : decisions) {
            Event reward = decision.reward();
            if (ObbyConfig.get().lootshareDebug) {
                ObbyAddons.LOGGER.info("[Lootshare debug] seq={} item={} x{} {} evidence={} tickOffsets={} reason={}",
                        reward.sequence(), reward.name(), reward.quantity(), decision.confidence(),
                        decision.evidence(), decision.tickOffsets(), decision.reason());
                var context = correlation.mobContext(reward);
                if (!context.isEmpty()) {
                    ObbyAddons.LOGGER.info("[Lootshare mob] rewardSeq={} itemId={} contexts={}",
                            reward.sequence(), reward.itemId(), context);
                }
            }
        }
        if (DungeonLocationTracker.inSkyblock()) {
            LootshareTracker.record(decisions);
        }
        tick++;
    }

    private static void snapshot(Minecraft client, String exclusion) {
        boolean eligible = exclusion.isEmpty();
        boolean debug = ObbyConfig.get().lootshareDebug;
        Inventory inventory = client.player.getInventory();
        ItemStack[] current = new ItemStack[Inventory.INVENTORY_SIZE];
        Map<String, ItemStack> representatives = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Long> gainPackets = new HashMap<>();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            inventorySlots.observe(slot, SkyblockItemUtils.getSkyblockId(inventory.getItem(slot)));
        }
        for (int slot = 0; slot < current.length; slot++) {
            ItemStack stack = inventory.getItem(slot);
            current[slot] = previous != null && ItemStack.matches(previous[slot], stack)
                    ? previous[slot] : stack.copy();
            String id = SkyblockItemUtils.getSkyblockId(stack);
            if (!id.isEmpty() && inventorySlots.eligible(slot, id)) {
                if (eligible && slotPacketSequences[slot] > 0 && current[slot] != previous[slot]) {
                    ItemStack old = previous[slot];
                    boolean grew = !id.equals(SkyblockItemUtils.getSkyblockId(old)) || stack.getCount() > old.getCount();
                    if (grew) {
                        gainPackets.merge(id, slotPacketSequences[slot], Math::min);
                    }
                }
                counts.merge(id, stack.getCount(), Integer::sum);
                representatives.putIfAbsent(id, stack);
                String name = LootshareCorrelation.itemName(stack.getHoverName().getString());
                if (sackItemIds.size() < 256 || sackItemIds.containsKey(name)) {
                    sackItemIds.merge(name, id, (old, next) -> old.equals(next) ? old : "");
                }
            }
        }
        if (previous != null && (eligible || debug)) {
            Map<String, Integer> before = new HashMap<>();
            for (int slot = 0; slot < previous.length; slot++) {
                ItemStack stack = previous[slot];
                String id = SkyblockItemUtils.getSkyblockId(stack);
                if (!id.isEmpty() && inventorySlots.eligible(slot, id)) {
                    before.merge(id, stack.getCount(), Integer::sum);
                }
            }
            Map<String, Integer> gains = InventoryDelta.additions(before, counts);
            if (debug && updates.contains(Update.CONTAINER_CONTENT) && !gains.isEmpty()) {
                ObbyAddons.LOGGER.info("[Lootshare inventory] tick={} updates={} netGains={} baselineExclusion={}",
                        tick, updates, gains, exclusion);
            }
            if (!eligible) {
                if (!gains.isEmpty()) {
                    logExcludedGains(gains, exclusion);
                }
                previous = current;
                return;
            }
            var losses = new java.util.HashSet<String>();
            for (int slot = 0; slot < previous.length; slot++) {
                ItemStack stack = previous[slot];
                String id = SkyblockItemUtils.getSkyblockId(stack);
                if (!inventorySlots.eligible(slot, id)) {
                    continue;
                }
                Integer prior = before.get(id);
                if (prior != null && counts.getOrDefault(id, 0) < prior && losses.add(id)) {
                    emit(Kind.BLOCK, id, stack.getHoverName().getString(), 0, null, "inventory loss or rearrangement");
                }
            }
            for (var entry : gains.entrySet()) {
                Long packetSequence = gainPackets.get(entry.getKey());
                if (packetSequence == null) {
                    if (debug) {
                        logExcludedGains(Map.of(entry.getKey(), entry.getValue()), "no matching player inventory slot packet");
                    }
                    continue;
                }
                var name = representatives.get(entry.getKey()).getHoverName();
                var color = name.getStyle().getColor();
                emit(Kind.INVENTORY, SkyblockItemResolver.canonicalizeId(entry.getKey()), name.getString(), entry.getValue(),
                        color == null ? null : color.getValue(), updates + ", last packet sequence=" + packetSequence);
            }
        }
        previous = current;
    }

    private static void emit(Kind kind, String id, String name, int quantity, Integer color, String detail) {
        emit(kind, id, name, quantity, color, detail, null);
    }

    private static void emit(Kind kind, String id, String name, int quantity, Integer color, String detail, String assistedPlayer) {
        logAdvance();
        Event event = new Event(kind, tick, ++sequence, System.nanoTime(), serverPings.get(),
                System.currentTimeMillis(), id, name, quantity, color, detail, assistedPlayer);
        correlation.add(event);
        if (ObbyConfig.get().lootshareDebug) {
            debug(event);
        }
    }

    private static void logExcludedGains(Map<String, Integer> gains, String reason) {
        ObbyAddons.LOGGER.info("[Lootshare inventory] tick={} excludedGains={} reason={}", tick, gains, reason);
    }

    private static void logAdvance() {
        // Log only when a decision is ready or before the next input. Replaying one
        // watermark over an idle gap advances the same engine without printing every tick.
        if (ObbyConfig.get().lootshareDebug && lastAdvancedTick > lastLoggedAdvance) {
            lastLoggedAdvance = lastAdvancedTick;
            debug(new Event(Kind.TICK, lastAdvancedTick, ++sequence, System.nanoTime(), serverPings.get(),
                    System.currentTimeMillis(), "", "", 0, null, ""));
        }
    }

    private static void debug(Event event) {
        ObbyAddons.LOGGER.info("{}", LootshareReplay.encode(event));
    }
}
