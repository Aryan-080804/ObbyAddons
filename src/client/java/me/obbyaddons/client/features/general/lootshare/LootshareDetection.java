package me.obbyaddons.client.features.general.lootshare;

import me.obbyaddons.ObbyAddons;
import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.util.ServerTickTracker;
import me.obbyaddons.client.util.SkyblockItemUtils;
import me.obbyaddons.lootshare.InventoryDelta;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

public final class LootshareDetection {

    public enum Update {
        PLAYER_INVENTORY, CONTAINER_SLOT, CONTAINER_CONTENT, CURSOR, CONTAINER_CLOSED, CONTAINER_OPENED
    }

    private static final Pattern GAME_NOTICE = Pattern.compile(
            "^(?:LOOT SHARE!? You received |\\[Sacks] [+-]|(?:CRAZY |VERY |INSANE )?RARE DROP! ).{1,220}$");
    private static final Pattern SACK_ENTRY = Pattern.compile("[+-][0-9,]+ [^:]{1,120} \\([^:]{1,80} Sack[^:]{0,40}\\)");
    private static final EnumSet<Update> updates = EnumSet.noneOf(Update.class);
    private static final AtomicLong serverPings = new AtomicLong();
    private static ItemStack[] previous;
    private static Object level;
    private static int warmup;
    private static boolean containerActivity;
    private static boolean quietBaseline;
    private static int logLines;

    private LootshareDetection() {
    }

    public static void init() {
        ServerTickTracker.register(serverPings::incrementAndGet);
        ClientTickEvents.END_CLIENT_TICK.register(LootshareDetection::endTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
    }

    public static void reset() {
        previous = null;
        level = null;
        warmup = 0;
        updates.clear();
        containerActivity = false;
        quietBaseline = false;
        logLines = 0;
    }

    private static boolean active(Minecraft client) {
        if (!ObbyConfig.get().lootshareDebug || client.player == null || client.level == null
                || client.getCurrentServer() == null) {
            return false;
        }
        String host = client.getCurrentServer().ip.toLowerCase(Locale.ROOT).split(":", 2)[0];
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
    }

    public static void packet(Update update, int containerId) {
        Minecraft client = Minecraft.getInstance();
        if (!active(client)) {
            return;
        }
        prepareWorld(client);
        if (updates.add(update)) {
            log(client, "packet " + update + " containerId=" + containerId);
        }
        containerActivity |= containerId > 0 || update == Update.CURSOR
                || update == Update.CONTAINER_CLOSED || update == Update.CONTAINER_OPENED;
    }

    public static void chat(Component message) {
        Minecraft client = Minecraft.getInstance();
        if (!active(client)) {
            return;
        }
        String text = message.getString().strip();
        if (GAME_NOTICE.matcher(text).matches()) {
            prepareWorld(client);
            log(client, "game notice: " + text + " | no inventory destination or source link verified");
            if (text.startsWith("[Sacks]")) {
                for (Component part : message.getSiblings()) {
                    if (part.getStyle().getHoverEvent() instanceof HoverEvent.ShowText hover) {
                        hover.value().getString().lines().map(String::strip)
                                .filter(line -> SACK_ENTRY.matcher(line).matches()).limit(8)
                                .forEach(line -> log(client, "sack summary: " + line));
                    }
                }
            }
        }
    }

    private static void prepareWorld(Minecraft client) {
        if (level != client.level) {
            reset();
            level = client.level;
            quietBaseline = true;
        }
    }

    private static void endTick(Minecraft client) {
        if (!active(client)) {
            if (level != null) {
                reset();
            }
            return;
        }
        prepareWorld(client);
        warmup = Math.min(40, warmup + 1);
        boolean dirty = !updates.isEmpty();
        if (!dirty && previous != null) {
            logLines = 0;
            return;
        }

        Inventory inventory = client.player.getInventory();
        ItemStack[] current = new ItemStack[Inventory.INVENTORY_SIZE];
        boolean changed = previous == null;
        for (int slot = 0; slot < current.length; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (previous != null && ItemStack.matches(previous[slot], stack)) {
                current[slot] = previous[slot];
            } else {
                current[slot] = stack.copy();
                changed = true;
                if (previous != null) {
                    log(client, "slot " + slot + ": " + describe(previous[slot]) + " -> " + describe(stack));
                }
            }
        }

        if (changed || dirty) {
            String decision;
            if (previous == null || quietBaseline || warmup < 40 || updates.contains(Update.CONTAINER_CONTENT)) {
                decision = "baseline or bulk sync";
            } else if (containerActivity || client.player.containerMenu != client.player.inventoryMenu || client.gui.screen() != null) {
                decision = "container or screen activity";
            } else {
                Map<String, Integer> additions = InventoryDelta.additions(totals(previous), totals(current));
                decision = additions.isEmpty() ? "no net SkyBlock item gain"
                        : "unattributed net gains " + additions;
            }
            log(client, "updates " + updates + " | ignored: " + decision);
        }

        previous = current;
        updates.clear();
        containerActivity = false;
        quietBaseline = false;
        logLines = 0;
    }

    private static Map<String, Integer> totals(ItemStack[] inventory) {
        Map<String, Integer> totals = new HashMap<>();
        for (ItemStack stack : inventory) {
            String id = SkyblockItemUtils.getSkyblockId(stack);
            if (!id.isEmpty()) {
                totals.merge(id, stack.getCount(), Integer::sum);
            }
        }
        return totals;
    }

    private static String describe(ItemStack stack) {
        if (stack.isEmpty()) {
            return "empty";
        }
        var data = stack.get(DataComponents.CUSTOM_DATA);
        // Keys expose potential provenance fields without dumping UUIDs or personal item data.
        var keys = data == null ? java.util.List.of() : data.copyTag().keySet().stream()
                .filter(key -> key.matches("[A-Za-z0-9_-]{1,48}")).sorted().limit(24).toList();
        return SkyblockItemUtils.getSkyblockId(stack) + " x" + stack.getCount() + " keys=" + keys;
    }

    private static void log(Minecraft client, String message) {
        if (logLines++ < 42) {
            ObbyAddons.LOGGER.info("[Lootshare debug] timeMs={} worldTick={} pingSequence={} {}",
                    System.currentTimeMillis(), client.level.getGameTime(), serverPings.get(), message);
        }
    }
}
