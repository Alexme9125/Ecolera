package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraSolarHelmet;
import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.bridge.ForgeCraftingRecipeCompat;
import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Shapeless crafting recipe for upgrading a Hybrid Solar Helmet into an Ultimate Hybrid Solar
 * Helmet while preserving stored EU and custom leather dye color across normal clicks, Shift-click,
 * and crafting previews.
 */
public final class SolarHelmetUpgradeRecipe implements ForgeCraftingRecipeCompat {

    private final ShapelessRecipe delegate;

    public SolarHelmetUpgradeRecipe(ShapelessRecipe delegate) {
        this.delegate = delegate;
    }

    @Override
    public ShapelessRecipe eceraDelegate() {
        return delegate;
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return delegate.matches(container, level);
    }

    @Override
    public ItemStack eceraAssemble(
            CraftingContainer container, @Nullable RegistryAccess registryAccess) {
        ItemStack result = ForgeCompat.assembleRecipe(delegate, container, registryAccess);
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack ingredient = container.getItem(i);
            if (!ingredient.isEmpty() && ingredient.getItem() instanceof EceraSolarHelmet) {
                copyHelmetUpgradeData(ingredient, result);
                break;
            }
        }
        return result;
    }

    /**
     * Copies stored EU (and custom leather dye color when both helmets are dyeable) from any
     * source {@link EceraSolarHelmet} to any compatible target {@link EceraSolarHelmet}.
     */
    public static void copyHelmetUpgradeData(ItemStack source, ItemStack target) {
        if (source.isEmpty() || target.isEmpty()) {
            return;
        }
        if (!(source.getItem() instanceof EceraSolarHelmet sourceHelmet)
                || !(target.getItem() instanceof EceraSolarHelmet targetHelmet)) {
            return;
        }
        if (!sourceHelmet.canInheritUpgradeDataTo(target)) {
            return;
        }
        if (sourceHelmet instanceof DyeableLeatherItem srcDye
                && targetHelmet instanceof DyeableLeatherItem dstDye
                && srcDye.hasCustomColor(source)) {
            dstDye.setColor(target, srcDye.getColor(source));
        }
        double priorEu = sourceHelmet.eceraStored(source);
        if (priorEu > 0.0) {
            targetHelmet.eceraSetStored(target, priorEu);
        }
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return delegate.canCraftInDimensions(width, height);
    }

    @Override
    public ItemStack eceraResultItem(@Nullable RegistryAccess registryAccess) {
        return ForgeCompat.recipeResultItem(delegate, registryAccess);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return delegate.getIngredients();
    }

    @Override
    public String getGroup() {
        return delegate.getGroup();
    }

    @Override
    public ResourceLocation getId() {
        return delegate.getId();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SolarKineticRegistry.SOLAR_HELMET_UPGRADE_SERIALIZER.get();
    }

    /** JSON and network serializer delegating shapeless fields to vanilla's shapeless serializer. */
    public static final class Serializer implements RecipeSerializer<SolarHelmetUpgradeRecipe> {

        @Override
        public SolarHelmetUpgradeRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new SolarHelmetUpgradeRecipe(
                    RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, json));
        }

        @Override
        public @Nullable SolarHelmetUpgradeRecipe fromNetwork(
                ResourceLocation id, FriendlyByteBuf buf) {
            ShapelessRecipe inner = RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buf);
            return inner == null ? null : new SolarHelmetUpgradeRecipe(inner);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, SolarHelmetUpgradeRecipe recipe) {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf, recipe.delegate);
        }
    }
}
