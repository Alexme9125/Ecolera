package com.ecolera.ecera.common;

import com.ecolera.ecera.api.EceraApi;
import com.ecolera.ecera.api.EceraExtensionProvider;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.CultureIncubatorEngine;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFurnaceEngine;
import com.ecolera.ecera.common.gas.GasGeneratorEngine;
import com.ecolera.ecera.common.gas.GasMachineOutcome;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.gas.OrganicFermenterEngine;
import com.ecolera.ecera.common.gas.ResolvedGasFuel;
import com.ecolera.ecera.common.gas.WaterGasEngine;
import com.ecolera.ecera.common.giant.BlockFace;
import com.ecolera.ecera.common.giant.BlockPos3;
import com.ecolera.ecera.common.giant.GiantFluidSpec;
import com.ecolera.ecera.common.giant.GiantMachineEngine;
import com.ecolera.ecera.common.giant.GiantMachineRegistry;
import com.ecolera.ecera.common.giant.GiantMachineSpec;
import com.ecolera.ecera.common.giant.GiantStructureValidator;
import com.ecolera.ecera.common.giant.MultiblockBounds;
import com.ecolera.ecera.common.giant.MultiblockGeometry;
import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.common.kinetic.KineticCalculation;
import com.ecolera.ecera.common.kinetic.KineticTierRegistry;
import com.ecolera.ecera.common.kinetic.RotorWearAccumulator;
import com.ecolera.ecera.common.kinetic.SimpleKineticTierSpec;
import com.ecolera.ecera.common.solar.MolecularTransformerRecipeDefinition;
import com.ecolera.ecera.common.solar.MolecularTransformerRegistry;
import com.ecolera.ecera.common.solar.SimpleSolarHelmetDefinition;
import com.ecolera.ecera.common.solar.SimpleSolarTierSpec;
import com.ecolera.ecera.common.solar.SolarHelmetEngine;
import com.ecolera.ecera.common.solar.SolarHelmetRegistry;
import com.ecolera.ecera.common.solar.SolarPanelEngine;
import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.common.solar.SolarTierRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Comprehensive Phase 3B extensibility verification suite covering all open registries,
 * fluid-identity preservation bugfixes, custom 3x3x3 giant machines, custom rotors &amp; kinetic
 * tiers, custom solar tiers &amp; helmets, custom gas/MT recipes, and {@code ServiceLoader} SPI
 * discovery.
 */
class ExtensibilityApiTest {

    // ---- 1. Clean Gas Extensibility & Third-Party Fluid Preservation Bugfix ----

    @Test
    void thirdPartyTaggedGasFuelStrictlyPreservesOriginalFluidId() {
        GasFuelRegistry registry = new GasFuelRegistry();
        String foreignFluidId = "othermod:synthetic_methane";

        Optional<ResolvedGasFuel> resolvedOpt =
                registry.resolve(foreignFluidId, "c", EceraIds.TAG_GAS_FUEL::equals);
        assertTrue(resolvedOpt.isPresent(), "Generic #ecera:gas_fuel fluid must resolve");

        ResolvedGasFuel resolved = resolvedOpt.get();
        assertEquals(foreignFluidId, resolved.fluidId());
        assertNotEquals(EceraIds.WATER_GAS_ID, resolved.fluidId(),
                "Third-party #ecera:gas_fuel must NEVER be silently rewritten to ecera:water_gas");

        // Verify GasGeneratorEngine preserves exact original fluidId across fill, drain, and tick
        GasGeneratorEngine gen = new GasGeneratorEngine();
        assertEquals(1_000, gen.fillGas(resolved, 1_000, false));
        assertEquals(foreignFluidId, gen.storedFluidId());

        // Reject mixing a different gas fuel while tank is non-empty
        ResolvedGasFuel waterGas =
                registry.resolve(EceraIds.WATER_GAS_ID, "c", tag -> false).orElseThrow();
        assertEquals(0, gen.fillGas(waterGas, 500, false));
        assertEquals(foreignFluidId, gen.storedFluidId());

        // Partial drain preserves original fluidId; burning produces FE
        assertEquals(200, gen.drainGas(200, false));
        assertEquals(800, gen.gasMb());
        assertEquals(foreignFluidId, gen.storedFluidId());

        double generated = gen.tick(null);
        assertTrue(generated > 0.0);
        assertEquals(foreignFluidId, gen.storedFluidId());

        // Verify GasFurnaceEngine preserves exact original fluidId across fill and smelting
        GasFurnaceEngine furnace = new GasFurnaceEngine();
        assertEquals(500, furnace.fillGas(resolved, 500, false));
        assertEquals(foreignFluidId, furnace.storedFluidId());
        assertEquals(0, furnace.fillGas(waterGas, 100, false));
        assertEquals(foreignFluidId, furnace.storedFluidId());
    }

