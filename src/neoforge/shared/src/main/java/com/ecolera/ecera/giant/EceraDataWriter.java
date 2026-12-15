package com.ecolera.ecera.giant;

import net.minecraft.core.component.DataComponentPatch;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

/**
 * Version-independent write facade for persisting Ecolera BlockEntity state across
 * NeoForge 1.21.1 ({@code CompoundTag}) and 26.x ({@code ValueOutput}).
 */
public interface EceraDataWriter {

    void putInt(String key, int value);

    void putLong(String key, long value);

    void putBoolean(String key, boolean value);

    void putString(String key, String value);

    void putIntArray(String key, int[] values);

    /** Persist non-default fluid data together with its registry ID and volume. */
    default void putFluidComponents(String key, DataComponentPatch components) {
        if (!components.isEmpty()) throw new UnsupportedOperationException("Fluid components");
    }

    void putItems(String key, NonNullList<ItemStack> items);
}
