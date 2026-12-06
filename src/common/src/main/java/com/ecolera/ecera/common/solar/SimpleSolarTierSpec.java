package com.ecolera.ecera.common.solar;

import java.util.Objects;

/**
 * Immutable addon-friendly implementation of {@link SolarTierSpec}.
 */
public record SimpleSolarTierSpec(
        String id,
        String blockPath,
        int defaultDayPower,
        int defaultNightPower,
        int defaultMaxStorage,
        int defaultTier
) implements SolarTierSpec {

    public SimpleSolarTierSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(blockPath, "blockPath");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (blockPath.isBlank()) {
            throw new IllegalArgumentException("blockPath must not be blank");
        }
        if (defaultDayPower < 0) {
            throw new IllegalArgumentException("defaultDayPower must be >= 0");
        }
        if (defaultNightPower < 0) {
            throw new IllegalArgumentException("defaultNightPower must be >= 0");
        }
        if (defaultMaxStorage < 0) {
            throw new IllegalArgumentException("defaultMaxStorage must be >= 0");
        }
        if (defaultTier < 1) {
            throw new IllegalArgumentException("defaultTier must be >= 1");
        }
        id = id.trim();
        blockPath = blockPath.trim();
    }
}