    @Test
    void parameterizedHighTierGasTurbineAndCustomFurnaceRates() {
        GasFuelRegistry registry = new GasFuelRegistry();
        GasFuelDefinition hydrogen = new GasFuelDefinition(
                "addon:hydrogen",
                "addon:hydrogen_fluid",
                "c:hydrogen",
                64_000,
                256,
                20,
                "fluid.addon.hydrogen",
                "");
        registry.registerAddon(hydrogen);

        ResolvedGasFuel resolved =
                registry.resolve("addon:hydrogen_fluid", "c", tag -> false).orElseThrow();
        assertEquals("addon:hydrogen_fluid", resolved.fluidId());
        assertEquals(256, resolved.definition().fePerTick());
        assertEquals(20, resolved.definition().furnaceMbPerItem());

        // High-tier addon gas turbine: 64,000 mB tank, 400,000 FE buffer, EV Tier 4 (8,192 FE/t)
        GasGeneratorEngine evTurbine = new GasGeneratorEngine(64_000, 100_000.0, 4);
        assertEquals(64_000, evTurbine.tankCapacityMb());
        assertEquals(100_000.0, evTurbine.bufferCapacity(), 1e-9);
        assertEquals(4, evTurbine.outputTier());
        assertEquals(8_192.0, SolarTier.outputLimit(evTurbine.outputTier()), 1e-9);

        assertEquals(64_000, evTurbine.fillGas(resolved, 100_000, false));
        double generated = evTurbine.tick(null);
        assertEquals(256.0, generated, 1e-9);
        assertEquals("addon:hydrogen_fluid", evTurbine.storedFluidId());

        // Custom gas furnace with per-fuel 20 mB/item consumption (instead of hardcoded 50 mB/item)
        GasFurnaceEngine furnace =
                new GasFurnaceEngine(
                        32_000, GasFurnaceEngine.GAS_PER_ITEM_MB, GasFurnaceEngine.BASE_SMELT_TICKS);
        assertEquals(32_000, furnace.tankCapacityMb());
        assertEquals(100, furnace.fillGas(resolved, 100, false));
        GasMachineOutcome outcome = GasMachineOutcome.IDLE;
        for (int t = 0; t < furnace.operationTicks(); t++) {
            outcome = furnace.tick(true, true);
        }
        assertEquals(GasMachineOutcome.COMPLETED, outcome);
        assertEquals(80, furnace.gasMb(), "Should consume exactly 20 mB per item for hydrogen");
        assertEquals("addon:hydrogen_fluid", furnace.storedFluidId());
    }

    @Test
    void gasFuelDatapackReloadPreservesAddonsAndFiltersRequiredMod() {
        GasFuelRegistry registry = new GasFuelRegistry();
        GasFuelDefinition addonFuel = new GasFuelDefinition(
                "myaddon:syngas", "myaddon:syngas", "", 24_000, 48, 40, "", "");
        registry.registerAddon(addonFuel);

        GasFuelDefinition loadedDatapackFuel = new GasFuelDefinition(
                "pack:ethanol", "pack:ethanol", "", 20_000, 40, 45, "", "loaded_mod");
        GasFuelDefinition missingModFuel = new GasFuelDefinition(
                "pack:absent", "pack:absent", "", 99_000, 512, 10, "", "missing_mod");

        registry.replaceDatapackEntries(
                List.of(loadedDatapackFuel, missingModFuel), "loaded_mod"::equals);

        assertTrue(registry.byId("myaddon:syngas").isPresent(), "Addon fuel must survive reload");
        assertTrue(registry.byId("pack:ethanol").isPresent(), "Loaded-mod datapack fuel must load");
        assertFalse(registry.byId("pack:absent").isPresent(), "Unloaded required_mod must be skipped");
    }

