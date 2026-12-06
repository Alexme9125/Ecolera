package com.ecolera.ecera.common.solar;

/**
 * Open specification interface for Ecolera and addon Solar Helmets.
 *
 * <p>Built-in {@link SolarHelmetSpec} enum constants implement this interface for backward
 * compatibility, while addon mods can implement it directly or construct
 * {@link SimpleSolarHelmetDefinition} instances and register them in {@link SolarHelmetRegistry}.
 */
public interface SolarHelmetDefinition {

    /** Unique helmet identifier (e.g. {@code "hybrid"}, {@code "myaddon:quantum_solar_helmet"}). */
    String id();

    /** Canonical item registry path (without namespace). */
    String itemPath();

    /** Backing {@link SolarTierSpec} providing default day/night EU/t generation. */
    SolarTierSpec solarTierSpec();

    /** Default daytime EU/t generation rate. */
    default int defaultDayPower() {
        return solarTierSpec().defaultDayPower();
    }

    /** Default nighttime/rain EU/t generation rate. */
    default int defaultNightPower() {
        return solarTierSpec().defaultNightPower();
    }

    /** Electric item voltage tier (e.g. 3 for Nano-class, 4 for Quantum-class). */
    int tier();

    /** Internal EU battery capacity. */
    int capacity();

    /** Maximum EU/t charge/discharge transfer limit. */
    int transferLimit();

    /** EU consumed per 1.0 point of absorbed damage. */
    int euPerDamage();

    /** Damage absorption ratio ({@code 0.0..1.0}). */
    double damageAbsorptionRatio();

    /** Whether wearing this helmet activates Quantum Helmet abilities (oxygen/cure/auto-feed). */
    boolean hasQuantumAbilities();

    /** Whether this helmet supports vanilla leather dyeing and dye inheritance on upgrade. */
    boolean isDyeable();

    /** Returns the matching legacy {@link SolarHelmetSpec}, or {@code null} for addon helmets. */
    default SolarHelmetSpec legacySpec() {
        return null;
    }
}
