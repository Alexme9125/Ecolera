package com.ecolera.ecera.common.gas;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Unit tests covering Ecolera's 15 Chemical Reaction Pool recipes and energy conservation. */
class EceraChemicalRecipesTest {

    @Test
    void catalogHasFifteenUniqueRecipesWithSymmetricLoaderTags() {
        var neo = EceraChemicalRecipes.all(false);
        var forge = EceraChemicalRecipes.all(true);
        assertEquals(15, neo.size());
        assertEquals(15, forge.size());

        var ids = new HashSet<String>();
        for (int i = 0; i < neo.size(); i++) {
            var n = neo.get(i);
            var f = forge.get(i);
            assertEquals(n.id(), f.id());
            assertTrue(n.id().startsWith("ecera:chemical_reaction/"), n.id());
            assertTrue(ids.add(n.id()), "Duplicate recipe ID: " + n.id());
            assertEquals(n.fluidInputs(), f.fluidInputs());
            assertEquals(n.fluidOutputs(), f.fluidOutputs());
            assertEquals(n.itemOutputs(), f.itemOutputs());
            assertEquals(n.duration(), f.duration());
            assertEquals(n.energyPerTick(), f.energyPerTick());
            assertEquals(n.heatTier(), f.heatTier());

            for (var inp : n.itemInputs()) {
                assertFalse(inp.idOrTag().startsWith("#forge:"), "NeoForge tag leak: " + inp);
            }
            for (var inp : f.itemInputs()) {
                assertFalse(inp.idOrTag().startsWith("#c:"), "Forge tag leak: " + inp);
            }
        }
        assertEquals(8, neo.stream().filter(EceraChemicalRecipes.RecipeSpec::isHeated).count());
        assertEquals(7, neo.stream().filter(r -> !r.isHeated()).count());
    }

