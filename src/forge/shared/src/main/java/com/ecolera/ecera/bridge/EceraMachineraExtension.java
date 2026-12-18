package com.ecolera.ecera.bridge;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.EceraChemicalRecipes;
import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.machinera.mhera.api.MachineraExtensionProvider;
import com.machinera.mhera.compat.MheraRecipeViewerApi;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.HeatTier;
import java.util.List;
import com.machinera.mhera.content.FluidFuelRegistry;
import com.machinera.mhera.power.RotorRegistry;
import com.machinera.mhera.power.RotorSpec;
import com.machinera.mhera.reactor.ReactorComponent;
import com.machinera.mhera.reactor.ReactorComponentRegistry;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@link MachineraExtensionProvider} SPI discovered once during Machinera 4.0.0 initialization on
 * Forge 1.19.2.
 *
 * <p>Registers Ecolera's 4 named fluid cells, compressor/extruder/canner recipes, chemical reaction
 * pool recipes, clean gas fuels for Machinera's Semifluid &amp; Fluid Heat Generators, Giant
 * Machine &amp; Gas Furnace JEI/EMI catalysts, and bidirectional rotor registry bridge with zero
 * Mixins.
 */
public final class EceraMachineraExtension implements MachineraExtensionProvider {

    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);

    @Override
    public String id() {
        return Ecolera.MOD_ID;
    }

    @Override
    public void register() {
        ensureRegistered();
    }

    /** Idempotent entry point safe to invoke from both Machinera SPI discovery and mod init. */
    public static void ensureRegistered() {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        registerNamedCells();
        registerMachineRecipes();
        registerChemicalPoolRecipes();
        registerFluidFuels();
        registerRecipeViewerCatalysts();
        registerReactorComponents();
        installRotorBridge();
    }

    private static void registerNamedCells() {
        // Biogas cells reuse mhera:biogas_cell natively.
        EceraExternalRecipes.registerNamedCell(
                true, "ecera:basic_culture_medium_cell", EceraIds.CULTURE_MEDIUM_ID);
        EceraExternalRecipes.registerNamedCell(
                false, "ecera:water_gas_cell", EceraIds.WATER_GAS_ID);
        EceraExternalRecipes.registerNamedCell(
                false, "ecera:natural_gas_cell", EceraIds.NATURAL_GAS_ID);
        EceraExternalRecipes.registerNamedCell(
                false, "ecera:culture_medium_cell", EceraIds.CULTURE_MEDIUM_ID);
    }

    private static void registerMachineRecipes() {
        // Methane ice canning bottle recipe (canner mode 0 / solid_canner / classic_canner).
        EceraExternalRecipes.registerCanningBottle(
                "mhera:fluid_cell", 1, "ecera:methane_ice_cluster", 3, "ecera:natural_gas_cell", 1);

        // Compressor recipes via #forge: common tags (Iridium -> ecera:iridium_ingot; Uranium -> mhera:uranium_ingot).
        // Raw uranium (#forge:raw_materials/uranium) is intentionally NOT overridden here so
        // Machinera's built-in 9 raw_uranium -> 1 raw_uranium_block rule stays authoritative.
        EceraExternalRecipes.registerCompressor("#forge:ores/iridium", 1, "ecera:iridium_ingot", 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:raw_materials/iridium", 1, "ecera:iridium_ingot", 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:ores/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:crushed_raw_materials/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:purified_ores/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#forge:dusts/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor("mhera:uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);

        // Metal former extruding recipe (Reinforced Iridium Plate mhera:iridium -> ecera:iridium_ingot).
        EceraExternalRecipes.registerExtruder("mhera:iridium", 1, "ecera:iridium_ingot", 1);
    }

    private static void registerChemicalPoolRecipes() {
        var recipes =
                EceraChemicalRecipes.all(true).stream()
                        .map(
                                spec ->
                                        new ChemicalReactionRecipe(
                                                spec.id(),
                                                spec.fluidInputs().stream()
                                                        .map(
                                                                f ->
                                                                        new ChemicalReactionRecipe
                                                                                .FluidAmount(
                                                                                f.fluidId(),
                                                                                f.amountMb()))
                                                        .toList(),
                                                spec.itemInputs().stream()
                                                        .map(
                                                                i ->
                                                                        new ChemicalReactionRecipe
                                                                                .ItemIngredient(
                                                                                i.idOrTag(),
                                                                                i.count()))
                                                        .toList(),
                                                spec.fluidOutputs().stream()
                                                        .map(
                                                                f ->
                                                                        new ChemicalReactionRecipe
                                                                                .FluidAmount(
                                                                                f.fluidId(),
                                                                                f.amountMb()))
                                                        .toList(),
                                                spec.itemOutputs().stream()
                                                        .map(
                                                                o ->
                                                                        new ChemicalReactionRecipe
                                                                                .ItemOutput(
                                                                                o.itemId(),
                                                                                o.count()))
                                                        .toList(),
                                                spec.duration(),
                                                spec.energyPerTick(),
                                                List.of(),
                                                HeatTier.byId(spec.heatTier())))
                        .toList();
        ChemicalReactionRecipes.registerAddon(recipes);
    }

    private static void registerFluidFuels() {
        // Expose Ecolera clean gases to Machinera's Semifluid Generator & Liquid Fuel Firebox.
        FluidFuelRegistry.registerSemifluidFuel(EceraIds.WATER_GAS_ID, 40, 1);
        FluidFuelRegistry.registerSemifluidFuel("#forge:water_gas", 40, 1);
        FluidFuelRegistry.registerSemifluidFuel(EceraIds.NATURAL_GAS_ID, 40, 2);
        FluidFuelRegistry.registerSemifluidFuel("#forge:natural_gas", 40, 2);

        FluidFuelRegistry.registerFluidHeatFuel(EceraIds.WATER_GAS_ID, 25, 1);
        FluidFuelRegistry.registerFluidHeatFuel("#forge:water_gas", 25, 1);
        FluidFuelRegistry.registerFluidHeatFuel(EceraIds.NATURAL_GAS_ID, 40, 1);
        FluidFuelRegistry.registerFluidHeatFuel("#forge:natural_gas", 40, 1);
    }

    private static void registerRecipeViewerCatalysts() {
        MheraRecipeViewerApi.registerCatalyst("macerator", "ecera:" + EceraIds.GIANT_MACERATOR_UNIT);
        MheraRecipeViewerApi.registerCatalyst(
                "compressor", "ecera:" + EceraIds.GIANT_COMPRESSOR_UNIT);
        MheraRecipeViewerApi.registerCatalyst("recycler", "ecera:" + EceraIds.GIANT_RECYCLER_UNIT);
        MheraRecipeViewerApi.registerCatalyst("extractor", "ecera:" + EceraIds.GIANT_EXTRACTOR_UNIT);
        MheraRecipeViewerApi.registerCatalyst(
                "ore_washer", "ecera:" + EceraIds.GIANT_ORE_WASHER_UNIT);
        MheraRecipeViewerApi.registerCatalyst(
                "fluid_recycler", "ecera:" + EceraIds.GIANT_FLUID_RECYCLER_UNIT);
        MheraRecipeViewerApi.registerCatalyst("smelting", "ecera:" + EceraIds.GAS_FURNACE);
    }

    private static void registerReactorComponents() {
        ReactorComponentRegistry.register(
                EceraIds.IRRADIANT_URANIUM_ROD_ID,
                ReactorComponent.fuelRod(
                        EceraConfigDefaults.IRRADIANT_URANIUM_ROD_CELLS,
                        EceraConfigDefaults.IRRADIANT_URANIUM_ROD_MAX_CYCLES,
                        EceraConfigDefaults.IRRADIANT_URANIUM_ROD_FE_PER_PULSE,
                        EceraConfigDefaults.IRRADIANT_URANIUM_ROD_HEAT_MULTIPLIER,
                        0.0,
                        "depleted_uranium_fuel_rod"));
    }

    private static void installRotorBridge() {
        // Inbound: any rotor registered in Machinera's shared RotorRegistry works in Ecolera kinetic generators.
        EceraRotorRegistry.DEFAULT.registerExternalResolver(
                key -> {
                    RotorSpec spec = RotorRegistry.get(key);
                    if (spec == null) {
                        return Optional.empty();
                    }
                    String fullTexture = spec.textureNamespace() + ":" + spec.texturePath();
                    return Optional.of(
                            new EceraRotorDefinition(
                                    spec.itemId(),
                                    spec.itemId(),
                                    spec.rating(),
                                    spec.windDiameter(),
                                    spec.waterDiameter(),
                                    spec.bladeWidth(),
                                    spec.maxDurability(),
                                    spec.maxSafeWind(),
                                    spec.waterAllowed(),
                                    fullTexture));
                });

        // Outbound: any addon rotor registered in EceraRotorRegistry also works in Machinera kinetic generators.
        EceraRotorRegistry.DEFAULT.addRegistrationListener(
                def -> {
                    if (def.legacySpec() != null) {
                        return;
                    }
                    try {
                        RotorRegistry.register(
                                new RotorSpec(
                                        def.itemId(),
                                        def.rating(),
                                        def.windDiameter(),
                                        def.waterDiameter(),
                                        def.bladeWidth(),
                                        def.maxDurability(),
                                        def.maxSafeWind(),
                                        def.waterAllowed(),
                                        def.textureLocation()));
                    } catch (IllegalArgumentException ignored) {
                        // Built-in rotor or already handled.
                    }
                });
    }
}
