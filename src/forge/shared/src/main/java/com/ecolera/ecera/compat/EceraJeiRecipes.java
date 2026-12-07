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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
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
import net.minecraftforge.registries.ForgeRegistries;

/** Shared Forge JEI recipe types, records, recipe collection, and catalyst registration. */
public final class EceraJeiRecipes {

    public static final ResourceLocation UID = EceraBridgePlatform.rl("jei_plugin");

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

    private EceraJeiRecipes() {}

    public static void registerRecipes(IRecipeRegistration registration) {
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

    public static void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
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

    public static Component giantSpecLine(GiantMachineEntry entry) {
        if (entry.waterPerOpMb() > 0) {
            return Component.translatable(
                    "jei.ecera.giant.spec_water",
                    entry.lanes(),
                    entry.batchPerLane(),
                    entry.baseEuPerTick(),
                    entry.baseTicks(),
                    entry.waterPerOpMb());
        }
        if (entry.scrapDenom() > 0) {
            return Component.translatable(
                    "jei.ecera.giant.spec_scrap",
                    entry.lanes(),
                    entry.batchPerLane(),
                    entry.baseEuPerTick(),
                    entry.baseTicks(),
                    entry.scrapDenom());
        }
        return Component.translatable(
                "jei.ecera.giant.spec",
                entry.lanes(),
                entry.batchPerLane(),
                entry.baseEuPerTick(),
                entry.baseTicks());
    }

    public static Component giantPowerLine(GiantMachineEntry entry) {
        return Component.translatable(
                "jei.ecera.giant.power", entry.baseTier(), entry.maxPacketEu());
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
}
