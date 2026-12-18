package com.ecolera.ecera.compat;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.gas.CultureIncubatorScreen;
import com.ecolera.ecera.gas.GasFurnaceScreen;
import com.ecolera.ecera.gas.GasGeneratorScreen;
import com.ecolera.ecera.gas.OrganicFermenterScreen;
import com.ecolera.ecera.gas.WaterGasMachineScreen;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantMachineScreen;
import com.ecolera.ecera.rules.WorldRules;
import com.ecolera.ecera.solar.EceraDataSync;
import com.ecolera.ecera.solar.MolecularTransformerScreen;
import com.ecolera.ecera.solar.SolarKineticModule;
import java.util.Collection;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * NeoForge 1.21.1 JEI plugin for Ecolera.
 *
 * <p>Loaded exclusively by JEI via {@code @JeiPlugin} when JEI is installed.
 */
@JeiPlugin
public final class EceraJeiPlugin implements IModPlugin {

    private static final ResourceLocation PLUGIN_UID = rl("jei_plugin");

    private static final ResourceLocation TEX_MT = rl("textures/gui/molecular_transformer.png");
    private static final ResourceLocation TEX_WATER_GAS = rl("textures/gui/water_gas_machine.png");
    private static final ResourceLocation TEX_GAS_FURNACE = rl("textures/gui/gas_furnace.png");
    private static final ResourceLocation TEX_GAS_GEN = rl("textures/gui/gas_generator.png");
    private static final ResourceLocation TEX_CULTURE = rl("textures/gui/culture_incubator.png");
    private static final ResourceLocation TEX_FERMENTER = rl("textures/gui/organic_fermenter.png");
    private static final ResourceLocation TEX_GIANT = rl("textures/gui/giant_machine.png");

    public static final RecipeType<CompatRecipes.MtEntry> MT_TYPE =
            RecipeType.create(
                    Ecolera.MOD_ID, "molecular_transformer", CompatRecipes.MtEntry.class);

    public static final RecipeType<CompatRecipes.FluidProcessEntry> WATER_GAS_TYPE =
            RecipeType.create(
                    Ecolera.MOD_ID, "water_gas", CompatRecipes.FluidProcessEntry.class);

    public static final RecipeType<CompatRecipes.GasFurnaceFuelEntry> GAS_FURNACE_TYPE =
            RecipeType.create(
                    Ecolera.MOD_ID, "gas_furnace", CompatRecipes.GasFurnaceFuelEntry.class);

    public static final RecipeType<CompatRecipes.GasGenFuelEntry> GAS_GEN_TYPE =
            RecipeType.create(
                    Ecolera.MOD_ID, "gas_generator", CompatRecipes.GasGenFuelEntry.class);

    public static final RecipeType<CompatRecipes.FluidProcessEntry> CULTURE_TYPE =
            RecipeType.create(
                    Ecolera.MOD_ID, "culture_incubator", CompatRecipes.FluidProcessEntry.class);

    public static final RecipeType<CompatRecipes.FermenterEntry> FERMENTER_TYPE =
            RecipeType.create(
                    Ecolera.MOD_ID, "organic_fermenter", CompatRecipes.FermenterEntry.class);

    public static final RecipeType<CompatRecipes.Ic2BridgeEntry> IC2_RECIPES_TYPE =
            RecipeType.create(
                    Ecolera.MOD_ID, "mhera_recipes", CompatRecipes.Ic2BridgeEntry.class);

