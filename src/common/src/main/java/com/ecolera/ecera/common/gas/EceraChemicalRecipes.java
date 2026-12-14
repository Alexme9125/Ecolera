package com.ecolera.ecera.common.gas;

import java.util.List;
import java.util.Objects;

/**
 * Platform-neutral catalog of all 15 Ecolera ({@code ecera}) recipes for Machinera's Chemical
 * Reaction Pool ({@code mhera:chemical_reaction_pool}).
 *
 * <p>Organized into three complementary groups:
 *
 * <ul>
 *   <li>Same-input multi-output switching pairs (6 recipes: syngas methanation / Fischer-Tropsch,
 *       SMR / pyrolysis, deep-sea methane ice water-bath dissociation / cryo-freezing).
 *   <li>Clean-gas &amp; bio-industry closed loops (4 recipes: WGS carbon capture, compound culture
 *       expansion, biomass digestion with culture-medium recycle, methane-ice coolant).
 *   <li>Mid/late wet-chemistry solar coating &amp; bioleaching (5 recipes, including Fluid Tank
 *       Expansion 3-fluid recipes and Item Tray 5–6 item recipes).
 * </ul>
 */
public final class EceraChemicalRecipes {

    /** Fluid requirement or output in millibuckets. */
    public record FluidSpec(String fluidId, int amountMb) {
        public FluidSpec {
            Objects.requireNonNull(fluidId, "fluidId");
            if (fluidId.isBlank() || amountMb <= 0) {
                throw new IllegalArgumentException("Invalid fluid spec: " + fluidId);
            }
        }
    }

    /** Item input (concrete ID or {@code #tag}) with positive stack count. */
    public record ItemInputSpec(String idOrTag, int count) {
        public ItemInputSpec {
            Objects.requireNonNull(idOrTag, "idOrTag");
            if (idOrTag.isBlank() || count <= 0) {
                throw new IllegalArgumentException("Invalid item input spec: " + idOrTag);
            }
        }
    }

    /** Concrete item output with positive stack count. */
    public record ItemOutputSpec(String itemId, int count) {
        public ItemOutputSpec {
            Objects.requireNonNull(itemId, "itemId");
            if (itemId.isBlank() || count <= 0) {
                throw new IllegalArgumentException("Invalid item output spec: " + itemId);
            }
        }
    }

    /** Complete Chemical Reaction Pool recipe descriptor. */
    public record RecipeSpec(
            String id,
            List<FluidSpec> fluidInputs,
            List<ItemInputSpec> itemInputs,
            List<FluidSpec> fluidOutputs,
            List<ItemOutputSpec> itemOutputs,
            int duration,
            int energyPerTick,
            String heatTier) {
        public RecipeSpec(
                String id,
                List<FluidSpec> fluidInputs,
                List<ItemInputSpec> itemInputs,
                List<FluidSpec> fluidOutputs,
                List<ItemOutputSpec> itemOutputs,
                int duration,
                int energyPerTick) {
            this(id, fluidInputs, itemInputs, fluidOutputs, itemOutputs, duration, energyPerTick, "none");
        }

        public RecipeSpec {
            Objects.requireNonNull(id, "id");
            fluidInputs = List.copyOf(fluidInputs);
            itemInputs = List.copyOf(itemInputs);
            fluidOutputs = List.copyOf(fluidOutputs);
            itemOutputs = List.copyOf(itemOutputs);
            heatTier = heatTier == null || heatTier.isBlank() ? "none" : heatTier.trim().toLowerCase(java.util.Locale.ROOT);
            if (!heatTier.equals("none")
                    && !heatTier.equals("low")
                    && !heatTier.equals("medium")
                    && !heatTier.equals("high")) {
                throw new IllegalArgumentException("Invalid heatTier for recipe " + id + ": " + heatTier);
            }
            if (id.isBlank() || duration < 1 || energyPerTick < 0) {
                throw new IllegalArgumentException("Invalid chemical reaction recipe: " + id);
            }
            if (fluidInputs.size() > 3 || fluidOutputs.size() > 3) {
                throw new IllegalArgumentException("Recipe exceeds 3 fluid slots: " + id);
            }
            if (itemInputs.size() > 6 || itemOutputs.size() > 6) {
                throw new IllegalArgumentException("Recipe exceeds 6 item slots: " + id);
            }
        }

        /** Whether this recipe requires Machinera's Heated Chemical Reaction Pool. */
        public boolean isHeated() {
            return !"none".equals(heatTier);
        }

        /** Whether this recipe requires the Fluid Tank Expansion Upgrade (&gt; 2 fluid lanes). */
        public boolean requiresFluidExpansion() {
            return fluidInputs.size() > 2 || fluidOutputs.size() > 2;
        }

        /** Whether this recipe requires the Item Tray Upgrade (&gt; 4 item lanes). */
        public boolean requiresItemTray() {
            return itemInputs.size() > 4 || itemOutputs.size() > 4;
        }
    }

