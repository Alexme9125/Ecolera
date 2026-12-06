package com.ecolera.ecera.common.solar;

import com.ecolera.ecera.common.config.EceraIds;
import java.util.Locale;

/**
 * Specifications for the three Ecolera solar helmets.
 */
public enum SolarHelmetSpec implements SolarHelmetDefinition {

    /**
     * Advanced Solar Helmet: 8/1 EU/t, Tier 3, 1,000,000 EU, 3,000 EU/t transfer,
     * 800 EU/damage, 0.9 absorption ratio (Nano Helmet equivalent), not dyeable.
     */
    ADVANCED(
            EceraIds.ADVANCED_SOLAR_HELMET,
            SolarTier.ADVANCED,
            3,
            1_000_000,
            3_000,
            800,
            0.9,
            false,
            false
    ),

    /**
     * Hybrid Solar Helmet: 64/8 EU/t, Tier 4, 10,000,000 EU, 10,000 EU/t transfer,
     * 2,000 EU/damage, 1.0 absorption ratio (Quantum Helmet equivalent), quantum abilities, dyeable.
     */
    HYBRID(
            EceraIds.HYBRID_SOLAR_HELMET,
            SolarTier.HYBRID,
            4,
            10_000_000,
            10_000,
            2_000,
            1.0,
            true,
            true
    ),

    /**
     * Ultimate Hybrid Solar Helmet: 512/64 EU/t, Tier 4, 10,000,000 EU, 10,000 EU/t transfer,
     * 2,000 EU/damage, 1.0 absorption ratio (Quantum Helmet equivalent), quantum abilities, dyeable.
     */
    ULTIMATE_HYBRID(
            EceraIds.ULTIMATE_HYBRID_SOLAR_HELMET,
            SolarTier.ULTIMATE_HYBRID,
            4,
            10_000_000,
            10_000,
            2_000,
            1.0,
            true,
            true
    );

    private final String itemPath;
    private final SolarTier solarTier;
    private final int tier;
    private final int capacity;
    private final int transferLimit;
    private final int euPerDamage;
    private final double damageAbsorptionRatio;
    private final boolean quantumAbilities;
    private final boolean dyeable;

    SolarHelmetSpec(
            String itemPath,
            SolarTier solarTier,
            int tier,
            int capacity,
            int transferLimit,
            int euPerDamage,
            double damageAbsorptionRatio,
            boolean quantumAbilities,
            boolean dyeable
    ) {
        this.itemPath = itemPath;
        this.solarTier = solarTier;
        this.tier = tier;
        this.capacity = capacity;
        this.transferLimit = transferLimit;
        this.euPerDamage = euPerDamage;
        this.damageAbsorptionRatio = damageAbsorptionRatio;
        this.quantumAbilities = quantumAbilities;
        this.dyeable = dyeable;
    }

    /** Returns the unique lowercase identifier for this built-in solar helmet. */
    @Override
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Returns the canonical item registry path (without namespace). */
    @Override
    public String itemPath() {
        return itemPath;
    }

    /** Returns the backing {@link SolarTier} determining default day/night EU/t. */
    public SolarTier solarTier() {
        return solarTier;
    }

    @Override
    public SolarTierSpec solarTierSpec() {
        return solarTier;
    }

    /** Returns the default daytime generation in EU/t. */
    @Override
    public int defaultDayPower() {
        return solarTier.defaultDayPower();
    }

    /** Returns the default nighttime/rain generation in EU/t. */
    @Override
    public int defaultNightPower() {
        return solarTier.defaultNightPower();
    }

    /** Returns the IC2 electric item voltage tier (3 for Advanced, 4 for Hybrid/Ultimate). */
    @Override
    public int tier() {
        return tier;
    }

    /** Returns the internal EU battery capacity. */
    @Override
    public int capacity() {
        return capacity;
    }

    /** Returns the max EU/t charge/discharge transfer limit. */
    @Override
    public int transferLimit() {
        return transferLimit;
    }

    /** Returns EU consumed per 1.0 point of absorbed damage. */
    @Override
    public int euPerDamage() {
        return euPerDamage;
    }

    /** Returns armor damage absorption ratio (0.9 for Nano-class, 1.0 for Quantum-class). */
    @Override
    public double damageAbsorptionRatio() {
        return damageAbsorptionRatio;
    }

    /** Returns {@code true} if this helmet grants full Quantum Helmet abilities. */
    @Override
    public boolean hasQuantumAbilities() {
        return quantumAbilities;
    }

    /** Returns {@code true} if this helmet supports vanilla leather dyeing and color preservation. */
    @Override
    public boolean isDyeable() {
        return dyeable;
    }

    @Override
    public SolarHelmetSpec legacySpec() {
        return this;
    }
}
