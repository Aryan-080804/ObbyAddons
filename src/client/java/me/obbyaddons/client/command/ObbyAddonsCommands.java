package me.obbyaddons.client.command;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;

public final class ObbyAddonsCommands {
    private ObbyAddonsCommands() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, buildContext) -> ClientCommandTree.registerRoots(dispatcher));
    }
}
