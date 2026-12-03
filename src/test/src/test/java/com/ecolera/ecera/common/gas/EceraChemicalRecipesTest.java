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

            for (var inp : n.itemInputs()) {
                assertFalse(inp.idOrTag().startsWith("#forge:"), "NeoForge tag leak: " + inp);
            }
            for (var inp : f.itemInputs()) {
                assertFalse(inp.idOrTag().startsWith("#c:"), "Forge tag leak: " + inp);
            }
        }
    }

    @Test
    void sameInputBranchingPairsUpgradeGatingAndGasEnergyConservationHold() {
        Map<String, EceraChemicalRecipes.RecipeSpec> byId =
                EceraChemicalRecipes.all(false).stream()
                        .collect(
                                Collectors.toMap(
                                        EceraChemicalRecipes.RecipeSpec::id, Function.identity()));

        // Group A: Water Gas + Hydrogen -> Natural Gas vs Creosote
        var sabatier = byId.get("ecera:chemical_reaction/sabatier_methanation");
        var ft = byId.get("ecera:chemical_reaction/fischer_tropsch_creosote");
        assertNotNull(sabatier);
        assertNotNull(ft);
        assertEquals(sabatier.fluidInputs(), ft.fluidInputs());
        assertEquals(sabatier.itemInputs(), ft.itemInputs());
        assertNotEquals(sabatier.fluidOutputs(), ft.fluidOutputs());

        // Energy conservation: 500 mB water_gas (5,000 EU) -> 400 mB natural_gas (4,000 EU)
        double wgInEu = 500 * GasFuelSpec.WATER_GAS.euPerMb();
        double ngOutEu = 400 * GasFuelSpec.NATURAL_GAS.euPerMb();
        assertTrue(ngOutEu < wgInEu, "Sabatier methanation must not create free gas EU");

        // Group B: Natural Gas + Steam -> Water Gas + H2 vs H2 + Coal Dust
        var smr = byId.get("ecera:chemical_reaction/steam_methane_reforming");
        var pyro = byId.get("ecera:chemical_reaction/methane_pyrolysis_carbon");
        assertNotNull(smr);
        assertNotNull(pyro);
        assertEquals(smr.fluidInputs(), pyro.fluidInputs());
        assertNotEquals(smr.fluidOutputs(), pyro.fluidOutputs());
        assertTrue(
                200 * GasFuelSpec.WATER_GAS.euPerMb() < 250 * GasFuelSpec.NATURAL_GAS.euPerMb(),
                "Steam methane reforming must not create free gas EU");

        // Group C: Methane Ice + Water -> Natural Gas + Snowball vs Packed Ice
        var dissoc = byId.get("ecera:chemical_reaction/methane_ice_dissociation");
        var cryo = byId.get("ecera:chemical_reaction/methane_ice_cryo_freeze");
        assertNotNull(dissoc);
        assertNotNull(cryo);
        assertEquals(dissoc.fluidInputs(), cryo.fluidInputs());
        assertEquals(dissoc.itemInputs(), cryo.itemInputs());
        assertNotEquals(dissoc.itemOutputs(), cryo.itemOutputs());

        // Dedicated upgrade gates
        assertTrue(
                byId.get("ecera:chemical_reaction/integrated_syngas_biorefinery")
                        .requiresFluidExpansion());
        assertTrue(
                byId.get("ecera:chemical_reaction/wet_irradiant_glass_coating")
                        .requiresFluidExpansion());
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
