package com.ecolera.ecera.fusion;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Full-bright ignition beams and plasma rings, rendered once per reactor. */
public final class FusionRenderer implements BlockEntityRenderer<FusionUnit, FusionRenderer.State> {
    private static final Identifier BEAM =
            Identifier.parse("ecera:textures/effect/fusion_beam.png");

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(FusionUnit unit) {
        return new net.minecraft.world.phys.AABB(unit.getBlockPos()).inflate(2);
    }

    /** Immutable input for each deferred draw is captured from this state. */
    public static final class State extends BlockEntityRenderState {
        int phase;
        double time;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(
            FusionUnit unit, State state, float partial, Vec3 camera, CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(unit, state, partial, camera, crumbling);
        state.phase = FusionEffects.phase(unit);
        if (state.phase != 0) state.time = unit.getLevel().getGameTime() + (double) partial;
    }

    @Override
    public void submit(
            State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int phase = state.phase;
        if (phase != 1 && phase != 2) return;
        double time = state.time;
        collector.submitCustomGeometry(
                pose,
                RenderTypes.entityTranslucentCullItemTarget(BEAM),
                (entry, out) ->
                        FusionEffects.draw(
                                phase,
                                time,
                                (x, y, z, u, v, c) ->
                                        out.addVertex(entry.pose(), x, y, z)
                                                .setColor(
                                                        c >> 16 & 255,
                                                        c >> 8 & 255,
                                                        c & 255,
                                                        c >>> 24)
                                                .setUv(u, v)
                                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                                .setLight(15728880)
                                                .setNormal(entry, 0, 1, 0)));
    }
}