    public static final RecipeType<CompatRecipes.GiantMachineEntry> GIANT_MACHINE_TYPE =
            RecipeType.create(
                    Ecolera.MOD_ID, "giant_machine", CompatRecipes.GiantMachineEntry.class);

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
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
                new FluidProcessCategory(
                        gui,
                        WATER_GAS_TYPE,
                        Component.translatable("jei.ecera.category.water_gas"),
                        new ItemStack(GiantGasModule.WATER_GAS_MACHINE.get()),
                        TEX_WATER_GAS),
                new GasFurnaceCategory(gui),
                new GasGenCategory(gui),
                new FluidProcessCategory(
                        gui,
                        CULTURE_TYPE,
                        Component.translatable("jei.ecera.category.culture_incubator"),
                        new ItemStack(GiantGasModule.CULTURE_INCUBATOR.get()),
                        TEX_CULTURE),
                new FermenterCategory(gui),
                new Ic2BridgeCategory(gui),
                new GiantMachineCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        registration.addRecipes(MT_TYPE, CompatRecipes.molecularTransformerRecipes(level));
        registration.addRecipes(WATER_GAS_TYPE, CompatRecipes.waterGasRecipes());
        registration.addRecipes(GAS_FURNACE_TYPE, CompatRecipes.gasFurnaceFuelRecipes());
        registration.addRecipes(GAS_GEN_TYPE, CompatRecipes.gasGeneratorFuelRecipes());
        registration.addRecipes(CULTURE_TYPE, CompatRecipes.cultureIncubatorRecipes());
        registration.addRecipes(FERMENTER_TYPE, CompatRecipes.organicFermenterRecipes());
        registration.addRecipes(IC2_RECIPES_TYPE, CompatRecipes.ic2BridgeRecipes());
        registration.addRecipes(GIANT_MACHINE_TYPE, CompatRecipes.giantMachineEntries());

