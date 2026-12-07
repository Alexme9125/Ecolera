package com.ecolera.ecera.bridge;

import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** Forge 1.19.2 {@link CraftingRecipe} signature bridge for shared crafting recipes. */
public interface ForgeCraftingRecipeCompat
        extends ForgeRecipeCompat<CraftingContainer>, CraftingRecipe {

    ShapelessRecipe eceraDelegate();
}
