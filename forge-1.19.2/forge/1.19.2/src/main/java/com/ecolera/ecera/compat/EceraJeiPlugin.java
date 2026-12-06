package com.ecolera.ecera.compat;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.giant.GiantMachineEngine;
import com.ecolera.ecera.common.giant.GiantMachineSpec;
import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.gas.GasRegistry;
import com.ecolera.ecera.giant.GiantMachineType;
import com.ecolera.ecera.giant.GiantRegistry;
import com.ecolera.ecera.solar.MolecularTransformerRecipe;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import net.minecraftforge.registries.ForgeRegistries;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;

/** Optional JEI plugin for Ecolera (Molecular Transformer + Water Gas / Gas Generator / Biogas). */
@JeiPlugin
public final class EceraJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID = EceraBridgePlatform.rl("jei_plugin");

    public static final RecipeType<MolecularTransformerRecipe> MT_TYPE =
            RecipeType.create("ecera", "molecular_transformer", MolecularTransformerRecipe.class);

    public static final RecipeType<GasFuelEntry> GAS_GEN_TYPE =
            RecipeType.create("ecera", "gas_generator", GasFuelEntry.class);

    public static final RecipeType<SimpleProcessEntry> WATER_GAS_TYPE =
            RecipeType.create("ecera", "water_gas", SimpleProcessEntry.class);

    public static final RecipeType<SimpleProcessEntry> CULTURE_TYPE =
            RecipeType.create("ecera", "culture_incubator", SimpleProcessEntry.class);

    public static final RecipeType<SimpleProcessEntry> FERMENTER_TYPE =
            RecipeType.create("ecera", "organic_fermenter", SimpleProcessEntry.class);

    public static final RecipeType<GiantMachineEntry> GIANT_TYPE =
            RecipeType.create("ecera", "giant_machine", GiantMachineEntry.class);

    public record GasFuelEntry(FluidStack fluid, int euPerBucket, int euPerTick) {}

    public record SimpleProcessEntry(
            List<ItemStack> inputItems, FluidStack inputFluid, FluidStack outputFluid, int euCost) {}

    public record GiantMachineEntry(
            GiantMachineType type,
            ItemStack unitCube,
            ItemStack sourceIcon,
            int lanes,
            int batchPerLane,
            int baseTier,
            int maxPacketEu,
            int baseEuPerTick,
            int baseTicks,
            int waterPerOpMb,
            int scrapDenom) {}

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new MtCategory(gui),
                new GasGenCategory(gui),
                new SimpleProcessCategory(
                        gui,
                        WATER_GAS_TYPE,
                        "jei.ecera.category.water_gas",
                        new ItemStack(GasRegistry.WATER_GAS_MACHINE.get())),
                new SimpleProcessCategory(
                        gui,
                        CULTURE_TYPE,
                        "jei.ecera.category.culture_incubator",
                        new ItemStack(GasRegistry.CULTURE_INCUBATOR.get())),
                new SimpleProcessCategory(
                        gui,
                        FERMENTER_TYPE,
                        "jei.ecera.category.organic_fermenter",
                        new ItemStack(GasRegistry.ORGANIC_FERMENTER.get())),
                new GiantMachineCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        Map<ResourceLocation, MolecularTransformerRecipe> mtById = new LinkedHashMap<>();
        if (level != null) {
            for (MolecularTransformerRecipe recipe :
                    level.getRecipeManager()
                            .getAllRecipesFor(SolarKineticRegistry.MT_RECIPE_TYPE.get())) {
                if (recipe.isAvailable()) {
                    mtById.put(recipe.getId(), recipe);
                }
            }
        }
        for (MolecularTransformerRecipe addon : MolecularTransformerRecipe.allAddonRecipes()) {
            if (addon.isAvailable()) {
                mtById.putIfAbsent(addon.getId(), addon);
            }
        }
        if (!mtById.isEmpty()) {
            registration.addRecipes(MT_TYPE, new ArrayList<>(mtById.values()));
        }

        List<GasFuelEntry> fuels = new ArrayList<>();
        for (GasFuelDefinition def : GasFuelRegistry.DEFAULT.all()) {
            Fluid fluid = resolveFuelFluid(def);
            if (fluid != Fluids.EMPTY) {
                fuels.add(
                        new GasFuelEntry(
                                new FluidStack(fluid, 1000),
                                effectiveEuPerBucket(def),
                                effectiveEuPerTick(def)));
            }
        }
        registration.addRecipes(GAS_GEN_TYPE, fuels);

        List<SimpleProcessEntry> waterGasEntries = new ArrayList<>();
        for (GasProcessRecipe recipe :
                GasProcessRegistry.DEFAULT.byMachine(GasProcessMachine.WATER_GAS_MACHINE)) {
            List<ItemStack> inputs =
                    GasProcessRegistry.DEFAULT_WATER_GAS.id().equals(recipe.id())
                            ? collectCoalDustInputs()
                            : resolveSpecStacks(recipe.inputItemOrTag(), recipe.inputCount());
            Fluid inFluid = resolveFluidOrDefault(recipe.inputFluidOrTag(), Fluids.WATER);
            Fluid outFluid =
                    resolveFluidOrDefault(recipe.outputFluidId(), GasRegistry.WATER_GAS.get());
            if (!inputs.isEmpty() && inFluid != Fluids.EMPTY && outFluid != Fluids.EMPTY) {
                waterGasEntries.add(
                        new SimpleProcessEntry(
                                inputs,
                                new FluidStack(inFluid, recipe.inputFluidMb()),
                                new FluidStack(outFluid, recipe.outputFluidMb()),
                                recipe.euCost()));
            }
        }
        registration.addRecipes(WATER_GAS_TYPE, waterGasEntries);

        List<SimpleProcessEntry> cultureEntries = new ArrayList<>();
        for (GasProcessRecipe recipe :
                GasProcessRegistry.DEFAULT.byMachine(GasProcessMachine.CULTURE_INCUBATOR)) {
            List<ItemStack> inputs =
                    GasProcessRegistry.DEFAULT_CULTURE_INCUBATOR.id().equals(recipe.id())
                            ? collectCultureNutrientInputs()
                            : resolveSpecStacks(recipe.inputItemOrTag(), recipe.inputCount());
            Fluid inFluid = resolveFluidOrDefault(recipe.inputFluidOrTag(), Fluids.WATER);
            Fluid outFluid =
                    resolveFluidOrDefault(recipe.outputFluidId(), GasRegistry.CULTURE_MEDIUM.get());
            if (!inputs.isEmpty() && inFluid != Fluids.EMPTY && outFluid != Fluids.EMPTY) {
                cultureEntries.add(
                        new SimpleProcessEntry(
                                inputs,
                                new FluidStack(inFluid, recipe.inputFluidMb()),
                                new FluidStack(outFluid, recipe.outputFluidMb()),
                                recipe.euCost()));
            }
        }
        registration.addRecipes(CULTURE_TYPE, cultureEntries);

        Fluid biogas = EceraBridgePlatform.findFluid(EceraIds.MHERA_BIOGAS_ID);
        List<SimpleProcessEntry> fermenterEntries = new ArrayList<>();
        if (biogas != Fluids.EMPTY) {
            int cultureCost = EceraConfig.organicFermenterCulturePerOp();
            int perHunger = EceraConfig.organicFermenterBiogasPerHunger();
            fermenterEntries.add(
                    new SimpleProcessEntry(
                            List.of(new ItemStack(Items.APPLE)),
                            new FluidStack(GasRegistry.CULTURE_MEDIUM.get(), cultureCost),
                            new FluidStack(biogas, 4 * perHunger),
                            200));
            fermenterEntries.add(
                    new SimpleProcessEntry(
                            List.of(new ItemStack(Items.BREAD)),
                            new FluidStack(GasRegistry.CULTURE_MEDIUM.get(), cultureCost),
                            new FluidStack(biogas, 5 * perHunger),
                            200));
            fermenterEntries.add(
                    new SimpleProcessEntry(
                            List.of(new ItemStack(Items.COOKED_BEEF)),
                            new FluidStack(GasRegistry.CULTURE_MEDIUM.get(), cultureCost),
                            new FluidStack(biogas, 8 * perHunger),
                            200));
        }
        for (GasProcessRecipe recipe :
                GasProcessRegistry.DEFAULT.byMachine(GasProcessMachine.ORGANIC_FERMENTER)) {
            if (recipe.isFoodNutritionRecipe()) {
                continue;
            }
            List<ItemStack> inputs = resolveSpecStacks(recipe.inputItemOrTag(), recipe.inputCount());
            Fluid inFluid =
                    resolveFluidOrDefault(
                            recipe.inputFluidOrTag(), GasRegistry.CULTURE_MEDIUM.get());
            Fluid outFluid = resolveFluidOrDefault(recipe.outputFluidId(), biogas);
            if (!inputs.isEmpty()
                    && inFluid != Fluids.EMPTY
                    && outFluid != Fluids.EMPTY
                    && recipe.outputFluidMb() > 0) {
                fermenterEntries.add(
                        new SimpleProcessEntry(
                                inputs,
                                new FluidStack(inFluid, recipe.inputFluidMb()),
                                new FluidStack(outFluid, recipe.outputFluidMb()),
                                recipe.euCost()));
            }
        }
        if (!fermenterEntries.isEmpty()) {
            registration.addRecipes(FERMENTER_TYPE, fermenterEntries);
        }

        List<GiantMachineEntry> giantEntries = new ArrayList<>();
        for (GiantMachineType type : GiantMachineType.all()) {
            var blockSupplier = GiantRegistry.giantUnitBlock(type);
            if (blockSupplier == null) {
                continue;
            }
            GiantMachineSpec spec = type.effectiveSpec();
            ItemStack unitCube = new ItemStack(blockSupplier.get(), 27);
            Item srcItem = EceraBridgePlatform.findItem(spec.sourceMachineId());
            ItemStack sourceIcon =
                    srcItem != null ? new ItemStack(srcItem, 1) : new ItemStack(blockSupplier.get(), 1);
            giantEntries.add(
                    new GiantMachineEntry(
                            type,
                            unitCube,
                            sourceIcon,
                            GiantMachineEngine.LANE_COUNT,
                            EceraConfig.giantMaxBatchPerLane(),
                            spec.baseTier(),
                            (int) Math.round(SolarTier.packetSize(spec.baseTier())),
                            spec.baseEuPerTick(),
                            spec.baseOperationTicks(),
                            spec.waterPerOperationMb(),
                            spec.scrapChanceDenominator()));
        }
        if (!giantEntries.isEmpty()) {
            registration.addRecipes(GIANT_TYPE, giantEntries);
        }
    }

    private static Fluid resolveFuelFluid(GasFuelDefinition def) {
        if (!def.fluidId().isEmpty()) {
            Fluid exact = EceraBridgePlatform.findFluid(def.fluidId());
            if (exact != Fluids.EMPTY) {
                return exact;
            }
        }
        if (!def.fluidTag().isEmpty()) {
            for (Fluid candidate : ForgeRegistries.FLUIDS) {
                if (candidate != Fluids.EMPTY
                        && EceraBridgePlatform.hasFluidTag(candidate, def.fluidTag())) {
                    return candidate;
                }
            }
        }
        return Fluids.EMPTY;
    }

    private static Fluid resolveFluidOrDefault(String idOrTag, Fluid fallback) {
        if (idOrTag == null || idOrTag.isEmpty()) {
            return fallback;
        }
        if (idOrTag.startsWith("#")) {
            String tag = idOrTag.substring(1);
            for (Fluid candidate : ForgeRegistries.FLUIDS) {
                if (candidate != Fluids.EMPTY && EceraBridgePlatform.hasFluidTag(candidate, tag)) {
                    return candidate;
                }
            }
            return fallback;
        }
        Fluid exact = EceraBridgePlatform.findFluid(idOrTag);
        return exact != Fluids.EMPTY ? exact : fallback;
    }

    private static List<ItemStack> resolveSpecStacks(String spec, int count) {
        if (spec == null || spec.isEmpty() || count <= 0) {
            return List.of();
        }
        if (spec.startsWith("#")) {
            return EceraBridgePlatform.allItemsInTag(spec.substring(1), count);
        }
        Item item = EceraBridgePlatform.findItem(spec);
        return item == null || item == Items.AIR ? List.of() : List.of(new ItemStack(item, count));
    }

    private static int effectiveEuPerBucket(GasFuelDefinition def) {
        GasFuelSpec legacy = def.legacySpec();
        if (legacy == GasFuelSpec.WATER_GAS
                && def.euPerBucket() == GasFuelRegistry.WATER_GAS.euPerBucket()) {
            return EceraConfig.waterGasEnergyPerBucket();
        }
        if (legacy == GasFuelSpec.NATURAL_GAS
                && def.euPerBucket() == GasFuelRegistry.NATURAL_GAS.euPerBucket()) {
            return EceraConfig.naturalGasEnergyPerBucket();
        }
        if (legacy == GasFuelSpec.BIOGAS
                && def.euPerBucket() == GasFuelRegistry.BIOGAS.euPerBucket()) {
            return EceraConfig.biogasEnergyPerBucket();
        }
        return def.euPerBucket();
    }

    private static int effectiveEuPerTick(GasFuelDefinition def) {
        GasFuelSpec legacy = def.legacySpec();
        if (legacy == GasFuelSpec.WATER_GAS
                && def.euPerTick() == GasFuelRegistry.WATER_GAS.euPerTick()) {
            return EceraConfig.waterGasOutputEuPerTick();
        }
        if (legacy == GasFuelSpec.NATURAL_GAS
                && def.euPerTick() == GasFuelRegistry.NATURAL_GAS.euPerTick()) {
            return EceraConfig.naturalGasOutputEuPerTick();
        }
        if (legacy == GasFuelSpec.BIOGAS
                && def.euPerTick() == GasFuelRegistry.BIOGAS.euPerTick()) {
            return EceraConfig.biogasOutputEuPerTick();
        }
        return def.euPerTick();
    }

    private static List<ItemStack> collectCoalDustInputs() {
        Map<Item, ItemStack> unique = new LinkedHashMap<>();
        Item coalDust = EceraBridgePlatform.findItem("mhera:coal_dust");
        if (coalDust != null && coalDust != Items.AIR) {
            unique.put(coalDust, new ItemStack(coalDust));
        }
        for (ItemStack tagged :
                EceraBridgePlatform.allItemsInTag(
                        EceraIds.commonTag("forge", EceraIds.COMMON_TAG_DUSTS_COAL), 1)) {
            if (!tagged.isEmpty()) {
                unique.putIfAbsent(tagged.getItem(), tagged);
            }
        }
        if (unique.isEmpty()) {
            unique.put(Items.COAL, new ItemStack(Items.COAL));
        }
        return new ArrayList<>(unique.values());
    }

    private static List<ItemStack> collectCultureNutrientInputs() {
        Map<Item, ItemStack> unique = new LinkedHashMap<>();
        unique.put(Items.BONE_MEAL, new ItemStack(Items.BONE_MEAL));
        unique.put(Items.ROTTEN_FLESH, new ItemStack(Items.ROTTEN_FLESH));
        for (ItemStack tagged :
                EceraBridgePlatform.allItemsInTag(EceraIds.TAG_CULTURE_NUTRIENTS, 1)) {
            if (!tagged.isEmpty()) {
                unique.putIfAbsent(tagged.getItem(), tagged);
            }
        }
        return new ArrayList<>(unique.values());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(
                new ItemStack(SolarKineticRegistry.MOLECULAR_TRANSFORMER.get()), MT_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GasRegistry.WATER_GAS_MACHINE.get()), WATER_GAS_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GasRegistry.GAS_FURNACE.get()), RecipeTypes.SMELTING);
        registration.addRecipeCatalyst(
                new ItemStack(GasRegistry.GAS_GENERATOR.get()), GAS_GEN_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GasRegistry.CULTURE_INCUBATOR.get()), CULTURE_TYPE);
        registration.addRecipeCatalyst(
                new ItemStack(GasRegistry.ORGANIC_FERMENTER.get()), FERMENTER_TYPE);
        for (GiantMachineType type : GiantMachineType.all()) {
            var blockSupplier = GiantRegistry.giantUnitBlock(type);
            if (blockSupplier != null) {
                registration.addRecipeCatalyst(new ItemStack(blockSupplier.get()), GIANT_TYPE);
            }
        }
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
            return MT_TYPE;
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
                PoseStack poseStack,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            Component text = Component.translatable("jei.ecera.energy_cost", recipe.energy());
            font.draw(poseStack, text, 38, 18, 0xFF334455);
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
            return GAS_GEN_TYPE;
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
                PoseStack poseStack,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            Component text =
                    Component.translatable(
                            "jei.ecera.fuel_output", recipe.euPerBucket(), recipe.euPerTick());
            font.draw(poseStack, text, 34, 16, 0xFF334455);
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
                PoseStack poseStack,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            Component text = Component.translatable("jei.ecera.energy_cost", recipe.euCost());
            font.draw(poseStack, text, 58, 18, 0xFF334455);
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
            return GIANT_TYPE;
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
                PoseStack poseStack,
                double mouseX,
                double mouseY) {
            var font = Minecraft.getInstance().font;
            Component specLine =
                    entry.waterPerOpMb() > 0
                            ? Component.translatable(
                                    "jei.ecera.giant.spec_water",
                                    entry.lanes(),
                                    entry.batchPerLane(),
                                    entry.baseEuPerTick(),
                                    entry.baseTicks(),
                                    entry.waterPerOpMb())
                            : entry.scrapDenom() > 0
                                    ? Component.translatable(
                                            "jei.ecera.giant.spec_scrap",
                                            entry.lanes(),
                                            entry.batchPerLane(),
                                            entry.baseEuPerTick(),
                                            entry.baseTicks(),
                                            entry.scrapDenom())
                                    : Component.translatable(
                                            "jei.ecera.giant.spec",
                                            entry.lanes(),
                                            entry.batchPerLane(),
                                            entry.baseEuPerTick(),
                                            entry.baseTicks());
            Component powerLine =
                    Component.translatable(
                            "jei.ecera.giant.power", entry.baseTier(), entry.maxPacketEu());
            font.draw(poseStack, specLine, 6, 28, 0xFF334455);
            font.draw(poseStack, powerLine, 6, 38, 0xFF334455);
        }
    }
}
