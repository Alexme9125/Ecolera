package com.ecolera.ecera.compat;

import com.ecolera.ecera.bridge.EceraExternalRecipes;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.gas.OrganicFermenterEngine;
import com.ecolera.ecera.common.giant.GiantMachineEngine;
import com.ecolera.ecera.common.giant.GiantMachineSpec;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.gas.EceraFluids;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantGasPlatform;
import com.ecolera.ecera.giant.GiantMachineType;
import com.ecolera.ecera.solar.EceraDataSync;
import com.ecolera.ecera.solar.SolarKineticModule;
import com.ecolera.ecera.solar.SolarPlatform;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Shared recipe models and builders for Ecolera's JEI and EMI recipe viewer plugins.
 *
 * <p>Has zero imports from JEI or EMI so all recipe discovery, food scanning, and IC2 bridge recipe
 * extraction stays unified across NeoForge 1.21.1, 26.1.2, and 26.2.
 */
public final class CompatRecipes {

    private CompatRecipes() {}

    /** Display entry for a single active {@code ecc2:molecular_transformer} recipe. */
    public record MtEntry(String id, List<ItemStack> inputs, ItemStack output, long energyFe) {}

    /** Display entry for Water Gas Machine or Culture Incubator fluid synthesis. */
    public record FluidProcessEntry(
            String id,
            List<ItemStack> inputItems,
            Fluid inputFluid,
            int inputFluidMb,
            Fluid outputFluid,
            int outputFluidMb,
            int feCost,
            int ticks,
            Component note) {}

    /** Display entry for a combustible Gas Furnace fuel. */
    public record GasFurnaceFuelEntry(
            String id,
            GasFuelDefinition definition,
            Component displayName,
            Fluid fluid,
            int mbPerOp,
            int baseTicks) {
        public GasFuelSpec spec() {
            return definition == null ? null : definition.legacySpec();
        }
    }

    /** Display entry for a combustible Gas Generator fuel (FE / 1,000 mB @ FE/t). */
    public record GasGenFuelEntry(
            String id,
            GasFuelDefinition definition,
            Component displayName,
            Fluid fluid,
            int amountMb,
            int fePerBucket,
            int fePerTick) {
        public GasFuelSpec spec() {
            return definition == null ? null : definition.legacySpec();
        }
    }

    /** Display entry for fermenting an edible item in the Organic Fermenter. */
    public record FermenterEntry(
            String id,
            ItemStack food,
            int nutrition,
            ItemStack containerRemainder,
            Fluid cultureFluid,
            int cultureMb,
            Fluid biogasFluid,
            int biogasMb,
            int feCost,
            int ticks) {}

    /**
     * Display entry for an Ecolera recipe bridged into Machinera machines (Methane Ice Canning in
     * IC2 Canners + ASP Compressor &amp; Metal Former Extruder recipes).
     */
    public record Ic2BridgeEntry(
            String id,
            Component machineLabel,
            List<List<ItemStack>> inputSlots,
            ItemStack output,
            List<ItemStack> catalystMachines) {}

    /** Display entry documenting one 3x3x3 Giant Machine multiblock and its throughput specs. */
    public record GiantMachineEntry(
            String id,
            GiantMachineType type,
            ItemStack unitCubeStack,
            ItemStack sourceMachineIcon,
            int lanes,
            int batchPerLane,
            int baseTier,
            int maxPacketFe,
            int baseFePerTick,
            int baseTicks,
            int waterPerOpMb,
            int waterCapacityMb,
            int scrapChanceDenom) {}

    /** Ingredient information page entry shared between JEI info and EMI {@code EmiInfoRecipe}. */
    public record InfoPage(String id, List<ItemStack> items, List<Component> lines) {}

