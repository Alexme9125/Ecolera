package com.ecolera.ecera.common.kinetic;

/** Whole-FE balance shared by integral and standalone shaft generators. */
public final class KineticDynamo {
    private final int capacity;
    private final int rate;
    private int previousOutput;
    private int generated;
    private long generatedAt = Long.MIN_VALUE;
    private long extractedAt = Long.MIN_VALUE;
    private int extracted;
    private int stored;

    /** Creates an empty generator for a model with an integral dynamo. */
    public KineticDynamo(KineticMachineTier tier) {
        if (!tier.integrated()) {
            throw new IllegalArgumentException("Mechanical models require an external dynamo");
        }
        capacity = tier.capacityFe();
        rate = tier.ratedFe();
    }

    /** Creates an empty standalone generator. */
    public KineticDynamo(DynamoTier tier) {
        capacity = tier.capacity;
        rate = tier.rate;
    }

    /** Maximum useful KU request before contacting any neighboring shaft. */
    public int demand(long tick) {
        return sampled(tick) ? 0 : Math.min(rate, capacity - stored);
    }

    /** Converts one shaft sample per tick at 1 KU per FE, discarding excess power. */
    public int generate(long tick, int ku) {
        if (generatedAt == tick) return 0;
        generatedAt = tick;
        generated = Math.min(capacity - stored, Math.min(rate, Math.max(0, ku)));
        stored += generated;
        return generated;
    }

    /** Actual FE credited on the latest tick, including a partially filled final batch. */
    public int generation(long tick) {
        return generatedAt == tick || generatedAt == tick - 1 ? generated : 0;
    }

    /** True after the turbine was sampled during this tick, even if it has stopped. */
    public boolean sampled(long tick) {
        return generatedAt == tick;
    }

    /** FE available to all cables combined, including draws before the block entity ticks. */
    public int offer(long tick) {
        return Math.min(stored, rate - (extractedAt == tick ? extracted : 0));
    }

    /** Debits only whole FE and never resets the allowance when generation occurs mid-tick. */
    public int draw(long tick, double request) {
        if (!(request >= 1) || !Double.isFinite(request)) return 0;
        int amount = Math.min(offer(tick), (int) request);
        if (amount > 0) {
            if (extractedAt != tick) {
                previousOutput = extractedAt == tick - 1 ? extracted : 0;
                extracted = 0;
            }
            extracted += amount;
            extractedAt = tick;
            stored -= amount;
        }
        return amount;
    }

    /** Actual FE delivered last tick, including extraction before this tick's generation. */
    public int lastOutput(long tick) {
        if (extractedAt == tick) return previousOutput;
        return extractedAt == tick - 1 ? extracted : 0;
    }

    /** Returns the saved FE balance. */
    public int stored() {
        return stored;
    }

    /** Reads a saved balance without accepting negative or over-capacity values. */
    public void restore(long fe) {
        stored = (int) Math.max(0, Math.min(capacity, fe));
    }
}
