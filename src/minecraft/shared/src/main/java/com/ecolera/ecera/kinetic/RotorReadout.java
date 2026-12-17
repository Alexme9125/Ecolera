package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.common.kinetic.KineticTierSpec;

/** Shared gauge data. The two loaders use different status codes and durability fields. */
record RotorReadout(
        KineticTierSpec tier,
        boolean water,
        int environment,
        double life,
        double hours,
        int remaining,
        int maximum,
        State state,
        int generation,
        int outputPercent,
        int wearPercent) {
    static final int WIDTH = 216, HEIGHT = 218;
    static final int ROTOR_X = 94, ROTOR_Y = 50;
    static final int INVENTORY_X = 28, INVENTORY_Y = 136, HOTBAR = 194;
    static final int ENERGY_WIDTH = 180;

    enum State {
        NO_ROTOR("no_rotor"),
        OBSTRUCTED("obstructed"),
        NO_WATER("no_water"),
        RUNNING(""),
        OVERWIND("overwind");

        final String message;

        State(String message) {
            this.message = message;
        }
    }
}
