package com.ecolera.ecera.common.giant;

import com.ecolera.ecera.common.config.EceraConfigDefaults;

/**
 * Upgrade counts and scaling for speed, shared FE throughput and storage.
 *
 * @param overclockers    number of Overclocker Upgrades ({@code >= 0})
 * @param transformers    number of Transformer Upgrades ({@code >= 0})
 * @param storageUpgrades number of Energy Storage Upgrades ({@code >= 0})
 */
public record GiantUpgradeProfile(int overclockers, int transformers, int storageUpgrades) {

    /** Profile with zero upgrades installed. */
    public static final GiantUpgradeProfile NONE = new GiantUpgradeProfile(0, 0, 0);

    /** Per-overclocker processing time multiplier ({@code 0.7^n}). */
    public static final double OVERCLOCKER_TIME_FACTOR = 0.7;

    /** Per-overclocker energy consumption multiplier ({@code 1.6^n}). */
    public static final double OVERCLOCKER_ENERGY_FACTOR = 1.6;

    /** Maximum effective voltage tier achievable with transformer upgrades. */
    public static final int MAX_EFFECTIVE_TIER = 14;

    public GiantUpgradeProfile {
        if (overclockers < 0) {
            throw new IllegalArgumentException("overclockers must be >= 0");
        }
        if (transformers < 0) {
            throw new IllegalArgumentException("transformers must be >= 0");
        }
        if (storageUpgrades < 0) {
            throw new IllegalArgumentException("storageUpgrades must be >= 0");
        }
    }

    /**
     * Computes scaled operation duration in ticks: {@code max(1, round(baseTicks * 0.7^overclockers))}.
     *
     * @param baseTicks base un-upgraded ticks ({@code > 0})
     * @return upgraded operation ticks ({@code >= 1})
     */
    public int operationTicks(int baseTicks) {
        if (baseTicks <= 0) {
            throw new IllegalArgumentException("baseTicks must be > 0");
        }
        if (overclockers == 0) {
            return baseTicks;
        }
        double scaled = baseTicks * Math.pow(OVERCLOCKER_TIME_FACTOR, overclockers);
        return Math.max(1, (int) Math.round(scaled));
    }

    /**
     * Computes scaled FE/t per single active operation: {@code baseFePerTick * 1.6^overclockers}.
     *
     * @param baseFePerTick base FE/t ({@code > 0})
     * @return upgraded FE/t per operation
     */
    public long fePerTickPerOp(int baseFePerTick) {
        if (baseFePerTick <= 0) {
            throw new IllegalArgumentException("baseFePerTick must be > 0");
        }
        // 1.6^94 already exceeds a signed 64-bit amount. Keep the slot removable and pause
        // unaffordable work instead of allowing an overflow to fabricate a free operation.
        if (overclockers >= 94) return Long.MAX_VALUE;
        return Math.round(baseFePerTick * Math.pow(OVERCLOCKER_ENERGY_FACTOR, overclockers));
    }

    /**
     * Computes scaled FE/t per single active operation for fractional/custom recipe FE/t values.
     *
     * @param baseFePerTick base FE/t ({@code >= 0.0})
     * @return upgraded FE/t per operation
     */
    public double fePerTickPerOp(double baseFePerTick) {
        if (!Double.isFinite(baseFePerTick) || baseFePerTick < 0.0) {
            throw new IllegalArgumentException("baseFePerTick must be finite and >= 0");
        }
        if (baseFePerTick == 0.0 || overclockers == 0) {
            return baseFePerTick;
        }
        double cost = baseFePerTick * Math.pow(OVERCLOCKER_ENERGY_FACTOR, overclockers);
        if (!Double.isFinite(cost) || cost >= Long.MAX_VALUE) {
            return Long.MAX_VALUE;
        }
        return Math.round(cost);
    }

    /** Multiplies shared FE input by four for each of the first four I/O upgrades. */
    public long inputRate(long basePower) {
        long rate = Math.max(4_096L, Math.multiplyExact(64L, basePower));
        return Math.multiplyExact(rate, 1L << (2 * Math.min(4, transformers)));
    }

    public int effectiveTier(int baseTier) {
        if (baseTier < 1) {
            throw new IllegalArgumentException("baseTier must be >= 1");
        }
        return Math.min(MAX_EFFECTIVE_TIER, baseTier + transformers);
    }

    /**
     * Computes total FE storage capacity: {@code baseCapacity + 40_000 * storageUpgrades}.
     *
     * @param baseCapacity base machine FE capacity ({@code >= 0})
     * @return upgraded FE capacity
     */
    public double energyCapacity(int baseCapacity) {
        if (baseCapacity < 0) {
            throw new IllegalArgumentException("baseCapacity must be >= 0");
        }
        return baseCapacity + (double) EceraConfigDefaults.GIANT_STORAGE_UPGRADE_BONUS * storageUpgrades;
    }
}
