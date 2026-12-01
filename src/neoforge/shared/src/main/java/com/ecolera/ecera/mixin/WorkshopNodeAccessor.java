package com.ecolera.ecera.mixin;

import com.machinera.mhera.industrial.WorkshopNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Package-crossing primitive field accessors for Machinera's {@link WorkshopNode}. */
@Mixin(value = WorkshopNode.class, remap = false)
public interface WorkshopNodeAccessor {

    @Accessor("energy")
    double ecera$energy();

    @Accessor("energy")
    void ecera$setEnergy(double energy);

    @Accessor("auxiliaryUnits")
    int ecera$auxiliaryUnits();

    @Accessor("auxiliaryUnits")
    void ecera$setAuxiliaryUnits(int auxiliaryUnits);
}
