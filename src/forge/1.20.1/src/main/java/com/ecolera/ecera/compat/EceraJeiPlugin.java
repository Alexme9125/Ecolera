package com.ecolera.ecera.compat;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.compat.EceraJeiRecipes.GasFuelEntry;
import com.ecolera.ecera.compat.EceraJeiRecipes.GiantMachineEntry;
import com.ecolera.ecera.compat.EceraJeiRecipes.SimpleProcessEntry;
import com.ecolera.ecera.gas.GasRegistry;
import com.ecolera.ecera.giant.GiantRegistry;
import com.ecolera.ecera.rules.WorldRules;
import com.ecolera.ecera.solar.MolecularTransformerRecipe;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Optional JEI plugin for Ecolera on Forge 1.20.1. */
@JeiPlugin
public final class EceraJeiPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return EceraJeiRecipes.UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        var hidden = WorldRules.hiddenStacks();
        if (!hidden.isEmpty()) runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hidden);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new MtCategory(gui),
                new GasGenCategory(gui),
                new SimpleProcessCategory(
                        gui,
                        EceraJeiRecipes.WATER_GAS_TYPE,
                        "jei.ecera.category.water_gas",
                        new ItemStack(GasRegistry.WATER_GAS_MACHINE.get())),
                new SimpleProcessCategory(
                        gui,
                        EceraJeiRecipes.CULTURE_TYPE,
                        "jei.ecera.category.culture_incubator",
                        new ItemStack(GasRegistry.CULTURE_INCUBATOR.get())),
                new SimpleProcessCategory(
                        gui,
                        EceraJeiRecipes.FERMENTER_TYPE,
                        "jei.ecera.category.organic_fermenter",
                        new ItemStack(GasRegistry.ORGANIC_FERMENTER.get())),
                new GiantMachineCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        EceraJeiRecipes.registerRecipes(registration);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        EceraJeiRecipes.registerRecipeCatalysts(registration);
    }

    private static final class MtCategory implements IRecipeCategory<MolecularTransformerRecipe> {
        private final IDrawable bg;
        private final IDrawable icon;

        MtCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(150, 46);
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(SolarKineticRegistry.MOLECULAR_TRANSFORMER.get()));
        }

        @Override
        public RecipeType<MolecularTransformerRecipe> getRecipeType() {
            return EceraJeiRecipes.MT_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ecera.category.molecular_transformer");
        }

        @Override
        public IDrawable getBackground() {
            return bg;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                MolecularTransformerRecipe recipe,
                IFocusGroup focuses) {
            ItemStack[] matches = recipe.input().getItems();
            List<ItemStack> inputs = new ArrayList<>();
            for (ItemStack m : matches) {
                inputs.add(EceraBridgePlatform.copyWithCount(m, recipe.inputCount()));
            }
            builder.addSlot(RecipeIngredientRole.INPUT, 12, 14).addItemStacks(inputs);
            builder.addSlot(RecipeIngredientRole.OUTPUT, 120, 14)
                    .addItemStack(recipe.resolveOutput());
        }

        @Override
        public void draw(
                MolecularTransformerRecipe recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            Component text = Component.translatable("jei.ecera.energy_cost", recipe.energy());
            graphics.drawString(font, text, 38, 18, 0xFF334455, false);
        }
    }

    private static final class GasGenCategory implements IRecipeCategory<GasFuelEntry> {
        private final IDrawable bg;
        private final IDrawable icon;

        GasGenCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(160, 40);
            this.icon = gui.createDrawableItemStack(new ItemStack(GasRegistry.GAS_GENERATOR.get()));
        }

        @Override
        public RecipeType<GasFuelEntry> getRecipeType() {
            return EceraJeiRecipes.GAS_GEN_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ecera.category.gas_generator");
        }

        @Override
        public IDrawable getBackground() {
            return bg;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder, GasFuelEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 12)
                    .addIngredient(ForgeTypes.FLUID_STACK, recipe.fluid())
                    .setFluidRenderer(1000, false, 16, 16);
        }

        @Override
        public void draw(
                GasFuelEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            Component text =
                    Component.translatable(
                            "jei.ecera.fuel_output", recipe.fePerBucket(), recipe.fePerTick());
            graphics.drawString(font, text, 34, 16, 0xFF334455, false);
        }
    }

    private static final class SimpleProcessCategory implements IRecipeCategory<SimpleProcessEntry> {
        private final RecipeType<SimpleProcessEntry> type;
        private final String titleKey;
        private final IDrawable bg;
        private final IDrawable icon;

        SimpleProcessCategory(
                IGuiHelper gui,
                RecipeType<SimpleProcessEntry> type,
                String titleKey,
                ItemStack iconStack) {
            this.type = type;
            this.titleKey = titleKey;
            this.bg = gui.createBlankDrawable(150, 44);
            this.icon = gui.createDrawableItemStack(iconStack);
        }

        @Override
        public RecipeType<SimpleProcessEntry> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return Component.translatable(titleKey);
        }

        @Override
        public IDrawable getBackground() {
            return bg;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder, SimpleProcessEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 14).addItemStacks(recipe.inputItems());
            builder.addSlot(RecipeIngredientRole.INPUT, 34, 14)
                    .addIngredient(ForgeTypes.FLUID_STACK, recipe.inputFluid())
                    .setFluidRenderer(Math.max(100, recipe.inputFluid().getAmount()), false, 16, 16);
            builder.addSlot(RecipeIngredientRole.OUTPUT, 120, 14)
                    .addIngredient(ForgeTypes.FLUID_STACK, recipe.outputFluid())
                    .setFluidRenderer(
                            Math.max(100, recipe.outputFluid().getAmount()), false, 16, 16);
        }

        @Override
        public void draw(
                SimpleProcessEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            Component text = Component.translatable("jei.ecera.energy_cost", recipe.feCost());
            graphics.drawString(font, text, 58, 18, 0xFF334455, false);
        }
    }

    private static final class GiantMachineCategory implements IRecipeCategory<GiantMachineEntry> {
        private final IDrawable bg;
        private final IDrawable icon;

        GiantMachineCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(176, 48);
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(GiantRegistry.GIANT_MACERATOR_UNIT.get()));
        }

        @Override
        public RecipeType<GiantMachineEntry> getRecipeType() {
            return EceraJeiRecipes.GIANT_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ecera.category.giant_machine");
        }

        @Override
        public IDrawable getBackground() {
            return bg;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder, GiantMachineEntry entry, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 8).addItemStack(entry.unitCube());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 152, 8).addItemStack(entry.sourceIcon());
        }

        @Override
        public void draw(
                GiantMachineEntry entry,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, EceraJeiRecipes.giantSpecLine(entry), 6, 28, 0xFF334455, false);
            graphics.drawString(font, EceraJeiRecipes.giantPowerLine(entry), 6, 38, 0xFF334455, false);
        }
    }
}
