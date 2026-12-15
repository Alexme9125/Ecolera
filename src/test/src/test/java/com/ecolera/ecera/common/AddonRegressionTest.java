package com.ecolera.ecera.common;

import static org.junit.jupiter.api.Assertions.*;

import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.*;
import com.ecolera.ecera.common.giant.*;
import com.ecolera.ecera.common.solar.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class AddonRegressionTest {
    private static final GiantFluidSpec COOLANT = new GiantFluidSpec("", "test:coolant", 1_000, 100);
    private static final GiantFluidSpec OUTPUT = new GiantFluidSpec("test:used", "", 1_000, 100);

    private static GiantMachineEngine machine(GiantFluidSpec in, GiantFluidSpec out) {
        return new GiantMachineEngine(new GiantMachineSpec("test:giant", "test:unit",
                "mhera:compressor", 1, 1, 1, 0, in, out));
    }

    private static final GiantMachineEngine.LaneHandler ONE_LANE = new GiantMachineEngine.LaneHandler() {
        @Override public int availableBatch(int lane, int limit) { return lane == 0 ? 1 : 0; }
        @Override public void completeOperations(int lane, int ops) { assertEquals(1, ops); }
    };

    @Test
    void tagIsAFilterAndConcreteIdentitySurvivesSimulationSaveAndDrain() {
        var tank = machine(COOLANT, OUTPUT);
        assertTrue(COOLANT.matchesFluid("test:first", "c", "test:coolant"::equals));
        assertTrue(COOLANT.matchesFluid("test:second", "c", "test:coolant"::equals));
        assertEquals(0, tank.fillInputFluid(500, false));
        assertEquals(500, tank.fillInputFluid("test:first", 500, true));
        assertEquals("", tank.inputFluidId());
        assertEquals(500, tank.fillInputFluid("test:first", 500, false));
        assertEquals(0, tank.fillInputFluid("test:second", 500, true));
        assertEquals(0, tank.fillInputFluid("test:second", 500, false));
        assertEquals(500, tank.fillInputFluid("test:first", 999, false));
        var restored = machine(COOLANT, OUTPUT);
        restored.restoreInputFluid(tank.inputFluidId(), tank.inputFluidMb());
        restored.injectFe(100);
        assertEquals(1, restored.tick(ONE_LANE).completedOps());
        assertEquals(100, restored.outputFluidMb());
        assertEquals("test:first", restored.inputFluidId());
        assertEquals(900, restored.drainInputFluid(1_000, true));
        assertEquals("test:first", restored.inputFluidId());
        assertEquals(900, restored.drainInputFluid(1_000, false));
        assertEquals("", restored.inputFluidId());
        assertEquals(500, restored.fillInputFluid("test:second", 500, false));
        assertEquals("test:second", restored.inputFluidId());
    }

    @Test
    void unresolvedInputAndTagOnlyOutputCannotConvertOrSpend() {
        var known = machine(GiantFluidSpec.water(1000, 100), OUTPUT);
        known.restoreInputFluid(null, 750);
        assertEquals("minecraft:water", known.inputFluidId());
        var unknown = machine(COOLANT, OUTPUT);
        unknown.restoreInputFluid(null, 750);
        unknown.injectFe(50);
        assertFalse(unknown.hasResolvedFluids());
        assertFalse(unknown.tick(ONE_LANE).isActive());
        assertEquals(750, unknown.inputFluidMb());
        assertEquals(0, unknown.drainInputFluid(750, false));
        assertEquals(0, unknown.fillInputFluid("test:other", 250, false));
        var invalid = machine(COOLANT, COOLANT);
        invalid.injectFe(50);
        invalid.restoreInputFluid("test:first", 500);
        assertFalse(invalid.tick(ONE_LANE).isActive());
        assertEquals(500, invalid.inputFluidMb());
        assertEquals(0, invalid.outputFluidMb());
        assertEquals(50, invalid.storedFe());
    }

    @Test
    void entireBatchOfContainersMustFitBeforeFermentation() {
        assertEquals(1, OrganicFermenterEngine.containerReturnCount(1, 1, 1));
        assertEquals(3, OrganicFermenterEngine.containerReturnCount(3, 1, 3));
        assertEquals(6, OrganicFermenterEngine.containerReturnCount(3, 2, 6));
        assertEquals(-1, OrganicFermenterEngine.containerReturnCount(Integer.MAX_VALUE, 2, 64));
        var engine = new OrganicFermenterEngine();
        engine.fillCulture(50, false);
        engine.injectFe(800);
        for (int free : List.of(2, 3)) {
            int returned = OrganicFermenterEngine.containerReturnCount(3, 1, free);
            var outcome = engine.tickCustom(true, 1, 125, 50, 800, 1, returned >= 0);
            if (free == 2) {
                assertEquals(GasMachineOutcome.OUTPUT_FULL, outcome);
                assertEquals(800, engine.storedFe());
                assertEquals(50, engine.cultureMb());
                assertEquals(0, engine.biogasMb());
            } else {
                assertEquals(GasMachineOutcome.COMPLETED, outcome);
                assertEquals(3, returned);
                assertEquals(125, engine.biogasMb());
            }
        }
    }

    private static GasFuelDefinition fuel(String name, String fluid, String tag, int cost) {
        return new GasFuelDefinition(name, fluid, tag, cost, 8, 1, "", "");
    }

    @Test
    void exactSpecificAndFallbackFuelsHonorSourcePriorityInEitherOrder() {
        for (boolean packFirst : new boolean[] {true, false}) {
            for (String tag : List.of("", "test:tag", EceraIds.TAG_GAS_FUEL)) {
                var fuels = new GasFuelRegistry();
                String id = tag.isEmpty() ? "test:gas" : "";
                var pack = fuel("pack:fuel", id, tag, 5000);
                var addon = fuel("addon:fuel", id, tag, 1000);
                if (packFirst) fuels.replaceDatapackEntries(List.of(pack), m -> true);
                fuels.registerAddon(addon);
                if (!packFirst) fuels.replaceDatapackEntries(List.of(pack), m -> true);
                var hit = fuels.resolve("test:gas", "c", tag::equals).orElseThrow();
                assertEquals(pack, hit.definition());
                assertEquals("test:gas", hit.fluidId());
                fuels.replaceDatapackEntries(List.of(), m -> true);
                assertEquals(addon, fuels.resolve("test:gas", "c", tag::equals).orElseThrow().definition());
            }
        }
    }

    @Test
    void specificMatchesBeatFallbackEvenWhenFallbackComesFromDatapack() {
        var fuels = new GasFuelRegistry();
        fuels.registerAddon(fuel("test:exact", "test:gas", "", 800));
        fuels.registerAddon(fuel("test:specific", "", "test:tag", 900));
        fuels.replaceDatapackEntries(List.of(fuel("test:generic", "", EceraIds.TAG_GAS_FUEL, 1000)), m -> true);
        assertEquals("test:exact", fuels.resolve("test:gas", "c", tag -> true).orElseThrow().definitionId());
        assertEquals("test:specific", fuels.resolve("test:other", "c", tag -> true).orElseThrow().definitionId());
    }

    @Test
    void rekeyingARegisteredDefinitionRemovesOldPathsAndPreservesUnrelatedEntries() {
        var tiers = new SolarTierRegistry();
        var helmets = new SolarHelmetRegistry();
        for (String path : List.of("old", "new")) {
            var tier = new SimpleSolarTierSpec("test:panel", path, 8, 4, 100, 1);
            tiers.register(tier);
            helmets.register(new SimpleSolarHelmetDefinition("test:helmet", path, tier, 1, 100, 8,
                    4, 0.1, false, false));
        }
        assertTrue(tiers.byBlockPath("old").isEmpty());
        assertTrue(helmets.byItemPath("old").isEmpty());
        assertEquals(tiers.byId("test:panel"), tiers.byBlockPath("new"));
        assertEquals(helmets.byId("test:helmet"), helmets.byItemPath("new"));
        assertThrows(IllegalArgumentException.class, () -> tiers.register(
                new SimpleSolarTierSpec("test:collision", "new", 8, 4, 100, 1)));
        assertThrows(IllegalArgumentException.class, () -> helmets.register(
                new SimpleSolarHelmetDefinition("test:collision", "new", SolarTier.ADVANCED, 1, 100,
                        8, 4, 0.1, false, false)));
        assertTrue(tiers.byId("test:collision").isEmpty());
        assertTrue(helmets.byId("test:collision").isEmpty());
        assertSame(SolarTier.ADVANCED, tiers.byBlockPath(SolarTier.ADVANCED.blockPath()).orElseThrow());
        assertSame(SolarHelmetSpec.ADVANCED, helmets.byItemPath(SolarHelmetSpec.ADVANCED.itemPath()).orElseThrow());
    }
}