    @Test
    void customGasProcessRecipesAndCustomPvBonusWorkAcrossAllThreeMachines() {
        GasProcessRegistry processes = new GasProcessRegistry();

        GasProcessRecipe customWaterGas = new GasProcessRecipe(
                "addon:coke_water_gas",
                GasProcessMachine.WATER_GAS_MACHINE,
                "addon:coal_coke",
                1,
                EceraIds.MINECRAFT_WATER_ID,
                150,
                EceraIds.WATER_GAS_ID,
                2_000,
                500,
                50,
                0,
                "");
        GasProcessRecipe customCulture = new GasProcessRecipe(
                "addon:yeast_culture",
                GasProcessMachine.CULTURE_INCUBATOR,
                "addon:yeast",
                1,
                EceraIds.MINECRAFT_WATER_ID,
                100,
                EceraIds.CULTURE_MEDIUM_ID,
                300,
                100,
                20,
                0,
                "");
        GasProcessRecipe customFerment = new GasProcessRecipe(
                "addon:biomass_ferment",
                GasProcessMachine.ORGANIC_FERMENTER,
                "addon:biomass",
                2,
                EceraIds.CULTURE_MEDIUM_ID,
                50,
                EceraIds.MHERA_BIOGAS_ID,
                600,
                100,
                25,
                0,
                "");

        processes.registerAddon(customWaterGas);
        processes.registerAddon(customCulture);
        processes.registerAddon(customFerment);

        // Verify matching & datapack reload survival
        processes.replaceDatapackEntries(List.of(), mod -> false);
        assertTrue(processes.matchItem(
                GasProcessMachine.WATER_GAS_MACHINE, "addon:coal_coke", 1, 0, t -> false).isPresent());
        assertTrue(processes.matchItem(
                GasProcessMachine.CULTURE_INCUBATOR, "addon:yeast", 1, 0, t -> false).isPresent());
        GasProcessRecipe matchedFerment = processes.matchItem(
                GasProcessMachine.ORGANIC_FERMENTER, "addon:biomass", 2, 0, t -> false).orElseThrow();
        assertEquals(600, matchedFerment.outputFluidMb());

        // WaterGasEngine custom PV bonus + custom recipe tick
        WaterGasEngine wg = new WaterGasEngine();
        wg.setCustomSolarBonusFePerTick(8.0);
        assertEquals(16.0, wg.effectiveSolarFePerTick(), 1e-9);
        wg.fillWater(1_000, false);
        GasMachineOutcome wgOut = GasMachineOutcome.IDLE;
        for (int t = 0; t < customWaterGas.ticks(); t++) {
            wgOut = wg.tickCustom(
                    true,
                    customWaterGas.inputFluidMb(),
                    customWaterGas.outputFluidMb(),
                    customWaterGas.baseFePerTick(),
                    customWaterGas.ticks(),
                    true, true, true, false, true);
        }
        assertEquals(GasMachineOutcome.COMPLETED, wgOut);
        assertEquals(2_000, wg.waterGasMb());
        assertEquals(850, wg.waterMb());

        // CultureIncubatorEngine custom recipe tick
        CultureIncubatorEngine ci = new CultureIncubatorEngine();
        ci.fillWater(500, false);
        ci.injectFe(1_000.0);
        GasMachineOutcome ciOut = GasMachineOutcome.IDLE;
        for (int t = 0; t < customCulture.ticks(); t++) {
            ciOut = ci.tickCustom(
                    true,
                    customCulture.inputFluidMb(),
                    customCulture.outputFluidMb(),
                    customCulture.baseFePerTick(),
                    customCulture.ticks());
        }
        assertEquals(GasMachineOutcome.COMPLETED, ciOut);
        assertEquals(300, ci.cultureMb());

        // OrganicFermenterEngine explicit custom recipe tick
        OrganicFermenterEngine of = new OrganicFermenterEngine();
        of.fillCulture(500, false);
        of.injectFe(1_000.0);
        GasMachineOutcome ofOut = GasMachineOutcome.IDLE;
        for (int t = 0; t < customFerment.ticks(); t++) {
            ofOut = of.tickCustom(
                    true,
                    1,
                    customFerment.outputFluidMb(),
                    customFerment.inputFluidMb(),
                    customFerment.baseFePerTick(),
                    customFerment.ticks(),
                    true);
        }
        assertEquals(GasMachineOutcome.COMPLETED, ofOut);
        assertEquals(600, of.biogasMb());
    }

