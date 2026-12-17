package com.ecolera.ecera.common.kinetic;

import java.util.Objects;

/**
 * Immutable addon-friendly implementation of {@link KineticTierSpec}.
 *
 * @param id               unique tier identifier (e.g. {@code "myaddon:ultra_precision"})
 * @param outputMultiplier KU output multiplier ({@code > 0})
 * @param wearMultiplier rotor durability wear multiplier ({@code >= 0})
 * @param tooltipKey localization key for badge tooltip
 * @param badgeVariant GUI badge sprite variant ({@code 0..4})
 */
public record SimpleKineticTierSpec(
        String id,
        double outputMultiplier,
        double wearMultiplier,
        String tooltipKey,
        int badgeVariant
) implements KineticTierSpec {

    public SimpleKineticTierSpec {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (!Double.isFinite(outputMultiplier) || outputMultiplier <= 0.0) {
            throw new IllegalArgumentException("outputMultiplier must be finite and > 0");
        }
        if (!Double.isFinite(wearMultiplier) || wearMultiplier < 0.0) {
            throw new IllegalArgumentException("wearMultiplier must be finite and >= 0");
        }
        id = id.trim();
        tooltipKey =
                (tooltipKey == null || tooltipKey.isBlank())
                        ? "tooltip.ecera.kinetic." + id.replace(':', '.')
                        : tooltipKey.trim();
        badgeVariant = Math.max(0, Math.min(4, badgeVariant));
    }

    public SimpleKineticTierSpec(String id, double outputMultiplier, double wearMultiplier) {
        this(id, outputMultiplier, wearMultiplier, "", 0);
    }
}