    /** Resolves all currently active Molecular Transformer recipes. */
    public static List<MtEntry> molecularTransformerRecipes(Level level) {
        var result = new ArrayList<MtEntry>();
        for (SolarKineticModule.MatchedMtRecipe matched :
                SolarKineticModule.allMolecularTransformerRecipes(level)) {
            var recipe = matched.recipe();
            if (!recipe.isAvailable()) {
                continue;
            }
            List<ItemStack> inputs = recipe.resolveInputExamples();
            ItemStack output = recipe.resolveOutput();
            if (!inputs.isEmpty() && !output.isEmpty() && recipe.energy() > 0L) {
                result.add(new MtEntry(matched.id(), inputs, output, recipe.energy()));
            }
        }
        return result;
    }

    /** Builds Water Gas Synthesis recipe entries dynamically from {@link GasProcessRegistry#DEFAULT}. */
    public static List<FluidProcessEntry> waterGasRecipes() {
        var list = new ArrayList<FluidProcessEntry>();
        Component note =
                Component.translatable(
                        "jei.ecera.water_gas.note",
                        EceraDataSync.formatInt(EceraConfig.waterGasSolarFePerTick()));
        for (GasProcessRecipe recipe :
                GasProcessRegistry.DEFAULT.byMachine(GasProcessMachine.WATER_GAS_MACHINE)) {
            List<ItemStack> inputs =
                    GasProcessRegistry.DEFAULT_WATER_GAS.id().equals(recipe.id())
                            ? collectCoalDustInputs()
                            : resolveSpecStacks(recipe.inputItemOrTag(), recipe.inputCount());
            Fluid inFluid = resolveFluidOrDefault(recipe.inputFluidOrTag(), Fluids.WATER);
            Fluid outFluid =
                    resolveFluidOrDefault(recipe.outputFluidId(), EceraFluids.WATER_GAS_SOURCE.get());
            if (!inputs.isEmpty() && inFluid != Fluids.EMPTY && outFluid != Fluids.EMPTY) {
                list.add(
                        new FluidProcessEntry(
                                recipe.id(),
                                inputs,
                                inFluid,
                                recipe.inputFluidMb(),
                                outFluid,
                                recipe.outputFluidMb(),
                                recipe.feCost(),
                                recipe.ticks(),
                                note));
            }
        }
        return list;
    }

    /** Builds Gas Furnace fuel entries dynamically from {@link GasFuelRegistry#DEFAULT}. */
    public static List<GasFurnaceFuelEntry> gasFurnaceFuelRecipes() {
        var list = new ArrayList<GasFurnaceFuelEntry>();
        int defaultMbPerItem = EceraConfig.gasFurnaceGasPerItem();
        int baseTicks = EceraConfig.gasFurnaceBaseTicks();
        for (GasFuelDefinition def : GasFuelRegistry.DEFAULT.all()) {
            Fluid fluid = resolveFuelFluid(def);
            if (fluid == Fluids.EMPTY) {
                continue;
            }
            String actualId = GiantGasPlatform.fluidId(fluid);
            Component name = GiantGasPlatform.fuelDisplayName(def, actualId);
            int mbPerItem = def.resolvedFurnaceMbPerItem(defaultMbPerItem);
            list.add(
                    new GasFurnaceFuelEntry(
                            "ecera:gas_furnace/" + sanitizePath(def.id()),
                            def,
                            name,
                            fluid,
                            mbPerItem,
                            baseTicks));
        }
        return list;
    }

    /** Builds Gas Generator fuel entries dynamically from {@link GasFuelRegistry#DEFAULT}. */
    public static List<GasGenFuelEntry> gasGeneratorFuelRecipes() {
        var list = new ArrayList<GasGenFuelEntry>();
        for (GasFuelDefinition def : GasFuelRegistry.DEFAULT.all()) {
            Fluid fluid = resolveFuelFluid(def);
            if (fluid == Fluids.EMPTY) {
                continue;
            }
            String actualId = GiantGasPlatform.fluidId(fluid);
            Component name = GiantGasPlatform.fuelDisplayName(def, actualId);
            int fePerBucket = effectiveFePerBucket(def);
            int fePerTick = effectiveFePerTick(def);
            list.add(
                    new GasGenFuelEntry(
                            "ecera:gas_generator/" + sanitizePath(def.id()),
                            def,
                            name,
                            fluid,
                            1000,
                            fePerBucket,
                            fePerTick));
        }
        return list;
    }

