package me.obbyaddons.client.features.general.fishing.hotspot

import me.obbyaddons.ObbyAddons
import me.obbyaddons.client.config.ObbyConfig
import me.obbyaddons.client.features.dungeon.shared.DungeonLocationTracker
import me.obbyaddons.client.util.SkyblockItemUtils
import me.obbyaddons.feature.Feature
import me.obbyaddons.hotspot.HotspotTrail
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3

class FishingHotspotLocator : Feature("Fishing Hotspot Locator", ObbyConfig.get().fishingHotspotEnabled) {
    override fun onEnable() {
        ObbyConfig.get().fishingHotspotEnabled = true
        ObbyConfig.save()
    }

    override fun onDisable() {
        ObbyConfig.get().fishingHotspotEnabled = false
        clear("feature disabled")
        ObbyConfig.save()
    }

    companion object {
        private const val CAPTURE_NANOS = 1_000_000_000L
        private const val REUSE_DELAY_NANOS = 200_000_000L
        private const val ARRIVAL_RANGE_SQUARED = 100.0
        private var world: ClientLevel? = null
        private var trail: HotspotTrail? = null
        private var usedAt = 0L
        private var lastSampleAt = 0L
        private var target: Vec3? = null
        private var rejectedSamples = 0

        @JvmStatic
        fun init() {
            UseItemCallback.EVENT.register(::onUse)
            UseBlockCallback.EVENT.register { player, level, hand, _ -> onUse(player, level, hand) }
            ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> clear("disconnected") }
            ClientTickEvents.END_CLIENT_TICK.register(::tick)
            FishingHotspotRenderer.init()
        }

        private fun onUse(player: Player, level: Level, hand: InteractionHand): InteractionResult {
            if (!ObbyConfig.get().fishingHotspotEnabled || !level.isClientSide) return InteractionResult.PASS
            val client = Minecraft.getInstance()
            if (player !== client.player || player.isSpectator || !DungeonLocationTracker.inSkyblock() ||
                SkyblockItemUtils.getSkyblockId(player.getItemInHand(hand)) != "HOTSPOT_RADAR"
            ) return InteractionResult.PASS
            if (world !== client.level) {
                clear("world changed")
                world = client.level
            }
            val now = System.nanoTime()
            val active = trail
            if (active == null || now - usedAt >= REUSE_DELAY_NANOS &&
                (active.size() == 0 || now - lastSampleAt >= REUSE_DELAY_NANOS)
            ) {
                val eye = player.eyePosition
                trail = HotspotTrail(eye)
                usedAt = now
                rejectedSamples = 0
                debug { ObbyAddons.LOGGER.info("[Hotspot debug] radar used at {}", eye) }
            }
            return InteractionResult.PASS
        }

        @JvmStatic
        fun onParticle(packet: ClientboundLevelParticlesPacket) {
            val active = trail ?: return
            val captureWorld = world ?: return
            if (packet.count() != 1 || packet.xMaxSpeed() != 0f || packet.yMaxSpeed() != 0f ||
                packet.zMaxSpeed() != 0f || packet.particle().type !== ParticleTypes.FLAME ||
                captureWorld !== Minecraft.getInstance().level || System.nanoTime() - usedAt >= CAPTURE_NANOS
            ) return
            if (!active.add(packet.x(), packet.y(), packet.z())) {
                rejectedSamples++
                return
            }
            lastSampleAt = System.nanoTime()
            val estimate = active.estimate()
            val debugging = ObbyConfig.get().fishingHotspotDebug
            if (debugging) {
                ObbyAddons.LOGGER.info("[Hotspot debug] sample {} at {}, estimate {}", active.size(),
                    Vec3(packet.x(), packet.y(), packet.z()), estimate)
            }
            if (estimate == null) return
            if (captureWorld.isOutsideBuildHeight(Math.floor(estimate.y).toInt()) ||
                !captureWorld.worldBorder.isWithinBounds(estimate)
            ) {
                if (debugging) ObbyAddons.LOGGER.info("[Hotspot debug] rejected estimate outside world bounds: {}", estimate)
                return
            }
            target = estimate
        }

        @JvmStatic
        fun onSystemMessage(message: Component) {
            if (trail != null && world === Minecraft.getInstance().level &&
                System.nanoTime() - usedAt < CAPTURE_NANOS &&
                message.string.trim(Character::isWhitespace) == "There are no Fishing Hotspots here!"
            ) clear("radar reported no fishing hotspots")
        }

        private fun tick(client: Minecraft) {
            if (world == null) return
            val player = client.player
            if (world !== client.level || player == null || !DungeonLocationTracker.inSkyblock()) {
                clear("world changed")
                return
            }
            val active = trail
            if (active != null && System.nanoTime() - usedAt >= CAPTURE_NANOS) {
                debug {
                    ObbyAddons.LOGGER.info("[Hotspot debug] capture ended with {} accepted and {} rejected samples, waypoint {}",
                        active.size(), rejectedSamples, target)
                }
                trail = null
            }
            val waypoint = target
            if (trail == null && waypoint != null && player.eyePosition.distanceToSqr(waypoint) <= ARRIVAL_RANGE_SQUARED) {
                clear("arrived within 10 blocks")
            }
        }

        @JvmStatic
        fun target(client: Minecraft): Vec3? = target(client, ObbyConfig.get())

        internal fun target(client: Minecraft, config: ObbyConfig): Vec3? {
            val waypoint = target ?: return null
            return waypoint.takeIf { config.fishingHotspotEnabled && world === client.level && DungeonLocationTracker.inSkyblock() }
        }

        @JvmStatic
        fun clear(reason: String) {
            if (trail != null || target != null) debug { ObbyAddons.LOGGER.info("[Hotspot debug] cleared: {}", reason) }
            world = null
            trail = null
            target = null
        }

        private inline fun debug(log: () -> Unit) {
            if (ObbyConfig.get().fishingHotspotDebug) log()
        }
    }
}
