package com.ecolera.ecera.common.kinetic;

import com.ecolera.ecera.common.config.EceraIds;

/** Standalone shaft converters. Each rating is shared by all physical faces. */
public enum DynamoTier {
    DUAL(EceraIds.DUAL_KINETIC_GENERATOR, 8_192),
    QUAD(EceraIds.QUAD_KINETIC_GENERATOR, 32_768),
    QUANTUM(EceraIds.QUANTUM_KINETIC_GENERATOR, 131_072);

    /** Registry path shared by the block and its item. */
    public final String path;

    /** Per-tick input in KU and per-tick electrical output in FE. */
    public final int rate;

    /** Internal energy reserve in FE. */
    public final int capacity;

    DynamoTier(String path, int rate) {
        this.path = path;
        this.rate = rate;
        // Five seconds of nominal generation at 20 TPS.
        this.capacity = rate * 100;
    }
}