    /** Builds Culture Incubator recipe entries dynamically from {@link GasProcessRegistry#DEFAULT}. */
    public static List<FluidProcessEntry> cultureIncubatorRecipes() {
        var list = new ArrayList<FluidProcessEntry>();
        Component note = Component.translatable("jei.ecera.culture_incubator.note");
        for (GasProcessRecipe recipe :
                GasProcessRegistry.DEFAULT.byMachine(GasProcessMachine.CULTURE_INCUBATOR)) {
            List<ItemStack> inputs =
                    GasProcessRegistry.DEFAULT_CULTURE_INCUBATOR.id().equals(recipe.id())
                            ? collectCultureNutrientInputs()
                            : resolveSpecStacks(recipe.inputItemOrTag(), recipe.inputCount());
            Fluid inFluid = resolveFluidOrDefault(recipe.inputFluidOrTag(), Fluids.WATER);
            Fluid outFluid =
                    resolveFluidOrDefault(
                            recipe.outputFluidId(), EceraFluids.CULTURE_MEDIUM_SOURCE.get());
            if (!inputs.isEmpty() && inFluid != Fluids.EMPTY && outFluid != Fluids.EMPTY) {
                list.add(
                        new FluidProcessEntry(
                                recipe.id(),
                                inputs,
                                inFluid,
                                recipe.inputFluidMb(),
                                outFluid,
                                recipe.outputFluidMb(),
                                recipe.feCost(),
                                recipe.ticks(),
                                note));
            }
        }
        return list;
    }

    /**
     * Scans {@link BuiltInRegistries#ITEM} for edible foods ({@code FoodProperties.nutrition() >
     * 0}) and appends explicit custom Organic Fermenter recipes from {@link GasProcessRegistry#DEFAULT}.
     */
    public static List<FermenterEntry> organicFermenterRecipes() {
        Fluid culture = EceraFluids.CULTURE_MEDIUM_SOURCE.get();
        Fluid biogas = GiantGasPlatform.findFluid(EceraIds.MHERA_BIOGAS_ID);
        int biogasPerHunger = EceraConfig.organicFermenterBiogasPerHunger();
        int culturePerOp = EceraConfig.organicFermenterCulturePerOp();
        var list = new ArrayList<FermenterEntry>();
        if (biogas != Fluids.EMPTY) {
            for (Item item : BuiltInRegistries.ITEM) {
                if (item == Items.AIR) {
                    continue;
                }
                ItemStack stack = new ItemStack(item);
                int nutrition = GiantGasPlatform.foodNutrition(stack);
                if (nutrition <= 0) {
                    continue;
                }
                int yieldMb =
                        (int)
                                Math.min(
                                        OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB,
                                        (long) nutrition * biogasPerHunger);
                if (yieldMb <= 0) {
                    continue;
                }
                ItemStack remainder = GiantGasPlatform.foodContainerRemainder(stack);
                String itemKey = GiantGasPlatform.itemId(stack).replace(':', '_');
                list.add(
                        new FermenterEntry(
                                "ecera:organic_fermenter/" + itemKey,
                                stack,
                                nutrition,
                                remainder,
                                culture,
                                culturePerOp,
                                biogas,
                                yieldMb,
                                OrganicFermenterEngine.BASE_FE_PER_OP,
                                OrganicFermenterEngine.BASE_TICKS_PER_OP));
            }
        }
        for (GasProcessRecipe recipe :
                GasProcessRegistry.DEFAULT.byMachine(GasProcessMachine.ORGANIC_FERMENTER)) {
            if (recipe.isFoodNutritionRecipe()) {
                continue;
            }
            Fluid inFluid = resolveFluidOrDefault(recipe.inputFluidOrTag(), culture);
            Fluid outFluid = resolveFluidOrDefault(recipe.outputFluidId(), biogas);
            if (inFluid == Fluids.EMPTY || outFluid == Fluids.EMPTY) {
                continue;
            }
            for (ItemStack inputStack : resolveSpecStacks(recipe.inputItemOrTag(), recipe.inputCount())) {
                int yieldMb =
                        recipe.resolveOutputMb(
                                GiantGasPlatform.foodNutrition(inputStack),
                                OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB);
                if (yieldMb <= 0) {
                    continue;
                }
                var remainder = GiantGasPlatform.foodContainerRemainder(inputStack.copyWithCount(1));
                if (!remainder.isEmpty()) {
                    int returned = OrganicFermenterEngine.containerReturnCount(
                            recipe.inputCount(), remainder.getCount(), remainder.getMaxStackSize());
                    if (returned < 0) continue;
                    remainder = remainder.copyWithCount(returned);
                }
                list.add(
                        new FermenterEntry(
                                "ecera:organic_fermenter/custom_"
                                        + sanitizePath(recipe.id())
                                        + "_"
                                        + sanitizePath(GiantGasPlatform.itemId(inputStack)),
                                inputStack,
                                Math.max(1, GiantGasPlatform.foodNutrition(inputStack)),
                                remainder,
                                inFluid,
                                recipe.inputFluidMb(),
                                outFluid,
                                yieldMb,
                                recipe.feCost(),
                                recipe.ticks()));
            }
        }
        list.sort(
                Comparator.comparingInt(FermenterEntry::nutrition)
                        .reversed()
                        .thenComparing(FermenterEntry::id));
        return list;
    }

