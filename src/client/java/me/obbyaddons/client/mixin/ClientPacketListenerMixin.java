package me.obbyaddons.client.mixin;

import me.obbyaddons.client.features.general.fishing.hotspot.FishingHotspotLocator;
import me.obbyaddons.client.features.general.lootshare.LootshareDetection;
import me.obbyaddons.client.features.general.lootshare.LootshareDetection.Update;
import me.obbyaddons.client.features.general.lootshare.LootshareInventoryDiagnostics;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetCursorItemPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    @Inject(method = "handleParticleEvent", at = @At("RETURN"))
    private void obbyaddons$hotspotParticle(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
        FishingHotspotLocator.onParticle(packet);
    }

    @Inject(method = "handleSystemChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/chat/ChatListener;handleSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void obbyaddons$systemChat(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        FishingHotspotLocator.onSystemMessage(packet.content());
    }

    @Inject(method = "handleSystemChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = At.Shift.AFTER))
    private void obbyaddons$lootshareSystemChat(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        // Only server packet content reaches attribution. Chat filters and mod-generated
        // display messages run through the chat listener or HUD after this point.
        LootshareDetection.serverSystemChat(packet.content());
    }

    @Inject(method = "handleTakeItemEntity", at = @At("RETURN"))
    private void obbyaddons$lootsharePickup(ClientboundTakeItemEntityPacket packet, CallbackInfo ci) {
        LootshareDetection.pickup(packet.getPlayerId());
    }

    @Inject(method = "handleContainerSetSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = At.Shift.AFTER))
    private void obbyaddons$beforeLootshareContainerSetSlot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        LootshareInventoryDiagnostics.beforeMenuSlot(packet.getContainerId(), packet.getSlot(), packet.getItem());
    }

    @Inject(method = "handleContainerSetSlot", at = @At("RETURN"))
    private void obbyaddons$lootshareContainerSetSlot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        LootshareDetection.menuSlot(packet.getContainerId(), packet.getSlot());
        LootshareInventoryDiagnostics.afterPacket();
    }

    @Inject(method = "handleContainerContent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = At.Shift.AFTER))
    private void obbyaddons$beforeLootshareContainerContent(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        LootshareInventoryDiagnostics.beforeContent(packet.containerId(), packet.items());
    }

    @Inject(method = "handleContainerContent", at = @At("RETURN"))
    private void obbyaddons$lootshareContainerContent(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        LootshareDetection.fullInventory(packet.containerId(), packet.items().size());
        LootshareInventoryDiagnostics.afterPacket();
    }

    @Inject(method = "handleSetPlayerInventory", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = At.Shift.AFTER))
    private void obbyaddons$beforeLootshareSetPlayerInventory(ClientboundSetPlayerInventoryPacket packet, CallbackInfo ci) {
        LootshareInventoryDiagnostics.beforePlayer(packet.slot(), packet.contents());
    }

    @Inject(method = "handleSetPlayerInventory", at = @At("RETURN"))
    private void obbyaddons$lootshareSetPlayerInventory(ClientboundSetPlayerInventoryPacket packet, CallbackInfo ci) {
        LootshareDetection.playerSlot(packet.slot());
        LootshareInventoryDiagnostics.afterPacket();
    }

    @Inject(method = "handleSetCursorItem", at = @At("RETURN"))
    private void obbyaddons$lootshareSetCursorItem(ClientboundSetCursorItemPacket packet, CallbackInfo ci) {
        LootshareDetection.packet(Update.CURSOR, 0);
    }

    @Inject(method = "handleOpenScreen", at = @At("RETURN"))
    private void obbyaddons$lootshareOpenScreen(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
        LootshareDetection.packet(Update.CONTAINER_OPENED, packet.getContainerId());
    }

    @Inject(method = "handleContainerClose", at = @At("RETURN"))
    private void obbyaddons$lootshareContainerClose(ClientboundContainerClosePacket packet, CallbackInfo ci) {
        LootshareDetection.packet(Update.CONTAINER_CLOSED, packet.getContainerId());
    }

    @Inject(method = "handleRespawn", at = @At("RETURN"))
    private void obbyaddons$respawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
        FishingHotspotLocator.clear("server respawn");
        LootshareDetection.reset();
    }

    @Inject(method = "handleLogin", at = @At("RETURN"))
    private void obbyaddons$login(ClientboundLoginPacket packet, CallbackInfo ci) {
        FishingHotspotLocator.clear("server login");
        LootshareDetection.reset();
    }
}
