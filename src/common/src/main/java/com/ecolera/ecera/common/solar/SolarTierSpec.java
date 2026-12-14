package com.ecolera.ecera.common.solar;

/**
 * Open specification interface for high-tier Solar Panel tiers.
 *
 * <p>Built-in {@link SolarTier} enum constants implement this interface for backward compatibility,
 * while addons may construct {@link SimpleSolarTierSpec} instances or custom implementations and
 * register them in {@link SolarTierRegistry}.
 */
public interface SolarTierSpec {

    /** Unique tier identifier (e.g. {@code "advanced"}, {@code "myaddon:spectral"}). */
    String id();

    /** Canonical block registry path (without namespace, e.g. {@code "advanced_solar_panel"}). */
    String blockPath();

    /** Default daytime FE/t generation rate ({@code >= 0}). */
    int defaultDayPower();

    /** Default nighttime/rain FE/t generation rate ({@code >= 0}). */
    int defaultNightPower();

    /** Default internal FE buffer capacity ({@code >= 0}). */
    int defaultMaxStorage();

    /** Default Machinera/IC2 output voltage tier ({@code >= 1}). */
    int defaultTier();

    /** Default single-packet FE output limit for {@link #defaultTier()}. */
    default double defaultOutputLimit() {
        return SolarTier.outputLimit(defaultTier());
    }

    /** Returns the matching built-in {@link SolarTier}, or {@code null} for custom addon tiers. */
    default SolarTier legacyTier() {
        return null;
    }
}