    private static Fluid resolveFuelFluid(GasFuelDefinition def) {
        if (!def.fluidId().isEmpty()) {
            Fluid exact = GiantGasPlatform.findFluid(def.fluidId());
            if (exact != Fluids.EMPTY) {
                return exact;
            }
        }
        if (!def.fluidTag().isEmpty()) {
            for (Fluid candidate : BuiltInRegistries.FLUID) {
                if (candidate != Fluids.EMPTY && GiantGasPlatform.hasFluidTag(candidate, def.fluidTag())) {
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
            for (Fluid candidate : BuiltInRegistries.FLUID) {
                if (candidate != Fluids.EMPTY && GiantGasPlatform.hasFluidTag(candidate, tag)) {
                    return candidate;
                }
            }
            return fallback;
        }
        Fluid exact = GiantGasPlatform.findFluid(idOrTag);
        return exact != Fluids.EMPTY ? exact : fallback;
    }

    private static int effectiveFePerBucket(GasFuelDefinition def) {
        GasFuelSpec legacy = def.legacySpec();
        if (legacy == GasFuelSpec.WATER_GAS && def.fePerBucket() == GasFuelRegistry.WATER_GAS.fePerBucket()) {
            return EceraConfig.waterGasEnergyPerBucket();
        }
        if (legacy == GasFuelSpec.NATURAL_GAS && def.fePerBucket() == GasFuelRegistry.NATURAL_GAS.fePerBucket()) {
            return EceraConfig.naturalGasEnergyPerBucket();
        }
        if (legacy == GasFuelSpec.BIOGAS && def.fePerBucket() == GasFuelRegistry.BIOGAS.fePerBucket()) {
            return EceraConfig.biogasEnergyPerBucket();
        }
        return def.fePerBucket();
    }

    private static int effectiveFePerTick(GasFuelDefinition def) {
        GasFuelSpec legacy = def.legacySpec();
        if (legacy == GasFuelSpec.WATER_GAS && def.fePerTick() == GasFuelRegistry.WATER_GAS.fePerTick()) {
            return EceraConfig.waterGasOutputFePerTick();
        }
        if (legacy == GasFuelSpec.NATURAL_GAS && def.fePerTick() == GasFuelRegistry.NATURAL_GAS.fePerTick()) {
            return EceraConfig.naturalGasOutputFePerTick();
        }
        if (legacy == GasFuelSpec.BIOGAS && def.fePerTick() == GasFuelRegistry.BIOGAS.fePerTick()) {
            return EceraConfig.biogasOutputFePerTick();
        }
        return def.fePerTick();
    }

    private static String sanitizePath(String raw) {
        return raw.toLowerCase(Locale.ROOT).replace(':', '_').replaceAll("[^a-z0-9/._-]", "_");
    }

    /**
     * Builds all Ecolera -> Machinera bridge recipes (Methane Ice Canning + 6 ASP Compressor recipes
     * + ASP Metal Former Extruder recipe) directly from {@link EceraExternalRecipes}.
     */
    public static List<Ic2BridgeEntry> ic2BridgeRecipes() {
        var list = new ArrayList<Ic2BridgeEntry>();

        List<ItemStack> canners =
                resolveItemStacks("mhera:canner", "mhera:solid_canner", "mhera:classic_canner");
        int canIdx = 0;
        for (var entry : EceraExternalRecipes.canningBottleRecipes()) {
            List<ItemStack> ingredient =
                    resolveSpecStacks(entry.ingredientId(), entry.ingredientCount());
            List<ItemStack> container =
                    resolveSpecStacks(entry.containerId(), entry.containerCount());
            ItemStack output = GiantGasPlatform.itemStack(entry.outputId(), entry.outputCount());
            if (!ingredient.isEmpty() && !container.isEmpty() && !output.isEmpty()) {
                list.add(
                        new Ic2BridgeEntry(
                                "ecera:mhera_recipes/canning_" + (canIdx++),
                                Component.translatable("jei.ecera.mhera_bridge.canning"),
                                List.of(ingredient, container),
                                output,
                                canners));
            }
        }

        List<ItemStack> compressors = new ArrayList<>(resolveItemStacks("mhera:compressor"));
        compressors.add(new ItemStack(GiantGasModule.GIANT_COMPRESSOR_UNIT.get()));
        int compIdx = 0;
        for (var entry : EceraExternalRecipes.compressorRecipes()) {
            List<ItemStack> input = resolveSpecStacks(entry.inputId(), entry.inputCount());
            ItemStack output = GiantGasPlatform.itemStack(entry.outputId(), entry.outputCount());
            if (!input.isEmpty() && !output.isEmpty()) {
                list.add(
                        new Ic2BridgeEntry(
                                "ecera:mhera_recipes/compressor_" + (compIdx++),
                                Component.translatable("jei.ecera.mhera_bridge.compressor"),
                                List.of(input),
                                output,
                                compressors));
            }
        }

        List<ItemStack> formers = resolveItemStacks("mhera:metal_former");
        int extIdx = 0;
        for (var entry : EceraExternalRecipes.extruderRecipes()) {
            List<ItemStack> input = resolveSpecStacks(entry.inputId(), entry.inputCount());
            ItemStack output = GiantGasPlatform.itemStack(entry.outputId(), entry.outputCount());
            if (!input.isEmpty() && !output.isEmpty()) {
                list.add(
                        new Ic2BridgeEntry(
                                "ecera:mhera_recipes/extruder_" + (extIdx++),
                                Component.translatable("jei.ecera.mhera_bridge.extruder"),
                                List.of(input),
                                output,
                                formers));
            }
        }
        return list;
    }

    /** Returns all Machinera workstation stacks relevant to {@link #ic2BridgeRecipes()}. */
    public static List<ItemStack> ic2BridgeCatalysts() {
        var list =
                new ArrayList<ItemStack>(
                        resolveItemStacks(
                                "mhera:canner",
                                "mhera:solid_canner",
                                "mhera:classic_canner",
                                "mhera:compressor",
                                "mhera:metal_former"));
        list.add(new ItemStack(GiantGasModule.GIANT_COMPRESSOR_UNIT.get()));
        return list;
    }

    /** Builds the 5 Giant Machine (3x3x3 multiblock) overview entries. */
    public static List<GiantMachineEntry> giantMachineEntries() {
        var list = new ArrayList<GiantMachineEntry>();
        for (GiantMachineType type : GiantMachineType.all()) {
            var blockHolder = GiantGasModule.giantUnitBlock(type);
            if (blockHolder == null) {
                continue;
            }
            GiantMachineSpec spec = type.effectiveSpec();
            ItemStack unitCube = new ItemStack(blockHolder.get(), 27);
            ItemStack sourceIcon = GiantGasPlatform.itemStack(spec.sourceMachineId(), 1);
            if (sourceIcon.isEmpty()) {
                sourceIcon = new ItemStack(blockHolder.get(), 1);
            }
            list.add(
                    new GiantMachineEntry(
                            "ecera:giant_machine/" + spec.id(),
                            type,
                            unitCube,
                            sourceIcon,
                            GiantMachineEngine.LANE_COUNT,
                            EceraConfig.giantMaxBatchPerLane(),
                            spec.baseTier(),
                            Math.toIntExact(spec.baseInputLimit(com.ecolera.ecera.config.EceraConfig.giantMaxBatchPerLane())),
                            spec.baseFePerTick(),
                            spec.baseOperationTicks(),
                            spec.waterPerOperationMb(),
                            spec.waterTankCapacityMb(),
                            spec.scrapChanceDenominator()));
        }
        return list;
    }

    /** Returns the 5 Giant Unit block stacks as catalysts/workstations. */
    public static List<ItemStack> giantMachineCatalysts() {
        var list = new ArrayList<ItemStack>();
        for (GiantMachineType type : GiantMachineType.all()) {
            var blockHolder = GiantGasModule.giantUnitBlock(type);
            if (blockHolder != null) {
                list.add(new ItemStack(blockHolder.get()));
            }
        }
        return list;
    }

    /** Builds informative JEI / EMI info pages for key Ecolera items and multiblocks. */
    public static List<InfoPage> infoPages() {
        var pages = new ArrayList<InfoPage>();
        pages.add(
                new InfoPage(
                        "ecera:info/methane_ice",
                        List.of(
                                new ItemStack(GiantGasModule.METHANE_ICE_CLUSTER_ITEM.get()),
                                new ItemStack(EceraFluids.NATURAL_GAS_CELL.get())),
                        List.of(
                                Component.translatable("tooltip.ecera.methane_ice_cluster"),
                                Component.translatable("jei.ecera.info.methane_ice.canning"),
                                Component.translatable(
                                        "jei.ecera.info.methane_ice.fuel",
                                        EceraDataSync.formatInt(EceraConfig.gasFurnaceGasPerItem()),
                                        EceraDataSync.formatInt(
                                                EceraConfig.naturalGasEnergyPerBucket()),
                                        EceraDataSync.formatInt(
                                                EceraConfig.naturalGasOutputFePerTick())))));
        pages.add(
                new InfoPage(
                        "ecera:info/giant_machines",
                        giantMachineCatalysts(),
                        List.of(
                                Component.translatable("tooltip.ecera.giant_unit"),
                                Component.translatable("tooltip.ecera.giant_unit.ports"),
                                Component.translatable("jei.ecera.info.giant_machines.usage"))));
        var cultureCells = new ArrayList<ItemStack>();
        cultureCells.add(new ItemStack(EceraFluids.CULTURE_MEDIUM_CELL.get()));
        cultureCells.add(new ItemStack(EceraFluids.BASIC_CULTURE_MEDIUM_CELL.get()));
        cultureCells.add(new ItemStack(EceraFluids.WATER_GAS_CELL.get()));
        ItemStack ic2BiogasCell = GiantGasPlatform.itemStack(EceraIds.MHERA_BIOGAS_CELL, 1);
        if (!ic2BiogasCell.isEmpty()) {
            cultureCells.add(ic2BiogasCell);
        }
        pages.add(
                new InfoPage(
                        "ecera:info/culture_cells",
                        cultureCells,
                        List.of(
                                Component.translatable("tooltip.ecera.water_gas_machine"),
                                Component.translatable("tooltip.ecera.culture_incubator"),
                                Component.translatable("tooltip.ecera.organic_fermenter"))));
        pages.add(
                new InfoPage(
                        "ecera:info/pv_power_upgrade",
                        List.of(
                                new ItemStack(GiantGasModule.PV_POWER_UPGRADE.get()),
                                new ItemStack(GiantGasModule.WATER_GAS_MACHINE_ITEM.get())),
                        List.of(
                                Component.translatable("tooltip.ecera.pv_power_upgrade"),
                                Component.translatable("tooltip.ecera.water_gas_machine"))));
        return pages;
    }

    /** Formats a Giant Machine's compact spec line for JEI/EMI category views. */
    public static Component giantSpecLine(GiantMachineEntry entry) {
        GiantMachineSpec spec = entry.type().effectiveSpec();
        if (spec.isFluidRecycler()) {
            long baseRateMb = (long) entry.lanes() * entry.batchPerLane() * entry.waterPerOpMb();
            long baseFePerTick = (long) entry.lanes() * entry.batchPerLane() * entry.baseFePerTick();
            return Component.translatable(
                    "jei.ecera.giant.spec_fluid_recycler",
                    EceraDataSync.formatInt(Math.max(1L, baseRateMb / 1_000L)),
                    EceraDataSync.formatInt(baseFePerTick),
                    EceraDataSync.formatInt(Math.max(1, spec.fluidScrapThresholdMb() / 1_000)));
        }
        if (entry.waterPerOpMb() > 0) {
            return Component.translatable(
                    "jei.ecera.giant.spec_water",
                    entry.lanes(),
                    entry.batchPerLane(),
                    entry.baseFePerTick(),
                    entry.baseTicks(),
                    EceraDataSync.formatInt(entry.waterPerOpMb()));
        }
        if (entry.scrapChanceDenom() > 0) {
            return Component.translatable(
                    "jei.ecera.giant.spec_scrap",
                    entry.lanes(),
                    entry.batchPerLane(),
                    entry.baseFePerTick(),
                    entry.baseTicks(),
                    entry.scrapChanceDenom());
        }
        return Component.translatable(
                "jei.ecera.giant.spec",
                entry.lanes(),
                entry.batchPerLane(),
                entry.baseFePerTick(),
                entry.baseTicks());
    }

    /** Formats a Giant Machine's power tier and port summary line. */
    public static Component giantPowerLine(GiantMachineEntry entry) {
        return Component.translatable(
                "jei.ecera.giant.power",
                entry.baseTier(),
                EceraDataSync.formatInt(entry.maxPacketFe()));
    }

    private static List<ItemStack> collectCoalDustInputs() {
        Map<Item, ItemStack> unique = new LinkedHashMap<>();
        Item ic2CoalDust = GiantGasPlatform.findItem("mhera:coal_dust");
        if (ic2CoalDust != null && ic2CoalDust != Items.AIR) {
            unique.put(ic2CoalDust, new ItemStack(ic2CoalDust));
        }
        for (ItemStack tagged :
                SolarPlatform.allItemsInTag(
                        EceraIds.commonTag("c", EceraIds.COMMON_TAG_DUSTS_COAL), 1)) {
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
        for (ItemStack tagged : SolarPlatform.allItemsInTag(EceraIds.TAG_CULTURE_NUTRIENTS, 1)) {
            if (!tagged.isEmpty()) {
                unique.putIfAbsent(tagged.getItem(), tagged);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private static List<ItemStack> resolveSpecStacks(String spec, int count) {
        if (spec == null || spec.isEmpty() || count <= 0) {
            return List.of();
        }
        if (spec.startsWith("#")) {
            return SolarPlatform.allItemsInTag(spec.substring(1), count);
        }
        ItemStack stack = GiantGasPlatform.itemStack(spec, count);
        return stack.isEmpty() ? List.of() : List.of(stack);
    }

    private static List<ItemStack> resolveItemStacks(String... ids) {
        var list = new ArrayList<ItemStack>(ids.length);
        for (String id : ids) {
            ItemStack stack = GiantGasPlatform.itemStack(id, 1);
            if (!stack.isEmpty()) {
                list.add(stack);
            }
        }
        return list;
    }
}
