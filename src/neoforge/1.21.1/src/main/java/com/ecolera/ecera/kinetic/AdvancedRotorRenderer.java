package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.config.EceraConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/**
 * NeoForge 1.21.1 3D spinning rotor renderer for Advanced Wind &amp; Water Kinetic Generators,
 * dynamically resolving arbitrary {@code namespace:path} blade textures from {@link EceraRotorDefinition}.
 */
public final class AdvancedRotorRenderer
        implements BlockEntityRenderer<AdvancedKineticBlockEntity> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            ResourceLocation.parse(EceraRotorRegistry.IRON.textureLocation());

    private final AdvancedRotorModel model = new AdvancedRotorModel();
    private final Map<String, RenderType> layers = new ConcurrentHashMap<>();

    public AdvancedRotorRenderer(BlockEntityRendererProvider.Context context) {}

    private RenderType layerFor(EceraRotorDefinition def) {
        return layers.computeIfAbsent(
                def.textureLocation(),
                loc -> {
                    ResourceLocation parsed = ResourceLocation.tryParse(loc);
                    return RenderType.entityCutout(parsed != null ? parsed : FALLBACK_TEXTURE);
                });
    }

    @Override
    public void render(
            AdvancedKineticBlockEntity be,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int packedLight,
            int overlay) {
        EceraRotorDefinition def = be.getVisualRotorDefinition();
        var level = be.getLevel();
        if (def == null || level == null) {
            return;
        }
        float angle = model.angle(be, def, partialTick, EceraConfig.enableRotorRenderAnimation());
        Direction face = be.getRotorFace();
        var parts = model.parts(be.isWaterType(), def);
        var vertices = buffers.getBuffer(layerFor(def));
        int light = LevelRenderer.getLightColor(level, be.getBlockPos().relative(face));

        pose.pushPose();
        AdvancedRotorModel.translateToHub(pose, face);
        pose.mulPose(
                face.getAxis().isVertical()
                        ? Axis.XP.rotationDegrees(-90.0f * face.getStepY())
                        : Axis.YP.rotationDegrees(-face.toYRot()));
        parts.shaft().render(pose, vertices, light, overlay);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        parts.wheel().render(pose, vertices, light, overlay);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(AdvancedKineticBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(AdvancedKineticBlockEntity be) {
        return AdvancedRotorModel.renderBounds(be);
    }
}
