package me.obbyaddons.client.features.dungeon.shared;

import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import net.hypixel.data.type.ServerType;
import net.hypixel.modapi.HypixelModAPI;
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DungeonStateTest {
    @Test
    @SuppressWarnings("unchecked")
    void dispatchesLocationPacketsWithExistingMissingMapAndServerRules() throws Exception {
        var api = HypixelModAPI.getInstance();
        var handlersField = api.getClass().getDeclaredField("handlers");
        var eventsField = api.getClass().getDeclaredField("subscribedEvents");
        handlersField.setAccessible(true);
        eventsField.setAccessible(true);
        var handlers = (Map<String, Collection<?>>) handlersField.get(api);
        var events = (Set<String>) eventsField.get(api);
        var id = api.getRegistry().getIdentifier(ClientboundLocationPacket.class);
        var original = handlers.remove(id);
        boolean added = events.add(id); // Avoid network subscription in the headless test.
        try {
            setFlag(DungeonLocationTracker.class, "inSkyblock", false);
            setFlag(DungeonLocationTracker.class, "inDungeon", false);
            DungeonLocationTracker.init();
            api.handle(location("SkyBlock", "dUnGeOn"));
            assertTrue(DungeonLocationTracker.inDungeon());
            api.handle(location("Lobby", null));
            assertTrue(DungeonLocationTracker.inDungeon());
            api.handle(location(null, "Hub"));
            assertTrue(DungeonLocationTracker.inSkyblock());
            assertFalse(DungeonLocationTracker.inDungeon());
            api.handle(location(null, "Dungeon"));
            assertTrue(DungeonLocationTracker.inDungeon());
            api.handle(location("skyblock", "Dungeon"));
            assertFalse(DungeonLocationTracker.inSkyblock());
            assertFalse(DungeonLocationTracker.inDungeon());
        } finally {
            handlers.remove(id);
            if (original != null) handlers.put(id, original);
            if (added) events.remove(id);
            setFlag(DungeonLocationTracker.class, "inSkyblock", false);
            setFlag(DungeonLocationTracker.class, "inDungeon", false);
        }
    }

    @Test
    void distinguishesWatcherDialogueAndResetsOnDungeonEntryBeforeBossPrefix() throws Exception {
        var message = DungeonBossTracker.class.getDeclaredMethod("onMessage", Component.class);
        message.setAccessible(true);
        var receiver = Modifier.isStatic(message.getModifiers()) ? null : DungeonBossTracker.class.getField("INSTANCE").get(null);
        try {
            setFlag(DungeonBossTracker.class, "inBoss", false);
            setFlag(DungeonLocationTracker.class, "inSkyblock", true);
            setFlag(DungeonLocationTracker.class, "inDungeon", false);
            message.invoke(receiver, Component.literal("[BOSS] Storm: Started"));
            assertFalse(DungeonBossTracker.inBoss());
            setFlag(DungeonLocationTracker.class, "inDungeon", true);
            message.invoke(receiver, Component.literal("[BOSS] The Watcher: Welcome"));
            assertFalse(DungeonBossTracker.inBoss());
            message.invoke(receiver, Component.literal("  [BOSS] Storm: Started  "));
            assertTrue(DungeonBossTracker.inBoss());
            message.invoke(receiver, Component.literal("[BOSS] Player entered MM The Catacombs, Floor VII!"));
            assertFalse(DungeonBossTracker.inBoss());
        } finally {
            setFlag(DungeonBossTracker.class, "inBoss", false);
            setFlag(DungeonLocationTracker.class, "inSkyblock", false);
            setFlag(DungeonLocationTracker.class, "inDungeon", false);
        }
    }

    private static ClientboundLocationPacket location(String serverName, String map) {
        ServerType type = serverName == null ? null : new ServerType() {
            @Override public String name() { return serverName; }
            @Override public String getName() { return serverName; }
        };
        return new ClientboundLocationPacket("server", type, null, null, map);
    }

    private static void setFlag(Class<?> owner, String field, boolean value) throws Exception {
        var flag = owner.getDeclaredField(field);
        flag.setAccessible(true);
        flag.setBoolean(null, value);
    }
}
