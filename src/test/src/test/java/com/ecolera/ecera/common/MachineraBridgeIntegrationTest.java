package com.ecolera.ecera.common;

import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.machinera.mhera.compat.MheraRecipeViewerApi;
import com.machinera.mhera.content.FluidFuelRegistry;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.power.RotorRegistry;
import com.machinera.mhera.power.RotorSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cross-mod integration tests validating Ecolera's zero-Mixin contracts directly against
 * Machinera 3.0.0's public registries ({@link CellFamily}, {@link ProcessingMachine},
 * {@link FluidFuelRegistry}, {@link RotorRegistry}, {@link MheraRecipeViewerApi},
 * {@link UpgradeIds}).
 */
class MachineraBridgeIntegrationTest {

    @AfterEach
    void cleanupMachineraTestRegistries() {
        ProcessingMachine.clearAddonRegistrationsForTest();
        RotorRegistry.clearAddonsForTest();
        MheraRecipeViewerApi.clearForTest();
    }

    @Test
    void namedFluidCellsRegisterCleanlyInMachineraCellFamily() {
        CellFamily.registerNamedCell(
                CellFamily.BASIC, "ecera:basic_culture_medium_cell", EceraIds.CULTURE_MEDIUM_ID);
        CellFamily.registerNamedCell(
                CellFamily.UNIVERSAL, "ecera:water_gas_cell", EceraIds.WATER_GAS_ID);
        CellFamily.registerNamedCell(
                CellFamily.UNIVERSAL, "ecera:natural_gas_cell", EceraIds.NATURAL_GAS_ID);
        CellFamily.registerNamedCell(
                CellFamily.UNIVERSAL, "ecera:culture_medium_cell", EceraIds.CULTURE_MEDIUM_ID);

        assertEquals(
                EceraIds.WATER_GAS_ID,
                CellFamily.fluidForNamedCell("ecera:water_gas_cell"));
        assertEquals(
                EceraIds.NATURAL_GAS_ID,
                CellFamily.fluidForNamedCell("ecera:natural_gas_cell"));
        assertEquals(
                EceraIds.CULTURE_MEDIUM_ID,
                CellFamily.fluidForNamedCell("ecera:basic_culture_medium_cell"));
        assertEquals(
                "ecera:water_gas_cell",
                CellFamily.namedCellIdForFluid(CellFamily.UNIVERSAL, EceraIds.WATER_GAS_ID));
        assertEquals(
                "ecera:basic_culture_medium_cell",
                CellFamily.namedCellIdForFluid(CellFamily.BASIC, EceraIds.CULTURE_MEDIUM_ID));
        assertTrue(CellFamily.BASIC.admits(EceraIds.CULTURE_MEDIUM_ID));
        assertTrue(CellFamily.allNamedCellIds().contains("ecera:water_gas_cell"));
        assertTrue(CellFamily.allNamedCellIds().contains("ecera:basic_culture_medium_cell"));
    }

