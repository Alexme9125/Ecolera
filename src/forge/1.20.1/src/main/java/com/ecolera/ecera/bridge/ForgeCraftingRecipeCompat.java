package com.ecolera.ecera.bridge;

import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** Forge 1.20.1 {@link CraftingRecipe} signature bridge for shared crafting recipes. */
public interface ForgeCraftingRecipeCompat
        extends ForgeRecipeCompat<CraftingContainer>, CraftingRecipe {

    ShapelessRecipe eceraDelegate();

    @Override
    default CraftingBookCategory category() {
        return eceraDelegate().category();
    }
}
