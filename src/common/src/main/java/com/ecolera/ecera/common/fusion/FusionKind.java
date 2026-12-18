package com.ecolera.ecera.common.fusion;

/** Reactor parts and stand-alone thermal machines. Registry order is also the GUI wire order. */
public enum FusionKind {
    CORE("fusion_core"),
    FRAME("electromagnetic_frame"),
    SHELL("fusion_casing"),
    HUB("fusion_control_hub"),
    EXCHANGER("advanced_liquid_heat_exchanger"),
    TURBINE("advanced_steam_kinetic_generator");
    public final String path;

    FusionKind(String path) {
        this.path = path;
    }

    /** Required part at an offset from the core, or null for the 26 air spaces around it. */
    public static FusionKind at(int x, int y, int z) {
        if (Math.abs(x) > 2 || Math.abs(y) > 2 || Math.abs(z) > 2)
            throw new IllegalArgumentException();
        if (x == 0 && y == 0 && z == 0) return CORE;
        int n =
                (Math.abs(x) == 2 ? 1 : 0)
                        + (Math.abs(y) == 2 ? 1 : 0)
                        + (Math.abs(z) == 2 ? 1 : 0);
        return n == 3 ? HUB : n == 2 ? FRAME : n == 1 ? SHELL : null;
    }

    /** Frames and glass need no ticking entity. */
    public boolean machine() {
        return this != FRAME && this != SHELL;
    }
}