    // ---- 2. Giant 3x3x3 Multiblock Extensibility (Custom Fluids + Heterogeneous Validator) ----

    @Test
    void giantMachineSupportsCustomInputOutputFluidsAndHeterogeneousValidator() {
        GiantMachineRegistry registry = new GiantMachineRegistry();
        GiantFluidSpec acidIn = new GiantFluidSpec("addon:sulfuric_acid", "c:sulfuric_acid", 20_000, 200);
        GiantFluidSpec brineOut = new GiantFluidSpec("addon:mineral_brine", "", 20_000, 150);

        GiantMachineSpec customSpec = new GiantMachineSpec(
                "addon:giant_leacher",
                "giant_leacher_unit",
                "addon:leacher",
                10,
                16,
                4,
                0,
                acidIn,
                brineOut);
        assertTrue(customSpec.usesInputFluid());
        assertTrue(customSpec.usesOutputFluid());
        assertFalse(customSpec.usesWater(), "Custom non-water fluid spec must not report usesWater=true");
        assertTrue(acidIn.matchesFluid("addon:sulfuric_acid", "c", tag -> false));
        assertTrue(acidIn.matchesFluid("other:acid", "c", "c:sulfuric_acid"::equals));
        assertFalse(acidIn.matchesFluid(EceraIds.MINECRAFT_WATER_ID, "c", tag -> false));

        // Built-in config isolation check
        assertTrue(registry.isBuiltIn("ore_washer"));
        assertFalse(registry.isBuiltIn("addon:giant_leacher"));

        // Heterogeneous 3x3x3 validator: bottom-center core must be controller, corners ports, rest casing
        GiantStructureValidator heterogeneousValidator = (bounds, facing, blockIdAt) -> {
            for (BlockPos3 p : bounds.allPositions()) {
                String id = blockIdAt.apply(p);
                MultiblockBounds.BlockRole role = bounds.roleOf(p);
                if (role == MultiblockBounds.BlockRole.CORE) {
                    if (!"addon:leacher_core".equals(id)) {
                        return false;
                    }
                } else if (role == MultiblockBounds.BlockRole.CORNER) {
                    if (!"addon:leacher_port".equals(id)) {
                        return false;
                    }
                } else {
                    if (!"addon:acid_casing".equals(id)) {
                        return false;
                    }
                }
            }
            return true;
        };

        registry.register(customSpec, heterogeneousValidator);
        assertTrue(registry.byId("addon:giant_leacher").isPresent());
        assertTrue(registry.validatorFor("addon:giant_leacher").isPresent());

        // Verify MultiblockGeometry finds the heterogeneous structure from any member block
        BlockPos3 expectedCore = new BlockPos3(10, 64, 10);
        MultiblockBounds expectedBounds = MultiblockGeometry.boundsFromCore(expectedCore);
        Function<BlockPos3, String> worldBlocks = p -> {
            if (!expectedBounds.contains(p)) {
                return "minecraft:air";
            }
            MultiblockBounds.BlockRole role = expectedBounds.roleOf(p);
            return switch (role) {
                case CORE -> "addon:leacher_core";
                case CORNER -> "addon:leacher_port";
                default -> "addon:acid_casing";
            };
        };

        Optional<MultiblockBounds> found = MultiblockGeometry.find3x3x3(
                new BlockPos3(11, 66, 11),
                BlockFace.NORTH,
                worldBlocks,
                registry.validatorFor("addon:giant_leacher").orElseThrow());
        assertTrue(found.isPresent(), "Heterogeneous 3x3x3 structure must form");
        assertEquals(expectedCore, found.get().core());

        // Verify GiantMachineEngine consumes custom input fluid AND produces custom output fluid
        GiantMachineEngine engine = new GiantMachineEngine(customSpec);
        engine.injectFe(engine.energyCapacity());
        assertEquals(2_000, engine.fillInputFluid(2_000, false));
        AtomicInteger completedOps = new AtomicInteger();

        GiantMachineEngine.LaneHandler host = new GiantMachineEngine.LaneHandler() {
            @Override
            public int availableBatch(int lane, int maxBatch) {
                return lane == 0 ? Math.min(2, maxBatch) : 0;
            }

            @Override
            public void completeOperations(int lane, int completedOpsCount) {
                completedOps.addAndGet(completedOpsCount);
            }
        };

        for (int t = 0; t < customSpec.baseOperationTicks(); t++) {
            engine.tick(host);
        }
        assertEquals(2, completedOps.get(), "Lane 0 should complete batch of 2");
        assertEquals(1_600, engine.inputFluidMb(), "2 ops * 200 mB acid consumed");
        assertEquals(300, engine.outputFluidMb(), "2 ops * 150 mB brine produced");
        assertEquals(300, engine.drainOutputFluid(500, false));
        assertEquals(0, engine.outputFluidMb());
    }

