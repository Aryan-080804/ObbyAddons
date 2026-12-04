package me.obbyaddons.client.features.dungeon.tracker;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import me.obbyaddons.pricing.PriceCatalog;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DungeonRewardScreenFlowTest {
    @TempDir static Path configDirectory;

    private Fixture fixture;

    @BeforeEach
    void start() throws Exception {
        fixture = new Fixture(configDirectory);
    }

    @AfterEach
    void stop() throws Exception {
        fixture.close();
    }

    @Test
    void staticScreenPreservesChestCostBookRulesQuantitiesPriceAndIcon() throws Exception {
        var run = fixture.run("F7", 100);
        DungeonRewardContext.setCurrentRewardRun(run);
        var chest = fixture.chest("Bedrock Chest");
        chest.contents.setItem(0, item(Items.ENCHANTED_BOOK, "ENCHANTED_BOOK", "Book", 2,
                "First XXX", "Duplex V", "Rare book"));
        chest.contents.setItem(1, item(Items.PAPER, "", "Wither Essence", 1, "Wither Essence x5"));
        chest.contents.setItem(7, item(Items.PAPER, "CHEST_CONTROL", "Open Reward Chest", 1,
                "Cost: 2.5M coins", "Cost: 10M coins"));
        fixture.inventory.setItem(0, item(Items.PAPER, "PLAYER_ITEM", "Player item", 1, "100M coins"));
        set(PriceProvider.class, null, "catalog",
                new PriceCatalog(Map.of("ENCHANTMENT_ULTIMATE_REITERATE_5", 50.0, "ESSENCE_WITHER", 2.0), Map.of()));

        DungeonRewardScreenTracker.onScreenRendered(chest.screen);
        DungeonRewardScreenTracker.onScreenRendered(chest.screen);
        assertFalse(run.isChestOpened());
        assertTrue(DungeonChestCommitter.confirmOpened());
        assertEquals("Bedrock Chest", run.getChestTitle());
        assertEquals(2_500_000, run.getChestCostCoins());
        assertEquals(102, run.getLootValueCoins());
        assertEquals(List.of("ENCHANTMENT_ULTIMATE_REITERATE_5", "ESSENCE_WITHER"),
                run.getLootItems().stream().map(DungeonLootItem::getItemId).toList());
        var book = run.getLootItems().getFirst();
        assertEquals("Enchanted Book (First XXX)", book.getDisplayName());
        assertEquals(2, book.getQuantity());
        assertEquals(1, DungeonChestTracker.getLootIcon(book.getItemId()).getCount());
        assertTrue(book.hasIconData());
        assertFalse(DungeonChestCommitter.confirmOpened());

        DungeonRunHistory.load();
        var saved = DungeonRunHistory.getById(run.getId());
        assertTrue(saved.isChestOpened());
        assertEquals(102, saved.getLootValueCoins());
        assertEquals(book.getIconData(), saved.getLootItems().getFirst().getIconData());
    }

    @Test
    void discoversDelayedRewardsAndInPlaceComponentAndCountChanges() {
        var run = fixture.run("F7", 100);
        DungeonRewardContext.setCurrentRewardRun(run);
        var chest = fixture.chest("Gold");
        chest.contents.setItem(8, item(Items.PAPER, "OPEN", "Open Chest", 1, "Gold Chest", "Cost: 1M coins"));
        DungeonRewardScreenTracker.onScreenRendered(chest.screen);
        assertFalse(DungeonChestCommitter.hasPendingSnapshot());

        var reward = item(Items.PAPER, "OLD_REWARD", "Old", 1, "Preview");
        chest.contents.setItem(0, reward);
        DungeonRewardScreenTracker.onScreenRendered(chest.screen);
        assertTrue(DungeonChestCommitter.hasPendingSnapshot());

        setData(reward, "NEW_REWARD", "New", "Updated");
        reward.setCount(4);
        chest.contents.setItem(8, item(Items.PAPER, "OPEN", "Gold Chest", 1, "Click to open", "500K coins"));
        DungeonRewardScreenTracker.onScreenRendered(chest.screen);
        assertTrue(DungeonChestCommitter.confirmOpened());
        assertEquals("Gold Chest", run.getChestTitle());
        assertEquals(1_000_000, run.getChestCostCoins());
        var loot = run.getLootItems().getFirst();
        assertEquals("NEW_REWARD", loot.getItemId());
        assertEquals("New", loot.getDisplayName());
        assertEquals(4, loot.getQuantity());
    }

    @Test
    void preservesKismetConfirmationRerollsAndRapidReopening() throws Exception {
        var run = fixture.run("F7", 100);
        DungeonRewardContext.setCurrentRewardRun(run);
        var first = fixture.chest("Gold Chest");
        first.contents.setItem(8, item(Items.PAPER, "OPEN", "Open Chest", 1, "Kismet Feather available"));
        first.contents.setItem(0, item(Items.PAPER, "FIRST", "First", 1, "Original roll"));
        DungeonRewardScreenTracker.onScreenRendered(first.screen);
        assertEquals(0, run.getKismetsUsed());

        var reroll = item(Items.PAPER, "KISMET_FEATHER", "Kismet Feather", 1, "Kismet Feather consumed");
        first.contents.setItem(9, reroll);
        first.contents.setItem(0, item(Items.PAPER, "SECOND", "Second", 1, "New roll"));
        DungeonRewardScreenTracker.onScreenRendered(first.screen);
        message("You used a Kismet Feather");
        assertEquals(1, run.getKismetsUsed());
        assertFalse(run.isChestOpened());

        DungeonRewardScreenTracker.onScreenRendered(fixture.otherScreen);
        assertFalse(DungeonRewardScreenTracker.isRewardScreenOpen());
        var reopened = fixture.chest("Gold Chest");
        reopened.contents.setItem(8, item(Items.PAPER, "OPEN", "Open Chest", 1));
        reopened.contents.setItem(9, reroll);
        reopened.contents.setItem(0, item(Items.PAPER, "SECOND", "Second", 3));
        DungeonRewardScreenTracker.onScreenRendered(reopened.screen);
        assertTrue(DungeonRewardScreenTracker.isRewardScreenOpen());
        assertEquals(1, run.getKismetsUsed());

        message("GOLD CHEST REWARDS");
        message("GOLD CHEST REWARDS");
        assertTrue(run.isChestOpened());
        assertEquals(1, run.getLootItems().size());
        assertEquals("SECOND", run.getLootItems().getFirst().getItemId());
        assertEquals(3, run.getLootItems().getFirst().getQuantity());
    }

    @Test
    void croesusPageSelectionTracksHistoryMembershipAndOpenState() {
        var oldest = fixture.run("F7", 100);
        var newest = fixture.run("F7", 300);
        var middle = fixture.run("F7", 200);
        newest.setOpenedChest("Gold Chest", 0, 0);
        var pageOne = fixture.chest("(1/2) Croesus");
        pageOne.contents.setItem(2, item(Items.PAPER, "RUN", "The Catacombs, Floor VII", 1, "Already opened"));
        pageOne.contents.setItem(4, item(Items.PAPER, "RUN", "F7", 1, "The Catacombs", "Unopened"));
        DungeonRewardScreenTracker.onScreenRendered(pageOne.screen);
        DungeonCroesusTracker.selectRunForSlot(pageOne.screen, 2);
        assertSame(newest, DungeonRewardContext.getCurrentRewardRun());
        DungeonCroesusTracker.selectRunForSlot(pageOne.screen, 4);
        assertSame(middle, DungeonRewardContext.getCurrentRewardRun());

        var pageTwo = fixture.chest("(2/2) Croesus");
        pageTwo.contents.setItem(5, item(Items.PAPER, "RUN", "F7", 1, "The Catacombs", "Opened chests: 0/1"));
        DungeonCroesusTracker.selectRunForSlot(pageTwo.screen, 5);
        assertSame(oldest, DungeonRewardContext.getCurrentRewardRun());
        var added = fixture.run("F7", 400);
        pageOne.contents.setItem(2, item(Items.PAPER, "RUN", "F7", 1, "The Catacombs", "Unopened"));
        DungeonCroesusTracker.selectRunForSlot(pageOne.screen, 2);
        assertSame(added, DungeonRewardContext.getCurrentRewardRun());
        added.setOpenedChest("Gold Chest", 0, 0);
        DungeonCroesusTracker.selectRunForSlot(pageOne.screen, 2);
        assertSame(middle, DungeonRewardContext.getCurrentRewardRun());

        DungeonRunHistory.save();
        DungeonRunHistory.load();
        DungeonCroesusTracker.selectRunForSlot(pageOne.screen, 2);
        assertEquals(middle.getId(), DungeonRewardContext.getCurrentRewardRun().getId());
        assertNotSame(middle, DungeonRewardContext.getCurrentRewardRun());

        DungeonRunHistory.clear();
        DungeonRewardContext.clear();
        DungeonCroesusTracker.selectRunForSlot(pageOne.screen, 2);
        assertFalse(DungeonRewardContext.hasCurrentRewardRun());
    }

    @Test
    void sameTitleAfterWorldChangeUsesNewMenuAndRewardContext() throws Exception {
        var first = fixture.run("F7", 100);
        DungeonRewardContext.setCurrentRewardRun(first);
        var oldMenu = fixture.chest("Gold Chest");
        oldMenu.contents.setItem(0, item(Items.PAPER, "OLD_WORLD", "Old reward", 1));
        oldMenu.contents.setItem(8, item(Items.PAPER, "OPEN", "Open Chest", 1));
        DungeonRewardScreenTracker.onScreenRendered(oldMenu.screen);
        assertTrue(DungeonChestCommitter.hasPendingSnapshot());

        fixture.changeLevel();
        var next = fixture.run("F7", 200);
        DungeonRewardContext.setCurrentRewardRun(next);
        var newMenu = fixture.chest("Gold Chest");
        newMenu.contents.setItem(0, item(Items.PAPER, "NEW_WORLD", "New reward", 1));
        newMenu.contents.setItem(8, item(Items.PAPER, "OPEN", "Open Chest", 1));
        DungeonRewardScreenTracker.onScreenRendered(newMenu.screen);
        assertTrue(DungeonChestCommitter.confirmOpened());
        assertFalse(first.isChestOpened());
        assertEquals("NEW_WORLD", next.getLootItems().getFirst().getItemId());
        assertTrue(next.getLootItems().getFirst().hasIconData());
    }

    @Test
    void duplicateCompletionAndConfirmationCommitExactlyOnce() throws Exception {
        boolean active = DungeonRunTracker.isActive();
        String floor = DungeonRunTracker.getCurrentFloor();
        long completed = field(DungeonRunTracker.class, "lastCompletionTime").getLong(null);
        @SuppressWarnings("unchecked")
        var session = (List<DungeonRunRecord>) field(DungeonRunTracker.class, "sessionRuns").get(null);
        var previousSession = new ArrayList<>(session);
        try {
            set(DungeonRunTracker.class, null, "lastCompletionTime", 0L);
            message("entered The Catacombs, Floor VII!");
            message("Defeated Necron in 5m 14s");
            message("Defeated Necron in 5m 14s");
            assertEquals(1, DungeonRunHistory.getTotalRuns());
            var run = DungeonRunHistory.getLatestRun();
            var chest = fixture.chest("Gold Chest");
            chest.contents.setItem(0, item(Items.PAPER, "REWARD", "Reward", 1));
            chest.contents.setItem(8, item(Items.PAPER, "OPEN", "Open Chest", 1));
            DungeonRewardScreenTracker.onScreenRendered(chest.screen);
            message("GOLD CHEST REWARDS");
            var history = Files.readString(configDirectory.resolve("obbyaddons/dungeon_runs.json"));
            message("GOLD CHEST REWARDS");
            assertEquals(history, Files.readString(configDirectory.resolve("obbyaddons/dungeon_runs.json")));
            assertTrue(run.isChestOpened());
            assertEquals(1, run.getLootItems().size());
        } finally {
            session.clear();
            session.addAll(previousSession);
            set(DungeonRunTracker.class, null, "active", active);
            set(DungeonRunTracker.class, null, "currentFloor", floor);
            set(DungeonRunTracker.class, null, "lastCompletionTime", completed);
        }
    }

    static void message(String text) throws Exception {
        var method = DungeonRunTracker.class.getDeclaredMethod("onMessage", Component.class);
        method.setAccessible(true);
        method.invoke(DungeonRunTracker.INSTANCE, Component.literal(text));
    }

    static ItemStack item(Item item, String id, String name, int count, String... lore) {
        var stack = new ItemStack(testHolder(item), count);
        setData(stack, id, name, lore);
        return stack;
    }

    private static Holder<Item> testHolder(Item item) {
        // Headless bootstrap registers the items before their default components are bound.
        var reference = Holder.Reference.createStandAlone(BuiltInRegistries.ITEM, item.builtInRegistryHolder().key());
        reference.bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        try {
            var bind = Holder.Reference.class.getDeclaredMethod("bindValue", Object.class);
            bind.setAccessible(true);
            bind.invoke(reference, item);
            return reference;
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    static void setData(ItemStack stack, String id, String name, String... lore) {
        var custom = new CompoundTag();
        custom.putString("id", id);
        var attributes = new CompoundTag();
        attributes.putInt("value", 5);
        custom.put("attributes", attributes);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.LORE, new ItemLore(Arrays.stream(lore).<Component>map(Component::literal).toList()));
    }

    static Field field(Class<?> owner, String name) throws Exception {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    static void set(Class<?> owner, Object receiver, String name, Object value) throws Exception {
        field(owner, name).set(receiver, value);
    }

    record Chest(ContainerScreen screen, SimpleContainer contents) {}

    static final class Fixture implements AutoCloseable {
        final Minecraft client;
        final Inventory inventory;
        final Screen otherScreen;
        final Field configDirField;
        final Object originalConfig;
        final Minecraft originalClient;
        final PriceCatalog originalPrices;
        final int originalPageSize;
        final sun.misc.Unsafe unsafe;

        Fixture(Path config) throws Exception {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            var loader = FabricLoader.getInstance();
            configDirField = field(loader.getClass(), "configDir");
            originalConfig = configDirField.get(loader);
            configDirField.set(loader, config);
            originalClient = Minecraft.getInstance();
            originalPrices = (PriceCatalog) field(PriceProvider.class, "catalog").get(null);
            originalPageSize = field(DungeonCroesusTracker.class, "observedPageSize").getInt(null);

            unsafe = (sun.misc.Unsafe) field(sun.misc.Unsafe.class, "theUnsafe").get(null);
            client = (Minecraft) unsafe.allocateInstance(Minecraft.class);
            var player = (LocalPlayer) unsafe.allocateInstance(LocalPlayer.class);
            inventory = new Inventory(player, new EntityEquipment());
            set(Player.class, player, "inventory", inventory);
            client.player = player;
            set(Minecraft.class, null, "instance", client);
            changeLevel();
            otherScreen = new Screen(Component.literal("Inventory")) {};
            DungeonRunHistory.clear();
            DungeonRewardContext.clear();
            DungeonRewardScreenTracker.onScreenRendered(otherScreen);
            DungeonCroesusTracker.scan(chest("Gold").screen);
            set(DungeonCroesusTracker.class, null, "observedPageSize", 0);
            set(PriceProvider.class, null, "catalog", PriceCatalog.EMPTY);
        }

        Chest chest(String title) {
            var contents = new SimpleContainer(54);
            var menu = ChestMenu.sixRows(1, inventory, contents);
            return new Chest(new ContainerScreen(menu, inventory, Component.literal(title)), contents);
        }

        void changeLevel() throws Exception {
            client.level = (ClientLevel) unsafe.allocateInstance(ClientLevel.class);
            set(Level.class, client.level, "registryAccess", RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        }

        DungeonRunRecord run(String floor, long completed) {
            var run = new DungeonRunRecord(floor, 1000, completed);
            DungeonRunHistory.addRun(run);
            return run;
        }

        @Override
        public void close() throws Exception {
            DungeonRewardScreenTracker.onScreenRendered(otherScreen);
            DungeonCroesusTracker.scan(chest("Gold").screen);
            DungeonRewardContext.clear();
            DungeonRunHistory.clear();
            set(DungeonCroesusTracker.class, null, "observedPageSize", originalPageSize);
            set(PriceProvider.class, null, "catalog", originalPrices);
            set(Minecraft.class, null, "instance", originalClient);
            configDirField.set(FabricLoader.getInstance(), originalConfig);
        }
    }
}
