package me.obbyaddons.client.features.general.fishing.hotspot;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import me.obbyaddons.ObbyAddons;
import me.obbyaddons.client.config.ObbyConfig;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class FishingHotspotRenderer {

    private static final RenderType GUIDE_LINES = createGuideLines();
    private static final Component LABEL = Component.literal("Hotspot");

    private FishingHotspotRenderer() {
    }

    static void init() {
        LevelRenderEvents.COLLECT_SUBMITS.register(FishingHotspotRenderer::render);
    }

    private static void render(LevelRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        Vec3 target = FishingHotspotLocator.target(client);
        if (target == null || client.player == null) {
            return;
        }

        ObbyConfig config = ObbyConfig.get();
        var camera = context.levelState().cameraRenderState;
        PoseStack poses = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        Vec3 relative = target.subtract(camera.pos);
        if (config.fishingHotspotGuidingLine) {
            Vector3f start = camera.orientation.transform(new Vector3f(0, -0.12f, -0.65f));
            Vec3 direction = relative.subtract(start.x(), start.y(), start.z()).normalize();
            if (direction.lengthSqr() > 0) {
                int color = config.fishingHotspotGuideColor;
                collector.submitCustomGeometry(poses, GUIDE_LINES, (pose, vertices) -> {
                    vertices.addVertex(pose.pose(), start.x(), start.y(), start.z()).setColor(color)
                            .setNormal((float) direction.x, (float) direction.y, (float) direction.z).setLineWidth(2);
                    vertices.addVertex(pose.pose(), (float) relative.x, (float) relative.y, (float) relative.z)
                            .setColor(color).setNormal((float) direction.x, (float) direction.y, (float) direction.z)
                            .setLineWidth(2);
                });
            }
        }

        if (!config.fishingHotspotWaypoint) {
            return;
        }
        double labelY = relative.y + 1.5;
        var view = camera.viewRotationMatrix;
        double depth = -(view.m02() * relative.x + view.m12() * labelY + view.m22() * relative.z);
        if (depth <= 0) {
            return;
        }

        // Perspective divides by view depth. Scale by that same depth to keep a fixed GUI size.
        double pixelsPerWorldUnit = camera.projectionMatrix.m11() * client.getWindow().getGuiScaledHeight() / 2.0;
        float scale = (float) (depth / pixelsPerWorldUnit * config.getFishingHotspotTextSize() / 100);
        if (!Float.isFinite(scale) || scale <= 0) {
            return;
        }
        poses.pushPose();
        poses.translate(relative.x, labelY, relative.z);
        poses.rotate(camera.orientation);
        poses.scale(scale, -scale, scale);
        submitLabel(collector, poses, client.font, LABEL, 0, config.fishingHotspotWaypointColor);
        if (config.fishingHotspotDistance) {
            long distance = Math.round(client.player.getEyePosition(camera.cameraEntityPartialTicks).distanceTo(target));
            submitLabel(collector, poses, client.font, Component.literal(distance + "m"),
                    client.font.lineHeight + 1, config.fishingHotspotWaypointColor);
        }
        poses.popPose();
    }

    private static RenderType createGuideLines() {
        RenderPipeline vanilla = RenderPipelines.LINES;
        var builder = RenderPipeline.builder()
                .withLocation(ObbyAddons.id("hotspot_guide"))
                .withVertexShader(vanilla.getShaders().get(ShaderType.VERTEX))
                .withFragmentShader(vanilla.getShaders().get(ShaderType.FRAGMENT))
                .withVertexBinding(0, vanilla.getVertexFormatBinding(0))
                .withPrimitiveTopology(vanilla.getPrimitiveTopology())
                .withColorTargetState(vanilla.getColorTargetStates().getFirst())
                .withCull(vanilla.isCull())
                .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false));
        vanilla.getBindGroupLayouts().forEach(builder::withBindGroupLayout);
        RenderPipeline pipeline = RenderPipelines.register(builder.build());
        return RenderType.create("obbyaddons-hotspot-guide", RenderSetup.builder(pipeline).createRenderSetup());
    }

    private static void submitLabel(SubmitNodeCollector collector, PoseStack poses, Font font,
                                    Component text, int y, int color) {
        collector.submitText(poses, -font.width(text) / 2f, y, text.getVisualOrderText(),
                true, Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, color, 0x60000000, 0);
    }
}
