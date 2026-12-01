package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraKineticSource;
import com.machinera.mhera.industrial.WorkshopNode;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bridges Machinera's {@code WorkshopKinetic} so {@code mhera:kinetic_generator} draws KU natively from
 * any adjacent {@link EceraKineticSource} block entity (Ecolera's 6 advanced wind/water kinetic
 * generators).
 *
 * <p>Vanilla Machinera wind/water rotor durability, wear, and tooltips are implemented natively by
 * base Machinera and are not duplicated here.
 */
@Mixin(targets = "com.machinera.mhera.industrial.WorkshopKinetic", remap = false)
public final class WorkshopKineticMixin {

    @Inject(method = "convert", at = @At("HEAD"), cancellable = true)
    private static void ecera$convertExternalKineticSource(
            WorkshopNode node,
            ServerLevel level,
            Direction facing,
            CallbackInfoReturnable<Boolean> cir) {
        var pos = node.getBlockPos().relative(facing);
        if (!level.hasChunkAt(pos)) {
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof EceraKineticSource source)) {
            return;
        }
        var accessor = (WorkshopNodeAccessor) (Object) node;
        var reading = node.bufferedEu();
        int room = (int) ((reading.capacity() - reading.stored()) * 4.0);
        if (room <= 0) {
            accessor.ecera$setAuxiliaryUnits(0);
            cir.setReturnValue(false);
            return;
        }
        int obtained =
                Math.max(
                        0,
                        Math.min(room, source.eceraDrawKinetic(level, facing.getOpposite(), room)));
        accessor.ecera$setAuxiliaryUnits(obtained);
        if (obtained <= 0) {
            cir.setReturnValue(false);
            return;
        }
        accessor.ecera$setEnergy(reading.stored() + obtained * 0.25);
        node.setChanged();
        cir.setReturnValue(true);
    }
}
