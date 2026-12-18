package com.ecolera.ecera.common.config;

import java.util.List;

/**
 * Canonical registry paths, resource IDs, and tags for Ecolera ({@code ecera}).
 *
 * <p>All paths strictly match {@code spec/CONTRACTS.md} and use lowercase {@code [a-z0-9/._-]}.
 */
public final class EceraIds {

    /** Mod namespace for Ecolera. */
    public static final String MOD_ID = "ecera";

    /** Host mod namespace for Machinera. */
    public static final String MHERA_MOD_ID = "mhera";

    /** Vanilla Minecraft namespace. */
    public static final String MINECRAFT_MOD_ID = "minecraft";

    // --- Placeable Block Paths (41) ---

    public static final String ADVANCED_SOLAR_PANEL = "advanced_solar_panel";
    public static final String HYBRID_SOLAR_PANEL = "hybrid_solar_panel";
    public static final String ULTIMATE_HYBRID_SOLAR_PANEL = "ultimate_hybrid_solar_panel";
    public static final String QUANTUM_SOLAR_PANEL = "quantum_solar_panel";
    public static final String QUANTUM_GENERATOR = "quantum_generator";
    public static final String MOLECULAR_TRANSFORMER = "molecular_transformer";

    public static final String EXTREME_VOLTAGE_CABLE = "extreme_voltage_cable";
    public static final String SUPERCONDUCTING_CABLE = "superconducting_cable";
    public static final String IRIDIUM_FLUID_PIPE = "iridium_fluid_pipe";
    public static final String REINFORCED_IRIDIUM_FLUID_PIPE = "reinforced_iridium_fluid_pipe";
    public static final String FUSION_CORE = "fusion_core";
    public static final String ELECTROMAGNETIC_FRAME = "electromagnetic_frame";
    public static final String FUSION_CASING = "fusion_casing";
    public static final String FUSION_CONTROL_HUB = "fusion_control_hub";
    public static final String ADVANCED_LIQUID_HEAT_EXCHANGER = "advanced_liquid_heat_exchanger";
    public static final String ADVANCED_STEAM_KINETIC_GENERATOR = "advanced_steam_kinetic_generator";
    public static final String DUAL_KINETIC_GENERATOR = "dual_kinetic_generator";
    public static final String QUAD_KINETIC_GENERATOR = "quad_kinetic_generator";
    public static final String QUANTUM_KINETIC_GENERATOR = "quantum_kinetic_generator";
    public static final String DURABLE_WIND_KINETIC_GENERATOR = "durable_wind_kinetic_generator";
    public static final String OVERCLOCKED_WIND_KINETIC_GENERATOR = "overclocked_wind_kinetic_generator";
    public static final String PRECISION_WIND_KINETIC_GENERATOR = "precision_wind_kinetic_generator";
    public static final String MAGLEV_WIND_KINETIC_GENERATOR = "maglev_wind_kinetic_generator";
    public static final String QUANTUM_WIND_KINETIC_GENERATOR = "quantum_wind_kinetic_generator";
    public static final String DURABLE_WATER_KINETIC_GENERATOR = "durable_water_kinetic_generator";
    public static final String OVERCLOCKED_WATER_KINETIC_GENERATOR = "overclocked_water_kinetic_generator";
    public static final String PRECISION_WATER_KINETIC_GENERATOR = "precision_water_kinetic_generator";
    public static final String MAGLEV_WATER_KINETIC_GENERATOR = "maglev_water_kinetic_generator";
    public static final String QUANTUM_WATER_KINETIC_GENERATOR = "quantum_water_kinetic_generator";

    public static final String GIANT_MACERATOR_UNIT = "giant_macerator_unit";
    public static final String GIANT_COMPRESSOR_UNIT = "giant_compressor_unit";
    public static final String GIANT_RECYCLER_UNIT = "giant_recycler_unit";
    public static final String GIANT_EXTRACTOR_UNIT = "giant_extractor_unit";
    public static final String GIANT_ORE_WASHER_UNIT = "giant_ore_washer_unit";
    public static final String GIANT_FLUID_RECYCLER_UNIT = "giant_fluid_recycler_unit";

    public static final String WATER_GAS_MACHINE = "water_gas_machine";
    public static final String GAS_FURNACE = "gas_furnace";
    public static final String GAS_GENERATOR = "gas_generator";
    public static final String METHANE_ICE_CLUSTER = "methane_ice_cluster";
    public static final String CULTURE_INCUBATOR = "culture_incubator";
    public static final String ORGANIC_FERMENTER = "organic_fermenter";

