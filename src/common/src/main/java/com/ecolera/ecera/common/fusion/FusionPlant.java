package com.ecolera.ecera.common.fusion;

import static com.ecolera.ecera.common.fusion.FusionKind.*;

import java.util.function.IntBinaryOperator;
import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

/** Whole-unit accounting for the fusion core, condensing turbine and liquid heat exchanger. */
public final class FusionPlant {
    public static final int START = 100_000_000, CAPACITY = 200_000_000, IGNITION = 100;
    public static final int HEAT = 1152 * 3000, PULSE = 20 * HEAT, PORT_FE = 131_072;
    /** Combined shaft capacity of the condensing turbine in KU per tick. */
    public static final int TURBINE_LIMIT = 1_048_576;
    public static final int FUEL = 1,
            WATER = 2,
            DISTILLED = 3,
            STEAM = 4,
            SUPER = 5,
            HOT = 6,
            COOLANT = 7,
            WARM = 8;
    private static final String[] IDS = {
        "",
        "mhera:fusion_fuel",
        "minecraft:water",
        "mhera:distilled_water",
        "mhera:steam",
        "mhera:superheated_steam",
        "mhera:hot_coolant",
        "mhera:coolant",
        "mhera:hot_water"
    };
    public static final int OFF = 0, CHARGING = 1, RUNNING = 2, WAITING = 3;
    public final FusionKind kind;
    private final int[] type = new int[3], volume = new int[3];
    private int phase, laser, stalled, prepaid, fe, delivered, previous, remainder;
    private boolean high = true, export;
    private long lastPull = Long.MIN_VALUE;
    private int rate;
    private int burnPercent = 100;

    /** New machines start cold and require manual ignition. */
    public FusionPlant(FusionKind kind) {
        this.kind = kind;
    }

    public static String id(int index) {
        return index >= 0 && index < IDS.length ? IDS[index] : "";
    }

