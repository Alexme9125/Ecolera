package com.ecolera.ecera.bridge;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.Nullable;

/** Forge 1.20.1 {@link Recipe} signature bridge for shared recipe implementations. */
public interface ForgeRecipeCompat<C extends Container> extends Recipe<C> {

    ItemStack eceraAssemble(C container, @Nullable RegistryAccess registryAccess);

    ItemStack eceraResultItem(@Nullable RegistryAccess registryAccess);

    @Override
    default ItemStack assemble(C container, RegistryAccess registryAccess) {
        return eceraAssemble(container, registryAccess);
    }

    @Override
    default ItemStack getResultItem(RegistryAccess registryAccess) {
        return eceraResultItem(registryAccess);
    }
}
