package com.ecolera.ecera.compat.wikiera;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.gas.OrganicFermenterBlockEntity;
import com.ecolera.ecera.solar.MolecularTransformerRecipe;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import com.wikiera.core.api.EraRecipeProvider;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiMachineRecipe;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

/**
 * Optional Wikiera {@link EraRecipeProvider} Java SPI exposing Ecolera's active Molecular
 * Transformer, Gas Generator, Gas Furnace, Water Gas Machine, Culture Incubator, and Organic
 * Fermenter recipes on Forge.
 */
public final class EceraRecipeProvider implements EraRecipeProvider {

    private static final String MT_MACHINE_ID = EceraIds.ecera(EceraIds.MOLECULAR_TRANSFORMER);
    private static final String GAS_GEN_ID = EceraIds.ecera(EceraIds.GAS_GENERATOR);
    private static final String GAS_FURNACE_ID = EceraIds.ecera(EceraIds.GAS_FURNACE);
    private static final String WATER_GAS_MACHINE_ID = EceraIds.ecera(EceraIds.WATER_GAS_MACHINE);
    private static final String CULTURE_INCUBATOR_ID = EceraIds.ecera(EceraIds.CULTURE_INCUBATOR);
    private static final String ORGANIC_FERMENTER_ID = EceraIds.ecera(EceraIds.ORGANIC_FERMENTER);

    @Override
    public String id() {
        return "ecera:machines";
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForOutput(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return List.of();
        }
        String norm = itemId.trim();
        String lookupFluid = fluidForContainer(norm);
        List<WikiMachineRecipe> results = new ArrayList<>();

        // 1. Molecular Transformer
        for (MolecularTransformerRecipe mt : activeMtRecipes()) {
            String outId = EceraBridgePlatform.itemId(mt.resolveOutput());
            if (norm.equalsIgnoreCase(outId) || norm.equalsIgnoreCase(MT_MACHINE_ID)) {
                results.add(toMtWikiRecipe(mt));
            }
        }

        // 2. Gas Process Machines
        for (GasProcessRecipe recipe : GasProcessRegistry.DEFAULT.all()) {
            String machineId = machineBlockId(recipe.machine());
            if (norm.equalsIgnoreCase(machineId)
                    || norm.equalsIgnoreCase(recipe.outputFluidId())
                    || (lookupFluid != null && lookupFluid.equalsIgnoreCase(recipe.outputFluidId()))) {
                results.add(toGasProcessWikiRecipe(recipe));
            }
        }

        // 3. Gas Generator & Gas Furnace (when querying machine block directly)
        if (norm.equalsIgnoreCase(GAS_GEN_ID)) {
            for (GasFuelDefinition def : GasFuelRegistry.DEFAULT.all()) {
                results.add(toGasGeneratorWikiRecipe(def));
            }
        }
        if (norm.equalsIgnoreCase(GAS_FURNACE_ID)) {
            for (GasFuelDefinition def : GasFuelRegistry.DEFAULT.all()) {
                results.add(toGasFurnaceWikiRecipe(def));
            }
        }

        return results;
    }

    @Override
    public List<WikiMachineRecipe> getRecipesForInput(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return List.of();
        }
        String norm = itemId.trim();
        String lookupFluid = fluidForContainer(norm);
        String fluidCandidate = lookupFluid != null ? lookupFluid : norm;
        Item probeItem = EceraBridgePlatform.findItem(norm);
        ItemStack probe = probeItem == null ? ItemStack.EMPTY : new ItemStack(probeItem);
        Fluid probeFluid = EceraBridgePlatform.findFluid(fluidCandidate);
        List<WikiMachineRecipe> results = new ArrayList<>();

        // 1. Molecular Transformer inputs
        for (MolecularTransformerRecipe mt : activeMtRecipes()) {
            boolean matches = false;
            if (!probe.isEmpty() && mt.input().test(probe)) {
                matches = true;
            } else {
                for (ItemStack st : mt.input().getItems()) {
                    if (norm.equalsIgnoreCase(EceraBridgePlatform.itemId(st))) {
                        matches = true;
                        break;
                    }
                }
            }
            if (matches) {
                results.add(toMtWikiRecipe(mt));
            }
        }

        // 2. Gas Generator & Gas Furnace fuels
        for (GasFuelDefinition def : GasFuelRegistry.DEFAULT.all()) {
            if (def.matchesExactFluid(fluidCandidate)
                    || def.matchesFluidTag(
                            "forge", tag -> EceraBridgePlatform.hasFluidTag(probeFluid, tag))) {
                results.add(toGasGeneratorWikiRecipe(def));
                results.add(toGasFurnaceWikiRecipe(def));
            }
        }

