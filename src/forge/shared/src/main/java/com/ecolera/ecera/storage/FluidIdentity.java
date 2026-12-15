package com.ecolera.ecera.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;

record FluidIdentity(Fluid fluid, CompoundTag tag) {
    static FluidIdentity of(FluidStack stack) {
        return new FluidIdentity(stack.getFluid(), stack.hasTag() ? stack.getTag().copy() : null);
    }

    FluidStack stack(int amount) {
        return new FluidStack(fluid, amount, tag == null ? null : tag.copy());
    }
}
