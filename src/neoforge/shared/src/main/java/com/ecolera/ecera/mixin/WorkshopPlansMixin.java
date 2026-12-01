package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.machinera.mhera.logistics.TransportPlatform;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Guards Machinera's {@code WorkshopPlans#matches} so a universal fluid cell ({@code mhera:fluid_cell})
 * that already holds encoded fluid cannot be accepted or consumed as an empty cell container in
 * solid/classic/bottle canning recipes.
 */
@Mixin(targets = "com.machinera.mhera.industrial.WorkshopPlans", remap = false)
public final class WorkshopPlansMixin {

    @Inject(method = "matches", at = @At("RETURN"), cancellable = true)
    private static void ecera$requireEmptyUniversalCellForCanning(
            ItemStack item, @Coerce Object expected, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()
                && "mhera:fluid_cell".equals(EceraBridgePlatform.itemId(item))
                && TransportPlatform.cellContainsFluid(item)) {
            cir.setReturnValue(false);
        }
    }
}
