package com.ecolera.ecera.gas;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

/** A transferable bucket that cannot empty into a world block, including from a dispenser. */
final class GasBucketItem extends BucketItem {
    GasBucketItem(Fluid fluid, Properties properties) {
        super(fluid, properties);
    }

    @Override
    public boolean emptyContents(
            Player player, Level level, BlockPos pos, BlockHitResult hit, ItemStack container) {
        return false;
    }

    // The loader only supplies a fluid handler automatically for the exact BucketItem class.
    static void registerCapabilities(RegisterCapabilitiesEvent event, Item... buckets) {
        event.registerItem(
                Capabilities.FluidHandler.ITEM,
                (stack, context) -> new FluidBucketWrapper(stack),
                buckets);
    }
}
