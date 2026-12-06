package com.ecolera.ecera.common.solar;

import java.util.Objects;

/**
 * Immutable addon-friendly implementation of {@link SolarHelmetDefinition}.
 */
public record SimpleSolarHelmetDefinition(
        String id,
        String itemPath,
        SolarTierSpec solarTierSpec,
        int tier,
        int capacity,
        int transferLimit,
        int euPerDamage,
        double damageAbsorptionRatio,
        boolean hasQuantumAbilities,
        boolean isDyeable
) implements SolarHelmetDefinition {

    public SimpleSolarHelmetDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(itemPath, "itemPath");
        Objects.requireNonNull(solarTierSpec, "solarTierSpec");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (itemPath.isBlank()) {
            throw new IllegalArgumentException("itemPath must not be blank");
        }
        if (tier < 1) {
            throw new IllegalArgumentException("tier must be >= 1");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be > 0");
        }
        if (transferLimit <= 0) {
            throw new IllegalArgumentException("transferLimit must be > 0");
        }
        if (euPerDamage < 0) {
            throw new IllegalArgumentException("euPerDamage must be >= 0");
        }
        if (!Double.isFinite(damageAbsorptionRatio)
                || damageAbsorptionRatio < 0.0
                || damageAbsorptionRatio > 1.0) {
            throw new IllegalArgumentException("damageAbsorptionRatio must be in [0.0, 1.0]");
        }
        id = id.trim();
        itemPath = itemPath.trim();
    }
}
