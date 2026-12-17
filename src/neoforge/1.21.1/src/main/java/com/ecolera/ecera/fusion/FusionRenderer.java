package com.ecolera.ecera.fusion;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Full-bright ignition beams and plasma rings, rendered once per reactor. */
public final class FusionRenderer implements BlockEntityRenderer<FusionUnit> {
    private static final ResourceLocation BEAM =
            ResourceLocation.parse("ecera:textures/effect/fusion_beam.png");

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(FusionUnit unit) {
        return new net.minecraft.world.phys.AABB(unit.getBlockPos()).inflate(2);
    }

    @Override
    public void render(
            FusionUnit unit,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        int phase = FusionEffects.phase(unit);
        if (phase != 1 && phase != 2) return;
        double time = unit.getLevel().getGameTime() + (double) partial;
        var entry = pose.last();
        var out = buffers.getBuffer(RenderType.entityTranslucentCull(BEAM));
        FusionEffects.draw(
                phase,
                time,
                (x, y, z, u, v, c) ->
                        out.addVertex(entry.pose(), x, y, z)
                                .setColor(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24)
                                .setUv(u, v)
                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(15728880)
                                .setNormal(entry, 0, 1, 0));
    }
}