    // --- Fluid Paths (3 new + 1 reused IC2 fluid) ---

    public static final String WATER_GAS = "water_gas";
    public static final String FLOWING_WATER_GAS = "flowing_water_gas";
    public static final String NATURAL_GAS = "natural_gas";
    public static final String FLOWING_NATURAL_GAS = "flowing_natural_gas";
    public static final String CULTURE_MEDIUM = "culture_medium";
    public static final String FLOWING_CULTURE_MEDIUM = "flowing_culture_medium";

    // --- Full Fluid Resource IDs ---

    public static final String WATER_GAS_ID = ecera(WATER_GAS);
    public static final String NATURAL_GAS_ID = ecera(NATURAL_GAS);
    public static final String CULTURE_MEDIUM_ID = ecera(CULTURE_MEDIUM);
    public static final String MHERA_BIOGAS_ID = mhera("biogas");
    public static final String MHERA_HYDROGEN_ID = mhera("hydrogen");
    public static final String MINECRAFT_WATER_ID = MINECRAFT_MOD_ID + ":water";

    // --- Standalone Item Paths (27) ---

    // ASP Crafting Materials (13; Uranium Ingot reuses mhera:uranium_ingot)
    public static final String SUNNARIUM = "sunnarium";
    public static final String SUNNARIUM_PART = "sunnarium_part";
    public static final String SUNNARIUM_ALLOY = "sunnarium_alloy";
    public static final String IRRADIANT_URANIUM = "irradiant_uranium";
    public static final String ENRICHED_SUNNARIUM = "enriched_sunnarium";
    public static final String ENRICHED_SUNNARIUM_ALLOY = "enriched_sunnarium_alloy";
    public static final String IRRADIANT_GLASS_PANE = "irradiant_glass_pane";
    public static final String IRIDIUM_IRON_PLATE = "iridium_iron_plate";
    public static final String REINFORCED_IRIDIUM_IRON_PLATE = "reinforced_iridium_iron_plate";
    public static final String IRRADIANT_REINFORCED_PLATE = "irradiant_reinforced_plate";
    public static final String IRIDIUM_INGOT = "iridium_ingot";
    public static final String MT_CORE = "mt_core";
    public static final String QUANTUM_CORE = "quantum_core";

    // ASP Solar Helmets (3)
    public static final String ADVANCED_SOLAR_HELMET = "advanced_solar_helmet";
    public static final String HYBRID_SOLAR_HELMET = "hybrid_solar_helmet";
    public static final String ULTIMATE_HYBRID_SOLAR_HELMET = "ultimate_hybrid_solar_helmet";

    // Giant Machine Component (1)
    public static final String MEGASTRUCTURE_COMPONENT = "megastructure_component";

    // Water Gas Machine Upgrade (1)
    public static final String PV_POWER_UPGRADE_PATH = "pv_power_upgrade";
    public static final String PV_POWER_UPGRADE_ID = MOD_ID + ":" + PV_POWER_UPGRADE_PATH;

    // Named Fluid Cells (4; Biogas Cell reuses mhera:biogas_cell)
    public static final String WATER_GAS_CELL = "water_gas_cell";
    public static final String NATURAL_GAS_CELL = "natural_gas_cell";
    public static final String CULTURE_MEDIUM_CELL = "culture_medium_cell";
    public static final String BASIC_CULTURE_MEDIUM_CELL = "basic_culture_medium_cell";

    // Fluid Buckets (3)
    public static final String WATER_GAS_BUCKET = "water_gas_bucket";
    public static final String NATURAL_GAS_BUCKET = "natural_gas_bucket";
    public static final String CULTURE_MEDIUM_BUCKET = "culture_medium_bucket";

    // High-tier Rotor & Thermal-Nuclear Fuel Rod (2)
    public static final String IRIDIUM_ROTOR = "iridium_rotor";
    public static final String IRIDIUM_ROTOR_ID = ecera(IRIDIUM_ROTOR);
    public static final String IRRADIANT_URANIUM_ROD = "irradiant_uranium_rod";
    public static final String IRRADIANT_URANIUM_ROD_ID = ecera(IRRADIANT_URANIUM_ROD);

    // --- External Machinera Resource IDs ---

    public static final String MHERA_WOODEN_ROTOR = mhera("wooden_rotor");
    public static final String MHERA_BRONZE_ROTOR = mhera("bronze_rotor");
    public static final String MHERA_IRON_ROTOR = mhera("iron_rotor");
    public static final String MHERA_STEEL_ROTOR = mhera("steel_rotor");
    public static final String MHERA_CARBON_ROTOR = mhera("carbon_rotor");

