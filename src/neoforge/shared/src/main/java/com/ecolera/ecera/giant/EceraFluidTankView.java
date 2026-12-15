package com.ecolera.ecera.giant;

import net.minecraft.core.component.DataComponentPatch;

/**
 * Platform-neutral multi-tank view exposed by Ecolera giant and gas machines, bridged cleanly to
 * NeoForge 1.21.1 {@code IFluidHandler} and NeoForge 26.x transactional {@code ResourceHandler}.
 */
public interface EceraFluidTankView {

    int tankCount();

    /** Full namespaced fluid ID (e.g. {@code "minecraft:water"}), or {@code ""} when empty. */
    String fluidId(int tank);

    /** Stored patch for a tank, or the default drain target when the index is -1. */
    default DataComponentPatch components(int tank) {
        return DataComponentPatch.EMPTY;
    }

    int fluidAmount(int tank);

    int tankCapacity(int tank);

    boolean acceptsFluid(int tank, String fluidId);

    /** Existing ID-only handlers continue to reject component-bearing resources. */
    default boolean acceptsFluid(int tank, String fluidId, DataComponentPatch patch) {
        return patch.isEmpty() && acceptsFluid(tank, fluidId);
    }

    boolean allowsInput();

    boolean allowsOutput();

    /**
     * Inserts fluid into any matching input tank (or {@code tank >= 0} if specified).
     *
     * @param tank target tank index, or {@code -1} to match any eligible input tank
     * @param fluidId full namespaced fluid ID
     * @param amount mB to insert
     * @param simulate when {@code true}, performs no mutation
     * @return accepted mB
     */
    int fillFluid(int tank, String fluidId, int amount, boolean simulate);

    /** Typed insertion for tanks capable of retaining the full fluid identity. */
    default int fillFluid(int tank, String fluidId, DataComponentPatch patch, int amount, boolean simulate) {
        return patch.isEmpty() ? fillFluid(tank, fluidId, amount, simulate) : 0;
    }

    /**
     * Drains fluid from an eligible output tank (or {@code tank >= 0} if specified).
     *
     * @param tank target tank index, or {@code -1} to match any eligible output tank
     * @param fluidId required fluid ID, or {@code ""} to drain whatever fluid is present
     * @param maxDrain maximum mB to drain
     * @param simulate when {@code true}, performs no mutation
     * @return drained mB
     */
    int drainFluid(int tank, String fluidId, int maxDrain, boolean simulate);

    /** Fluid ID that would be drained by {@code drainFluid(-1, "", ...)} or {@code ""}. */
    default String defaultDrainFluidId() {
        for (int i = 0; i < tankCount(); i++) {
            if (fluidAmount(i) > 0 && !fluidId(i).isEmpty()) {
                return fluidId(i);
            }
        }
        return "";
    }

    /** Captures a rollback snapshot for NeoForge 26.x transactional transfers. */
    default Snapshot captureSnapshot() {
        int n = tankCount();
        String[] ids = new String[n];
        int[] amounts = new int[n];
        DataComponentPatch[] patches = new DataComponentPatch[n];
        for (int i = 0; i < n; i++) {
            ids[i] = fluidId(i);
            amounts[i] = fluidAmount(i);
            patches[i] = components(i);
        }
        return new Snapshot(ids, amounts, patches);
    }

    /** Restores a previously captured snapshot on transaction rollback. */
    void restoreSnapshot(Snapshot snapshot);

    /** Notifies the backing BlockEntity that its tank state changed. */
    void markChanged();

    record Snapshot(String[] fluidIds, int[] amounts, DataComponentPatch[] patches) {
        /** Preserve the legacy constructor for ID-only tank implementations. */
        public Snapshot(String[] fluidIds, int[] amounts) {
            this(fluidIds, amounts, new DataComponentPatch[0]);
        }

        /** Resolve a patch from a current or legacy snapshot. */
        public DataComponentPatch components(int tank) {
            return tank < patches.length ? patches[tank] : DataComponentPatch.EMPTY;
        }
    }
}
