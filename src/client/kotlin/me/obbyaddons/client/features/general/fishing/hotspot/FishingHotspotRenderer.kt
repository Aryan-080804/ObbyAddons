package me.obbyaddons.client.features.general.fishing.hotspot

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.renderpearl.api.pipeline.CompareOp
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import com.mojang.renderpearl.api.pipeline.ShaderType
import me.obbyaddons.ObbyAddons
import me.obbyaddons.client.config.ObbyConfig
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.network.chat.Component
import net.minecraft.util.LightCoordsUtil
import org.joml.Vector3f

internal object FishingHotspotRenderer {
    private val guideLines = createGuideLines()
    private val label = Component.literal("Hotspot")
    private var labelDistance = Long.MIN_VALUE
    private var distanceLabel = Component.empty()


    @JvmStatic
    fun init() {
        LevelRenderEvents.COLLECT_SUBMITS.register(::render)
    }

    private fun render(context: LevelRenderContext) {
        val config = ObbyConfig.get()
        if (!config.fishingHotspotEnabled || !config.fishingHotspotGuidingLine && !config.fishingHotspotWaypoint) return
        val client = Minecraft.getInstance()
        val target = FishingHotspotLocator.target(client, config) ?: return
        val player = client.player ?: return
        val camera = context.levelState().cameraRenderState
        val poses = context.poseStack()
        val collector = context.submitNodeCollector()
        val relative = target.subtract(camera.pos)
        if (config.fishingHotspotGuidingLine) {
            val start = camera.orientation.transform(Vector3f(0f, -0.12f, -0.65f))
            val direction = relative.subtract(start.x().toDouble(), start.y().toDouble(), start.z().toDouble()).normalize()
            if (direction.lengthSqr() > 0) {
                val color = config.fishingHotspotGuideColor
                collector.submitCustomGeometry(poses, guideLines) { pose, vertices ->
                    vertices.addVertex(pose.pose(), start.x(), start.y(), start.z()).setColor(color)
                        .setNormal(direction.x.toFloat(), direction.y.toFloat(), direction.z.toFloat()).setLineWidth(2f)
                    vertices.addVertex(pose.pose(), relative.x.toFloat(), relative.y.toFloat(), relative.z.toFloat())
                        .setColor(color).setNormal(direction.x.toFloat(), direction.y.toFloat(), direction.z.toFloat())
                        .setLineWidth(2f)
                }
            }
        }
        if (!config.fishingHotspotWaypoint) return

        val labelY = relative.y + 1.5
        val view = camera.viewRotationMatrix
        val depth = -(view.m02() * relative.x + view.m12() * labelY + view.m22() * relative.z)
        if (depth <= 0) return
        // Match perspective division so the label keeps its GUI size.
        val pixelsPerWorldUnit = camera.projectionMatrix.m11() * client.window.guiScaledHeight / 2.0
        val scale = (depth / pixelsPerWorldUnit * config.getFishingHotspotTextSize() / 100).toFloat()
        if (!scale.isFinite() || scale <= 0) return
        poses.pushPose()
        poses.translate(relative.x, labelY, relative.z)
        poses.rotate(camera.orientation)
        poses.scale(scale, -scale, scale)
        submitLabel(collector, poses, client.font, label, 0, config.fishingHotspotWaypointColor)
        if (config.fishingHotspotDistance) {
            val distance = Math.round(player.getEyePosition(camera.cameraEntityPartialTicks).distanceTo(target))
            if (distance != labelDistance) {
                labelDistance = distance
                distanceLabel = Component.literal("${distance}m")
            }
            submitLabel(collector, poses, client.font, distanceLabel,
                client.font.lineHeight + 1, config.fishingHotspotWaypointColor)
        }
        poses.popPose()
    }

    private fun createGuideLines(): RenderType {
        val vanilla = RenderPipelines.LINES
        val builder = RenderPipeline.builder()
            .withLocation(ObbyAddons.id("hotspot_guide"))
            .withVertexShader(vanilla.shaders.getValue(ShaderType.VERTEX))
            .withFragmentShader(vanilla.shaders.getValue(ShaderType.FRAGMENT))
            .withVertexBinding(0, checkNotNull(vanilla.getVertexFormatBinding(0)))
            .withPrimitiveTopology(vanilla.primitiveTopology)
            .withColorTargetState(checkNotNull(vanilla.colorTargetStates.first()))
            .withCull(vanilla.isCull)
            .withDepthStencilState(DepthStencilState(CompareOp.ALWAYS_PASS, false))
        vanilla.bindGroupLayouts.forEach(builder::withBindGroupLayout)
        val pipeline = RenderPipelines.register(builder.build())
        return RenderType.create("obbyaddons-hotspot-guide", RenderSetup.builder(pipeline).createRenderSetup())
    }

    private fun submitLabel(
        collector: SubmitNodeCollector, poses: PoseStack, font: Font, text: Component, y: Int, color: Int,
    ) {
        collector.submitText(poses, -font.width(text) / 2f, y.toFloat(), text.visualOrderText,
            true, Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, color, 0x60000000, 0)
    }
}
