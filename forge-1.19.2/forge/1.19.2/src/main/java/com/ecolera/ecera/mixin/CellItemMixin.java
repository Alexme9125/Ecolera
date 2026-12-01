package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraExternalRecipes;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Integrates Ecolera's named 1000 mB fluid cells with Machinera Forge 1.19.2's {@link CellItem},
 * preserving full bidirectional conversion with {@code mhera:fluid_cell} and {@code mhera:empty_cell}.
 */
@Mixin(value = CellItem.class, remap = false)
public final class CellItemMixin {

    @Inject(method = "path", at = @At("HEAD"), cancellable = true)
    private static void ecera$externalCellPath(ItemStack stack, CallbackInfoReturnable<String> cir) {
        if (!(stack.getItem() instanceof CellItem)) {
            String id = EceraBridgePlatform.itemId(stack);
            if (EceraExternalRecipes.isNamedCell(id)) {
                cir.setReturnValue(id);
            }
        }
    }

    @Inject(method = "contents", at = @At("RETURN"), cancellable = true)
    private static void ecera$readExternalNamedCellFluid(
            ItemStack stack, CallbackInfoReturnable<FluidStack> cir) {
        if (!cir.getReturnValue().isEmpty()) {
            return;
        }
        String fluidId = EceraExternalRecipes.fluidForNamedCell(EceraBridgePlatform.itemId(stack));
        if (fluidId != null) {
            cir.setReturnValue(EceraBridgePlatform.fluidStack(fluidId, CellFamily.CAPACITY));
        }
    }

    @Inject(method = "withContents", at = @At("RETURN"))
    private static void ecera$stripRedundantNamedCellNbt(
            ItemStack stack, FluidStack fluid, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result.isEmpty()
                || fluid.isEmpty()
                || fluid.hasTag()
                || fluid.getAmount() != CellFamily.CAPACITY) {
            return;
        }
        String expectedFluid =
                EceraExternalRecipes.fluidForNamedCell(EceraBridgePlatform.itemId(result));
        if (expectedFluid != null && expectedFluid.equals(EceraBridgePlatform.fluidId(fluid))) {
            if (result.getTag() != null) {
                result.removeTagKey("Fluid");
            }
        }
    }

    @Inject(method = "retype", at = @At("HEAD"), cancellable = true)
    private static void ecera$retypeExternalNamedCell(
            ItemStack stack, String target, CallbackInfoReturnable<ItemStack> cir) {
        if (target == null || target.indexOf(':') < 0) {
            return;
        }
        CompoundTag saved = stack.save(new CompoundTag());
        saved.putString("id", target);
        saved.putByte("Count", (byte) 1);
        cir.setReturnValue(ItemStack.of(saved));
    }
}
