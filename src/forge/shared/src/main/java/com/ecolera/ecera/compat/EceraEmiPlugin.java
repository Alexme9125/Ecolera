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
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.gas.GasRegistry;
import com.ecolera.ecera.giant.GiantMachineType;
import com.ecolera.ecera.giant.GiantRegistry;
import com.ecolera.ecera.rules.WorldRules;
import com.ecolera.ecera.solar.MolecularTransformerRecipe;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import net.minecraftforge.registries.ForgeRegistries;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** Optional EMI plugin for Ecolera (discovered automatically by EMI when present). */
@EmiEntrypoint
public final class EceraEmiPlugin implements EmiPlugin {

    @Override
    public void register(EmiRegistry registry) {
        if (WorldRules.disabled()) registry.removeEmiStacks(stack -> WorldRules.hidden(stack.getItemStack()));
        EmiRecipeCategory mtCategory =
                new EmiRecipeCategory(
                        EceraBridgePlatform.rl("molecular_transformer"),
                        EmiStack.of(SolarKineticRegistry.MOLECULAR_TRANSFORMER.get()));
        EmiRecipeCategory waterGasCategory =
                new EmiRecipeCategory(
                        EceraBridgePlatform.rl("water_gas"),
                        EmiStack.of(GasRegistry.WATER_GAS_MACHINE.get()));
        EmiRecipeCategory gasGenCategory =
                new EmiRecipeCategory(
                        EceraBridgePlatform.rl("gas_generator"),
                        EmiStack.of(GasRegistry.GAS_GENERATOR.get()));
        EmiRecipeCategory cultureCategory =
                new EmiRecipeCategory(
                        EceraBridgePlatform.rl("culture_incubator"),
                        EmiStack.of(GasRegistry.CULTURE_INCUBATOR.get()));
        EmiRecipeCategory fermenterCategory =
                new EmiRecipeCategory(
                        EceraBridgePlatform.rl("organic_fermenter"),
                        EmiStack.of(GasRegistry.ORGANIC_FERMENTER.get()));
        EmiRecipeCategory giantCategory =
                new EmiRecipeCategory(
                        EceraBridgePlatform.rl("giant_machine"),
                        EmiStack.of(GiantRegistry.GIANT_MACERATOR_UNIT.get()));

        registry.addCategory(mtCategory);
        registry.addWorkstation(
                mtCategory, EmiStack.of(SolarKineticRegistry.MOLECULAR_TRANSFORMER.get()));

        registry.addCategory(waterGasCategory);
        registry.addWorkstation(
                waterGasCategory, EmiStack.of(GasRegistry.WATER_GAS_MACHINE.get()));

        registry.addWorkstation(
                VanillaEmiRecipeCategories.SMELTING, EmiStack.of(GasRegistry.GAS_FURNACE.get()));

        registry.addCategory(gasGenCategory);
        registry.addWorkstation(gasGenCategory, EmiStack.of(GasRegistry.GAS_GENERATOR.get()));

        registry.addCategory(cultureCategory);
        registry.addWorkstation(
                cultureCategory, EmiStack.of(GasRegistry.CULTURE_INCUBATOR.get()));

        registry.addCategory(fermenterCategory);
        registry.addWorkstation(
                fermenterCategory, EmiStack.of(GasRegistry.ORGANIC_FERMENTER.get()));

        registry.addCategory(giantCategory);
        for (GiantMachineType type : GiantMachineType.all()) {
            var blockSupplier = GiantRegistry.giantUnitBlock(type);
            if (blockSupplier != null) {
                registry.addWorkstation(giantCategory, EmiStack.of(blockSupplier.get()));
                GiantMachineSpec spec = type.effectiveSpec();
                Item srcItem = EceraBridgePlatform.findItem(spec.sourceMachineId());
                ItemStack sourceIcon =
                        srcItem != null
                                ? new ItemStack(srcItem, 1)
                                : new ItemStack(blockSupplier.get(), 1);
                registry.addRecipe(
                        new GiantEmiRecipe(
                                giantCategory,
                                EceraBridgePlatform.rl(
                                        "/emi/giant_machine/" + sanitizePath(spec.id())),
                                EmiStack.of(new ItemStack(blockSupplier.get(), 27)),
                                EmiStack.of(sourceIcon),
                                spec));
            }
        }

        Map<ResourceLocation, MolecularTransformerRecipe> mtById = new LinkedHashMap<>();
        for (MolecularTransformerRecipe recipe :
                registry.getRecipeManager()
                        .getAllRecipesFor(SolarKineticRegistry.MT_RECIPE_TYPE.get())) {
            if (recipe.isAvailable()) {
                mtById.put(recipe.getId(), recipe);
            }
        }
        for (MolecularTransformerRecipe addon : MolecularTransformerRecipe.allAddonRecipes()) {
            if (addon.isAvailable()) {
                mtById.putIfAbsent(addon.getId(), addon);
            }
        }
        for (MolecularTransformerRecipe recipe : mtById.values()) {
            registry.addRecipe(new MtEmiRecipe(mtCategory, recipe));
        }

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
                registry.addRecipe(
                        new ProcessEmiRecipe(
                                waterGasCategory,
                                EceraBridgePlatform.rl("/emi/water_gas/" + sanitizePath(recipe.id())),
                                itemChoices(inputs),
                                EmiStack.of(inFluid, recipe.inputFluidMb()),
                                EmiStack.of(outFluid, recipe.outputFluidMb()),
                                recipe.feCost()));
            }
        }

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
                registry.addRecipe(
                        new ProcessEmiRecipe(
                                cultureCategory,
                                EceraBridgePlatform.rl(
                                        "/emi/culture_incubator/" + sanitizePath(recipe.id())),
                                itemChoices(inputs),
                                EmiStack.of(inFluid, recipe.inputFluidMb()),
                                EmiStack.of(outFluid, recipe.outputFluidMb()),
                                recipe.feCost()));
            }
        }

        Fluid biogas = EceraBridgePlatform.findFluid(EceraIds.MHERA_BIOGAS_ID);
        if (biogas != Fluids.EMPTY) {
            for (var food : FermenterFood.entries()) {
                String itemPath = EceraBridgePlatform.itemId(food.input()).replace(':', '/');
                registry.addRecipe(
                        new ProcessEmiRecipe(
                                fermenterCategory,
                                EceraBridgePlatform.rl("/emi/organic_fermenter/food/" + itemPath),
                                EmiStack.of(food.input()),
                                EmiStack.of(GasRegistry.CULTURE_MEDIUM.get(), food.cultureMb()),
                                EmiStack.of(biogas, food.biogasMb()),
                                food.feCost()));
            }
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
                registry.addRecipe(
                        new ProcessEmiRecipe(
                                fermenterCategory,
                                EceraBridgePlatform.rl(
                                        "/emi/organic_fermenter/" + sanitizePath(recipe.id())),
                                itemChoices(inputs),
                                EmiStack.of(inFluid, recipe.inputFluidMb()),
                                EmiStack.of(outFluid, recipe.outputFluidMb()),
                                recipe.feCost()));
            }
        }

        for (GasFuelDefinition def : GasFuelRegistry.DEFAULT.all()) {
            Fluid fluid = resolveFuelFluid(def);
            if (fluid != Fluids.EMPTY) {
                registry.addRecipe(
                        new GasGenEmiRecipe(
                                gasGenCategory,
                                EceraBridgePlatform.rl(
                                        "/emi/gas_generator/" + sanitizePath(def.id())),
                                EmiStack.of(fluid, 1000),
                                effectiveFePerBucket(def),
                                effectiveFePerTick(def)));
            }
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

    private static int effectiveFePerBucket(GasFuelDefinition def) {
        GasFuelSpec legacy = def.legacySpec();
        if (legacy == GasFuelSpec.WATER_GAS
                && def.fePerBucket() == GasFuelRegistry.WATER_GAS.fePerBucket()) {
            return EceraConfig.waterGasEnergyPerBucket();
        }
        if (legacy == GasFuelSpec.NATURAL_GAS
                && def.fePerBucket() == GasFuelRegistry.NATURAL_GAS.fePerBucket()) {
            return EceraConfig.naturalGasEnergyPerBucket();
        }
        if (legacy == GasFuelSpec.BIOGAS
                && def.fePerBucket() == GasFuelRegistry.BIOGAS.fePerBucket()) {
            return EceraConfig.biogasEnergyPerBucket();
        }
        return def.fePerBucket();
    }

    private static int effectiveFePerTick(GasFuelDefinition def) {
        GasFuelSpec legacy = def.legacySpec();
        if (legacy == GasFuelSpec.WATER_GAS
                && def.fePerTick() == GasFuelRegistry.WATER_GAS.fePerTick()) {
            return EceraConfig.waterGasOutputFePerTick();
        }
        if (legacy == GasFuelSpec.NATURAL_GAS
                && def.fePerTick() == GasFuelRegistry.NATURAL_GAS.fePerTick()) {
            return EceraConfig.naturalGasOutputFePerTick();
        }
        if (legacy == GasFuelSpec.BIOGAS
                && def.fePerTick() == GasFuelRegistry.BIOGAS.fePerTick()) {
            return EceraConfig.biogasOutputFePerTick();
        }
        return def.fePerTick();
    }

    private static String sanitizePath(String raw) {
        return raw.toLowerCase(Locale.ROOT).replace(':', '_').replaceAll("[^a-z0-9/._-]", "_");
    }

    private static final class MtEmiRecipe extends BasicEmiRecipe {
        private final long energy;

        MtEmiRecipe(EmiRecipeCategory category, MolecularTransformerRecipe recipe) {
            super(category, recipe.getId(), 148, 38);
            this.energy = recipe.energy();
            this.inputs.add(EmiIngredient.of(recipe.input(), recipe.inputCount()));
            this.outputs.add(EmiStack.of(recipe.resolveOutput()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 8, 10);
            widgets.addText(
                    Component.translatable("jei.ecera.energy_cost", energy), 34, 15, 0xFF334455, false);
            widgets.addSlot(outputs.get(0), 120, 10).recipeContext(this);
        }
    }

    private static EmiIngredient itemChoices(List<ItemStack> stacks) {
        if (stacks.size() == 1) {
            return EmiStack.of(stacks.get(0));
        }
        return EmiIngredient.of(Ingredient.of(stacks.toArray(ItemStack[]::new)));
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

    private static final class ProcessEmiRecipe extends BasicEmiRecipe {
        private final int feCost;

        ProcessEmiRecipe(
                EmiRecipeCategory cat,
                ResourceLocation id,
                EmiIngredient itemIn,
                EmiStack fluidIn,
                EmiStack fluidOut,
                int feCost) {
            super(cat, id, 148, 38);
            this.feCost = feCost;
            this.inputs.add(itemIn);
            this.inputs.add(fluidIn);
            this.outputs.add(fluidOut);
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 8, 10);
            widgets.addSlot(inputs.get(1), 30, 10);
            widgets.addText(
                    Component.translatable("jei.ecera.energy_cost", feCost), 54, 15, 0xFF334455, false);
            widgets.addSlot(outputs.get(0), 120, 10).recipeContext(this);
        }
    }

    private static final class GasGenEmiRecipe extends BasicEmiRecipe {
        private final int fePerBucket;
        private final int fePerTick;

        GasGenEmiRecipe(
                EmiRecipeCategory category,
                ResourceLocation id,
                EmiStack fluid,
                int fePerBucket,
                int fePerTick) {
            super(category, id, 160, 34);
            this.fePerBucket = fePerBucket;
            this.fePerTick = fePerTick;
            this.inputs.add(fluid);
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 8, 8);
            widgets.addText(
                    Component.translatable("jei.ecera.fuel_output", fePerBucket, fePerTick),
                    32,
                    13,
                    0xFF334455,
                    false);
        }
    }

    private static final class GiantEmiRecipe extends BasicEmiRecipe {
        private final GiantMachineSpec spec;

        GiantEmiRecipe(
                EmiRecipeCategory category,
                ResourceLocation id,
                EmiStack unitCube,
                EmiStack sourceIcon,
                GiantMachineSpec spec) {
            super(category, id, 176, 48);
            this.spec = spec;
            this.inputs.add(unitCube);
            this.outputs.add(sourceIcon);
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 6, 4);
            widgets.addSlot(outputs.get(0), 152, 4).recipeContext(this);
            int lanes = GiantMachineEngine.LANE_COUNT;
            int batch = EceraConfig.giantMaxBatchPerLane();
            Component specLine =
                    spec.isFluidRecycler()
                            ? Component.translatable(
                                    "jei.ecera.giant.spec_fluid_recycler",
                                    Math.max(
                                            1L,
                                            ((long) lanes * batch * spec.waterPerOperationMb())
                                                    / 1_000L),
                                    (long) lanes * batch * spec.baseFePerTick(),
                                    Math.max(1, spec.fluidScrapThresholdMb() / 1_000))
                            : spec.waterPerOperationMb() > 0
                                    ? Component.translatable(
                                            "jei.ecera.giant.spec_water",
                                            lanes,
                                            batch,
                                            spec.baseFePerTick(),
                                            spec.baseOperationTicks(),
                                            spec.waterPerOperationMb())
                                    : spec.scrapChanceDenominator() > 0
                                            ? Component.translatable(
                                                    "jei.ecera.giant.spec_scrap",
                                                    lanes,
                                                    batch,
                                                    spec.baseFePerTick(),
                                                    spec.baseOperationTicks(),
                                                    spec.scrapChanceDenominator())
                                            : Component.translatable(
                                                    "jei.ecera.giant.spec",
                                                    lanes,
                                                    batch,
                                                    spec.baseFePerTick(),
                                                    spec.baseOperationTicks());
            Component powerLine =
                    Component.translatable(
                            "jei.ecera.giant.power",
                            spec.baseTier(),
                            Math.toIntExact(spec.baseInputLimit(com.ecolera.ecera.config.EceraConfig.giantMaxBatchPerLane())));
            widgets.addText(specLine, 6, 26, 0xFF334455, false);
            widgets.addText(powerLine, 6, 37, 0xFF334455, false);
        }
    }
}