    // ---- 3. Open Rotor & Kinetic Tier Extensibility ----

    @Test
    void customRotorWithThirdPartyTextureAndExternalResolverAndCustomKineticTier() {
        EceraRotorRegistry rotorRegistry = new EceraRotorRegistry();
        EceraRotorDefinition titanium = new EceraRotorDefinition(
                "myaddon:titanium_rotor",
                "myaddon:titanium_rotor",
                140,
                13,
                9,
                12,
                1_500_000,
                160,
                true,
                "myaddon:textures/entity/titanium_rotor.png");
        rotorRegistry.register(titanium);

        EceraRotorDefinition lookedUp =
                rotorRegistry.byItemId("myaddon:titanium_rotor").orElseThrow();
        assertEquals("myaddon:textures/entity/titanium_rotor.png", lookedUp.textureLocation());
        assertEquals("myaddon", lookedUp.textureNamespace());
        assertEquals("textures/entity/titanium_rotor.png", lookedUp.texturePath());
        assertEquals(13, lookedUp.diameter(false));
        assertEquals(9, lookedUp.diameter(true));
        assertTrue(KineticCalculation.canUseInWater(lookedUp));
        assertFalse(KineticCalculation.isOverWind(150.0, lookedUp));
        assertTrue(KineticCalculation.isOverWind(161.0, lookedUp));

        // Phase 3A external bridge resolver hook
        EceraRotorDefinition bridgedRotor = new EceraRotorDefinition(
                "mhera:iridium_rotor",
                "mhera:iridium_rotor",
                160,
                15,
                11,
                14,
                3_000_000,
                200,
                true,
                "mhera:textures/items/rotor/iridium_rotor.png");
        Function<String, Optional<EceraRotorDefinition>> externalBridge =
                key -> "mhera:iridium_rotor".equals(key) ? Optional.of(bridgedRotor) : Optional.empty();
        rotorRegistry.registerExternalResolver(externalBridge);
        assertEquals(bridgedRotor, rotorRegistry.byItemId("mhera:iridium_rotor").orElseThrow());
        assertTrue(rotorRegistry.isRotorItem("mhera:iridium_rotor"));

        // Custom KineticTierSpec
        KineticTierRegistry tierRegistry = new KineticTierRegistry();
        SimpleKineticTierSpec customTier = new SimpleKineticTierSpec(
                "myaddon:hyper_precision", 3.5, 0.25, "gui.myaddon.hyper", 2);
        tierRegistry.register(customTier);
        assertEquals(customTier, tierRegistry.byId("myaddon:hyper_precision").orElseThrow());

        assertEquals(350, KineticCalculation.scaleOutput(100.0, customTier));
        assertEquals(0.25, KineticCalculation.effectiveWearPerSecond(false, customTier), 1e-9);

        RotorWearAccumulator wear = new RotorWearAccumulator();
        assertEquals(0, wear.recordWearInterval(false, customTier.wearMultiplier()));
        assertEquals(0, wear.recordWearInterval(false, customTier.wearMultiplier()));
        assertEquals(0, wear.recordWearInterval(false, customTier.wearMultiplier()));
        assertEquals(1, wear.recordWearInterval(false, customTier.wearMultiplier()),
                "4 intervals at 0.25x wear must emit exactly 1 durability damage");
    }

    // ---- 4. Open Solar Tier, Solar Helmet & Molecular Transformer Extensibility ----

