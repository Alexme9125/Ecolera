package com.ecolera.ecera.common.kinetic;

/**
 * Open specification interface for kinetic generator tiers (KU output multiplier and rotor wear
 * multiplier).
 *
 * <p>Built-in {@link KineticMachineTier} constants implement this interface for 100% backward
 * compatibility, while addons may construct {@link SimpleKineticTierSpec} instances or custom
 * implementations and register them in {@link KineticTierRegistry}.
 */
public interface KineticTierSpec {

    /** Unique lowercase identifier (e.g. {@code "durable"}, {@code "myaddon:quantum"}). */
    String id();

    /** Multiplier applied to base wind/water KU output ({@code > 0}). */
    double outputMultiplier();

    /** Multiplier applied to rotor durability wear every 20 active ticks ({@code >= 0}). */
    double wearMultiplier();

    /** Translation key for GUI badge tooltips. */
    default String tooltipKey() {
        return "tooltip.ecera.kinetic." + id().replace(':', '.');
    }

    /**
     * GUI badge sprite index ({@code 0 = durable/standard, 1 = overclocked, 2 = precision, 3 =
     * maglev, 4 = quantum}).
     */
    default int badgeVariant() {
        return 0;
    }

    /** Top pixel of this badge in the kinetic generator sprite sheet. */
    default int badgeY() {
        return switch (badgeVariant()) {
            case 1 -> 46;
            case 2 -> 60;
            case 3 -> 90;
            case 4 -> 104;
            default -> 32;
        };
    }

    /** Returns the matching built-in {@link KineticMachineTier}, or {@code null} for addon tiers. */
    default KineticMachineTier legacyTier() {
        return null;
    }
}