    private static final List<RecipeSpec> NEOFORGE = build(false);
    private static final List<RecipeSpec> FORGE = build(true);

    private EceraChemicalRecipes() {}

    /**
     * Returns all 15 Ecolera chemical reaction recipes using platform-native item tag namespaces
     * ({@code #forge:...} when {@code forgeTags} is true, {@code #c:...} otherwise).
     */
    public static List<RecipeSpec> all(boolean forgeTags) {
        return forgeTags ? FORGE : NEOFORGE;
    }

    private static List<RecipeSpec> build(boolean forge) {
        String ns = forge ? "#forge:" : "#c:";
        String gravel = forge ? "#forge:gravel" : "#c:gravels";
        return List.of(
                // --- Group A: Water Gas + Hydrogen (same-input branching, Heated Low) ---
                new RecipeSpec(
                        "ecera:chemical_reaction/sabatier_methanation",
                        List.of(f("ecera:water_gas", 1000), f("mhera:hydrogen", 500)),
                        List.of(),
                        List.of(f("ecera:natural_gas", 950), f("mhera:distilled_water", 300)),
                        List.of(),
                        100,
                        32,
                        "low"),
                new RecipeSpec(
                        "ecera:chemical_reaction/fischer_tropsch_creosote",
                        List.of(f("ecera:water_gas", 1000), f("mhera:hydrogen", 500)),
                        List.of(),
                        List.of(f("mhera:creosote", 800), f("mhera:hot_water", 300)),
                        List.of(),
                        100,
                        32,
                        "low"),
                // --- Group B: Natural Gas + Steam (same-input branching, carbon-conserving) ---
                new RecipeSpec(
                        "ecera:chemical_reaction/steam_methane_reforming",
                        List.of(f("ecera:natural_gas", 1000), f("mhera:steam", 1500)),
                        List.of(),
                        List.of(f("ecera:water_gas", 750), f("mhera:hydrogen", 1400)),
                        List.of(),
                        100,
                        32,
                        "low"),
                new RecipeSpec(
                        "ecera:chemical_reaction/methane_pyrolysis_carbon",
                        List.of(f("ecera:natural_gas", 1000), f("mhera:steam", 1500)),
                        List.of(),
                        List.of(f("mhera:hydrogen", 1000), f("mhera:hot_water", 500)),
                        List.of(out("mhera:coal_dust", 1)),
                        80,
                        32,
                        "medium"),
                // --- Group C: Methane Ice + Water (same-input branching) ---
                new RecipeSpec(
                        "ecera:chemical_reaction/methane_ice_dissociation",
                        List.of(f("minecraft:water", 250)),
                        List.of(in("ecera:methane_ice_cluster", 3)),
                        List.of(f("ecera:natural_gas", 1000)),
                        List.of(out("minecraft:snowball", 2)),
                        80,
                        32),
                new RecipeSpec(
                        "ecera:chemical_reaction/methane_ice_cryo_freeze",
                        List.of(f("minecraft:water", 250)),
                        List.of(in("ecera:methane_ice_cluster", 3)),
                        List.of(f("ecera:natural_gas", 400)),
                        List.of(out("minecraft:packed_ice", 2)),
                        80,
                        32),
                // --- Clean Gas & Bio-Industry Loops ---
                new RecipeSpec(
                        "ecera:chemical_reaction/water_gas_shift_ccus",
                        List.of(f("ecera:water_gas", 400), f("mhera:steam", 400)),
                        List.of(in("mhera:ashes", 1)),
                        List.of(f("mhera:hydrogen", 500), f("mhera:distilled_water", 200)),
                        List.of(out("mhera:fertilizer", 1)),
                        120,
                        32,
                        "low"),
                new RecipeSpec(
                        "ecera:chemical_reaction/compound_culture_medium",
                        List.of(f("minecraft:water", 500), f("mhera:biomass", 250)),
                        List.of(
                                in("minecraft:bone_meal", 2),
                                in("minecraft:sugar", 2),
                                in("minecraft:rotten_flesh", 2)),
                        List.of(f("ecera:culture_medium", 1000)),
                        List.of(out("mhera:fertilizer", 2)),
                        140,
                        32),
                new RecipeSpec(
                        "ecera:chemical_reaction/anaerobic_biomass_digestion",
                        List.of(f("ecera:culture_medium", 250), f("minecraft:water", 250)),
                        List.of(in("mhera:bio_chaff", 2), in("mhera:plant_ball", 1)),
                        List.of(f("mhera:biogas", 750), f("ecera:culture_medium", 100)),
                        List.of(out("mhera:fertilizer", 2)),
                        140,
                        32),
                new RecipeSpec(
                        "ecera:chemical_reaction/methane_ice_coolant",
                        List.of(f("mhera:distilled_water", 1000)),
                        List.of(in("ecera:methane_ice_cluster", 1), in(ns + "dusts/lapis", 4)),
                        List.of(f("mhera:coolant", 1000), f("ecera:natural_gas", 250)),
                        List.of(),
                        100,
                        32),
                // --- Mid/Late Wet-Chemistry Solar & Bioleaching ---
                new RecipeSpec(
                        "ecera:chemical_reaction/wet_irradiant_uranium",
                        List.of(f("mhera:heavy_water", 200), f("mhera:coolant", 200)),
                        List.of(
                                in(ns + "ingots/uranium", 1),
                                in(ns + "dusts/glowstone", 4),
                                in(ns + "dusts/lapis", 1)),
                        List.of(f("mhera:hot_water", 200)),
                        List.of(out("ecera:irradiant_uranium", 1)),
                        160,
                        64,
                        "medium"),
                new RecipeSpec(
                        "ecera:chemical_reaction/integrated_syngas_biorefinery",
                        List.of(
                                f("ecera:water_gas", 400),
                                f("ecera:culture_medium", 200),
                                f("mhera:steam", 200)),
                        List.of(in("mhera:bio_chaff", 2), in("mhera:ashes", 1)),
                        List.of(
                                f("ecera:natural_gas", 300),
                                f("mhera:biogas", 250),
                                f("mhera:distilled_water", 200)),
                        List.of(out("mhera:fertilizer", 2)),
                        180,
                        64),
                new RecipeSpec(
                        "ecera:chemical_reaction/wet_irradiant_glass_coating",
                        List.of(
                                f("mhera:distilled_water", 500),
                                f("ecera:natural_gas", 250),
                                f("mhera:coolant", 250)),
                        List.of(
                                in("mhera:reinforced_glass", 6),
                                in(ns + "dusts/glowstone", 2),
                                in("ecera:irradiant_uranium", 1)),
                        List.of(f("mhera:hot_water", 500), f("mhera:steam", 250)),
                        List.of(out("ecera:irradiant_glass_pane", 8)),
                        160,
                        64,
                        "high"),
                new RecipeSpec(
                        "ecera:chemical_reaction/wet_irradiant_reinforced_plate",
                        List.of(f("mhera:coolant", 500), f("ecera:natural_gas", 250)),
                        List.of(
                                in("ecera:reinforced_iridium_iron_plate", 1),
                                in("ecera:sunnarium_part", 1),
                                in(ns + "dusts/redstone", 2),
                                in(ns + "dusts/glowstone", 1),
                                in("mhera:industrial_diamond", 1)),
                        List.of(f("mhera:hot_water", 250)),
                        List.of(
                                out("ecera:irradiant_reinforced_plate", 1), out("mhera:slag", 1)),
                        200,
                        64,
                        "high"),
                new RecipeSpec(
                        "ecera:chemical_reaction/bioleaching_slag_recovery",
                        List.of(f("ecera:culture_medium", 500), f("mhera:oxygen", 200)),
                        List.of(
                                in("mhera:slag", 2),
                                in("mhera:stone_dust", 2),
                                in(gravel, 2),
                                in("minecraft:bone_meal", 1),
                                in(ns + "dusts/sulfur", 1)),
                        List.of(f("minecraft:water", 300)),
                        List.of(
                                out("mhera:small_iron_dust", 2),
                                out("mhera:small_copper_dust", 2),
                                out("mhera:small_tin_dust", 2),
                                out("mhera:small_lead_dust", 1),
                                out("mhera:small_lithium_dust", 1),
                                out("mhera:fertilizer", 2)),
                        200,
                        64));
    }

    private static FluidSpec f(String id, int mb) {
        return new FluidSpec(id, mb);
    }

    private static ItemInputSpec in(String idOrTag, int count) {
        return new ItemInputSpec(idOrTag, count);
    }

    private static ItemOutputSpec out(String id, int count) {
        return new ItemOutputSpec(id, count);
    }
}