    @Test
    void customSolarTierHelmetAndMolecularTransformerAddonRegistry() {
        SolarTierRegistry solarTiers = new SolarTierRegistry();
        SimpleSolarTierSpec stellarTier = new SimpleSolarTierSpec(
                "myaddon:stellar_solar", "stellar_solar_panel", 32_768, 16_384, 200_000_000, 6);
        solarTiers.register(stellarTier);
        assertEquals(stellarTier, solarTiers.byId("myaddon:stellar_solar").orElseThrow());

        SolarPanelEngine panel = new SolarPanelEngine(stellarTier);
        assertEquals(32_768, panel.dayPower());
        assertEquals(16_384, panel.nightPower());
        assertEquals(200_000_000, panel.maxStorage());
        panel.tick(true, true, true, false, true, List.of());
        assertEquals(32_768.0, panel.storage(), 1e-9);

        SolarHelmetRegistry helmets = new SolarHelmetRegistry();
        SimpleSolarHelmetDefinition stellarHelmet = new SimpleSolarHelmetDefinition(
                "myaddon:stellar_helmet",
                "stellar_helmet",
                stellarTier,
                6,
                200_000_000,
                65_536,
                500,
                0.95,
                true,
                false);
        helmets.register(stellarHelmet);
        assertEquals(stellarHelmet, helmets.byId("myaddon:stellar_helmet").orElseThrow());

        SolarHelmetEngine helmetEngine = new SolarHelmetEngine(stellarHelmet);
        double[] charged = {0.0};
        SolarHelmetEngine.GenerationResult genResult = helmetEngine.tickGeneration(
                true,
                true,
                true,
                false,
                true,
                false,
                (slot, offer, tier) -> {
                    if (slot == SolarHelmetEngine.ChargeTargetSlot.CHEST) {
                        double take = Math.min(offer, 10_000.0);
                        charged[0] += take;
                        return take;
                    }
                    return 0.0;
                });
        assertEquals(32_768.0, genResult.generatedFe(), 1e-9);
        assertEquals(10_000.0, genResult.distributedFe(), 1e-9);
        assertEquals(10_000.0, charged[0], 1e-9);

        // Molecular Transformer programmatic addon registry
        MolecularTransformerRegistry mtRegistry = new MolecularTransformerRegistry();
        MolecularTransformerRecipeDefinition recipe = new MolecularTransformerRecipeDefinition(
                "myaddon:stellar_ingot",
                List.of("minecraft:netherite_ingot", "#c:ingots/platinum"),
                1,
                "#c:ingots/iridium",
                2,
                500_000L,
                "");
        mtRegistry.registerAddon(recipe);
        assertEquals(1, mtRegistry.addonRecipes().size());
        assertTrue(recipe.isOutputTag());
        assertEquals("c:ingots/iridium", recipe.outputTagId());
        assertEquals(2, recipe.inputItemsOrTags().size());
    }

    // ---- 5. ServiceLoader SPI Discovery ----

    @Test
    void serviceLoaderDiscoversEceraExtensionProviderIntoIsolatedRegistries() {
        GasFuelRegistry gasFuels = new GasFuelRegistry();
        GasProcessRegistry gasProcesses = new GasProcessRegistry();
        GiantMachineRegistry giantMachines = new GiantMachineRegistry();
        EceraRotorRegistry rotors = new EceraRotorRegistry();
        KineticTierRegistry kineticTiers = new KineticTierRegistry();
        SolarTierRegistry solarTiers = new SolarTierRegistry();
        SolarHelmetRegistry solarHelmets = new SolarHelmetRegistry();
        MolecularTransformerRegistry mtRecipes = new MolecularTransformerRegistry();

        List<EceraExtensionProvider> discovered = EceraApi.discoverExtensionsInto(
                ExtensibilityApiTest.class.getClassLoader(),
                gasFuels,
                gasProcesses,
                giantMachines,
                rotors,
                kineticTiers,
                solarTiers,
                solarHelmets,
                mtRecipes);

        assertFalse(discovered.isEmpty(), "ServiceLoader must discover TestEceraExtensionProvider");
        assertTrue(discovered.stream().anyMatch(p -> "testaddon:extensibility_provider".equals(p.id())));

        assertTrue(gasFuels.byId(TestEceraExtensionProvider.HYDROGEN_FLUID_ID).isPresent());
        assertTrue(gasProcesses.byId(TestEceraExtensionProvider.WATER_GAS_CHARCOAL_RECIPE_ID).isPresent());
        assertTrue(giantMachines.byId(TestEceraExtensionProvider.GIANT_DISTILLER_ID).isPresent());
        assertTrue(giantMachines.validatorFor(TestEceraExtensionProvider.GIANT_DISTILLER_ID).isPresent());

        EceraRotorDefinition rotor =
                rotors.byItemId(TestEceraExtensionProvider.TITANIUM_ROTOR_ID).orElseThrow();
        assertEquals(TestEceraExtensionProvider.TITANIUM_ROTOR_TEXTURE, rotor.textureLocation());

        assertTrue(kineticTiers.byId(TestEceraExtensionProvider.ULTRA_KINETIC_TIER_ID).isPresent());
        assertTrue(solarTiers.byId(TestEceraExtensionProvider.PHOTONIC_SOLAR_TIER_ID).isPresent());
        assertTrue(solarHelmets.byId(TestEceraExtensionProvider.PHOTONIC_HELMET_ID).isPresent());

        MolecularTransformerRecipeDefinition mt =
                mtRecipes.byId(TestEceraExtensionProvider.MT_CUSTOM_ALLOY_ID).orElseThrow();
        assertNotNull(mt);
        assertEquals(2, mt.inputItemsOrTags().size());
    }

