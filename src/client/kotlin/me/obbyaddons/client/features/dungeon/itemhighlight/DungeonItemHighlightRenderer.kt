package me.obbyaddons.client.features.dungeon.itemhighlight

import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.renderpearl.api.pipeline.CompareOp
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.AABB
import org.joml.Matrix4f

object DungeonItemHighlightRenderer {
    private val filledPipeline = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("obbyaddons", "item-highlight-filled-no-depth"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_NORMAL)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .build(),
    )
    private val filledNoDepth = RenderType.create(
        "obbyaddons-item-highlight-filled-no-depth", RenderSetup.builder(filledPipeline).createRenderSetup(),
    )

    @JvmStatic
    fun init() {
        LevelRenderEvents.COLLECT_SUBMITS.register(::render)
    }

    private fun render(context: LevelRenderContext) {
        if (!DungeonItemHighlight.hasHighlights()) return
        val level: LevelRenderState? = context.levelState()
        val poses: PoseStack? = context.poseStack()
        if (level == null || poses == null) return
        val collector: SubmitNodeCollector? = context.submitNodeCollector()
        if (collector == null) return
        val camera = level.cameraRenderState.pos
        poses.pushPose()
        poses.translate(-camera.x, -camera.y, -camera.z)
        collector.submitCustomGeometry(poses, filledNoDepth) { _, consumer ->
            DungeonItemHighlight.render(context, poses, consumer)
        }
        poses.popPose()
    }

    @JvmStatic
    fun renderFilledBox(poseStack: PoseStack, consumer: VertexConsumer, box: AABB, argb: Int) {
        val alpha = argb ushr 24
        if (alpha == 0) return
        val red = (argb ushr 16 and 0xFF) / 255f
        val green = (argb ushr 8 and 0xFF) / 255f
        val blue = (argb and 0xFF) / 255f
        val a = alpha / 255f
        val matrix = poseStack.last().pose()
        val x1 = box.minX.toFloat()
        val y1 = box.minY.toFloat()
        val z1 = box.minZ.toFloat()
        val x2 = box.maxX.toFloat()
        val y2 = box.maxY.toFloat()
        val z2 = box.maxZ.toFloat()
        quad(matrix, consumer, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, red, green, blue, a)
        quad(matrix, consumer, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, red, green, blue, a)
        quad(matrix, consumer, x2, y1, z2, x2, y2, z2, x1, y2, z2, x1, y1, z2, red, green, blue, a)
        quad(matrix, consumer, x1, y1, z2, x1, y2, z2, x1, y2, z1, x1, y1, z1, red, green, blue, a)
        quad(matrix, consumer, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, red, green, blue, a)
        quad(matrix, consumer, x2, y1, z1, x2, y1, z2, x1, y1, z2, x1, y1, z1, red, green, blue, a)
    }

    private fun quad(
        matrix: Matrix4f, consumer: VertexConsumer,
        ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
        r: Float, g: Float, b: Float, a: Float,
    ) {
        consumer.addVertex(matrix, ax, ay, az).setColor(r, g, b, a).setNormal(0f, 1f, 0f)
        consumer.addVertex(matrix, bx, by, bz).setColor(r, g, b, a).setNormal(0f, 1f, 0f)
        consumer.addVertex(matrix, cx, cy, cz).setColor(r, g, b, a).setNormal(0f, 1f, 0f)
        consumer.addVertex(matrix, dx, dy, dz).setColor(r, g, b, a).setNormal(0f, 1f, 0f)
    }
}
