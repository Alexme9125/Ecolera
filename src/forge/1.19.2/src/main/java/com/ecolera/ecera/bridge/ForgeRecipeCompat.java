package com.ecolera.ecera.bridge;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.Nullable;

/** Forge 1.19.2 {@link Recipe} signature bridge for shared recipe implementations. */
public interface ForgeRecipeCompat<C extends Container> extends Recipe<C> {

    ItemStack eceraAssemble(C container, @Nullable RegistryAccess registryAccess);

    ItemStack eceraResultItem(@Nullable RegistryAccess registryAccess);

    @Override
    default ItemStack assemble(C container) {
        return eceraAssemble(container, null);
    }

    @Override
    default ItemStack getResultItem() {
        return eceraResultItem(null);
    }
}
