package me.obbyaddons.client.features.general.fishing.hotspot;

import me.obbyaddons.ObbyAddons;
import me.obbyaddons.client.config.ObbyConfig;
import me.obbyaddons.client.features.dungeon.shared.DungeonLocationTracker;
import me.obbyaddons.client.util.SkyblockItemUtils;
import me.obbyaddons.feature.Feature;
import me.obbyaddons.hotspot.HotspotTrail;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class FishingHotspotLocator extends Feature {

    private static final long CAPTURE_NANOS = 1_000_000_000L;
    private static final long REUSE_DELAY_NANOS = 200_000_000L;
    private static final double ARRIVAL_RANGE_SQUARED = 100;
    private static ClientLevel world;
    private static HotspotTrail trail;
    private static long usedAt;
    private static long lastSampleAt;
    private static Vec3 target;
    private static int rejectedSamples;

    public FishingHotspotLocator() {
        super("Fishing Hotspot Locator", ObbyConfig.get().fishingHotspotEnabled);
    }

    public static void init() {
        UseItemCallback.EVENT.register(FishingHotspotLocator::onUse);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> onUse(player, level, hand));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear("disconnected"));
        ClientTickEvents.END_CLIENT_TICK.register(FishingHotspotLocator::tick);
        FishingHotspotRenderer.init();
    }

    private static InteractionResult onUse(Player player, Level level, InteractionHand hand) {
        if (!ObbyConfig.get().fishingHotspotEnabled || !level.isClientSide()) {
            return InteractionResult.PASS;
        }
        Minecraft client = Minecraft.getInstance();
        if (player != client.player || player.isSpectator() || !DungeonLocationTracker.inSkyblock()
                || !"HOTSPOT_RADAR".equals(SkyblockItemUtils.getSkyblockId(player.getItemInHand(hand)))) {
            return InteractionResult.PASS;
        }
        if (world != client.level) {
            clear("world changed");
            world = client.level;
        }
        long now = System.nanoTime();
        if (trail == null || (now - usedAt >= REUSE_DELAY_NANOS
                && (trail.size() == 0 || now - lastSampleAt >= REUSE_DELAY_NANOS))) {
            trail = new HotspotTrail(player.getEyePosition());
            usedAt = now;
            rejectedSamples = 0;
            debug("radar used at {}", player.getEyePosition());
        }
        return InteractionResult.PASS;
    }

    public static void onParticle(ClientboundLevelParticlesPacket packet) {
        if (trail == null || world != Minecraft.getInstance().level
                || System.nanoTime() - usedAt >= CAPTURE_NANOS || packet.particle().getType() != ParticleTypes.FLAME
                || packet.count() != 1 || packet.xMaxSpeed() != 0 || packet.yMaxSpeed() != 0 || packet.zMaxSpeed() != 0) {
            return;
        }
        Vec3 sample = new Vec3(packet.x(), packet.y(), packet.z());
        if (!trail.add(sample)) {
            rejectedSamples++;
            return;
        }

        lastSampleAt = System.nanoTime();
        Vec3 estimate = trail.estimate();
        if (ObbyConfig.get().fishingHotspotDebug) {
            debug("sample {} at {}, estimate {}", trail.size(), sample, estimate);
        }
        if (estimate == null) {
            return;
        }
        if (world.isOutsideBuildHeight((int) Math.floor(estimate.y))
                || !world.getWorldBorder().isWithinBounds(estimate)) {
            debug("rejected estimate outside world bounds: {}", estimate);
            return;
        }
        target = estimate;
    }

    public static void onSystemMessage(Component message) {
        if (trail != null && world == Minecraft.getInstance().level
                && System.nanoTime() - usedAt < CAPTURE_NANOS
                && message.getString().strip().equals("There are no Fishing Hotspots here!")) {
            clear("radar reported no fishing hotspots");
        }
    }

    private static void tick(Minecraft client) {
        if (world == null) {
            return;
        }
        if (world != client.level || client.player == null || !DungeonLocationTracker.inSkyblock()) {
            clear("world changed");
            return;
        }
        if (trail != null && System.nanoTime() - usedAt >= CAPTURE_NANOS) {
            debug("capture ended with {} accepted and {} rejected samples, waypoint {}", trail.size(), rejectedSamples, target);
            trail = null;
        }
        if (trail == null && target != null && client.player.getEyePosition().distanceToSqr(target) <= ARRIVAL_RANGE_SQUARED) {
            clear("arrived within 10 blocks");
        }
    }

    static Vec3 target(Minecraft client) {
        return ObbyConfig.get().fishingHotspotEnabled && world == client.level && DungeonLocationTracker.inSkyblock()
                ? target : null;
    }

    public static void clear(String reason) {
        if (trail != null || target != null) {
            debug("cleared: {}", reason);
        }
        world = null;
        trail = null;
        target = null;
    }

    private static void debug(String message, Object... args) {
        if (ObbyConfig.get().fishingHotspotDebug) {
            ObbyAddons.LOGGER.info("[Hotspot debug] " + message, args);
        }
    }

    @Override
    protected void onEnable() {
        ObbyConfig.get().fishingHotspotEnabled = true;
        ObbyConfig.save();
    }

    @Override
    protected void onDisable() {
        ObbyConfig.get().fishingHotspotEnabled = false;
        clear("feature disabled");
        ObbyConfig.save();
    }
}
