package com.ecolera.ecera.common.solar;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;
import java.util.Locale;

/**
 * Canonical high-tier solar panel tiers and IC2 voltage tier packet sizing.
 */
public enum SolarTier implements SolarTierSpec {

    /** Advanced Solar Panel: 8/4 FE/t, 128,000 FE, Tier 1 (LV, 128 FE/t). */
    ADVANCED(
            EceraIds.ADVANCED_SOLAR_PANEL,
            EceraConfigDefaults.ADV_SOLAR_GEN_DAY,
            EceraConfigDefaults.ADV_SOLAR_GEN_NIGHT,
            EceraConfigDefaults.ADV_SOLAR_STORAGE,
            EceraConfigDefaults.ADV_SOLAR_TIER
    ),

    /** Hybrid Solar Panel: 64/32 FE/t, 400,000 FE, Tier 2 (MV, 512 FE/t). */
    HYBRID(
            EceraIds.HYBRID_SOLAR_PANEL,
            EceraConfigDefaults.HYBRID_SOLAR_GEN_DAY,
            EceraConfigDefaults.HYBRID_SOLAR_GEN_NIGHT,
            EceraConfigDefaults.HYBRID_SOLAR_STORAGE,
            EceraConfigDefaults.HYBRID_SOLAR_TIER
    ),

    /** Ultimate Hybrid Solar Panel: 512/256 FE/t, 4,000,000 FE, Tier 3 (HV, 2,048 FE/t). */
    ULTIMATE_HYBRID(
            EceraIds.ULTIMATE_HYBRID_SOLAR_PANEL,
            EceraConfigDefaults.ULTIMATE_SOLAR_GEN_DAY,
            EceraConfigDefaults.ULTIMATE_SOLAR_GEN_NIGHT,
            EceraConfigDefaults.ULTIMATE_SOLAR_STORAGE,
            EceraConfigDefaults.ULTIMATE_SOLAR_TIER
    ),

    /** Quantum Solar Panel: 4,096/8,192 FE/t, 40,000,000 FE, Tier 5 (IV, 32,768 FE/t). */
    QUANTUM(
            EceraIds.QUANTUM_SOLAR_PANEL,
            EceraConfigDefaults.QUANTUM_SOLAR_GEN_DAY,
            EceraConfigDefaults.QUANTUM_SOLAR_GEN_NIGHT,
            EceraConfigDefaults.QUANTUM_SOLAR_STORAGE,
            EceraConfigDefaults.QUANTUM_SOLAR_TIER
    );

    private final String blockPath;
    private final int defaultDayPower;
    private final int defaultNightPower;
    private final int defaultMaxStorage;
    private final int defaultTier;

    SolarTier(String blockPath, int defaultDayPower, int defaultNightPower, int defaultMaxStorage, int defaultTier) {
        this.blockPath = blockPath;
        this.defaultDayPower = defaultDayPower;
        this.defaultNightPower = defaultNightPower;
        this.defaultMaxStorage = defaultMaxStorage;
        this.defaultTier = defaultTier;
    }

    /** Returns the unique lowercase identifier for this built-in solar tier. */
    @Override
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Returns the canonical block registry path (without namespace). */
    @Override
    public String blockPath() {
        return blockPath;
    }

    /** Returns the default daytime generation rate in FE/t. */
    @Override
    public int defaultDayPower() {
        return defaultDayPower;
    }

    /** Returns the default nighttime/rain generation rate in FE/t. */
    @Override
    public int defaultNightPower() {
        return defaultNightPower;
    }

    /** Returns the default internal FE storage capacity. */
    @Override
    public int defaultMaxStorage() {
        return defaultMaxStorage;
    }

    /** Returns the default IC2 output power tier. */
    @Override
    public int defaultTier() {
        return defaultTier;
    }

    /** Returns the default maximum single-packet FE output for this solar tier. */
    @Override
    public double defaultOutputLimit() {
        return outputLimit(defaultTier);
    }

    @Override
    public SolarTier legacyTier() {
        return this;
    }

    /**
     * Computes the IC2 voltage packet size for a power tier using
     * {@code Math.scalb(32.0, 2 * Math.min(tier, 30))}.
     *
     * <p>Examples: tier 1 = 32, tier 2 = 128, tier 3 = 512, tier 4 = 2048,
     * tier 5 = 8192, tier 6 = 32768.
     *
     * @param tier IC2 voltage tier
     * @return maximum FE per packet, or {@code 0.0} if {@code tier < 0}
     */
    public static double outputLimit(int tier) {
        if (tier < 0) {
            return 0.0;
        }
        return Math.scalb(32.0, 2 * Math.min(tier, 30));
    }
}