        // 3. Gas Process Machines
        int foodNutrition = OrganicFermenterBlockEntity.foodNutrition(probe);
        for (GasProcessRecipe recipe : GasProcessRegistry.DEFAULT.all()) {
            boolean itemMatches =
                    !probe.isEmpty()
                            && recipe.matchesItem(
                                    norm,
                                    Math.max(1, recipe.inputCount()),
                                    foodNutrition,
                                    tag -> EceraBridgePlatform.hasItemTag(probe, tag));
            boolean fluidMatches =
                    recipe.inputFluidMb() > 0
                            && recipe.matchesFluid(
                                    fluidCandidate,
                                    "forge",
                                    tag -> EceraBridgePlatform.hasFluidTag(probeFluid, tag));
            if (itemMatches || fluidMatches) {
                results.add(toGasProcessWikiRecipe(recipe));
            }
        }

        return results;
    }

    private static List<MolecularTransformerRecipe> activeMtRecipes() {
        Map<ResourceLocation, MolecularTransformerRecipe> byId = new LinkedHashMap<>();
        Level level = clientLevel();
        if (level != null) {
            for (MolecularTransformerRecipe r :
                    level.getRecipeManager()
                            .getAllRecipesFor(SolarKineticRegistry.MT_RECIPE_TYPE.get())) {
                if (r.isAvailable()) {
                    byId.put(r.getId(), r);
                }
            }
        }
        for (MolecularTransformerRecipe addon : MolecularTransformerRecipe.allAddonRecipes()) {
            if (addon.isAvailable()) {
                byId.putIfAbsent(addon.getId(), addon);
            }
        }
        return new ArrayList<>(byId.values());
    }

    private static Level clientLevel() {
        try {
            return Minecraft.getInstance().level;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static WikiMachineRecipe toMtWikiRecipe(MolecularTransformerRecipe mt) {
        List<WikiItemStack> inputs = new ArrayList<>();
        ItemStack[] stacks = mt.input().getItems();
        if (stacks.length > 0) {
            String inId = EceraBridgePlatform.itemId(stacks[0]);
            if (!inId.isEmpty()) {
                inputs.add(WikiItemStack.of(inId, Math.max(1, mt.inputCount())));
            }
        }
        ItemStack outStack = mt.resolveOutput();
        String outId = EceraBridgePlatform.itemId(outStack);
        List<WikiItemStack> outputs =
                outId.isEmpty()
                        ? List.of()
                        : List.of(WikiItemStack.of(outId, Math.max(1, outStack.getCount())));
        int nominalEuTick = 512;
        int ticks = (int) Math.max(1L, Math.min(Integer.MAX_VALUE, mt.energy() / nominalEuTick));
        return new WikiMachineRecipe(
                MT_MACHINE_ID,
                "Molecular Transformer",
                inputs,
                outputs,
                nominalEuTick,
                ticks,
                "",
                formatEu(mt.energy()) + " EU",
                WikiBlock.ProgressStyle.ARROW);
    }

    private static WikiMachineRecipe toGasGeneratorWikiRecipe(GasFuelDefinition def) {
        String fluidId = def.fluidId().isEmpty() ? "#" + def.fluidTag() : def.fluidId();
        int euPerBucket = def.euPerBucket();
        int euPerTick = def.euPerTick();
        int ticks = Math.max(1, (int) Math.round((double) euPerBucket / Math.max(1, euPerTick)));
        return new WikiMachineRecipe(
                GAS_GEN_ID,
                "Gas Generator",
                List.of(),
                List.of(),
                euPerTick,
                ticks,
                "1,000 mB " + friendlyFluidName(fluidId),
                formatEu(euPerBucket) + " EU (" + euPerTick + " EU/t)",
                WikiBlock.ProgressStyle.SMELT);
    }

    private static WikiMachineRecipe toGasFurnaceWikiRecipe(GasFuelDefinition def) {
        String fluidId = def.fluidId().isEmpty() ? "#" + def.fluidTag() : def.fluidId();
        int mbPerItem = def.resolvedFurnaceMbPerItem(EceraConfig.gasFurnaceGasPerItem());
        int ticks = EceraConfig.gasFurnaceBaseTicks();
        return new WikiMachineRecipe(
                GAS_FURNACE_ID,
                "Gas Furnace",
                List.of(),
                List.of(),
                0,
                ticks,
                mbPerItem + " mB " + friendlyFluidName(fluidId) + " / item",
                "",
                WikiBlock.ProgressStyle.SMELT);
    }

    private static WikiMachineRecipe toGasProcessWikiRecipe(GasProcessRecipe recipe) {
        List<WikiItemStack> inputs = new ArrayList<>();
        if (recipe.isExactInputItem()) {
            inputs.add(WikiItemStack.of(recipe.inputItemOrTag(), recipe.inputCount()));
        } else if (recipe.isInputItemTag()) {
            inputs.add(WikiItemStack.of(recipe.inputItemOrTag(), recipe.inputCount()));
        } else if (recipe.isFoodNutritionRecipe()) {
            inputs.add(WikiItemStack.of("minecraft:bread", 1));
        }

        String fluidIn =
                recipe.inputFluidMb() > 0 && !recipe.inputFluidOrTag().isEmpty()
                        ? recipe.inputFluidMb() + " mB " + friendlyFluidName(recipe.inputFluidOrTag())
                        : "";
        String fluidOut =
                recipe.outputFluidMb() > 0
                        ? recipe.outputFluidMb() + " mB " + friendlyFluidName(recipe.outputFluidId())
                        : recipe.nutritionMultiplierMb()
                                + " mB/H "
                                + friendlyFluidName(recipe.outputFluidId());
        int euPerTick = (int) Math.round(recipe.baseEuPerTick());
        return new WikiMachineRecipe(
                machineBlockId(recipe.machine()),
                machineName(recipe.machine()),
                inputs,
                List.of(),
                euPerTick,
                recipe.ticks(),
                fluidIn,
                fluidOut,
                recipe.machine() == GasProcessMachine.WATER_GAS_MACHINE
                        ? WikiBlock.ProgressStyle.SMELT
                        : WikiBlock.ProgressStyle.EXTRACT);
    }

    private static String machineBlockId(GasProcessMachine machine) {
        return switch (machine) {
            case WATER_GAS_MACHINE -> WATER_GAS_MACHINE_ID;
            case CULTURE_INCUBATOR -> CULTURE_INCUBATOR_ID;
            case ORGANIC_FERMENTER -> ORGANIC_FERMENTER_ID;
        };
    }

    private static String machineName(GasProcessMachine machine) {
        return switch (machine) {
            case WATER_GAS_MACHINE -> "Water Gas Machine";
            case CULTURE_INCUBATOR -> "Culture Incubator";
            case ORGANIC_FERMENTER -> "Organic Fermenter";
        };
    }

    private static String fluidForContainer(String itemId) {
        return switch (itemId) {
            case "ecera:water_gas_cell", "ecera:water_gas_bucket" -> EceraIds.WATER_GAS_ID;
            case "ecera:natural_gas_cell", "ecera:natural_gas_bucket" -> EceraIds.NATURAL_GAS_ID;
            case "ecera:culture_medium_cell",
                    "ecera:basic_culture_medium_cell",
                    "ecera:culture_medium_bucket" ->
                    EceraIds.CULTURE_MEDIUM_ID;
            case "mhera:biogas_cell", "mhera:biogas_bucket" -> EceraIds.MHERA_BIOGAS_ID;
            case "mhera:hydrogen_cell", "mhera:hydrogen_bucket" -> EceraIds.MHERA_HYDROGEN_ID;
            case "minecraft:water_bucket", "mhera:water_cell" -> EceraIds.MINECRAFT_WATER_ID;
            default -> null;
        };
    }

    private static String friendlyFluidName(String fluidId) {
        if (EceraIds.WATER_GAS_ID.equals(fluidId)) {
            return "Water Gas";
        }
        if (EceraIds.NATURAL_GAS_ID.equals(fluidId)) {
            return "Natural Gas";
        }
        if (EceraIds.CULTURE_MEDIUM_ID.equals(fluidId)) {
            return "Culture Medium";
        }
        if (EceraIds.MHERA_BIOGAS_ID.equals(fluidId)) {
            return "Biogas";
        }
        if (EceraIds.MHERA_HYDROGEN_ID.equals(fluidId)) {
            return "Hydrogen";
        }
        if (EceraIds.MINECRAFT_WATER_ID.equals(fluidId)) {
            return "Water";
        }
        return fluidId == null ? "" : fluidId;
    }

    private static String formatEu(long eu) {
        if (eu >= 1_000_000L && eu % 100_000L == 0L) {
            double m = eu / 1_000_000.0;
            return m == Math.floor(m)
                    ? ((long) m) + "M"
                    : String.format(Locale.ROOT, "%.1fM", m);
        }
        if (eu >= 1_000L && eu % 1_000L == 0L) {
            return (eu / 1_000L) + "k";
        }
        return Long.toString(eu);
    }
}
