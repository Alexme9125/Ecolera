package com.ecolera.ecera.storage;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Draws the registered still texture, tint and light of the liquid from the bottom center. */
public final class StorageRenderer implements BlockEntityRenderer<StorageUnit> {
    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(StorageUnit unit) {
        return new net.minecraft.world.phys.AABB(unit.getBlockPos()).inflate(1, 1, 1).move(0, 1, 0);
    }

    @Override
    public void render(
            StorageUnit unit,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!TankMesh.visible(unit)) return;
        var fluid = BuiltInRegistries.FLUID.byId(unit.visibleFluid);
        if (fluid == null || fluid == Fluids.EMPTY) return;
        var stack = new FluidStack(fluid, unit.visibleAmount);
        var ext = IClientFluidTypeExtensions.of(fluid);
        var texture = ext.getStillTexture(stack);
        if (texture == null) texture = ext.getFlowingTexture(stack);
        if (texture == null) return;
        var sprite =
                Minecraft.getInstance()
                        .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                        .apply(texture);
        int tint = ext.getTintColor(fluid.defaultFluidState(), unit.getLevel(), unit.getBlockPos());
        int color = tint == 0 ? -1 : tint;
        boolean gas = fluid.getFluidType().isLighterThanAir();
        int packed = light | (fluid.getFluidType().getLightLevel(stack) << 4);
        var out = buffers.getBuffer(RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS));
        var entry = pose.last();
        TankMesh.draw(
                (float) unit.visibleAmount / unit.volume(),
                gas,
                (x, y, z, u, v, n) ->
                        out.addVertex(entry.pose(), x, y, z)
                                .setColor(
                                        (color >> 16) & 255,
                                        (color >> 8) & 255,
                                        color & 255,
                                        gas ? 160 : 225)
                                .setUv(
                                        sprite.getU0() + u * (sprite.getU1() - sprite.getU0()),
                                        sprite.getV0() + v * (sprite.getV1() - sprite.getV0()))
                                .setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(packed)
                                .setNormal(entry, n.getStepX(), n.getStepY(), n.getStepZ()));
    }
}