    @Test
    void sameInputBranchingPairsUpgradeGatingAndGasEnergyConservationHold() {
        Map<String, EceraChemicalRecipes.RecipeSpec> byId =
                EceraChemicalRecipes.all(false).stream()
                        .collect(
                                Collectors.toMap(
                                        EceraChemicalRecipes.RecipeSpec::id, Function.identity()));

        // Group A: Water Gas + Hydrogen -> Natural Gas vs Creosote (Heated Low)
        var sabatier = byId.get("ecera:chemical_reaction/sabatier_methanation");
        var ft = byId.get("ecera:chemical_reaction/fischer_tropsch_creosote");
        assertNotNull(sabatier);
        assertNotNull(ft);
        assertEquals("low", sabatier.heatTier());
        assertEquals("low", ft.heatTier());
        assertEquals(sabatier.fluidInputs(), ft.fluidInputs());
        assertEquals(sabatier.itemInputs(), ft.itemInputs());
        assertNotEquals(sabatier.fluidOutputs(), ft.fluidOutputs());

        // Energy conservation: 1,000 mB water_gas (40,000 FE) -> 950 mB natural_gas (38,000 FE)
        double wgInFe = 1000 * GasFuelSpec.WATER_GAS.fePerMb();
        double ngOutFe = 950 * GasFuelSpec.NATURAL_GAS.fePerMb();
        assertTrue(ngOutFe < wgInFe, "Sabatier methanation must not create free gas FE");

        // Group B: Natural Gas + Steam -> Water Gas + H2 (Low) vs H2 + Coal Dust (Medium)
        var smr = byId.get("ecera:chemical_reaction/steam_methane_reforming");
        var pyro = byId.get("ecera:chemical_reaction/methane_pyrolysis_carbon");
        assertNotNull(smr);
        assertNotNull(pyro);
        assertEquals("low", smr.heatTier());
        assertEquals("medium", pyro.heatTier());
        assertEquals(smr.fluidInputs(), pyro.fluidInputs());
        assertNotEquals(smr.fluidOutputs(), pyro.fluidOutputs());
        assertTrue(
                750 * GasFuelSpec.WATER_GAS.fePerMb() < 1000 * GasFuelSpec.NATURAL_GAS.fePerMb(),
                "Steam methane reforming must not create free gas FE");

        // Anti-perpetual-motion closed-loop invariants (even under Magnetic Stirring & free solar
        // WaterGasMachine!):
        // Loop 1: 1000 NG -> SMR (750 WG + 1400 H2) -> 0.75x Sabatier (712.5 NG + 1025 H2 left)
        double smrMagFe = smr.duration() * (64 + 8);
        double sabMagFe = sabatier.duration() * (64 + 8);
        double loop1NetDirect =
                (0.75 * 950 - 1000) * GasFuelSpec.NATURAL_GAS.fePerMb()
                        + (1400 - 0.75 * 500) * GasFuelSpec.HYDROGEN.fePerMb()
                        - 1500 * 2.0
                        - smrMagFe
                        - 0.75 * sabMagFe;
        assertTrue(loop1NetDirect < 0, "SMR <-> Sabatier loop must be strictly net-negative");

        assertEquals(-2500.0, loop1NetDirect, 0.0);
        assertEquals(-10000.0, 4 * loop1NetDirect, 0.0);

        // Loop 2: 1000 NG -> Pyrolysis (1 coal_dust + 1000 H2) -> WaterGasMachine (1000 WG) ->
        // Sabatier (950 NG + 500 H2 left)
        double pyroMagFe = pyro.duration() * (160 + 8);
        double loop2NetDirect =
                (950 - 1000) * GasFuelSpec.NATURAL_GAS.fePerMb()
                        + (1000 - 500) * GasFuelSpec.HYDROGEN.fePerMb()
                        - 1500 * 2.0
                        - pyroMagFe
                        - sabMagFe;
        assertTrue(
                loop2NetDirect < 0,
                "Pyrolysis -> WaterGas -> Sabatier loop must be strictly net-negative");

        assertEquals(-13640.0, loop2NetDirect, 0.0);

        // Heated solar wet-chemistry & WGS tiers
        assertEquals("low", byId.get("ecera:chemical_reaction/water_gas_shift_ccus").heatTier());
        assertEquals("medium", byId.get("ecera:chemical_reaction/wet_irradiant_uranium").heatTier());
        assertEquals(
                "high", byId.get("ecera:chemical_reaction/wet_irradiant_glass_coating").heatTier());
        assertEquals(
                "high",
                byId.get("ecera:chemical_reaction/wet_irradiant_reinforced_plate").heatTier());

        // Group C: Methane Ice + Water -> Natural Gas + Snowball vs Packed Ice
        var dissoc = byId.get("ecera:chemical_reaction/methane_ice_dissociation");
        var cryo = byId.get("ecera:chemical_reaction/methane_ice_cryo_freeze");
        assertNotNull(dissoc);
        assertNotNull(cryo);
        assertEquals(dissoc.fluidInputs(), cryo.fluidInputs());
        assertEquals(dissoc.itemInputs(), cryo.itemInputs());
        assertNotEquals(dissoc.itemOutputs(), cryo.itemOutputs());

        // Dedicated upgrade gates
        var wetGlass = byId.get("ecera:chemical_reaction/wet_irradiant_glass_coating");
        assertTrue(
                wetGlass.itemInputs().stream()
                        .anyMatch(i -> "ecera:irradiant_uranium".equals(i.idOrTag()) && i.count() == 1),
                "wet_irradiant_glass_coating must use ecera:irradiant_uranium to avoid MT deadlock");
        assertTrue(
                wetGlass.itemInputs().stream()
                        .noneMatch(i -> "ecera:sunnarium_part".equals(i.idOrTag())),
                "wet_irradiant_glass_coating must not require ecera:sunnarium_part");
        assertTrue(
                byId.get("ecera:chemical_reaction/integrated_syngas_biorefinery")
                        .requiresFluidExpansion());
        assertTrue(wetGlass.requiresFluidExpansion());
        assertTrue(
                byId.get("ecera:chemical_reaction/wet_irradiant_reinforced_plate")
                        .requiresItemTray());
        assertTrue(
                byId.get("ecera:chemical_reaction/bioleaching_slag_recovery").requiresItemTray());
        assertEquals(
                6,
                byId.get("ecera:chemical_reaction/bioleaching_slag_recovery")
                        .itemOutputs()
                        .size());
    }
}
