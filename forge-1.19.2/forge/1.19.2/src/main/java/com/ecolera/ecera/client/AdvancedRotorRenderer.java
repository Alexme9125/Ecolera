package com.ecolera.ecera.client;

import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.kinetic.AdvancedKineticBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/**
 * Forge 1.19.2 3D spinning rotor BlockEntityRenderer for Advanced Wind &amp; Water Kinetic
 * Generators, dynamically resolving arbitrary {@code namespace:path} textures and lazily baking
 * 4-blade meshes from {@link EceraRotorDefinition} without {@code EnumMap} or namespace coupling.
 */
public final class AdvancedRotorRenderer
        implements BlockEntityRenderer<AdvancedKineticBlockEntity> {

    private record Parts(ModelPart shaft, ModelPart wheel) {}

    private static final double HUB_OFFSET = 0.875;
    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation(EceraRotorRegistry.IRON.textureLocation());

    private final Map<String, Parts> partsCache = new ConcurrentHashMap<>();
    private final Map<String, RenderType> layers = new ConcurrentHashMap<>();

    public AdvancedRotorRenderer(BlockEntityRendererProvider.Context ctx) {}

    private Parts partsFor(boolean water, EceraRotorDefinition def) {
        int diameter = def.diameter(water);
        String key = def.bladeWidth() + "x" + diameter;
        return partsCache.computeIfAbsent(key, ignored -> bake(def.bladeWidth(), diameter));
    }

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
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay) {
        EceraRotorDefinition def = be.getVisualRotorDefinition();
        var level = be.getLevel();
        if (def == null || level == null) {
            return;
        }
        Direction face = be.rotorFace();
        Parts parts = partsFor(be.isWater(), def);
        var vertices = buffers.getBuffer(layerFor(def));
        int light = LevelRenderer.getLightColor(level, be.getBlockPos().relative(face));

        long time = level.getGameTime();
        float speed = EceraConfig.enableRotorRenderAnimation() ? be.visualRotorSpeed() : 0.0f;
        float degPerTick = speed <= 0.0f ? 0.0f : Math.min(18.0f, 0.65f + speed / 24.0f);
        float angle = ((time + partialTick) * degPerTick) % 360.0f;

        poseStack.pushPose();
        poseStack.translate(
                0.5 + face.getStepX() * HUB_OFFSET,
                0.5 + face.getStepY() * HUB_OFFSET,
                0.5 + face.getStepZ() * HUB_OFFSET);
        poseStack.mulPose(
                face.getAxis().isVertical()
                        ? Vector3f.XP.rotationDegrees(-90.0f * face.getStepY())
                        : Vector3f.YP.rotationDegrees(-face.toYRot()));
        parts.shaft().render(poseStack, vertices, light, packedOverlay);
        poseStack.mulPose(Vector3f.ZP.rotationDegrees(angle));
        parts.wheel().render(poseStack, vertices, light, packedOverlay);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(AdvancedKineticBlockEntity be) {
        return true;
    }

    private static Parts bake(int bladeWidth, int diameter) {
        var mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild(
                "shaft",
                CubeListBuilder.create()
                        .texOffs(0, 192)
                        .addBox(-2.5f, -2.5f, -7.0f, 5.0f, 5.0f, 7.0f),
                PartPose.ZERO);

        PartDefinition wheel =
                root.addOrReplaceChild(
                        "wheel",
                        CubeListBuilder.create()
                                .texOffs(0, 208)
                                .addBox(-4.0f, -4.0f, -2.5f, 8.0f, 8.0f, 5.0f)
                                .texOffs(0, 232)
                                .addBox(-2.5f, -2.5f, 2.5f, 5.0f, 5.0f, 2.0f),
                        PartPose.ZERO);

        float width = Math.max(4, bladeWidth);
        float radiusPx = diameter * 8.0f - 0.5f;
        float length = (float) Math.sqrt(Math.max(1.0, radiusPx * radiusPx - width * width * 0.25f));
        for (int i = 0; i < 4; i++) {
            wheel.addOrReplaceChild(
                    "blade_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 0)
                            .addBox(-width / 2.0f, -length, -1.0f, width, length - 8.0f, 2.0f)
                            .texOffs(0, 176)
                            .addBox(-2.5f, -8.0f, -1.5f, 5.0f, 8.0f, 3.0f),
                    PartPose.offsetAndRotation(
                            0.0f, 0.0f, 0.0f, 0.0f, 0.24f, (float) (i * Math.PI / 2.0)));
        }

        ModelPart baked = LayerDefinition.create(mesh, 32, 256).bakeRoot();
        return new Parts(baked.getChild("shaft"), baked.getChild("wheel"));
    }
}
