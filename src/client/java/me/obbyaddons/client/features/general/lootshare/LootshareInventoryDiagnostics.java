package me.obbyaddons.client.features.general.lootshare;

import me.obbyaddons.ObbyAddons;
import me.obbyaddons.client.util.SkyblockItemUtils;
import me.obbyaddons.lootshare.LootshareInventorySlots;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.IntSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class LootshareInventoryDiagnostics {

    private record Stack(String id, int count) {
        @Override
        public String toString() {
            return id + "x" + count;
        }
    }

    private record SlotState(int packetSlot, int inventorySlot, boolean playerInventory, Stack before, Stack incoming) {
    }

    private record PacketState(String type, int container, List<SlotState> slots) {
    }

    private record Excluded(String type, int container, String reason) {
    }

    private static final Map<Excluded, IntSummaryStatistics> excluded = new LinkedHashMap<>();
    private static PacketState pending;

    static void flushExcluded() {
        if (!excluded.isEmpty()) {
            ObbyAddons.LOGGER.info("[Lootshare packet] tick={} excludedNonPlayerOrUnmapped={}",
                    LootshareDetection.clientTick(), excluded.entrySet().stream()
                            .map(entry -> entry.getKey() + " count=" + entry.getValue().getCount()
                                    + " slotRange=" + entry.getValue().getMin() + ".." + entry.getValue().getMax())
                            .toList());
            excluded.clear();
        }
    }

    private LootshareInventoryDiagnostics() {
    }

    public static void beforeMenuSlot(int container, int slot, ItemStack incoming) {
        if (LootshareDetection.inventoryDebugActive(Minecraft.getInstance())) {
            beforeMenu("ContainerSetSlot", container, slot, List.of(incoming));
        }
    }

    public static void beforeContent(int container, List<ItemStack> incoming) {
        if (LootshareDetection.inventoryDebugActive(Minecraft.getInstance())) {
            beforeMenu("ContainerSetContent", container, 0, incoming);
        }
    }

    private static void beforeMenu(String type, int container, int firstSlot, List<ItemStack> incoming) {
        pending = null;
        Minecraft client = Minecraft.getInstance();
        var player = client.player;
        Inventory inventory = player.getInventory();
        var menu = container == 0 ? player.inventoryMenu : player.containerMenu;
        boolean active = menu.containerId == container;
        List<SlotState> slots = new ArrayList<>();
        for (int i = 0; i < incoming.size(); i++) {
            int index = firstSlot + i;
            var slot = active && index >= 0 && index < menu.slots.size() ? menu.getSlot(index) : null;
            boolean playerSlot = slot != null && slot.container == inventory;
            slots.add(new SlotState(index, playerSlot ? slot.getContainerSlot() : -1, playerSlot,
                    slot == null ? null : stack(slot.getItem()), stack(incoming.get(i))));
        }
        pending = new PacketState(type, container, slots);
    }

    public static void beforePlayer(int index, ItemStack incoming) {
        pending = null;
        Minecraft client = Minecraft.getInstance();
        if (!LootshareDetection.inventoryDebugActive(client)) {
            return;
        }
        Inventory inventory = client.player.getInventory();
        boolean valid = index >= 0 && index < inventory.getContainerSize();
        pending = new PacketState("SetPlayerInventory", 0, List.of(new SlotState(index, index, valid,
                valid ? stack(inventory.getItem(index)) : null, stack(incoming))));
    }

    public static void afterPacket() {
        PacketState packet = pending;
        pending = null;
        if (packet == null) {
            return;
        }
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        Inventory inventory = player.getInventory();
        var menu = packet.container() == 0 ? player.inventoryMenu : player.containerMenu;
        List<String> changes = new ArrayList<>();
        Map<String, Integer> balance = new HashMap<>();
        for (SlotState slot : packet.slots()) {
            Stack after = slot.playerInventory() ? stack(inventory.getItem(slot.inventorySlot()))
                    : slot.before() == null || menu.containerId != packet.container() ? null
                    : stack(menu.getSlot(slot.packetSlot()).getItem());
            boolean substitution = slot.playerInventory() && LootshareDetection.menuSubstitution(
                    slot.inventorySlot(), slot.before().id(), after.id());
            boolean relevant = slot.playerInventory() && slot.inventorySlot() < Inventory.INVENTORY_SIZE && !substitution
                    && !LootshareInventorySlots.MENU_ITEM_ID.equals(slot.before().id())
                    && !LootshareInventorySlots.MENU_ITEM_ID.equals(after.id());
            if (relevant) {
                balance.merge(slot.before().id(), -slot.before().count(), Integer::sum);
                balance.merge(after.id(), after.count(), Integer::sum);
            }
            boolean appliedChange = !Objects.equals(slot.before(), after);
            boolean unmatchedPacket = slot.before() == null || !Objects.equals(slot.incoming(), after);
            if (appliedChange || packet.slots().size() == 1 && unmatchedPacket) {
                if (!slot.playerInventory()) {
                    var key = new Excluded(packet.type(), packet.container(),
                            slot.before() == null ? "inactive or unmapped" : "non-player slot");
                    if (excluded.size() >= 32 && !excluded.containsKey(key)) {
                        flushExcluded();
                    }
                    excluded.computeIfAbsent(key, unused -> new IntSummaryStatistics()).accept(slot.packetSlot());
                    continue;
                }
                changes.add("packetSlot=" + slot.packetSlot() + " inventorySlot=" + slot.inventorySlot()
                        + " playerInventory=" + slot.playerInventory() + " before=" + slot.before() + " after=" + after
                        + " incoming=" + slot.incoming() + " menuSubstitution=" + substitution
                        + (substitution ? " excluded=SkyBlock-Menu-substitution"
                        : !relevant ? " excluded=outside-main-inventory-or-menu-item" : ""));
            }
        }
        balance.remove("empty");
        balance.remove("no-skyblock-id");
        balance.values().removeIf(quantity -> quantity <= 0);
        if (!changes.isEmpty() || !balance.isEmpty()) {
            ObbyAddons.LOGGER.info("[Lootshare packet] tick={} seq={} type={} containerId={} slotCount={} changes={}{}",
                    LootshareDetection.clientTick(), LootshareDetection.currentSequence(), packet.type(), packet.container(), packet.slots().size(), changes,
                    packet.type().equals("ContainerSetContent") ? " netPlayerGains=" + balance : "");
        }
    }

    private static Stack stack(ItemStack stack) {
        String id = SkyblockItemUtils.getSkyblockId(stack);
        return new Stack(id.isEmpty() ? (stack.isEmpty() ? "empty" : "no-skyblock-id") : id, stack.getCount());
    }
}