    public static final String MHERA_EMPTY_CELL = mhera("empty_cell");
    public static final String MHERA_FLUID_CELL = mhera("fluid_cell");
    public static final String MHERA_BIOGAS_CELL = mhera("biogas_cell");
    public static final String MHERA_BIOGAS_BUCKET = mhera("biogas_bucket");
    public static final String MHERA_HYDROGEN_CELL = mhera("hydrogen_cell");
    public static final String MHERA_HYDROGEN_BUCKET = mhera("hydrogen_bucket");
    public static final String MHERA_URANIUM_INGOT = mhera("uranium_ingot");
    public static final String MHERA_FUEL_ROD = mhera("fuel_rod");
    public static final String MHERA_DEPLETED_URANIUM_FUEL_ROD = mhera("depleted_uranium_fuel_rod");

    public static final String MHERA_MACERATOR = mhera("macerator");
    public static final String MHERA_COMPRESSOR = mhera("compressor");
    public static final String MHERA_RECYCLER = mhera("recycler");
    public static final String MHERA_EXTRACTOR = mhera("extractor");
    public static final String MHERA_ORE_WASHING_PLANT = mhera("ore_washing_plant");
    public static final String MHERA_FLUID_RECYCLER = mhera("fluid_recycler");
    public static final String MHERA_SCRAP = mhera("scrap");
    public static final String MHERA_KINETIC_GENERATOR = mhera("kinetic_generator");

    // --- Recipe Type & Tag IDs / Platform-Neutral Common Tag Paths ---

    public static final String RECIPE_MOLECULAR_TRANSFORMER = "molecular_transformer";

    public static final String TAG_GAS_FUEL = ecera("gas_fuel");
    public static final String TAG_CULTURE_NUTRIENTS = ecera("culture_nutrients");

    public static final String COMMON_TAG_WATER_GAS = "water_gas";
    public static final String COMMON_TAG_NATURAL_GAS = "natural_gas";
    public static final String COMMON_TAG_CULTURE_MEDIUM = "culture_medium";
    public static final String COMMON_TAG_BIOGAS = "biogas";
    public static final String COMMON_TAG_HYDROGEN = "hydrogen";
    public static final String COMMON_TAG_WATER = "water";
    public static final String COMMON_TAG_INGOTS_IRIDIUM = "ingots/iridium";
    public static final String COMMON_TAG_INGOTS_URANIUM = "ingots/uranium";
    public static final String COMMON_TAG_DUSTS_COAL = "dusts/coal";
    public static final String COMMON_TAG_DUSTS_REDSTONE = "dusts/redstone";
    public static final String COMMON_TAG_TOOLS_WRENCH = "tools/wrench";
    public static final String COMMON_TAG_WRENCHES = "wrenches";

    // --- Fluid Properties (matching spec/CONTRACTS.md §2.3) ---

    public static final int WATER_GAS_DENSITY = -400;
    public static final int WATER_GAS_VISCOSITY = 400;
    public static final int WATER_GAS_TEMPERATURE = 310;
    public static final int WATER_GAS_LIGHT = 2;
    public static final int WATER_GAS_TINT_ARGB = 0xD89BD0D6;

    public static final int NATURAL_GAS_DENSITY = -600;
    public static final int NATURAL_GAS_VISCOSITY = 350;
    public static final int NATURAL_GAS_TEMPERATURE = 290;
    public static final int NATURAL_GAS_LIGHT = 0;
    public static final int NATURAL_GAS_TINT_ARGB = 0xC888D4FF;

    public static final int CULTURE_MEDIUM_DENSITY = 1020;
    public static final int CULTURE_MEDIUM_VISCOSITY = 1800;
    public static final int CULTURE_MEDIUM_TEMPERATURE = 300;
    public static final int CULTURE_MEDIUM_LIGHT = 1;
    public static final int CULTURE_MEDIUM_TINT_ARGB = 0xE84CC77A;

