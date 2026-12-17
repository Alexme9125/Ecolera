package com.ecolera.ecera.common.kinetic;

import java.util.Arrays;
import java.util.function.IntBinaryOperator;

/** Combines up to six shafts, sampling each eligible input once and only for available FE space. */
public final class ShaftBank {
    private final int[] inputs = new int[6];
    private int first;
    private int total;

    /** Samples enabled face bits. The supplier takes a face index and a maximum KU debit. */
    public int sample(KineticDynamo dynamo, long tick, int enabled, IntBinaryOperator draw) {
        if (dynamo.sampled(tick)) return 0;
        int room = dynamo.demand(tick);
        Arrays.fill(inputs, 0);
        total = 0;
        int start = first;
        for (int i = 0; i < inputs.length && total < room; i++) {
            int face = (start + i) % inputs.length;
            if ((enabled & (1 << face)) == 0) continue;
            int request = room - total;
            inputs[face] = Math.min(request, Math.max(0, draw.applyAsInt(face, request)));
            total += inputs[face];
            // When demand is limited, give the next shaft first priority on the next tick.
            if (total == room) first = (face + 1) % inputs.length;
        }
        return dynamo.generate(tick, total);
    }

    /** KU drawn at a physical face on the latest sample. */
    public int input(int face) {
        return inputs[face];
    }

    /** Sum of the actual KU draws in the latest sample. */
    public int total() {
        return total;
    }
}
