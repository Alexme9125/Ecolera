package com.ecolera.ecera.storage;

import com.ecolera.ecera.bridge.ForgeCompat;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;

/** Draws the registered still texture, tint and light of the liquid from the bottom center. */
public final class StorageRenderer implements BlockEntityRenderer<StorageUnit> {
    @Override
    public void render(
            StorageUnit unit,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!TankMesh.visible(unit)) return;
        var fluid = ForgeCompat.fluidByRegistryId(unit.visibleFluid);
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
                        out.vertex(entry.pose(), x, y, z)
                                .color(
                                        (color >> 16) & 255,
                                        (color >> 8) & 255,
                                        color & 255,
                                        gas ? 160 : 225)
                                .uv(
                                        sprite.getU0() + u * (sprite.getU1() - sprite.getU0()),
                                        sprite.getV0() + v * (sprite.getV1() - sprite.getV0()))
                                .overlayCoords(OverlayTexture.NO_OVERLAY)
                                .uv2(packed)
                                .normal(entry.normal(), n.getStepX(), n.getStepY(), n.getStepZ())
                                .endVertex());
    }
}
