package me.obbyaddons.client.features.dungeon.itemhighlight

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import me.obbyaddons.client.features.dungeon.shared.DungeonBossTracker
import me.obbyaddons.client.features.dungeon.shared.DungeonLocationTracker
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3
import java.util.concurrent.ConcurrentHashMap

object DungeonItemHighlight {
    private val items = hashSetOf(
        "Revive Stone", "Trap", "Decoy", "Inflatable Jerry", "Defuse Kit", "Dungeon Chest Key",
        "Treasure Talisman", "Architect's First Draft", "Spirit Leap", "Healing VIII Splash Potion",
        "Training Weights", "Candycomb",
    )
    private const val GOLD = 0xFFFFAA00.toInt()
    private const val GREEN = 0xFF55FF55.toInt()
    private const val RED = 0xFFFF5555.toInt()
    private val trackedItems = ConcurrentHashMap.newKeySet<ItemEntity>()
    private var trackedLevel: ClientLevel? = null

    @JvmStatic
    fun init() {
        ClientTickEvents.END_CLIENT_TICK.register { client -> tick(client.level) }
        ClientEntityEvents.ENTITY_LOAD.register { entity, _ ->
            if (entity is ItemEntity && highlightItem(entity)) {
                trackedItems.add(entity)
            }
        }
        ClientEntityEvents.ENTITY_UNLOAD.register { entity, _ ->
            if (entity is ItemEntity) trackedItems.remove(entity)
        }
    }

    private fun tick(world: ClientLevel?) {
        if (world == null) {
            clearTrackedItems()
            trackedLevel = null
            return
        }
        if (trackedLevel !== world) {
            clearTrackedItems()
            trackedLevel = world
        }
        if (!inHighlightContext()) {
            if (trackedItems.isNotEmpty()) clearTrackedItems()
            return
        }
        trackedItems.removeIf { it.isRemoved || it.level() !== world || !matchesStack(it.item) }
        for (entity in world.entitiesForRendering()) {
            if (entity is ItemEntity && !entity.isRemoved && entity !in trackedItems && matchesStack(entity.item)) {
                trackedItems.add(entity)
            }
        }
    }

    @JvmStatic
    @Suppress("UNUSED_PARAMETER")
    fun render(context: LevelRenderContext, poseStack: PoseStack, consumer: VertexConsumer) {
        if (!hasHighlights()) return
        val client = Minecraft.getInstance()
        val world = client.level ?: return
        val playerPosition = client.player?.position() ?: return
        val progress = client.deltaTracker.getGameTimeDeltaPartialTick(false).toDouble()
        for (item in trackedItems) {
            if (item.isRemoved || item.level() !== world) continue
            val color = getColor(item, playerPosition)
            if (color == 0 || !matchesStack(item.item)) continue
            val x = Mth.lerp(progress, item.xOld, item.x)
            val y = Mth.lerp(progress, item.yOld, item.y)
            val z = Mth.lerp(progress, item.zOld, item.z)
            val box = item.getDimensions(item.pose).makeBoundingBox(x, y, z).inflate(0.1).move(0.0, 0.05, 0.0)
            DungeonItemHighlightRenderer.renderFilledBox(poseStack, consumer, box, color)
        }
    }

    @JvmStatic
    fun highlightItem(item: ItemEntity?): Boolean =
        item != null && !item.isRemoved && inHighlightContext() && matchesStack(item.item)

    @JvmName("inHighlightContext")
    internal fun inHighlightContext(): Boolean =
        DungeonItemHighlightSettings.enabled && DungeonLocationTracker.inDungeon() && !DungeonBossTracker.inBoss()

    internal fun hasHighlights(): Boolean = inHighlightContext() && trackedItems.isNotEmpty()

    @JvmName("matchesStack")
    internal fun matchesStack(stack: ItemStack): Boolean {
        val name: Component? = stack.hoverName
        return matchesName(name?.string)
    }

    @JvmName("matchesName")
    internal fun matchesName(name: String?): Boolean = name != null && name.trim { it <= ' ' } in items

    @JvmStatic
    fun getColor(item: ItemEntity?): Int {
        if (item == null) return 0
        val player = Minecraft.getInstance().player ?: return 0
        return getColor(item, player.position())
    }

    private fun getColor(item: ItemEntity, playerPosition: Vec3): Int =
        colorForDistance(item.position().distanceTo(playerPosition), item.tickCount)

    @JvmName("colorForDistance")
    internal fun colorForDistance(distance: Double, itemAge: Int): Int = when {
        distance > 20.0 -> 0
        distance > 3.5 -> RED
        itemAge > 5 -> GREEN
        else -> GOLD
    }

    @JvmStatic
    fun hideItem(item: ItemEntity?): Boolean {
        if (item == null || !DungeonItemHighlightSettings.enabled || item.isRemoved || item !in trackedItems) return false
        if (!DungeonLocationTracker.inDungeon() || DungeonBossTracker.inBoss()) return false
        val world = Minecraft.getInstance().level ?: return false
        return item.level() === world && getColor(item) != 0 && matchesStack(item.item)
    }

    @JvmStatic
    fun clearTrackedItems() {
        trackedItems.clear()
    }
}