    // ---- 6. L1-E1 Precedence / Multi-Mod Pruning & L1-E3 Dynamic Dual Fluid Tanks ----

    @Test
    void gasProcessPrecedencePrefersExactItemOverTagAndFoodWildcardAndPrunesMultiMods() {
        GasProcessRegistry registry = new GasProcessRegistry();
        GasProcessRecipe exactPhantom = new GasProcessRecipe(
                "ecera:culture_incubator_phantom_membrane",
                GasProcessMachine.CULTURE_INCUBATOR,
                "minecraft:phantom_membrane",
                1,
                EceraIds.MINECRAFT_WATER_ID,
                1_000,
                EceraIds.CULTURE_MEDIUM_ID,
                1_500,
                200,
                100,
                0,
                "",
                List.of());
        GasProcessRecipe exactSteak = new GasProcessRecipe(
                "addon:ferment_beef_override",
                GasProcessMachine.ORGANIC_FERMENTER,
                "minecraft:cooked_beef",
                1,
                EceraIds.CULTURE_MEDIUM_ID,
                50,
                "avera:organic_mana",
                500,
                200,
                80,
                0,
                "",
                List.of("avera", "mhera"));
        GasProcessRecipe tagRoute = new GasProcessRecipe(
                "addon:ferment_meat_tag",
                GasProcessMachine.ORGANIC_FERMENTER,
                "#c:foods/cooked_meat",
                1,
                EceraIds.CULTURE_MEDIUM_ID,
                50,
                EceraIds.MHERA_BIOGAS_ID,
                400,
                200,
                90,
                0,
                "",
                List.of());
        GasProcessRecipe missingTarget = new GasProcessRecipe(
                "addon:ghost_recipe",
                GasProcessMachine.ORGANIC_FERMENTER,
                "missing:item",
                1,
                EceraIds.CULTURE_MEDIUM_ID,
                50,
                "missing:fluid",
                200,
                200,
                100,
                0,
                "",
                List.of());

        registry.replaceDatapackEntries(
                List.of(tagRoute, exactPhantom, exactSteak, missingTarget),
                mod -> "avera".equals(mod) || "mhera".equals(mod),
                r -> !r.outputFluidId().startsWith("missing:"));

        assertTrue(registry.byId("addon:ghost_recipe").isEmpty(), "Missing fluid target must be pruned");

        // Exact item beats #ecera:culture_nutrients tag even if item were also in the tag
        GasProcessRecipe matchedCulture =
                registry.matchItem(
                                GasProcessMachine.CULTURE_INCUBATOR,
                                "minecraft:phantom_membrane",
                                1,
                                0,
                                "ecera:culture_nutrients"::equals)
                        .orElseThrow();
        assertEquals("ecera:culture_incubator_phantom_membrane", matchedCulture.id());

        // Exact item beats #tag AND wildcard food nutrition on Organic Fermenter
        GasProcessRecipe matchedBeef =
                registry.match(
                                GasProcessMachine.ORGANIC_FERMENTER,
                                "minecraft:cooked_beef",
                                1,
                                8,
                                "c:foods/cooked_meat"::equals,
                                EceraIds.CULTURE_MEDIUM_ID,
                                "c",
                                t -> false)
                        .orElseThrow();
        assertEquals("addon:ferment_beef_override", matchedBeef.id());
        assertEquals("avera:organic_mana", matchedBeef.outputFluidId());

        // #tag beats wildcard food nutrition when no exact item matches
        GasProcessRecipe matchedPork =
                registry.match(
                                GasProcessMachine.ORGANIC_FERMENTER,
                                "minecraft:cooked_porkchop",
                                1,
                                8,
                                "c:foods/cooked_meat"::equals,
                                EceraIds.CULTURE_MEDIUM_ID,
                                "c",
                                t -> false)
                        .orElseThrow();
        assertEquals("addon:ferment_meat_tag", matchedPork.id());

        // Multi-mod requirement drops entry if any listed mod is unloaded
        registry.replaceDatapackEntries(List.of(exactSteak), "mhera"::equals, r -> true);
        assertTrue(registry.byId("addon:ferment_beef_override").isEmpty());
    }