        for (CompatRecipes.InfoPage page : CompatRecipes.infoPages()) {
            if (!page.items().isEmpty()) {
                registration.addItemStackInfo(
                        page.items(), page.lines().toArray(Component[]::new));
            }
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
                new ItemStack(SolarKineticModule.MOLECULAR_TRANSFORMER.get()), MT_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GiantGasModule.WATER_GAS_MACHINE.get()), WATER_GAS_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GiantGasModule.GAS_FURNACE.get()),
                RecipeTypes.SMELTING,
                GAS_FURNACE_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GiantGasModule.GAS_GENERATOR.get()), GAS_GEN_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GiantGasModule.CULTURE_INCUBATOR.get()), CULTURE_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GiantGasModule.ORGANIC_FERMENTER.get()), FERMENTER_TYPE);
        for (ItemStack catalyst : CompatRecipes.ic2BridgeCatalysts()) {
            registration.addRecipeCatalyst(catalyst, IC2_RECIPES_TYPE);
        }
        for (ItemStack giant : CompatRecipes.giantMachineCatalysts()) {
            registration.addRecipeCatalyst(giant, GIANT_MACHINE_TYPE);
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // Exact coordinates from assets-gen/gui_coordinates.json
        registration.addRecipeClickArea(MolecularTransformerScreen.class, 23, 47, 10, 15, MT_TYPE);
        registration.addRecipeClickArea(
                WaterGasMachineScreen.class, 60, 46, 24, 15, WATER_GAS_TYPE);
        registration.addRecipeClickArea(
                GasFurnaceScreen.class, 90, 36, 24, 15, RecipeTypes.SMELTING, GAS_FURNACE_TYPE);
        registration.addRecipeClickArea(GasGeneratorScreen.class, 76, 36, 14, 14, GAS_GEN_TYPE);
        registration.addRecipeClickArea(
                CultureIncubatorScreen.class, 64, 46, 24, 15, CULTURE_TYPE);
        registration.addRecipeClickArea(
                OrganicFermenterScreen.class, 64, 44, 24, 15, FERMENTER_TYPE);
        registration.addGuiContainerHandler(
                GiantMachineScreen.class,
                new IGuiContainerHandler<>() {
                    @Override
                    public Collection<IGuiClickableArea> getGuiClickableAreas(
                            GiantMachineScreen screen, double guiMouseX, double guiMouseY) {
                        return List.of(
                                screen.getMenu().isFluidRecycler()
                                        ? IGuiClickableArea.createBasic(
                                                112, 44, 24, 15, GIANT_MACHINE_TYPE)
                                        : IGuiClickableArea.createBasic(
                                                100, 44, 24, 15, GIANT_MACHINE_TYPE));
                    }
                });
    }

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(Ecolera.MOD_ID, path);
    }

    private static String trim(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(1, maxWidth - 6)) + "…";
    }

    // ---- Category 1: Molecular Transformer ----

    private static final class MtCategory implements IRecipeCategory<CompatRecipes.MtEntry> {
        private static final int WIDTH = 172;
        private static final int HEIGHT = 68;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic progressIdle;
        private final IDrawableAnimated progressFill;

        MtCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(SolarKineticModule.MOLECULAR_TRANSFORMER.get()));
            this.slotBg = gui.getSlotDrawable();
            this.progressIdle =
                    gui.drawableBuilder(TEX_MT, 224, 18, 10, 15).setTextureSize(256, 256).build();
            this.progressFill =
                    gui.drawableBuilder(TEX_MT, 224, 0, 10, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(60, IDrawableAnimated.StartDirection.TOP, false);
        }

        @Override
        public RecipeType<CompatRecipes.MtEntry> getRecipeType() {
            return MT_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ecera.category.molecular_transformer");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder, CompatRecipes.MtEntry recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 12, 5)
                    .setBackground(slotBg, -1, -1)
                    .addItemStacks(recipe.inputs());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 12, 47)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.output());
        }

        @Override
        public void draw(
                CompatRecipes.MtEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            progressIdle.draw(graphics, 15, 26);
            progressFill.draw(graphics, 15, 26);

            Font font = Minecraft.getInstance().font;
            int maxW = WIDTH - 42;
            String inName =
                    recipe.inputs().isEmpty()
                            ? "-"
                            : recipe.inputs().get(0).getHoverName().getString();
            String outName = recipe.output().getHoverName().getString();
            if (recipe.output().getCount() > 1) {
                outName = recipe.output().getCount() + "× " + outName;
            }
            String feLine =
                    Component.translatable(
                                    "jei.ecera.energy_cost",
                                    EceraDataSync.formatInt(recipe.energyFe()))
                            .getString();

            graphics.drawString(
                    font,
                    trim(
                            font,
                            Component.translatable("gui.ecera.mt.input", inName).getString(),
                            maxW),
                    38,
                    7,
                    0xFF283240,
                    false);
            graphics.drawString(
                    font,
                    trim(
                            font,
                            Component.translatable("gui.ecera.mt.output", outName).getString(),
                            maxW),
                    38,
                    20,
                    0xFF1A5A6E,
                    false);
            graphics.drawString(
                    font,
                    trim(
                            font,
                            Component.translatable(
                                            "gui.ecera.mt.energy",
                                            EceraDataSync.formatInt(recipe.energyFe()))
                                    .getString(),
                            maxW),
                    38,
                    35,
                    0xFF2C4A2C,
                    false);
            graphics.drawString(
                    font,
                    trim(
                            font,
                            Component.translatable("jei.ecera.mt.tier_unlimited", feLine)
                                    .getString(),
                            maxW),
                    38,
                    49,
                    0xFF556677,
                    false);
        }
    }

    // ---- Categories 2 & 5: Water Gas Machine & Culture Incubator ----

    private static final class FluidProcessCategory
            implements IRecipeCategory<CompatRecipes.FluidProcessEntry> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 56;

        private final RecipeType<CompatRecipes.FluidProcessEntry> type;
        private final Component title;
        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrowEmpty;
        private final IDrawableAnimated arrowFill;

        FluidProcessCategory(
                IGuiHelper gui,
                RecipeType<CompatRecipes.FluidProcessEntry> type,
                Component title,
                ItemStack iconStack,
                ResourceLocation tex) {
            this.type = type;
            this.title = title;
            this.icon = gui.createDrawableItemStack(iconStack);
            this.slotBg = gui.getSlotDrawable();
            this.arrowEmpty = gui.getRecipeArrow();
            this.arrowFill =
                    gui.drawableBuilder(tex, 180, 0, 24, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(80, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<CompatRecipes.FluidProcessEntry> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return title;
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                CompatRecipes.FluidProcessEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 8)
                    .setBackground(slotBg, -1, -1)
                    .addIngredient(
                            NeoForgeTypes.FLUID_STACK,
                            new FluidStack(recipe.inputFluid(), recipe.inputFluidMb()))
                    .setFluidRenderer(Math.max(100, recipe.inputFluidMb()), false, 16, 16);
            builder.addSlot(RecipeIngredientRole.INPUT, 34, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStacks(recipe.inputItems());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 96, 8)
                    .setBackground(slotBg, -1, -1)
                    .addIngredient(
                            NeoForgeTypes.FLUID_STACK,
                            new FluidStack(recipe.outputFluid(), recipe.outputFluidMb()))
                    .setFluidRenderer(Math.max(100, recipe.outputFluidMb()), false, 16, 16);
        }

        @Override
        public void draw(
                CompatRecipes.FluidProcessEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrowEmpty.draw(graphics, 60, 9);
            arrowFill.draw(graphics, 60, 9);

            Font font = Minecraft.getInstance().font;
            String feTicks =
                    Component.translatable(
                                            "jei.ecera.energy_cost",
                                            EceraDataSync.formatInt(recipe.feCost()))
                                    .getString()
                            + " / "
                            + recipe.ticks()
                            + "t";
            graphics.drawString(font, feTicks, 120, 12, 0xFF283240, false);
            graphics.drawString(
                    font,
                    trim(font, recipe.note().getString(), WIDTH - 16),
                    8,
                    34,
                    0xFF445566,
                    false);
            String flow =
                    EceraDataSync.formatInt(recipe.inputFluidMb())
                            + " mB → "
                            + EceraDataSync.formatInt(recipe.outputFluidMb())
                            + " mB";
            graphics.drawString(font, flow, 8, 45, 0xFF1A5A6E, false);
        }
    }

    // ---- Category 3: Gas Furnace Fuels ----

    private static final class GasFurnaceCategory
            implements IRecipeCategory<CompatRecipes.GasFurnaceFuelEntry> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 44;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableAnimated flame;

        GasFurnaceCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(new ItemStack(GiantGasModule.GAS_FURNACE.get()));
            this.slotBg = gui.getSlotDrawable();
            this.flame =
                    gui.drawableBuilder(TEX_GAS_FURNACE, 180, 0, 14, 14)
                            .setTextureSize(256, 256)
                            .buildAnimated(60, IDrawableAnimated.StartDirection.TOP, true);
        }

        @Override
        public RecipeType<CompatRecipes.GasFurnaceFuelEntry> getRecipeType() {
            return GAS_FURNACE_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ecera.category.gas_furnace");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                CompatRecipes.GasFurnaceFuelEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 14)
                    .setBackground(slotBg, -1, -1)
                    .addIngredient(
                            NeoForgeTypes.FLUID_STACK,
                            new FluidStack(recipe.fluid(), recipe.mbPerOp()))
                    .setFluidRenderer(recipe.mbPerOp(), false, 16, 16);
        }

        @Override
        public void draw(
                CompatRecipes.GasFurnaceFuelEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            flame.draw(graphics, 34, 15);
            Font font = Minecraft.getInstance().font;
            Component fuelName = recipe.displayName();
            graphics.drawString(font, fuelName, 54, 10, 0xFF1E3A52, false);
            graphics.drawString(
                    font,
                    trim(
                            font,
                            Component.translatable(
                                            "jei.ecera.gas_furnace.rate",
                                            recipe.mbPerOp(),
                                            recipe.baseTicks())
                                    .getString(),
                            WIDTH - 58),
                    54,
                    24,
                    0xFF445566,
                    false);
        }
    }

    // ---- Category 4: Gas Generator Fuels ----

    private static final class GasGenCategory
            implements IRecipeCategory<CompatRecipes.GasGenFuelEntry> {
        private static final int WIDTH = 180;
        private static final int HEIGHT = 44;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableAnimated flame;

        GasGenCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(new ItemStack(GiantGasModule.GAS_GENERATOR.get()));
            this.slotBg = gui.getSlotDrawable();
            this.flame =
                    gui.drawableBuilder(TEX_GAS_GEN, 180, 0, 14, 14)
                            .setTextureSize(256, 256)
                            .buildAnimated(60, IDrawableAnimated.StartDirection.TOP, true);
        }

        @Override
        public RecipeType<CompatRecipes.GasGenFuelEntry> getRecipeType() {
            return GAS_GEN_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ecera.category.gas_generator");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                CompatRecipes.GasGenFuelEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 14)
                    .setBackground(slotBg, -1, -1)
                    .addIngredient(
                            NeoForgeTypes.FLUID_STACK,
                            new FluidStack(recipe.fluid(), recipe.amountMb()))
                    .setFluidRenderer(recipe.amountMb(), false, 16, 16);
        }

        @Override
        public void draw(
                CompatRecipes.GasGenFuelEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            flame.draw(graphics, 34, 15);
            Font font = Minecraft.getInstance().font;
            Component fuelName = recipe.displayName();
            Component stats =
                    Component.translatable(
                            "jei.ecera.fuel_output",
                            EceraDataSync.formatInt(recipe.fePerBucket()),
                            EceraDataSync.formatInt(recipe.fePerTick()));
            graphics.drawString(font, fuelName, 54, 10, 0xFF1E3A52, false);
            graphics.drawString(
                    font, trim(font, stats.getString(), WIDTH - 58), 54, 24, 0xFF2C4A2C, false);
        }
    }

    // ---- Category 6: Organic Fermenter ----

    private static final class FermenterCategory
            implements IRecipeCategory<CompatRecipes.FermenterEntry> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 54;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrowEmpty;
        private final IDrawableAnimated arrowFill;

        FermenterCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(GiantGasModule.ORGANIC_FERMENTER.get()));
            this.slotBg = gui.getSlotDrawable();
            this.arrowEmpty = gui.getRecipeArrow();
            this.arrowFill =
                    gui.drawableBuilder(TEX_FERMENTER, 180, 0, 24, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(80, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<CompatRecipes.FermenterEntry> getRecipeType() {
            return FERMENTER_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ecera.category.organic_fermenter");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                CompatRecipes.FermenterEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 10, 8)
                    .setBackground(slotBg, -1, -1)
                    .addIngredient(
                            NeoForgeTypes.FLUID_STACK,
                            new FluidStack(recipe.cultureFluid(), recipe.cultureMb()))
                    .setFluidRenderer(Math.max(100, recipe.cultureMb()), false, 16, 16);
            builder.addSlot(RecipeIngredientRole.INPUT, 34, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.food());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 96, 8)
                    .setBackground(slotBg, -1, -1)
                    .addIngredient(
                            NeoForgeTypes.FLUID_STACK,
                            new FluidStack(recipe.biogasFluid(), recipe.biogasMb()))
                    .setFluidRenderer(Math.max(100, recipe.biogasMb()), false, 16, 16);
            if (!recipe.containerRemainder().isEmpty()) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, 120, 8)
                        .setBackground(slotBg, -1, -1)
                        .addItemStack(recipe.containerRemainder());
            }
        }

        @Override
        public void draw(
                CompatRecipes.FermenterEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrowEmpty.draw(graphics, 60, 9);
            arrowFill.draw(graphics, 60, 9);
            Font font = Minecraft.getInstance().font;
            String formula =
                    Component.translatable(
                                    "jei.ecera.fermenter.yield",
                                    recipe.nutrition(),
                                    EceraDataSync.formatInt(recipe.biogasMb()))
                            .getString();
            String cost =
                    Component.translatable(
                                    "jei.ecera.fermenter.cost",
                                    recipe.cultureMb(),
                                    recipe.feCost(),
                                    recipe.ticks())
                            .getString();
            graphics.drawString(font, trim(font, formula, WIDTH - 16), 8, 31, 0xFF1A5A6E, false);
            graphics.drawString(font, trim(font, cost, WIDTH - 16), 8, 43, 0xFF445566, false);
        }
    }

    // ---- Category 7: Methane Ice Canning & ASP IC2 Bridge Recipes ----

    private static final class Ic2BridgeCategory
            implements IRecipeCategory<CompatRecipes.Ic2BridgeEntry> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 50;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableStatic arrow;

        Ic2BridgeCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(GiantGasModule.METHANE_ICE_CLUSTER_ITEM.get()));
            this.slotBg = gui.getSlotDrawable();
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<CompatRecipes.Ic2BridgeEntry> getRecipeType() {
            return IC2_RECIPES_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatableWithFallback(
                    "jei.ecera.category.mhera_recipes", "Industrial Canning & Metal Processing");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                CompatRecipes.Ic2BridgeEntry recipe,
                IFocusGroup focuses) {
            if (!recipe.inputSlots().isEmpty()) {
                builder.addSlot(RecipeIngredientRole.INPUT, 10, 22)
                        .setBackground(slotBg, -1, -1)
                        .addItemStacks(recipe.inputSlots().get(0));
            }
            if (recipe.inputSlots().size() > 1) {
                builder.addSlot(RecipeIngredientRole.INPUT, 32, 22)
                        .setBackground(slotBg, -1, -1)
                        .addItemStacks(recipe.inputSlots().get(1));
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 94, 22)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.output());
            if (!recipe.catalystMachines().isEmpty()) {
                builder.addSlot(RecipeIngredientRole.CATALYST, 146, 22)
                        .setBackground(slotBg, -1, -1)
                        .addItemStacks(recipe.catalystMachines());
            }
        }

        @Override
        public void draw(
                CompatRecipes.Ic2BridgeEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            arrow.draw(graphics, 58, 23);
            Font font = Minecraft.getInstance().font;
            graphics.drawString(
                    font,
                    trim(font, recipe.machineLabel().getString(), WIDTH - 12),
                    6,
                    6,
                    0xFF283240,
                    false);
        }
    }

    // ---- Category 8: Giant Machines (3x3x3 Multiblocks) ----

    private static final class GiantMachineCategory
            implements IRecipeCategory<CompatRecipes.GiantMachineEntry> {
        private static final int WIDTH = 188;
        private static final int HEIGHT = 58;

        private final IDrawable icon;
        private final IDrawableStatic slotBg;
        private final IDrawableAnimated flowArrow;

        GiantMachineCategory(IGuiHelper gui) {
            this.icon =
                    gui.createDrawableItemStack(
                            new ItemStack(GiantGasModule.GIANT_MACERATOR_UNIT.get()));
            this.slotBg = gui.getSlotDrawable();
            this.flowArrow =
                    gui.drawableBuilder(TEX_GIANT, 24, 238, 24, 15)
                            .setTextureSize(256, 256)
                            .buildAnimated(60, IDrawableAnimated.StartDirection.LEFT, false);
        }

        @Override
        public RecipeType<CompatRecipes.GiantMachineEntry> getRecipeType() {
            return GIANT_MACHINE_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.ecera.category.giant_machine");
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(
                IRecipeLayoutBuilder builder,
                CompatRecipes.GiantMachineEntry recipe,
                IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 8, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.unitCubeStack());
            builder.addSlot(RecipeIngredientRole.CATALYST, 64, 8)
                    .setBackground(slotBg, -1, -1)
                    .addItemStack(recipe.sourceMachineIcon());
        }

        @Override
        public void draw(
                CompatRecipes.GiantMachineEntry recipe,
                IRecipeSlotsView slotsView,
                GuiGraphics graphics,
                double mouseX,
                double mouseY) {
            flowArrow.draw(graphics, 32, 9);
            Font font = Minecraft.getInstance().font;
            Component title = Component.translatable(recipe.type().containerTitleKey());
            graphics.drawString(
                    font, trim(font, title.getString(), WIDTH - 92), 88, 12, 0xFF1E3A52, false);
            graphics.drawString(
                    font,
                    trim(font, CompatRecipes.giantSpecLine(recipe).getString(), WIDTH - 14),
                    8,
                    32,
                    0xFF2C4A2C,
                    false);
            graphics.drawString(
                    font,
                    trim(font, CompatRecipes.giantPowerLine(recipe).getString(), WIDTH - 14),
                    8,
                    44,
                    0xFF445566,
                    false);
        }
    }
}