    public static int code(String id) {
        for (int i = 1; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return 0;
    }

    public int grade(int tank) {
        return tank >= 0 && tank < 3 ? type[tank] : 0;
    }

    public int amount(int tank) {
        return tank >= 0 && tank < 3 ? volume[tank] : 0;
    }

    public int capacity(int tank) {
        if (tank < 0 || tank >= 3) return 0;
        if (kind != CORE) return tank == 1 ? 0 : 8000000;
        return tank == 0 ? 100000 : tank == 1 ? 8000000 : 128000000;
    }

    public int energy() {
        return fe;
    }

    public int phase() {
        return phase;
    }

    public int laser() {
        return laser;
    }

    public int rate() {
        return rate;
    }

    /** Requested power as a percentage of the full thermal output. */
    public int burnPercent() {
        return burnPercent;
    }

    /** Changing the throttle does not discard the remainder of an already paid pulse. */
    public boolean setBurnPercent(int percent) {
        if (kind != CORE || percent < 20 || percent > 100 || percent % 20 != 0) return false;
        burnPercent = percent;
        return true;
    }

    public boolean high() {
        return high;
    }

    public boolean export() {
        return export;
    }

    public int powerLimit() {
        return kind == TURBINE ? TURBINE_LIMIT : 65536;
    }

    public boolean canFill(int slot, int fluid) {
        if (grade(slot) != 0 && grade(slot) != fluid) return false;
        if (kind == CORE)
            return slot == 0 ? fluid == FUEL : slot == 1 && (fluid == WATER || fluid == DISTILLED);
        if (slot != 0) return false;
        return fluid == STEAM
                || fluid == SUPER
                || kind == EXCHANGER && (fluid == HOT || fluid == WARM);
    }

    public int fill(int slot, int fluid, int amount, boolean simulate) {
        if (slot == -1) slot = kind == CORE && fluid != FUEL ? 1 : 0;
        if (amount <= 0 || !canFill(slot, fluid)) return 0;
        int n = Math.min(capacity(slot) - volume[slot], amount);
        if (n > 0 && !simulate) {
            volume[slot] += n;
            type[slot] = fluid;
        }
        return n;
    }

    public int drain(int tank, int limit, boolean simulate) {
        if (limit <= 0 || amount(tank) == 0) return 0;
        int n = Math.min(volume[tank], limit);
        if (!simulate && (volume[tank] -= n) == 0) type[tank] = 0;
        return n;
    }

    /**
     * Shares an outlet over 24 exterior reactor faces or six machine faces. Each pass either
     * empties the outlet or eliminates at least one saturated face. Rotating the first face also
     * shares batches smaller than the number of receivers. Returns the cursor for the next tick.
     * The callback takes the face index and offer in mB and returns the amount actually accepted.
     */
    public int distribute(int first, IntBinaryOperator send) {
        int faces = kind == CORE ? 24 : 6;
        int open = (1 << faces) - 1;
        while (open != 0 && volume[2] > 0) {
            int count = Integer.bitCount(open);
            int share = (volume[2] + count - 1) / count;
            for (int bits = open; bits != 0 && volume[2] > 0; bits &= bits - 1) {
                int offset = Integer.numberOfTrailingZeros(bits);
                int offer = Math.min(volume[2], share);
                int moved = bound(send.applyAsInt((first + offset) % faces, offer), offer);
                if (moved < offer) open &= ~(1 << offset);
                drain(2, moved, false);
            }
        }
        return (first + 1) % faces;
    }

    /** Restores one known tank during persistence or transactional rollback. */
    public void restoreTank(int tank, int fluid, int count) {
        boolean valid =
                tank == 2
                        ? (kind == CORE
                                ? (fluid == STEAM || fluid == SUPER)
                                : fluid == DISTILLED
                                        || kind == EXCHANGER
                                                && (fluid == COOLANT || fluid == WATER))
                        : false;
        type[tank] = volume[tank] = 0;
        if (count > 0 && (valid || canFill(tank, fluid))) {
            volume[tank] = Math.min(count, capacity(tank));
            type[tank] = fluid;
        }
    }

    public int transfer(int amount, boolean out, boolean simulate) {
        if (kind != CORE || out != export || amount <= 0) return 0;
        int moved = Math.min(amount, out ? fe : CAPACITY - fe);
        if (!simulate) fe += out ? -moved : moved;
        return moved;
    }

    public int missing() {
        if (fe < START) return 1;
        if (volume[0] == 0) return 2;
        if (volume[1] == 0) return 3;
        if (capacity(2) - volume[2] < 100) return 4;
        return 0;
    }

    /** The laser pulse is paid once, even if the user cancels it. */
    public boolean ignite() {
        if (kind != CORE || phase != OFF || export || missing() != 0) return false;
        fe -= START;
        phase = CHARGING;
        laser = IGNITION;
        stalled = 0;
        return true;
    }

    public void stop() {
        phase = OFF;
        laser = stalled = prepaid = rate = remainder = 0;
        export = false;
    }

    public boolean toggleMode() {
        if (kind != CORE || phase != OFF || volume[2] != 0) return false;
        high = !high;
        return true;
    }

    public boolean toggleExport() {
        if (kind != CORE || phase != OFF) return false;
        export = !export;
        return true;
    }

    /** Persist only paid heat. The 110-HU recipe carries fractional batches between ticks. */
    public void tick() {
        rate = 0;
        if (phase == OFF) return;
        if (phase == CHARGING) {
            if (--laser <= 0) phase = RUNNING;
            return;
        }
        int cost = high ? 300 : 110;
        int available = Math.min(volume[1], (capacity(2) - volume[2]) / 100);
        int budget = (HEAT / 100) * burnPercent + remainder;
        int count = Math.min(available, budget / cost);
        if (volume[0] == 0) count = Math.min(count, prepaid / cost);
        if (count == 0) {
            phase = WAITING;
            if (++stalled >= 200) stop();
            return;
        }
        phase = RUNNING;
        stalled = 0;
        int bill = count * cost;
        if (bill > prepaid) {
            drain(0, 1, false);
            prepaid += PULSE;
        }
        prepaid -= bill;
        remainder = budget % cost;
        drain(1, count, false);
        type[2] = high ? SUPER : STEAM;
        rate = count * 100;
        volume[2] += rate;
    }

    /** Draw from a shared mechanical or thermal budget. A partial last batch is banked. */
    public int pull(long tick, int requested) {
        if (requested <= 0 || kind != EXCHANGER && kind != TURBINE) return 0;
        if (tick != lastPull) {
            previous = lastPull == tick - 1 ? delivered : 0;
            lastPull = tick;
            delivered = 0;
        }
        int demand = Math.min(requested, powerLimit() - delivered);
        if (demand <= 0) return 0;
        int fluid = type[0];
        int input = fluid == HOT ? 1 : fluid == WARM ? 4 : 100;
        int result = fluid == HOT ? COOLANT : fluid == WARM ? WATER : DISTILLED;
        int output = fluid == WARM ? 4 : 1;
        // The integrated low-pressure stage uses the same 90% exhaust as the ordinary turbine.
        int perBatch =
                kind == TURBINE
                        ? (fluid == SUPER ? 580 : 200)
                        : fluid == HOT ? 10 : fluid == WARM ? 1 : fluid == SUPER ? 280 : 100;
        if (prepaid < demand && (type[2] == 0 || type[2] == result)) {
            int batches = Math.min(volume[0] / input, (capacity(2) - volume[2]) / output);
            batches = Math.min(batches, (demand - prepaid + perBatch - 1) / perBatch);
            if (batches > 0) {
                drain(0, input * batches, false);
                type[2] = result;
                volume[2] += output * batches;
                prepaid += batches * perBatch;
            }
        }
        int n = Math.min(demand, prepaid);
        prepaid -= n;
        delivered += n;
        return n;
    }

    public int recent(long tick) {
        return lastPull == tick
                ? Math.max(previous, delivered)
                : lastPull == tick - 1 ? delivered : 0;
    }

    public void save(ObjIntConsumer<String> out) {
        for (int i = 0; i < 3; i++) {
            out.accept("fluid" + i, type[i]);
            out.accept("mb" + i, volume[i]);
        }
        out.accept("fe", fe);
        out.accept("stage", phase);
        out.accept("pulse", laser);
        out.accept("stall", stalled);
        out.accept("credit", prepaid);
        out.accept("residue", remainder);
        out.accept("burnPercent", burnPercent);
        out.accept("normal", high ? 0 : 1);
        out.accept("returnFe", export ? 1 : 0);
    }

    private static int bound(int n, int max) {
        return Math.max(0, Math.min(n, max));
    }

    public void load(ToIntFunction<String> in) {
        for (int i = 0; i < 3; i++)
            restoreTank(i, in.applyAsInt("fluid" + i), in.applyAsInt("mb" + i));
        prepaid = bound(in.applyAsInt("credit"), kind == CORE ? PULSE : 579);
        if (kind != CORE) return;
        if (!setBurnPercent(in.applyAsInt("burnPercent"))) burnPercent = 100;
        high = type[2] == 0 ? in.applyAsInt("normal") == 0 : type[2] == SUPER;
        fe = bound(in.applyAsInt("fe"), CAPACITY);
        phase = bound(in.applyAsInt("stage"), WAITING);
        laser = bound(in.applyAsInt("pulse"), IGNITION);
        stalled = bound(in.applyAsInt("stall"), 199);
        remainder = bound(in.applyAsInt("residue"), high ? 299 : 109);
        export = phase == OFF && in.applyAsInt("returnFe") != 0;
    }
}
