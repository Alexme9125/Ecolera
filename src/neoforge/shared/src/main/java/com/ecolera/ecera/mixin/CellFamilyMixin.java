package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraExternalRecipes;
import com.machinera.mhera.logistics.CellFamily;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends Machinera's {@link CellFamily} lookup, admission, and full-cell mapping tables to support
 * Ecolera's named basic and universal fluid cells without mutating Machinera's own item registration
 * loop.
 */
@Mixin(value = CellFamily.class, remap = false)
public abstract class CellFamilyMixin {

    @Inject(method = "itemPath", at = @At("HEAD"), cancellable = true)
    private static void ecera$preserveExternalCellId(
            String id, CallbackInfoReturnable<String> cir) {
        if (EceraExternalRecipes.isNamedCell(id)) {
            cir.setReturnValue(id);
        }
    }

    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void ecera$resolveExternalCellFamily(
            String path, CallbackInfoReturnable<CellFamily> cir) {
        Boolean basic = EceraExternalRecipes.isBasicNamedCell(path);
        if (basic != null) {
            cir.setReturnValue(basic ? CellFamily.BASIC : CellFamily.UNIVERSAL);
        }
    }

    @Inject(method = "admits", at = @At("RETURN"), cancellable = true)
    private void ecera$admitExternalBasicFluids(
            String liquid, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()
                && (Object) this == CellFamily.BASIC
                && EceraExternalRecipes.basicCellAdmits(liquid)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "resultingPath", at = @At("HEAD"), cancellable = true)
    private void ecera$resolveExternalNamedCellPath(
            String liquid, int amount, CallbackInfoReturnable<String> cir) {
        if (amount == CellFamily.CAPACITY) {
            String cellId =
                    EceraExternalRecipes.namedCellForFluid(
                            (Object) this == CellFamily.BASIC, liquid);
            if (cellId != null) {
                cir.setReturnValue(cellId);
            }
        }
    }
}
