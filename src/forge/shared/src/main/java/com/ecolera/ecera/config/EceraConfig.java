package com.ecolera.ecera.config;

import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/**
 * Forge 1.19.2 {@link ForgeConfigSpec} definitions for Ecolera (COMMON gameplay/
 * balance settings and CLIENT rendering settings).
 */
public final class EceraConfig {

    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        var commonPair = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON = commonPair.getLeft();
        COMMON_SPEC = commonPair.getRight();

        var clientPair = new ForgeConfigSpec.Builder().configure(Client::new);
        CLIENT = clientPair.getLeft();
        CLIENT_SPEC = clientPair.getRight();
    }

    private EceraConfig() {}

    /** Registers both common and client {@link ForgeConfigSpec} files with Forge. */
    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
    }

    private static <T> T read(ForgeConfigSpec spec, ForgeConfigSpec.ConfigValue<T> value) {
        return spec.isLoaded() ? value.get() : value.getDefault();
    }

    // ---- Solar Panel accessors ----

    public static int advancedSolarGenDay() {
        return read(COMMON_SPEC, COMMON.advancedSolarGenDay);
    }

    public static int advancedSolarGenNight() {
        return read(COMMON_SPEC, COMMON.advancedSolarGenNight);
    }

    public static long advancedSolarStorage() {
        return read(COMMON_SPEC, COMMON.advancedSolarStorage);
    }

    public static int advancedSolarTier() {
        return read(COMMON_SPEC, COMMON.advancedSolarTier);
    }

    public static int hybridSolarGenDay() {
        return read(COMMON_SPEC, COMMON.hybridSolarGenDay);
    }

    public static int hybridSolarGenNight() {
        return read(COMMON_SPEC, COMMON.hybridSolarGenNight);
    }

    public static long hybridSolarStorage() {
        return read(COMMON_SPEC, COMMON.hybridSolarStorage);
    }

    public static int hybridSolarTier() {
        return read(COMMON_SPEC, COMMON.hybridSolarTier);
    }

    public static int ultimateSolarGenDay() {
        return read(COMMON_SPEC, COMMON.ultimateSolarGenDay);
    }

    public static int ultimateSolarGenNight() {
        return read(COMMON_SPEC, COMMON.ultimateSolarGenNight);
    }

    public static long ultimateSolarStorage() {
        return read(COMMON_SPEC, COMMON.ultimateSolarStorage);
    }

    public static int ultimateSolarTier() {
        return read(COMMON_SPEC, COMMON.ultimateSolarTier);
    }

    public static int quantumSolarGenDay() {
        return read(COMMON_SPEC, COMMON.quantumSolarGenDay);
    }

    public static int quantumSolarGenNight() {
        return read(COMMON_SPEC, COMMON.quantumSolarGenNight);
    }

    public static long quantumSolarStorage() {
        return read(COMMON_SPEC, COMMON.quantumSolarStorage);
    }

    public static int quantumSolarTier() {
        return read(COMMON_SPEC, COMMON.quantumSolarTier);
    }

    // ---- Quantum Generator & Helmets accessors ----

    public static int quantumGeneratorDefaultProduction() {
        return read(COMMON_SPEC, COMMON.quantumGeneratorDefaultProduction);
    }


    public static boolean helmetsChargeArmorOnly() {
        return read(COMMON_SPEC, COMMON.helmetsChargeArmorOnly);
    }

    public static int advancedHelmetGenDay() {
        return read(COMMON_SPEC, COMMON.advancedHelmetGenDay);
    }

    public static int advancedHelmetGenNight() {
        return read(COMMON_SPEC, COMMON.advancedHelmetGenNight);
    }

    public static int hybridHelmetGenDay() {
        return read(COMMON_SPEC, COMMON.hybridHelmetGenDay);
    }

    public static int hybridHelmetGenNight() {
        return read(COMMON_SPEC, COMMON.hybridHelmetGenNight);
    }

    public static int ultimateHelmetGenDay() {
        return read(COMMON_SPEC, COMMON.ultimateHelmetGenDay);
    }

    public static int ultimateHelmetGenNight() {
        return read(COMMON_SPEC, COMMON.ultimateHelmetGenNight);
    }

    // ---- Recipe toggles ----

    public static boolean hardRecipes() {
        return read(COMMON_SPEC, COMMON.hardRecipes);
    }

    public static boolean easySolarRecipe() {
        return read(COMMON_SPEC, COMMON.easySolarRecipe);
    }

    public static boolean disableAdvancedSolarRecipe() {
        return read(COMMON_SPEC, COMMON.disableAdvancedSolarRecipe);
    }

    public static boolean disableHybridSolarRecipe() {
        return read(COMMON_SPEC, COMMON.disableHybridSolarRecipe);
    }

    public static boolean disableUltimateSolarRecipe() {
        return read(COMMON_SPEC, COMMON.disableUltimateSolarRecipe);
    }

    public static boolean disableQuantumSolarRecipe() {
        return read(COMMON_SPEC, COMMON.disableQuantumSolarRecipe);
    }

    public static boolean disableAdvancedHelmetRecipe() {
        return read(COMMON_SPEC, COMMON.disableAdvancedHelmetRecipe);
    }

    public static boolean disableHybridHelmetRecipe() {
        return read(COMMON_SPEC, COMMON.disableHybridHelmetRecipe);
    }

    public static boolean disableUltimateHelmetRecipe() {
        return read(COMMON_SPEC, COMMON.disableUltimateHelmetRecipe);
    }

    public static boolean disableMolecularTransformerRecipe() {
        return read(COMMON_SPEC, COMMON.disableMolecularTransformerRecipe);
    }

    // ---- Kinetic & Rotor Wear accessors ----

    public static boolean enableVanillaRotorWear() {
        return read(COMMON_SPEC, COMMON.enableVanillaRotorWear);
    }

    public static double vanillaRotorWearMultiplier() {
        return read(COMMON_SPEC, COMMON.vanillaRotorWearMultiplier);
    }

    /** Configured output multiplier, including the fallback for addon models. */
    public static double kineticOutputMultiplier(KineticTierSpec spec) {
        KineticMachineTier tier = spec.legacyTier();
        if (tier == null) return spec.outputMultiplier();
        return switch (tier) {
            case STANDARD -> spec.outputMultiplier();
            case DURABLE -> read(COMMON_SPEC, COMMON.durableKineticOutputMultiplier);
            case OVERCLOCKED -> read(COMMON_SPEC, COMMON.overclockedKineticOutputMultiplier);
            case PRECISION -> read(COMMON_SPEC, COMMON.precisionKineticOutputMultiplier);
            case MAGLEV -> read(COMMON_SPEC, COMMON.maglevKineticOutputMultiplier);
            case QUANTUM -> read(COMMON_SPEC, COMMON.quantumKineticOutputMultiplier);
        };
    }

    /** Configured wear multiplier, including the fallback for addon models. */
    public static double kineticWearMultiplier(KineticTierSpec spec) {
        KineticMachineTier tier = spec.legacyTier();
        if (tier == null) return spec.wearMultiplier();
        return switch (tier) {
            case STANDARD -> spec.wearMultiplier();
            case DURABLE -> read(COMMON_SPEC, COMMON.durableKineticWearMultiplier);
            case OVERCLOCKED -> read(COMMON_SPEC, COMMON.overclockedKineticWearMultiplier);
            case PRECISION -> read(COMMON_SPEC, COMMON.precisionKineticWearMultiplier);
            case MAGLEV -> read(COMMON_SPEC, COMMON.maglevKineticWearMultiplier);
            case QUANTUM -> read(COMMON_SPEC, COMMON.quantumKineticWearMultiplier);
        };
    }

    public static double durableKineticOutputMultiplier() {
        return read(COMMON_SPEC, COMMON.durableKineticOutputMultiplier);
    }

    public static double durableKineticWearMultiplier() {
        return read(COMMON_SPEC, COMMON.durableKineticWearMultiplier);
    }

    public static double overclockedKineticOutputMultiplier() {
        return read(COMMON_SPEC, COMMON.overclockedKineticOutputMultiplier);
    }

    public static double overclockedKineticWearMultiplier() {
        return read(COMMON_SPEC, COMMON.overclockedKineticWearMultiplier);
    }

    public static double precisionKineticOutputMultiplier() {
        return read(COMMON_SPEC, COMMON.precisionKineticOutputMultiplier);
    }

    public static double precisionKineticWearMultiplier() {
        return read(COMMON_SPEC, COMMON.precisionKineticWearMultiplier);
    }

    // ---- Giant Machine accessors ----

    public static int giantBaseTier() {
        return read(COMMON_SPEC, COMMON.giantBaseTier);
    }

    public static int giantMaxBatchPerLane() {
        return read(COMMON_SPEC, COMMON.giantMaxBatchPerLane);
    }

    public static int giantWasherWaterCapacity() {
        return read(COMMON_SPEC, COMMON.giantWasherWaterCapacity);
    }

    public static int giantFluidRecyclerTankCapacity() {
        return read(COMMON_SPEC, COMMON.giantFluidRecyclerTankCapacity);
    }

    // ---- Gas & Biogas accessors ----

    public static int waterGasSolarFePerTick() {
        return read(COMMON_SPEC, COMMON.waterGasSolarFePerTick);
    }

    public static int waterGasEnergyPerBucket() {
        return read(COMMON_SPEC, COMMON.waterGasEnergyPerBucket);
    }

    public static int waterGasOutputFePerTick() {
        return read(COMMON_SPEC, COMMON.waterGasOutputFePerTick);
    }

    public static int naturalGasEnergyPerBucket() {
        return read(COMMON_SPEC, COMMON.naturalGasEnergyPerBucket);
    }

    public static int naturalGasOutputFePerTick() {
        return read(COMMON_SPEC, COMMON.naturalGasOutputFePerTick);
    }

    public static int biogasEnergyPerBucket() {
        return read(COMMON_SPEC, COMMON.biogasEnergyPerBucket);
    }

    public static int biogasOutputFePerTick() {
        return read(COMMON_SPEC, COMMON.biogasOutputFePerTick);
    }

    public static int gasFurnaceGasPerItem() {
        return read(COMMON_SPEC, COMMON.gasFurnaceGasPerItem);
    }

    public static int gasFurnaceBaseTicks() {
        return read(COMMON_SPEC, COMMON.gasFurnaceBaseTicks);
    }

    public static int organicFermenterBiogasPerHunger() {
        return read(COMMON_SPEC, COMMON.organicFermenterBiogasPerHunger);
    }

    public static int organicFermenterCulturePerOp() {
        return read(COMMON_SPEC, COMMON.organicFermenterCulturePerOp);
    }

    // ---- Client accessors ----

    public static boolean drawMolecularTransformerCore() {
        return read(CLIENT_SPEC, CLIENT.drawMolecularTransformerCore);
    }

    public static boolean enableRotorRenderAnimation() {
        return read(CLIENT_SPEC, CLIENT.enableRotorRenderAnimation);
    }

    /** Common/server balance configuration schema. */
    public static final class Common {
        public final ForgeConfigSpec.IntValue advancedSolarGenDay;
        public final ForgeConfigSpec.IntValue advancedSolarGenNight;
        public final ForgeConfigSpec.LongValue advancedSolarStorage;
        public final ForgeConfigSpec.IntValue advancedSolarTier;

        public final ForgeConfigSpec.IntValue hybridSolarGenDay;
        public final ForgeConfigSpec.IntValue hybridSolarGenNight;
        public final ForgeConfigSpec.LongValue hybridSolarStorage;
        public final ForgeConfigSpec.IntValue hybridSolarTier;

        public final ForgeConfigSpec.IntValue ultimateSolarGenDay;
        public final ForgeConfigSpec.IntValue ultimateSolarGenNight;
        public final ForgeConfigSpec.LongValue ultimateSolarStorage;
        public final ForgeConfigSpec.IntValue ultimateSolarTier;

        public final ForgeConfigSpec.IntValue quantumSolarGenDay;
        public final ForgeConfigSpec.IntValue quantumSolarGenNight;
        public final ForgeConfigSpec.LongValue quantumSolarStorage;
        public final ForgeConfigSpec.IntValue quantumSolarTier;

        public final ForgeConfigSpec.IntValue quantumGeneratorDefaultProduction;

        public final ForgeConfigSpec.BooleanValue helmetsChargeArmorOnly;
        public final ForgeConfigSpec.IntValue advancedHelmetGenDay;
        public final ForgeConfigSpec.IntValue advancedHelmetGenNight;
        public final ForgeConfigSpec.IntValue hybridHelmetGenDay;
        public final ForgeConfigSpec.IntValue hybridHelmetGenNight;
        public final ForgeConfigSpec.IntValue ultimateHelmetGenDay;
        public final ForgeConfigSpec.IntValue ultimateHelmetGenNight;

        public final ForgeConfigSpec.BooleanValue hardRecipes;
        public final ForgeConfigSpec.BooleanValue easySolarRecipe;
        public final ForgeConfigSpec.BooleanValue disableAdvancedSolarRecipe;
        public final ForgeConfigSpec.BooleanValue disableHybridSolarRecipe;
        public final ForgeConfigSpec.BooleanValue disableUltimateSolarRecipe;
        public final ForgeConfigSpec.BooleanValue disableQuantumSolarRecipe;
        public final ForgeConfigSpec.BooleanValue disableAdvancedHelmetRecipe;
        public final ForgeConfigSpec.BooleanValue disableHybridHelmetRecipe;
        public final ForgeConfigSpec.BooleanValue disableUltimateHelmetRecipe;
        public final ForgeConfigSpec.BooleanValue disableMolecularTransformerRecipe;

        public final ForgeConfigSpec.BooleanValue enableVanillaRotorWear;
        public final ForgeConfigSpec.DoubleValue vanillaRotorWearMultiplier;
        public final ForgeConfigSpec.DoubleValue durableKineticOutputMultiplier;
        public final ForgeConfigSpec.DoubleValue durableKineticWearMultiplier;
        public final ForgeConfigSpec.DoubleValue overclockedKineticOutputMultiplier;
        public final ForgeConfigSpec.DoubleValue overclockedKineticWearMultiplier;
        public final ForgeConfigSpec.DoubleValue precisionKineticOutputMultiplier;
        public final ForgeConfigSpec.DoubleValue maglevKineticOutputMultiplier;
        public final ForgeConfigSpec.DoubleValue quantumKineticOutputMultiplier;
        public final ForgeConfigSpec.DoubleValue precisionKineticWearMultiplier;
        public final ForgeConfigSpec.DoubleValue maglevKineticWearMultiplier;
        public final ForgeConfigSpec.DoubleValue quantumKineticWearMultiplier;

        public final ForgeConfigSpec.IntValue giantBaseTier;
        public final ForgeConfigSpec.IntValue giantMaxBatchPerLane;
        public final ForgeConfigSpec.IntValue giantWasherWaterCapacity;
        public final ForgeConfigSpec.IntValue giantFluidRecyclerTankCapacity;

        public final ForgeConfigSpec.IntValue waterGasSolarFePerTick;
        public final ForgeConfigSpec.IntValue waterGasEnergyPerBucket;
        public final ForgeConfigSpec.IntValue waterGasOutputFePerTick;
        public final ForgeConfigSpec.IntValue naturalGasEnergyPerBucket;
        public final ForgeConfigSpec.IntValue naturalGasOutputFePerTick;
        public final ForgeConfigSpec.IntValue biogasEnergyPerBucket;
        public final ForgeConfigSpec.IntValue biogasOutputFePerTick;
        public final ForgeConfigSpec.IntValue gasFurnaceGasPerItem;
        public final ForgeConfigSpec.IntValue gasFurnaceBaseTicks;
        public final ForgeConfigSpec.IntValue organicFermenterBiogasPerHunger;
        public final ForgeConfigSpec.IntValue organicFermenterCulturePerOp;

        Common(ForgeConfigSpec.Builder builder) {
            builder.comment("High-tier solar panel, quantum generator, and solar helmet energy settings")
                    .push("solar");

            advancedSolarGenDay =
                    builder.comment("Advanced Solar Panel daytime FE/t")
                            .defineInRange("advancedSolarGenDay", 32, 0, 1_000_000);
            advancedSolarGenNight =
                    builder.comment("Advanced Solar Panel nighttime/rain FE/t")
                            .defineInRange("advancedSolarGenNight", 4, 0, 1_000_000);
            advancedSolarStorage =
                    builder.comment("Advanced Solar Panel internal FE capacity")
                            .defineInRange("advancedSolarStorage", 128_000L, 1L, 4_000_000_000L);
            advancedSolarTier =
                    builder.comment("Advanced Solar Panel output voltage tier (1=LV)")
                            .defineInRange("advancedSolarTier", 1, 1, 14);

            hybridSolarGenDay =
                    builder.comment("Hybrid Solar Panel daytime FE/t")
                            .defineInRange("hybridSolarGenDay", 256, 0, 1_000_000);
            hybridSolarGenNight =
                    builder.comment("Hybrid Solar Panel nighttime/rain FE/t")
                            .defineInRange("hybridSolarGenNight", 32, 0, 1_000_000);
            hybridSolarStorage =
                    builder.comment("Hybrid Solar Panel internal FE capacity")
                            .defineInRange("hybridSolarStorage", 400_000L, 1L, 4_000_000_000L);
            hybridSolarTier =
                    builder.comment("Hybrid Solar Panel output voltage tier (2=MV)")
                            .defineInRange("hybridSolarTier", 2, 1, 14);

            ultimateSolarGenDay =
                    builder.comment("Ultimate Hybrid Solar Panel daytime FE/t")
                            .defineInRange("ultimateSolarGenDay", 2_048, 0, 1_000_000);
            ultimateSolarGenNight =
                    builder.comment("Ultimate Hybrid Solar Panel nighttime/rain FE/t")
                            .defineInRange("ultimateSolarGenNight", 256, 0, 1_000_000);
            ultimateSolarStorage =
                    builder.comment("Ultimate Hybrid Solar Panel internal FE capacity")
                            .defineInRange("ultimateSolarStorage", 4_000_000L, 1L, 4_000_000_000L);
            ultimateSolarTier =
                    builder.comment("Ultimate Hybrid Solar Panel output voltage tier (3=HV)")
                            .defineInRange("ultimateSolarTier", 3, 1, 14);

            quantumSolarGenDay =
                    builder.comment("Quantum Solar Panel daytime FE/t")
                            .defineInRange("quantumSolarGenDay", 16_384, 0, 10_000_000);
            quantumSolarGenNight =
                    builder.comment("Quantum Solar Panel nighttime/rain FE/t")
                            .defineInRange("quantumSolarGenNight", 8_192, 0, 10_000_000);
            quantumSolarStorage =
                    builder.comment("Quantum Solar Panel internal FE capacity")
                            .defineInRange("quantumSolarStorage", 40_000_000L, 1L, 4_000_000_000L);
            quantumSolarTier =
                    builder.comment("Quantum Solar Panel output voltage tier (5=IV)")
                            .defineInRange("quantumSolarTier", 5, 1, 14);

            quantumGeneratorDefaultProduction =
                    builder.comment("Default FE/t production for newly placed Quantum Generators")
                            .defineInRange("quantumGeneratorDefaultProduction", 2_048, 0, 8_388_608);

            helmetsChargeArmorOnly =
                    builder.comment(
                                    "When true, Solar Helmets only charge worn armor slots (skipping offhand/inventory)")
                            .define("helmetsChargeArmorOnly", false);
            advancedHelmetGenDay =
                    builder.comment("Advanced Solar Helmet daytime FE/t")
                            .defineInRange("advancedHelmetGenDay", 32, 0, 1_000_000);
            advancedHelmetGenNight =
                    builder.comment("Advanced Solar Helmet nighttime/rain FE/t")
                            .defineInRange("advancedHelmetGenNight", 4, 0, 1_000_000);
            hybridHelmetGenDay =
                    builder.comment("Hybrid Solar Helmet daytime FE/t")
                            .defineInRange("hybridHelmetGenDay", 256, 0, 1_000_000);
            hybridHelmetGenNight =
                    builder.comment("Hybrid Solar Helmet nighttime/rain FE/t")
                            .defineInRange("hybridHelmetGenNight", 32, 0, 1_000_000);
            ultimateHelmetGenDay =
                    builder.comment("Ultimate Hybrid Solar Helmet daytime FE/t")
                            .defineInRange("ultimateHelmetGenDay", 2_048, 0, 1_000_000);
            ultimateHelmetGenNight =
                    builder.comment("Ultimate Hybrid Solar Helmet nighttime/rain FE/t")
                            .defineInRange("ultimateHelmetGenNight", 256, 0, 1_000_000);
            builder.pop();

            builder.comment("Recipe difficulty and enable/disable switches").push("recipes");
            hardRecipes = builder.define("hardRecipes", true);
            easySolarRecipe = builder.define("easySolarRecipe", false);
            disableAdvancedSolarRecipe = builder.define("disableAdvancedSolarRecipe", false);
            disableHybridSolarRecipe = builder.define("disableHybridSolarRecipe", false);
            disableUltimateSolarRecipe = builder.define("disableUltimateSolarRecipe", false);
            disableQuantumSolarRecipe = builder.define("disableQuantumSolarRecipe", false);
            disableAdvancedHelmetRecipe = builder.define("disableAdvancedHelmetRecipe", false);
            disableHybridHelmetRecipe = builder.define("disableHybridHelmetRecipe", false);
            disableUltimateHelmetRecipe = builder.define("disableUltimateHelmetRecipe", false);
            disableMolecularTransformerRecipe =
                    builder.define("disableMolecularTransformerRecipe", false);
            builder.pop();

            builder.comment("Kinetic wind/water generator multipliers and standard rotor durability wear")
                    .push("kinetic");
            enableVanillaRotorWear = builder.define("enableVanillaRotorWear", true);
            vanillaRotorWearMultiplier =
                    builder.defineInRange("vanillaRotorWearMultiplier", 1.0, 0.0, 100.0);
            durableKineticOutputMultiplier =
                    builder.defineInRange("durableKineticOutputMultiplier", 0.80, 0.05, 100.0);
            durableKineticWearMultiplier =
                    builder.defineInRange("durableKineticWearMultiplier", 0.50, 0.0, 100.0);
            overclockedKineticOutputMultiplier =
                    builder.defineInRange("overclockedKineticOutputMultiplier", 2.20, 0.05, 100.0);
            overclockedKineticWearMultiplier =
                    builder.defineInRange("overclockedKineticWearMultiplier", 2.00, 0.0, 100.0);
            precisionKineticOutputMultiplier =
                    builder.defineInRange("precisionKineticOutputMultiplier", 2.40, 0.05, 100.0);
            maglevKineticOutputMultiplier =
                    builder.defineInRange(
                            "maglevKineticOutputMultiplier",
                            KineticMachineTier.MAGLEV.outputMultiplier(),
                            0.05,
                            100.0);
            quantumKineticOutputMultiplier =
                    builder.defineInRange(
                            "quantumKineticOutputMultiplier",
                            KineticMachineTier.QUANTUM.outputMultiplier(),
                            0.05,
                            100.0);
            precisionKineticWearMultiplier =
                    builder.defineInRange("precisionKineticWearMultiplier", 0.50, 0.0, 100.0);
            maglevKineticWearMultiplier =
                    builder.defineInRange(
                            "maglevKineticWearMultiplier",
                            KineticMachineTier.MAGLEV.wearMultiplier(),
                            0.0,
                            100.0);
            quantumKineticWearMultiplier =
                    builder.defineInRange(
                            "quantumKineticWearMultiplier",
                            KineticMachineTier.QUANTUM.wearMultiplier(),
                            0.0,
                            100.0);
            builder.pop();

            builder.comment("3x3x3 Giant Machine multiblock balance settings").push("giant");
            giantBaseTier = builder.defineInRange("giantBaseTier", 3, 1, 14);
            giantMaxBatchPerLane = builder.defineInRange("giantMaxBatchPerLane", 3, 1, 64);
            giantWasherWaterCapacity =
                    builder.defineInRange("giantWasherWaterCapacity", 64_000, 1_000, 1_000_000);
            giantFluidRecyclerTankCapacity =
                    builder.defineInRange(
                            "giantFluidRecyclerTankCapacity", 1_080_000, 27_000, 100_000_000);
            builder.pop();

            builder.comment("Water Gas, Natural Gas, and Biogas industry settings").push("gas");
            waterGasSolarFePerTick = builder.defineInRange("waterGasSolarFePerTick", 8, 0, 1_000);
            waterGasEnergyPerBucket =
                    builder.defineInRange("waterGasEnergyPerBucket", 40_000, 100, 10_000_000);
            waterGasOutputFePerTick =
                    builder.defineInRange("waterGasOutputFePerTick", 128, 1, 100_000);
            naturalGasEnergyPerBucket =
                    builder.defineInRange("naturalGasEnergyPerBucket", 40_000, 100, 10_000_000);
            naturalGasOutputFePerTick =
                    builder.defineInRange("naturalGasOutputFePerTick", 256, 1, 100_000);
            biogasEnergyPerBucket =
                    builder.defineInRange("biogasEnergyPerBucket", 64_000, 100, 10_000_000);
            biogasOutputFePerTick =
                    builder.defineInRange("biogasOutputFePerTick", 128, 1, 100_000);
            gasFurnaceGasPerItem = builder.defineInRange("gasFurnaceGasPerItem", 50, 1, 10_000);
            gasFurnaceBaseTicks = builder.defineInRange("gasFurnaceBaseTicks", 100, 1, 10_000);
            organicFermenterBiogasPerHunger =
                    builder.defineInRange("organicFermenterBiogasPerHunger", 30, 1, 1_000);
            organicFermenterCulturePerOp =
                    builder.defineInRange("organicFermenterCulturePerOp", 50, 1, 8_000);
            builder.pop();
        }
    }

    /** Client-only rendering configuration schema. */
    public static final class Client {
        public final ForgeConfigSpec.BooleanValue drawMolecularTransformerCore;
        public final ForgeConfigSpec.BooleanValue enableRotorRenderAnimation;

        Client(ForgeConfigSpec.Builder builder) {
            builder.comment("Ecolera client rendering options").push("rendering");
            drawMolecularTransformerCore =
                    builder.comment("Render animated 3D plasma core inside Molecular Transformers")
                            .define("drawMolecularTransformerCore", true);
            enableRotorRenderAnimation =
                    builder.comment(
                                    "Render animated 3D rotors on advanced wind and water kinetic generators")
                            .define("enableRotorRenderAnimation", true);
            builder.pop();
        }
    }
}
