package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraCellHelper;
import com.ecolera.ecera.bridge.EceraExternalRecipes;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import com.machinera.mhera.logistics.TransportPlatform;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Integrates Ecolera's named fluid cells with Machinera Forge 1.19.2's {@link TransportPlatform}
 * container helpers so tanks, pipes, canners, and crafting remainders recognize them natively.
 */
@Mixin(value = TransportPlatform.class, remap = false)
public final class TransportPlatformMixin {

    @Shadow
    private static CellFamily.Contents measure(FluidStack fluid) {
        throw new AssertionError();
    }

    @Inject(method = "cellContents", at = @At("HEAD"), cancellable = true)
    private static void ecera$cellContentsForExternalNamedCell(
            ItemStack cell, CallbackInfoReturnable<CellFamily.Contents> cir) {
        if (!cell.isEmpty()
                && !(cell.getItem() instanceof CellItem)
                && EceraExternalRecipes.isNamedCell(EceraBridgePlatform.itemId(cell))) {
            cir.setReturnValue(measure(EceraCellHelper.readContents(cell)));
        }
    }

    @Inject(method = "emptyCellRemainder", at = @At("HEAD"), cancellable = true)
    private static void ecera$emptyRemainderForExternalNamedCell(
            ItemStack cell, CallbackInfoReturnable<ItemStack> cir) {
        if (!cell.isEmpty()
                && !(cell.getItem() instanceof CellItem)
                && EceraExternalRecipes.isNamedCell(EceraBridgePlatform.itemId(cell))) {
            ItemStack single = EceraBridgePlatform.copyWithCount(cell, 1);
            cir.setReturnValue(EceraCellHelper.withContents(single, FluidStack.EMPTY));
        }
    }
}
