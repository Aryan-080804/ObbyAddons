package me.obbyaddons.client.features.general.pearltrajectory

import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.renderpearl.api.pipeline.CompareOp
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import org.joml.Matrix4f

object PearlTrajectoryRenderer {
    private const val IMPACT_HALF_SIZE = 0.125

    private val impactRenderType = RenderType.create(
        "obbyaddons-pearl-trajectory-impact",
        RenderSetup.builder(
            RenderPipelines.register(
                RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("obbyaddons", "pearl-trajectory-impact"))
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withDepthStencilState(DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .build(),
            ),
        ).createRenderSetup(),
    )

    @JvmStatic
    fun init() {
        LevelRenderEvents.COLLECT_SUBMITS.register(::render)
    }

    private fun render(context: LevelRenderContext?) {
        if (!PearlTrajectorySettings.enabled) return

        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return
        val world = minecraft.level ?: return
        val mainHand = player.mainHandItem
        val offHand = player.offhandItem
        if (!mainHand.`is`(Items.ENDER_PEARL) && !offHand.`is`(Items.ENDER_PEARL)) return
        val state = context!!.levelState() ?: return
        val poseStack = context.poseStack() ?: return
        val collector = context.submitNodeCollector() ?: return
        val result = PearlTrajectoryPhysics.calculate(world, CollisionContext.of(player), player.x, player.y, player.z,
            player.eyeHeight, player.yRot, player.xRot)
        if (result.points.size < 2) return
        val camera = state.cameraRenderState.pos
        val color = PearlTrajectorySettings.color

        // The simulation creates a fresh list and never changes it after returning.
        val points = result.points
        poseStack.pushPose()
        poseStack.translate(-camera.x, -camera.y, -camera.z)
        collector.submitCustomGeometry(poseStack, RenderTypes.lines()) { pose, consumer ->
            drawTrajectoryLine(pose.pose(), consumer, points, color)
        }
        val hit = result.hit
        if (hit != null) {
            val impact = result.impactPosition ?: hit.location
            collector.submitCustomGeometry(poseStack, impactRenderType) { pose, consumer ->
                renderImpactBox(pose.pose(), consumer, impact, color)
            }
        }
        poseStack.popPose()
    }

    private fun drawTrajectoryLine(matrix: Matrix4f, consumer: VertexConsumer, points: List<Vec3>, argb: Int) {
        val a = channel(argb, 24)
        val r = channel(argb, 16)
        val g = channel(argb, 8)
        val b = channel(argb, 0)
        for (index in 0 until points.lastIndex) {
            val start = points[index]
            val end = points[index + 1]
            val delta = end.subtract(start)
            if (delta.lengthSqr() <= 0.0000001) continue
            val normal = delta.normalize()
            consumer.addVertex(matrix, start.x.toFloat(), start.y.toFloat(), start.z.toFloat())
                .setColor(r, g, b, a)
                .setNormal(normal.x.toFloat(), normal.y.toFloat(), normal.z.toFloat()).setLineWidth(1.5f)
            consumer.addVertex(matrix, end.x.toFloat(), end.y.toFloat(), end.z.toFloat())
                .setColor(r, g, b, a)
                .setNormal(normal.x.toFloat(), normal.y.toFloat(), normal.z.toFloat()).setLineWidth(1.5f)
        }
    }

    private fun renderImpactBox(matrix: Matrix4f, consumer: VertexConsumer, position: Vec3, argb: Int) {
        val box = AABB(position.x - IMPACT_HALF_SIZE, position.y - IMPACT_HALF_SIZE, position.z - IMPACT_HALF_SIZE,
            position.x + IMPACT_HALF_SIZE, position.y + IMPACT_HALF_SIZE, position.z + IMPACT_HALF_SIZE)
        val a = channel(argb, 24)
        val r = channel(argb, 16)
        val g = channel(argb, 8)
        val b = channel(argb, 0)
        val minX = box.minX
        val minY = box.minY
        val minZ = box.minZ
        val maxX = box.maxX
        val maxY = box.maxY
        val maxZ = box.maxZ

        quad(matrix, consumer, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, maxX, minY, minZ, r, g, b, a)
        quad(matrix, consumer, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ, r, g, b, a)
        quad(matrix, consumer, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, minX, minY, maxZ, r, g, b, a)
        quad(matrix, consumer, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, minX, minY, minZ, r, g, b, a)
        quad(matrix, consumer, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, r, g, b, a)
        quad(matrix, consumer, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, minX, minY, minZ, r, g, b, a)
    }

    private fun quad(matrix: Matrix4f, consumer: VertexConsumer,
                     x1: Double, y1: Double, z1: Double, x2: Double, y2: Double, z2: Double,
                     x3: Double, y3: Double, z3: Double, x4: Double, y4: Double, z4: Double,
                     r: Float, g: Float, b: Float, a: Float) {
        consumer.addVertex(matrix, x1.toFloat(), y1.toFloat(), z1.toFloat()).setColor(r, g, b, a).setNormal(0f, 1f, 0f)
        consumer.addVertex(matrix, x2.toFloat(), y2.toFloat(), z2.toFloat()).setColor(r, g, b, a).setNormal(0f, 1f, 0f)
        consumer.addVertex(matrix, x3.toFloat(), y3.toFloat(), z3.toFloat()).setColor(r, g, b, a).setNormal(0f, 1f, 0f)
        consumer.addVertex(matrix, x4.toFloat(), y4.toFloat(), z4.toFloat()).setColor(r, g, b, a).setNormal(0f, 1f, 0f)
    }

    private fun channel(argb: Int, shift: Int): Float = (argb ushr shift and 0xFF) / 255.0f
}
