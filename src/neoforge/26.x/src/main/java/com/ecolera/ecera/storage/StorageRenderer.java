package com.ecolera.ecera.storage;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Extracts just the tank surface and tint before the deferred 26.x render pass. */
public final class StorageRenderer
        implements BlockEntityRenderer<StorageUnit, StorageRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        TextureAtlasSprite sprite;
        int color, light;
        float fill;
        boolean gas;
    }

    @Override
    public AABB getRenderBoundingBox(StorageUnit unit) {
        return new AABB(unit.getBlockPos()).inflate(1, 1, 1).move(0, 1, 0);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(
            StorageUnit unit, State state, float tick, Vec3 camera, CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(unit, state, tick, camera, crumbling);
        state.sprite = null;
        if (!TankMesh.visible(unit)) return;
        var fluid = BuiltInRegistries.FLUID.byId(unit.visibleFluid);
        if (fluid == null || fluid == Fluids.EMPTY) return;
        var fs = fluid.defaultFluidState();
        var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fs);
        if (model.stillMaterial() == null) return;
        state.sprite = model.stillMaterial().sprite();
        var tint = model.fluidTintSource();
        int color = tint == null ? -1 : tint.color(fs);
        if (tint == null && model.tintSource() != null)
            color = model.tintSource().color(fs.createLegacyBlock());
        state.color = fluid == Fluids.WATER && (color & 0xffffff) == 0xffffff ? 0xff3f76e4 : color;
        state.fill = (float) unit.visibleAmount / unit.volume();
        state.gas = fluid.getFluidType().isLighterThanAir();
        var stack = new net.neoforged.neoforge.fluids.FluidStack(fluid, unit.visibleAmount);
        state.light = state.lightCoords | (fluid.getFluidType().getLightLevel(stack) << 4);
    }

    @Override
    public void submit(
            State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var sprite = state.sprite;
        if (sprite == null) return;
        int color = state.color, light = state.light;
        float fill = state.fill;
        boolean gas = state.gas;
        collector.submitCustomGeometry(
                pose,
                RenderTypes.entityTranslucentCullItemTarget(TextureAtlas.LOCATION_BLOCKS),
                (entry, out) ->
                        TankMesh.draw(
                                fill,
                                gas,
                                (x, y, z, u, v, n) ->
                                        out.addVertex(entry.pose(), x, y, z)
                                                .setColor(
                                                        (color >> 16) & 255,
                                                        (color >> 8) & 255,
                                                        color & 255,
                                                        gas ? 160 : 225)
                                                .setUv(
                                                        sprite.getU0()
                                                                + u
                                                                        * (sprite.getU1()
                                                                                - sprite.getU0()),
                                                        sprite.getV0()
                                                                + v
                                                                        * (sprite.getV1()
                                                                                - sprite.getV0()))
                                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                                .setLight(light)
                                                .setNormal(
                                                        entry,
                                                        n.getStepX(),
                                                        n.getStepY(),
                                                        n.getStepZ())));
    }
}
