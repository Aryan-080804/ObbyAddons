package me.obbyaddons.client.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import me.obbyaddons.client.gui.HudEditorScreen;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ObbyAddonsCommandTreeTest {
    private static final CommandDispatcher<FabricClientCommandSource> COMMANDS = new CommandDispatcher<>();
    private static final List<String> ROUTES = List.of(
            "", "hud", "loot", "breadcrumbs", "test", "calc", "calc expression", "fishingpet", "fishingpet slot",
            "lootshare", "lootshare status", "lootshare experimental", "lootshare experimental enable",
            "lootshare experimental disable", "lootshare mode conservative", "lootshare mode balanced",
            "lootshare verified", "lootshare sacks", "lootshare sacks enable", "lootshare sacks disable",
            "lootshare window ticks", "lootshare debug", "lootshare debug enable", "lootshare debug disable",
            "lootshare hud", "lootshare session", "lootshare lifetime", "lootshare values", "lootshare rate",
            "lootshare duration", "lootshare color rgb", "lootshare reset", "lootshare advanced",
            "lootshare advanced overlay", "lootshare advanced status", "lootshare advanced experimental",
            "lootshare advanced experimental enable", "lootshare advanced experimental disable",
            "lootshare advanced mode conservative", "lootshare advanced mode balanced", "lootshare advanced verified",
            "lootshare advanced sacks", "lootshare advanced sacks enable", "lootshare advanced sacks disable",
            "lootshare advanced window ticks", "lootshare advanced debug", "lootshare advanced debug enable",
            "lootshare advanced debug disable", "lootshare advanced values", "lootshare advanced rate",
            "lootshare advanced duration", "hotspot", "hotspot debug", "help"
    );

    @BeforeAll
    static void registerThroughJavaAdapter() {
        ObbyAddonsCommands.register();
        ClientCommandRegistrationCallback.EVENT.invoker().register(COMMANDS, null);
    }

    @Test
    void registersEveryExecutablePathForEachAliasInOrder() {
        assertEquals(List.of("obbyaddons", "oa", "ob"),
                COMMANDS.getRoot().getChildren().stream().map(CommandNode::getName).toList());
        for (var alias : COMMANDS.getRoot().getChildren()) {
            var routes = new ArrayList<String>();
            collect(alias, "", routes);
            assertEquals(ROUTES, routes, alias.getName());
        }
    }

    @Test
    void acceptsOptionalDefaultsAndArgumentBoundariesForEveryAlias() {
        for (String alias : List.of("obbyaddons", "oa", "ob")) {
            for (String path : List.of("", " breadcrumbs", " calc", " calc 1 + 2 * (3 - 4)", " fishingpet",
                    " fishingpet 1", " fishingpet 9", " lootshare experimental",
                    " lootshare advanced window 1", " lootshare advanced window 10",
                    " lootshare color Ab12fF", " lootshare color invalid", " lootshare debug disable")) {
                assertTrue(executable(alias + path), alias + path);
            }
        }
    }

    @Test
    void rejectsMissingExtraUnknownAndOutOfRangeSyntax() {
        for (String input : List.of("Oa", "oa nope", "oa help extra", "oa fishingpet 0", "oa fishingpet 10",
                "oa fishingpet abc", "oa lootshare window", "oa lootshare window 0", "oa lootshare window 11",
                "oa lootshare color", "oa lootshare mode", "oa lootshare mode fast", "oa lootshare debug yes",
                "oa lootshare advanced reset", "oa hotspot debug enable")) {
            assertFalse(executable(input), input);
        }
        var parsed = COMMANDS.parse("oa fishingpet 10", null);
        assertEquals("Integer must not be more than 9, found 10",
                parsed.getExceptions().values().iterator().next().getRawMessage().getString());
    }

    @Test
    void executesCalculatorAndQueuesOriginalBrandedFeedback() throws Exception {
        withHeadlessClient(client -> {
            assertEquals(1, COMMANDS.execute("oa calc 1 + 2", null));
            assertEquals(0, COMMANDS.execute("ob calc", null));
            assertEquals(0, COMMANDS.execute("obbyaddons calc nope", null));
            assertEquals(3, client.tasks.size());
            assertTrue(client.messages.isEmpty());
            while (!client.tasks.isEmpty()) client.tasks.removeFirst().run();
            assertEquals(List.of("[OBBY] 1 + 2 = 3", "[OBBY] Usage: /oa calc <expression>",
                    "[OBBY] Invalid calculation."), client.messages.stream().map(Component::getString).toList());
            var style = client.messages.getFirst().getSiblings().getFirst().getStyle();
            assertTrue(style.isBold());
            assertEquals(0xAA55FF, style.getColor().getValue());
        });
    }

    @Test
    void opensHudOnlyWhenTheScheduledTaskRuns() throws Exception {
        withHeadlessClient(client -> {
            assertEquals(1, COMMANDS.execute("ob hud", null));
            assertNull(client.opened);
            assertEquals(1, client.tasks.size());
            client.tasks.removeFirst().run();
            assertInstanceOf(HudEditorScreen.class, client.opened);
        });
    }

    private static boolean executable(String input) {
        var result = COMMANDS.parse(input, null);
        return !result.getReader().canRead() && result.getContext().getCommand() != null;
    }

    private static void collect(CommandNode<FabricClientCommandSource> node, String path, List<String> routes) {
        assertTrue(node.canUse(null), path);
        assertNull(node.getRedirect(), path);
        if (node.getCommand() != null) routes.add(path);
        for (var child : node.getChildren()) {
            collect(child, path.isEmpty() ? child.getName() : path + " " + child.getName(), routes);
        }
    }

    private static void withHeadlessClient(CheckedClientAction test) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Bypass native window creation. Only the task queue and chat receiver are used.
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        var client = (HeadlessClient) unsafe.allocateInstance(HeadlessClient.class);
        var chat = (TestChat) unsafe.allocateInstance(TestChat.class);
        var gui = (Gui) unsafe.allocateInstance(Gui.class);
        var hud = (Hud) unsafe.allocateInstance(Hud.class);
        client.tasks = new ArrayDeque<>();
        client.messages = new ArrayList<>();
        chat.client = client;
        setField(Minecraft.class, "gui", client, gui);
        setField(Gui.class, "hud", gui, hud);
        setField(Hud.class, "chat", hud, chat);
        var original = Minecraft.getInstance();
        setField(Minecraft.class, "instance", null, client);
        try {
            test.run(client);
        } finally {
            setField(Minecraft.class, "instance", null, original);
        }
    }

    private static void setField(Class<?> owner, String name, Object receiver, Object value) throws Exception {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(receiver, value);
    }

    private interface CheckedClientAction {
        void run(HeadlessClient client) throws Exception;
    }

    private static final class HeadlessClient extends Minecraft {
        ArrayDeque<Runnable> tasks;
        List<Component> messages;
        Screen opened;

        private HeadlessClient() { super(null); }
        @Override public void execute(Runnable task) { tasks.add(task); }
        @Override public void setScreenAndShow(Screen screen) { opened = screen; }
    }

    private static final class TestChat extends ChatComponent {
        HeadlessClient client;

        private TestChat() { super(null); }
        @Override public void addClientSystemMessage(Component message) { client.messages.add(message); }
    }
}
