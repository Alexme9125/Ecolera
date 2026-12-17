package com.ecolera.ecera.common.fusion;

import com.ecolera.ecera.common.config.EceraIds;

/** Lossless trunk cables and industrial fluid pipes. Ratings are per physical segment per tick. */
public enum Conduit {
    EXTREME(EceraIds.EXTREME_VOLTAGE_CABLE, 1_048_576, 6, false),
    SUPERCONDUCTING(EceraIds.SUPERCONDUCTING_CABLE, 8_388_608, 8, false),
    IRIDIUM(EceraIds.IRIDIUM_FLUID_PIPE, 524_288, 8, true),
    REINFORCED(EceraIds.REINFORCED_IRIDIUM_FLUID_PIPE, 4_194_304, 10, true);

    public final String path;
    public final String id;
    public final int rate;
    public final int diameter;
    public final boolean fluid;

    Conduit(String path, int rate, int diameter, boolean fluid) {
        this.path = path;
        this.id = EceraIds.MOD_ID + ":" + path;
        this.rate = rate;
        this.diameter = diameter;
        this.fluid = fluid;
    }

    /** Twenty ticks of storage per fluid segment, matching the host pipe convention. */
    public int capacity() {
        return fluid ? Math.multiplyExact(20, rate) : 0;
    }
}
