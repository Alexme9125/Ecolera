package com.ecolera.ecera.giant;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

/**
 * Version-independent read facade for restoring Ecolera BlockEntity state across
 * NeoForge 1.21.1 ({@code CompoundTag}) and 26.x ({@code ValueInput}).
 */
public interface EceraDataReader {

    int getInt(String key, int defaultValue);

    double getDouble(String key, double defaultValue);

    boolean getBoolean(String key, boolean defaultValue);

    String getString(String key, String defaultValue);

    int[] getIntArray(String key, int expectedLength);

    void loadItems(String key, NonNullList<ItemStack> target);
}
