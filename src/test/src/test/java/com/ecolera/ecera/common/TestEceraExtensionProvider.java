package com.ecolera.ecera.common;

import com.ecolera.ecera.api.EceraExtensionProvider;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.giant.GiantFluidSpec;
import com.ecolera.ecera.common.giant.GiantMachineRegistry;
import com.ecolera.ecera.common.giant.GiantMachineSpec;
import com.ecolera.ecera.common.giant.GiantStructureValidator;
import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.common.kinetic.KineticTierRegistry;
import com.ecolera.ecera.common.kinetic.SimpleKineticTierSpec;
import com.ecolera.ecera.common.solar.MolecularTransformerRecipeDefinition;
import com.ecolera.ecera.common.solar.MolecularTransformerRegistry;
import com.ecolera.ecera.common.solar.SimpleSolarHelmetDefinition;
import com.ecolera.ecera.common.solar.SimpleSolarTierSpec;
import com.ecolera.ecera.common.solar.SolarHelmetRegistry;
import com.ecolera.ecera.common.solar.SolarTierRegistry;

import java.util.List;

/** Test {@link EceraExtensionProvider} discovered via {@code META-INF/services}. */
public final class TestEceraExtensionProvider implements EceraExtensionProvider {

    public static final String HYDROGEN_FLUID_ID = "testaddon:hydrogen_gas";
    public static final String WATER_GAS_CHARCOAL_RECIPE_ID = "testaddon:charcoal_water_gas";
    public static final String GIANT_DISTILLER_ID = "testaddon:giant_distiller";
    public static final String TITANIUM_ROTOR_ID = "testaddon:titanium_rotor";
    public static final String TITANIUM_ROTOR_TEXTURE = "testaddon:textures/entity/titanium_rotor.png";
    public static final String ULTRA_KINETIC_TIER_ID = "testaddon:ultra_precision";
    public static final String PHOTONIC_SOLAR_TIER_ID = "testaddon:photonic_solar";
    public static final String PHOTONIC_HELMET_ID = "testaddon:photonic_solar_helmet";
    public static final String MT_CUSTOM_ALLOY_ID = "testaddon:mt_custom_alloy";

    public static final SimpleSolarTierSpec PHOTONIC_TIER = new SimpleSolarTierSpec(
            PHOTONIC_SOLAR_TIER_ID, "photonic_solar_panel", 16_384, 8_192, 100_000_000, 6);

    @Override
    public String id() {
        return "testaddon:extensibility_provider";
    }

    @Override
    public void registerGasFuels(GasFuelRegistry registry) {
        registry.registerAddon(new GasFuelDefinition(
                HYDROGEN_FLUID_ID,
                HYDROGEN_FLUID_ID,
                "c:hydrogen",
                48_000,
                128,
                25,
                "fluid.testaddon.hydrogen_gas",
                ""));
    }

    @Override
    public void registerGasProcesses(GasProcessRegistry registry) {
        registry.registerAddon(new GasProcessRecipe(
                WATER_GAS_CHARCOAL_RECIPE_ID,
                GasProcessMachine.WATER_GAS_MACHINE,
                "minecraft:charcoal",
                2,
                "minecraft:water",
                200,
                "ecera:water_gas",
                1_500,
                1_500,
                150,
                0,
                ""));
    }

    @Override
    public void registerGiantMachines(GiantMachineRegistry registry) {
        GiantMachineSpec distiller = new GiantMachineSpec(
                GIANT_DISTILLER_ID,
                "giant_distiller_unit",
                "testaddon:distiller",
                80,
                16,
                4,
                0,
                new GiantFluidSpec("testaddon:crude_oil", "c:crude_oil", 32_000, 250),
                new GiantFluidSpec("testaddon:refined_fuel", "", 32_000, 150));
        GiantStructureValidator validator =
                (bounds, facing, blockIdAt) ->
                        "testaddon:giant_distiller_core".equals(blockIdAt.apply(bounds.core()));
        registry.register(distiller, validator);
    }

    @Override
    public void registerRotors(EceraRotorRegistry registry) {
        registry.register(new EceraRotorDefinition(
                TITANIUM_ROTOR_ID,
                TITANIUM_ROTOR_ID,
                135,
                13,
                9,
                12,
                1_200_000,
                150,
                true,
                TITANIUM_ROTOR_TEXTURE));
    }

    @Override
    public void registerKineticTiers(KineticTierRegistry registry) {
        registry.register(new SimpleKineticTierSpec(
                ULTRA_KINETIC_TIER_ID, 3.0, 0.25, "gui.testaddon.kinetic.ultra", 2));
    }

    @Override
    public void registerSolarTiers(SolarTierRegistry registry) {
        registry.register(PHOTONIC_TIER);
    }

    @Override
    public void registerSolarHelmets(SolarHelmetRegistry registry) {
        registry.register(new SimpleSolarHelmetDefinition(
                PHOTONIC_HELMET_ID,
                "photonic_solar_helmet",
                PHOTONIC_TIER,
                6,
                100_000_000,
                32_768,
                500,
                0.95,
                true,
                true));
    }

    @Override
    public void registerMolecularTransformerRecipes(MolecularTransformerRegistry registry) {
        registry.registerAddon(new MolecularTransformerRecipeDefinition(
                MT_CUSTOM_ALLOY_ID,
                List.of("minecraft:iron_ingot", "#c:ingots/steel"),
                2,
                "testaddon:quantum_alloy",
                1,
                250_000L,
                ""));
    }
}
