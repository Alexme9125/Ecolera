package com.ecolera.ecera.common.kinetic;

import com.ecolera.ecera.common.config.EceraConfigDefaults;

import java.util.Objects;

/**
 * Pure kinetic power and over-wind calculations for standard and advanced Wind/Water Kinetic Generators.
 */
public final class KineticCalculation {

    private KineticCalculation() {
    }

    /**
     * Scales a base wind or water KU value by the machine tier's output multiplier and rounds to integer KU.
     *
     * @param baseKu base kinetic output in KU
     * @param tier   kinetic machine tier
     * @return scaled integer KU ({@code >= 0})
     */
    public static int scaleOutput(double baseKu, KineticMachineTier tier) {
        return scaleOutput(baseKu, (KineticTierSpec) tier);
    }

    /** Scales a base wind or water KU value by any {@link KineticTierSpec} output multiplier. */
    public static int scaleOutput(double baseKu, KineticTierSpec tier) {
        return (int) Math.min(Integer.MAX_VALUE, Math.round(scaleOutputExact(baseKu, tier)));
    }

    /** Uses configured scaling and the machine's minimum of one KU for a positive shaft sample. */
    public static int runningOutput(double baseKu, KineticTierSpec tier, double multiplier) {
        double output = scaled(baseKu, tier, multiplier);
        return output > 0 ? (int) Math.min(Integer.MAX_VALUE, Math.max(1L, Math.round(output))) : 0;
    }

    private static double scaled(double baseKu, KineticTierSpec tier, double multiplier) {
        if (!(baseKu > 0.0)
                || !Double.isFinite(baseKu)
                || !(multiplier > 0.0)
                || !Double.isFinite(multiplier)) {
            return 0;
        }
        KineticMachineTier model = tier.legacyTier();
        double output = baseKu * multiplier;
        return model != null && model.integrated() ? Math.min(model.ratedFe(), output) : output;
    }

    /**
     * Scales a base wind or water KU value by the machine tier's output multiplier without integer rounding.
     *
     * @param baseKu base kinetic output in KU
     * @param tier   kinetic machine tier
     * @return exact scaled KU ({@code >= 0.0})
     */
    public static double scaleOutputExact(double baseKu, KineticMachineTier tier) {
        return scaleOutputExact(baseKu, (KineticTierSpec) tier);
    }

    /** Scales a base wind or water KU value by any {@link KineticTierSpec} without integer rounding. */
    public static double scaleOutputExact(double baseKu, KineticTierSpec tier) {
        Objects.requireNonNull(tier, "tier");
        return scaled(baseKu, tier, tier.outputMultiplier());
    }

    /**
     * Tests whether wind strength exceeds the rotor's maximum safe MCW limit (triggering 4x wear).
     *
     * @param windStrengthMcw current wind strength in MCW
     * @param rotor           installed rotor specification
     * @return {@code true} iff {@code windStrengthMcw > rotor.maxSafeWind()}
     */
    public static boolean isOverWind(double windStrengthMcw, RotorSpec rotor) {
        Objects.requireNonNull(rotor, "rotor");
        return Double.isFinite(windStrengthMcw) && windStrengthMcw > rotor.maxSafeWind();
    }

    /** Tests whether wind strength exceeds any {@link EceraRotorDefinition}'s safe MCW limit. */
    public static boolean isOverWind(double windStrengthMcw, EceraRotorDefinition rotor) {
        Objects.requireNonNull(rotor, "rotor");
        return rotor.isOverWind(windStrengthMcw);
    }

    /**
     * Returns whether the given rotor is permitted inside a Water Kinetic Generator.
     *
     * @param rotor rotor specification
     * @return {@code true} for bronze/iron/steel/carbon; {@code false} for wooden rotor
     */
    public static boolean canUseInWater(RotorSpec rotor) {
        return Objects.requireNonNull(rotor, "rotor").waterAllowed();
    }

    /** Returns whether any {@link EceraRotorDefinition} is permitted inside a Water Kinetic Generator. */
    public static boolean canUseInWater(EceraRotorDefinition rotor) {
        return Objects.requireNonNull(rotor, "rotor").waterAllowed();
    }

    /**
     * Converts kinetic units (KU) to electrical units (FE) at 1 KU per FE.
     *
     * @param ku kinetic output in KU
     * @return equivalent FE ({@code >= 0.0})
     */
    public static double kuToFe(double ku) {
        if (ku <= 0.0 || !Double.isFinite(ku)) {
            return 0.0;
        }
        return ku / EceraConfigDefaults.KU_PER_FE;
    }

    /**
     * Computes the effective wear rate per 20 active ticks for a given over-wind state and machine tier.
     *
     * @param overWind whether wind exceeds safe rotor threshold
     * @param tier     kinetic machine tier
     * @return durability points per 20 active ticks
     */
    public static double effectiveWearPerSecond(boolean overWind, KineticMachineTier tier) {
        return effectiveWearPerSecond(overWind, (KineticTierSpec) tier);
    }

    /** Computes the effective wear rate per 20 active ticks for any {@link KineticTierSpec}. */
    public static double effectiveWearPerSecond(boolean overWind, KineticTierSpec tier) {
        Objects.requireNonNull(tier, "tier");
        double base = overWind ? RotorWearAccumulator.OVERWIND_BASE_WEAR : RotorWearAccumulator.NORMAL_BASE_WEAR;
        return base * tier.wearMultiplier();
    }
}