    @Test
    void compressorAddonsSupportCrossLoaderTagAliases() {
        ProcessingMachine.registerAddon(
                "compressor",
                new ProcessingMachine.Recipe("#c:ores/iridium", 1, "ecera:iridium_ingot", 1));
        ProcessingMachine.registerAddon(
                "compressor",
                new ProcessingMachine.Recipe("#c:ores/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1));

        ProcessingMachine.Recipe iridiumViaForgeTag =
                ProcessingMachine.recipe(
                        "compressor",
                        "thirdparty:iridium_ore",
                        "forge:ores/iridium"::equals);
        assertNotNull(iridiumViaForgeTag);
        assertEquals("ecera:iridium_ingot", iridiumViaForgeTag.output());

        ProcessingMachine.Recipe uraniumViaCommonTag =
                ProcessingMachine.recipe(
                        "compressor",
                        "mhera:uranium_ore",
                        "c:ores/uranium"::equals);
        assertNotNull(uraniumViaCommonTag);
        assertEquals(EceraIds.MHERA_URANIUM_INGOT, uraniumViaCommonTag.output());
    }

    @Test
    void cleanGasFuelsBridgeIntoMachineraSemifluidAndFluidHeatRegistries() {
        FluidFuelRegistry.registerSemifluidFuel(EceraIds.WATER_GAS_ID, 10, 1);
        FluidFuelRegistry.registerSemifluidFuel("#c:water_gas", 10, 1);
        FluidFuelRegistry.registerSemifluidFuel(EceraIds.NATURAL_GAS_ID, 10, 2);
        FluidFuelRegistry.registerFluidHeatFuel(EceraIds.WATER_GAS_ID, 25, 1);
        FluidFuelRegistry.registerFluidHeatFuel(EceraIds.NATURAL_GAS_ID, 40, 1);

        var wgSemi = FluidFuelRegistry.findSemifluid(EceraIds.WATER_GAS_ID, null);
        assertNotNull(wgSemi);
        assertEquals(10, wgSemi.euPerMb());
        assertEquals(10, wgSemi.euPerTick());

        var ngSemi = FluidFuelRegistry.findSemifluid(EceraIds.NATURAL_GAS_ID, null);
        assertNotNull(ngSemi);
        assertEquals(20, ngSemi.euPerTick());

        var thirdPartyWg =
                FluidFuelRegistry.findSemifluid("other:syngas", "forge:water_gas"::equals);
        assertNotNull(thirdPartyWg);
        assertEquals(10, thirdPartyWg.euPerMb());

        var wgHeat = FluidFuelRegistry.findFluidHeat(EceraIds.WATER_GAS_ID, null);
        var ngHeat = FluidFuelRegistry.findFluidHeat(EceraIds.NATURAL_GAS_ID, null);
        assertNotNull(wgHeat);
        assertNotNull(ngHeat);
        assertEquals(25, wgHeat.huPerTick());
        assertEquals(40, ngHeat.huPerTick());
    }

    @Test
    void giantMachinesAndGasFurnaceRegisterAsMachineraViewerCatalysts() {
        MheraRecipeViewerApi.registerCatalyst("macerator", "ecera:" + EceraIds.GIANT_MACERATOR_UNIT);
        MheraRecipeViewerApi.registerCatalyst("compressor", "ecera:" + EceraIds.GIANT_COMPRESSOR_UNIT);
        MheraRecipeViewerApi.registerCatalyst("recycler", "ecera:" + EceraIds.GIANT_RECYCLER_UNIT);
        MheraRecipeViewerApi.registerCatalyst("extractor", "ecera:" + EceraIds.GIANT_EXTRACTOR_UNIT);
        MheraRecipeViewerApi.registerCatalyst("ore_washer", "ecera:" + EceraIds.GIANT_ORE_WASHER_UNIT);
        MheraRecipeViewerApi.registerCatalyst("smelting", "ecera:" + EceraIds.GAS_FURNACE);

        assertTrue(MheraRecipeViewerApi.catalystsFor("macerator").contains("ecera:giant_macerator_unit"));
        assertTrue(MheraRecipeViewerApi.catalystsFor("ore_washer").contains("ecera:giant_ore_washer_unit"));
        assertTrue(MheraRecipeViewerApi.catalystsFor("smelting").contains("ecera:gas_furnace"));
    }

    @Test
    void bidirectionalSharedRotorRegistryBridgePreservesTexturesAndUnbreakableRotors() {
        EceraRotorRegistry eceraRotors = new EceraRotorRegistry();
        Function<String, Optional<EceraRotorDefinition>> inbound =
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
                };
        Consumer<EceraRotorDefinition> outbound =
                def -> {
                    if (def.legacySpec() != null) {
                        return;
                    }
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
                };

        eceraRotors.registerExternalResolver(inbound);
        eceraRotors.addRegistrationListener(outbound);

        // 1. Addon registers directly in Machinera RotorRegistry (including unbreakable maxDurability=0)
        int netId =
                RotorRegistry.register(
                        new RotorSpec(
                                "otheraddon:osmium_rotor",
                                180,
                                13,
                                10,
                                14,
                                0,
                                140,
                                true,
                                "otheraddon:textures/item/osmium_rotor_model.png"));
        assertTrue(netId > 5);

        EceraRotorDefinition resolvedInEcera =
                eceraRotors.byItemId("otheraddon:osmium_rotor").orElseThrow();
        assertEquals(180, resolvedInEcera.rating());
        assertEquals(0, resolvedInEcera.maxDurability());
        assertEquals(100.0, resolvedInEcera.remainingPercent(0));
        assertEquals("otheraddon", resolvedInEcera.textureNamespace());
        assertEquals("textures/item/osmium_rotor_model.png", resolvedInEcera.texturePath());

        // 2. Addon registers in EceraRotorRegistry -> mirrored automatically to Machinera RotorRegistry
        eceraRotors.register(
                new EceraRotorDefinition(
                        "ecaddon:iridium_rotor",
                        "ecaddon:iridium_rotor",
                        210,
                        15,
                        12,
                        15,
                        900_000,
                        160,
                        true,
                        "ecaddon:textures/entity/iridium_rotor.png"));

        RotorSpec mirroredInMhera = RotorRegistry.get("ecaddon:iridium_rotor");
        assertNotNull(mirroredInMhera);
        assertEquals(210, mirroredInMhera.rating());
        assertEquals("ecaddon", mirroredInMhera.textureNamespace());
        assertEquals("textures/entity/iridium_rotor.png", mirroredInMhera.texturePath());
        assertTrue(RotorRegistry.networkId("ecaddon:iridium_rotor") > 5);
        assertFalse(RotorRegistry.isWaterAllowed("mhera:wooden_rotor"));
        assertTrue(RotorRegistry.isWaterAllowed("ecaddon:iridium_rotor"));

        // 3. UpgradeIds canonical alignment check
        assertEquals("mhera:overclocker_upgrade", UpgradeIds.OVERCLOCKER);
        assertEquals("mhera:fluid_pulling_upgrade", UpgradeIds.FLUID_PULLING);
    }
}