    @Test
    void processingEnginesTrackDynamicDualFluidTanksAndCustomOperationTicks() {
        // Culture Incubator with custom input/output fluids and 40-tick recipe
        CultureIncubatorEngine inc = new CultureIncubatorEngine();
        assertEquals(500, inc.fillInputFluid("avera:organic_mana", 500, false));
        assertEquals("avera:organic_mana", inc.inputFluidId());
        assertEquals(0, inc.fillInputFluid(EceraIds.MINECRAFT_WATER_ID, 500, false), "No mixing input fluids");
        inc.injectFe(1_000.0);

        GasMachineOutcome out = GasMachineOutcome.IDLE;
        for (int t = 1; t <= 40; t++) {
            out = inc.tickCustom(true, 200, 300, 4.0, 40, "avera:enriched_culture");
            if (t == 1) {
                assertEquals(40, inc.operationTicks(), "operationTicks must reflect active custom recipe ticks");
            }
        }
        assertEquals(GasMachineOutcome.COMPLETED, out);
        assertEquals(300, inc.inputMb());
        assertEquals("avera:enriched_culture", inc.outputFluidId());
        assertEquals(300, inc.outputMb());

        // Output tank holding avera:enriched_culture blocks a recipe producing ecera:culture_medium
        assertEquals(
                GasMachineOutcome.OUTPUT_FULL,
                inc.tickCustom(true, 100, 100, 2.0, 100, EceraIds.CULTURE_MEDIUM_ID));

        // WaterGasEngine custom operationTicks and dynamic output fluid
        WaterGasEngine wg = new WaterGasEngine();
        wg.fillInputFluid("avera:inorganic_mana", 400, false);
        wg.injectFe(1_000.0);
        for (int t = 1; t <= 50; t++) {
            out = wg.tickCustom(true, 100, 250, 5.0, 50, "avera:vapor_mana", false, false, false, false, false);
            if (t == 1) {
                assertEquals(50, wg.operationTicks());
            }
        }
        assertEquals(GasMachineOutcome.COMPLETED, out);
        assertEquals("avera:vapor_mana", wg.outputFluidId());
        assertEquals(250, wg.outputMb());

        // OrganicFermenterEngine dynamic output fluid + operationTicks
        OrganicFermenterEngine ferm = new OrganicFermenterEngine();
        ferm.fillInputFluid(EceraIds.CULTURE_MEDIUM_ID, 500, false);
        ferm.injectFe(1_000.0);
        for (int t = 1; t <= 60; t++) {
            out = ferm.tickCustom(true, 1, 200, 50, 2.0, 60, "avera:organic_mana", true);
            if (t == 1) {
                assertEquals(60, ferm.operationTicks());
            }
        }
        assertEquals(GasMachineOutcome.COMPLETED, out);
        assertEquals("avera:organic_mana", ferm.outputFluidId());
        assertEquals(200, ferm.outputMb());
    }

    @Test
    void builtinIridiumRotorHasCanonicalStatsAndOutboundMirroringEligibility() {
        EceraRotorDefinition iridium =
                EceraRotorRegistry.DEFAULT.byItemId(EceraIds.IRIDIUM_ROTOR_ID).orElseThrow();
        assertEquals(180, iridium.rating());
        assertEquals(145, iridium.maxSafeWind());
        assertEquals(1_008_000, iridium.maxDurability());
        assertEquals(13, iridium.windDiameter());
        assertEquals(10, iridium.waterDiameter());
        assertTrue(iridium.waterAllowed());
        assertEquals("ecera:textures/item/iridium_rotor_model.png", iridium.textureLocation());
        assertTrue(iridium.legacySpec() == null, "Iridium rotor must mirror outbound into Machinera RotorRegistry");
    }
}