    /** Immutable list of all 41 placeable block registry paths. */
    public static final List<String> PLACEABLE_BLOCKS = List.of(
            ADVANCED_SOLAR_PANEL,
            HYBRID_SOLAR_PANEL,
            ULTIMATE_HYBRID_SOLAR_PANEL,
            QUANTUM_SOLAR_PANEL,
            QUANTUM_GENERATOR,
            MOLECULAR_TRANSFORMER,
            EXTREME_VOLTAGE_CABLE,
            SUPERCONDUCTING_CABLE,
            IRIDIUM_FLUID_PIPE,
            REINFORCED_IRIDIUM_FLUID_PIPE,
            FUSION_CORE,
            ELECTROMAGNETIC_FRAME,
            FUSION_CASING,
            FUSION_CONTROL_HUB,
            ADVANCED_LIQUID_HEAT_EXCHANGER,
            ADVANCED_STEAM_KINETIC_GENERATOR,
            DUAL_KINETIC_GENERATOR,
            QUAD_KINETIC_GENERATOR,
            QUANTUM_KINETIC_GENERATOR,
            DURABLE_WIND_KINETIC_GENERATOR,
            OVERCLOCKED_WIND_KINETIC_GENERATOR,
            PRECISION_WIND_KINETIC_GENERATOR,
            MAGLEV_WIND_KINETIC_GENERATOR,
            QUANTUM_WIND_KINETIC_GENERATOR,
            DURABLE_WATER_KINETIC_GENERATOR,
            OVERCLOCKED_WATER_KINETIC_GENERATOR,
            PRECISION_WATER_KINETIC_GENERATOR,
            MAGLEV_WATER_KINETIC_GENERATOR,
            QUANTUM_WATER_KINETIC_GENERATOR,
            GIANT_MACERATOR_UNIT,
            GIANT_COMPRESSOR_UNIT,
            GIANT_RECYCLER_UNIT,
            GIANT_EXTRACTOR_UNIT,
            GIANT_ORE_WASHER_UNIT,
            GIANT_FLUID_RECYCLER_UNIT,
            WATER_GAS_MACHINE,
            GAS_FURNACE,
            GAS_GENERATOR,
            METHANE_ICE_CLUSTER,
            CULTURE_INCUBATOR,
            ORGANIC_FERMENTER
    );

    /** Immutable list of all 3 new fluid block registry paths. */
    public static final List<String> FLUID_BLOCKS = List.of(
            WATER_GAS,
            NATURAL_GAS,
            CULTURE_MEDIUM
    );

    /** Immutable list of all 27 standalone item registry paths. */
    public static final List<String> STANDALONE_ITEMS = List.of(
            SUNNARIUM,
            SUNNARIUM_PART,
            SUNNARIUM_ALLOY,
            IRRADIANT_URANIUM,
            ENRICHED_SUNNARIUM,
            ENRICHED_SUNNARIUM_ALLOY,
            IRRADIANT_GLASS_PANE,
            IRIDIUM_IRON_PLATE,
            REINFORCED_IRIDIUM_IRON_PLATE,
            IRRADIANT_REINFORCED_PLATE,
            IRIDIUM_INGOT,
            MT_CORE,
            QUANTUM_CORE,
            ADVANCED_SOLAR_HELMET,
            HYBRID_SOLAR_HELMET,
            ULTIMATE_HYBRID_SOLAR_HELMET,
            MEGASTRUCTURE_COMPONENT,
            PV_POWER_UPGRADE_PATH,
            WATER_GAS_CELL,
            NATURAL_GAS_CELL,
            CULTURE_MEDIUM_CELL,
            BASIC_CULTURE_MEDIUM_CELL,
            WATER_GAS_BUCKET,
            NATURAL_GAS_BUCKET,
            CULTURE_MEDIUM_BUCKET,
            IRIDIUM_ROTOR,
            IRRADIANT_URANIUM_ROD
    );

    private EceraIds() {
    }

    /**
     * Qualifies a path under the {@code ecera} namespace.
     *
     * @param path lowercase registry path
     * @return {@code "ecera:" + path}
     */
    public static String ecera(String path) {
        return MOD_ID + ":" + path;
    }

    /**
     * Qualifies a path under the {@code mhera} namespace.
     *
     * @param path lowercase registry path
     * @return {@code "mhera:" + path}
     */
    public static String mhera(String path) {
        return MHERA_MOD_ID + ":" + path;
    }

    /**
     * Qualifies a common tag path under the target platform's common namespace ({@code "c"} on
     * NeoForge 1.21+/26.x, {@code "forge"} on Forge 1.19.2).
     *
     * @param commonNamespace common tag namespace ({@code "c"} or {@code "forge"})
     * @param path lowercase tag path without namespace
     * @return {@code commonNamespace + ":" + path}
     */
    public static String commonTag(String commonNamespace, String path) {
        return commonNamespace + ":" + path;
    }
}
