package com.ecolera.ecera.common.giant;

import com.ecolera.ecera.common.config.EceraConfigDefaults;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.IntUnaryOperator;

/**
 * Pure-Java 9-lane x 3-operation parallel execution engine for 3x3x3 Giant Machines.
 *
 * <p>Core invariants:
 * <ul>
 *     <li>Maintains 9 independent lanes ({@code 0..8}), each tracking its own {@code progress} and locked {@code batchSize} ({@code 0..3}).</li>
 *     <li>Partial batches of 1 or 2 operations run normally whenever fewer than 3 inputs or output/water slots are available.</li>
 *     <li>Energy consumed per tick equals {@code sum(activeLaneBatch) * upgradedFePerTick}.</li>
 *     <li>The input allowance is shared across all exposed faces. Only advancing lanes spend FE.</li>
 *     <li>Water-consuming machines (Ore Washer) reserve uncommitted water on lane start and deduct exact
 *         {@code batchSize * waterPerOperationMb} on completion with zero water loss on cancellation.</li>
 * </ul>
 */
public final class GiantMachineEngine {

    /** Number of independent parallel input lanes (3x3 grid). */
    public static final int LANE_COUNT = EceraConfigDefaults.GIANT_LANE_COUNT;

    /** Maximum concurrent operations per lane batch. */
    public static final int MAX_BATCH_PER_LANE = EceraConfigDefaults.GIANT_MAX_BATCH_PER_LANE;

    /**
     * Platform-neutral callback bridging the 9 input/output slot lanes to the engine.
     */
    public interface LaneHandler {

        /**
         * Returns how many operations in {@code [0, maxBatch]} lane {@code lane} can currently run,
         * bounded by input item count / recipe requirement and output slot space.
         *
         * @param lane     lane index ({@code 0..8})
         * @param maxBatch upper bound ({@code 1..maxBatchPerLane})
         * @return runnable operations count ({@code 0..maxBatch})
         */
        int availableBatch(int lane, int maxBatch);

        /** Current input and resolved outputs. A different key starts a new job on this lane. */
        default String recipeKey(int lane) {
            return "";
        }

        /**
         * Returns how many operations in {@code [0, maxBatch]} lane {@code lane} still have valid
         * inputs for, ignoring transient output slot fullness so an in-progress lane pauses instead
         * of resetting progress and wasting FE when the output grid fills up.
         *
         * @param lane     lane index ({@code 0..8})
         * @param maxBatch upper bound ({@code 1..maxBatchPerLane})
         * @return input-supported operations count ({@code 0..maxBatch})
         */
        default int availableInputBatch(int lane, int maxBatch) {
            return availableBatch(lane, maxBatch);
        }

        /**
         * Executes completion for {@code completedOps} operations on {@code lane},
         * consuming inputs and inserting outputs.
         *
         * @param lane         lane index ({@code 0..8})
         * @param completedOps number of completed operations ({@code 1..maxBatchPerLane})
         */
        void completeOperations(int lane, int completedOps);
    }

    /**
     * Summary of a single Giant Machine tick.
     *
     * @param activeLanes      number of lanes that advanced this tick ({@code 0..9})
     * @param activeTotalBatch sum of batch sizes across advancing lanes ({@code 0..27})
     * @param completedOps     total operations completed across all lanes this tick
     * @param feConsumed       exact FE deducted this tick
     * @param waterConsumedMb  exact water in mB deducted this tick
     */
    public record TickSummary(
            int activeLanes,
            int activeTotalBatch,
            int completedOps,
            long feConsumed,
            int waterConsumedMb
    ) {
        /** Returns {@code true} if at least one lane advanced or completed on this tick. */
        public boolean isActive() {
            return activeLanes > 0 || completedOps > 0;
        }
    }

    private final GiantMachineSpec spec;
    private final int[] progress = new int[LANE_COUNT];
    private final int[] batchSize = new int[LANE_COUNT];
    private final String[] recipeKeys = new String[LANE_COUNT];
    private final boolean[] laneActive = new boolean[LANE_COUNT];
    private final GiantPortPermissions portPermissions = new GiantPortPermissions();

    private GiantUpgradeProfile upgrades = GiantUpgradeProfile.NONE;
    private int baseTier;
    private int maxBatchPerLane = MAX_BATCH_PER_LANE;
    private int waterTankCapacityMb;
    private int outputFluidTankCapacityMb;
    private long storedFe;
    private int waterMb;
    private String inputFluidId = "";
    private int outputFluidMb;
    private long lastTickFeConsumed;
    private int lastActiveTotalBatch;
    private int lastTickOutputFluidMb;
    private boolean active;
    private boolean autoSpreadInputs;

    /**
     * Creates a Giant Machine engine for a built-in {@link GiantMachineKind}.
     *
     * @param kind built-in giant machine kind
     */
    public GiantMachineEngine(GiantMachineKind kind) {
        this(Objects.requireNonNull(kind, "kind").spec());
    }

    /**
     * Creates a Giant Machine engine for any {@link GiantMachineSpec} (built-in or addon).
     *
     * @param spec machine specification
     */
    public GiantMachineEngine(GiantMachineSpec spec) {
        this.spec = Objects.requireNonNull(spec, "spec");
        this.baseTier = spec.baseTier();
        this.waterTankCapacityMb =
                spec.usesInputFluid() ? spec.inputFluid().tankCapacityMb() : spec.waterTankCapacityMb();
        this.outputFluidTankCapacityMb =
                spec.usesOutputFluid() ? spec.outputFluid().tankCapacityMb() : 0;
    }

    /** Returns the configured maximum batch size per lane ({@code 1..64}). */
    public int maxBatchPerLane() {
        return maxBatchPerLane;
    }

    /** Sets the configured maximum batch size per lane (clamped to {@code [1, 64]}). */
    public void setMaxBatchPerLane(int maxBatchPerLane) {
        this.maxBatchPerLane = Math.max(1, Math.min(64, maxBatchPerLane));
    }

    /** Configures the legacy display index (clamped to {@code [1, 14]}). */
    public void setBaseTier(int baseTier) {
        this.baseTier = Math.max(1, Math.min(14, baseTier));
    }

    /** Configures the input fluid tank capacity in mB (effective only for input-fluid-using specs). */
    public void setWaterTankCapacityMb(int capacityMb) {
        setInputFluidTankCapacityMb(capacityMb);
    }

    /** Configures the generalized input fluid tank capacity in mB. */
    public void setInputFluidTankCapacityMb(int capacityMb) {
        if (!spec.usesInputFluid()) {
            this.waterTankCapacityMb = 0;
            this.waterMb = 0;
            return;
        }
        this.waterTankCapacityMb = Math.max(spec.inputFluid().perOperationMb(), capacityMb);
        this.waterMb = Math.min(this.waterMb, this.waterTankCapacityMb);
    }

    /**
     * Advances all 9 lanes by one tick.
     *
     * @param handler callback providing per-lane batch availability and completion handling
     * @return {@link TickSummary} of work performed this tick
     */
    public TickSummary tick(LaneHandler handler) {
        Objects.requireNonNull(handler, "handler");

        if (!hasResolvedFluids()) {
            java.util.Arrays.fill(laneActive, false);
            active = false;
            lastTickFeConsumed = 0;
            lastActiveTotalBatch = 0;
            lastTickOutputFluidMb = 0;
            return new TickSummary(0, 0, 0, 0, 0);
        }
        int opTicks = operationTicks();
        long fePerOp = upgradedFePerTick();
        boolean usesInputFluid = spec.usesInputFluid();
        int inputFluidPerOp = usesInputFluid ? spec.inputFluid().perOperationMb() : 0;
        boolean usesOutputFluid = spec.usesOutputFluid();
        int outputFluidPerOp = usesOutputFluid ? spec.outputFluid().perOperationMb() : 0;

        // Pass 1: validate already-running lanes against input availability and compute already-committed fluid.
        // Transient output fullness pauses the lane instead of resetting progress and wasting FE.
        int committedWater = 0;
        for (int i = 0; i < LANE_COUNT; i++) {
            laneActive[i] = false;
            if (batchSize[i] > 0) {
                int inputAvail = clampBatch(handler.availableInputBatch(i, batchSize[i]), batchSize[i]);
                String current = handler.recipeKey(i);
                boolean replaced = recipeKeys[i] != null && !recipeKeys[i].equals(current);
                recipeKeys[i] = current;
                if (inputAvail == 0 || replaced) {
                    batchSize[i] = 0;
                    progress[i] = 0;
                } else {
                    if (inputAvail < batchSize[i]) {
                        batchSize[i] = inputAvail;
                    }
                    if (usesInputFluid) {
                        committedWater += batchSize[i] * inputFluidPerOp;
                    }
                }
            }
        }

        // Pass 2: start idle lanes that have inputs, output space, and uncommitted input fluid.
        for (int i = 0; i < LANE_COUNT; i++) {
            if (batchSize[i] == 0) {
                int avail = clampBatch(handler.availableBatch(i, maxBatchPerLane), maxBatchPerLane);
                if (avail <= 0) {
                    continue;
                }
                int startBatch = avail;
                if (usesInputFluid) {
                    int freeFluid = Math.max(0, waterMb - committedWater);
                    int fluidCap = freeFluid / inputFluidPerOp;
                    startBatch = Math.min(startBatch, fluidCap);
                }
                if (usesOutputFluid) {
                    int outRoom = Math.max(0, outputFluidTankCapacityMb - outputFluidMb);
                    int outCap = outRoom / outputFluidPerOp;
                    startBatch = Math.min(startBatch, outCap);
                }
                if (startBatch > 0) {
                    batchSize[i] = startBatch;
                    recipeKeys[i] = handler.recipeKey(i);
                    progress[i] = 0;
                    if (usesInputFluid) {
                        committedWater += startBatch * inputFluidPerOp;
                    }
                }
            }
        }

        // Pass 3: advance lanes that have output space and can afford their FE cost
        // (or finalize already-finished lanes waiting on output space or fluids).
        int activeLanesCount = 0;
        int activeBatchSum = 0;
        int completedOpsTotal = 0;
        long feSpent = 0;
        int waterSpent = 0;
        int outputFluidProduced = 0;

        for (int i = 0; i < LANE_COUNT; i++) {
            int batch = batchSize[i];
            if (batch <= 0) {
                continue;
            }

            if (progress[i] < opTicks) {
                if (clampBatch(handler.availableBatch(i, batch), batch) < batch) {
                    // Output full while inputs still exist: pause and preserve progress/FE.
                    continue;
                }
                if (usesOutputFluid && outputFluidMb + outputFluidPerOp > outputFluidTankCapacityMb) {
                    continue;
                }
                if (fePerOp == Long.MAX_VALUE || fePerOp > Long.MAX_VALUE / batch) continue;
                long laneCost = batch * fePerOp;
                if (storedFe < laneCost) {
                    continue;
                }
                storedFe -= laneCost;
                feSpent += laneCost;
                progress[i]++;
                laneActive[i] = true;
                activeLanesCount++;
                activeBatchSum += batch;
            }

            if (progress[i] >= opTicks) {
                int fluidNeeded = usesInputFluid ? batch * inputFluidPerOp : 0;
                if (!usesInputFluid || waterMb >= fluidNeeded) {
                    // Re-verify output/input availability right before completion to guarantee zero loss.
                    int finalOps = clampBatch(handler.availableBatch(i, batch), batch);
                    if (usesOutputFluid && finalOps > 0) {
                        int outRoom = Math.max(0, outputFluidTankCapacityMb - outputFluidMb);
                        finalOps = Math.min(finalOps, outRoom / outputFluidPerOp);
                    }
                    if (finalOps == batch) {
                        int actualFluid = usesInputFluid ? finalOps * inputFluidPerOp : 0;
                        if (!usesInputFluid || waterMb >= actualFluid) {
                            waterMb -= actualFluid;
                            waterSpent += actualFluid;
                            if (usesOutputFluid) {
                                int produced = finalOps * outputFluidPerOp;
                                outputFluidMb = Math.min(outputFluidTankCapacityMb, outputFluidMb + produced);
                                outputFluidProduced += produced;
                            }
                            handler.completeOperations(i, finalOps);
                            completedOpsTotal += finalOps;
                            progress[i] = 0;
                            batchSize[i] = 0;
                        }
                    } else if (clampBatch(handler.availableInputBatch(i, batch), batch) <= 0) {
                        progress[i] = 0;
                        batchSize[i] = 0;
                    }
                    // Otherwise inputs remain intact and only output space is full: hold at progress == opTicks.
                }
            }
        }

        this.lastTickFeConsumed = feSpent;
        this.lastActiveTotalBatch = activeBatchSum;
        this.lastTickOutputFluidMb = outputFluidProduced;
        this.active = activeLanesCount > 0 || completedOpsTotal > 0;
        return new TickSummary(activeLanesCount, activeBatchSum, completedOpsTotal, feSpent, waterSpent);
    }

    /**
     * Rolls an independent recycler scrap chance ({@code 1 / scrapChanceDenominator}) for one operation.
     *
     * @param randomNextIntBound function equivalent to {@code Random#nextInt(int bound)}
     * @return {@code true} if this operation produces a Scrap item
     */
    public boolean rollRecyclerScrap(IntUnaryOperator randomNextIntBound) {
        Objects.requireNonNull(randomNextIntBound, "randomNextIntBound");
        if (!spec.isRecycler()) {
            return false;
        }
        return randomNextIntBound.applyAsInt(spec.scrapChanceDenominator()) == 0;
    }

    // --- Energy API ---

    /** Returns the legacy display index ({@code baseTier + transformerUpgrades}, capped at 14). */
    public int inputTier() {
        return upgrades.effectiveTier(baseTier);
    }

    /** Returns the shared FE input allowance for a single tick. */
    public long inputLimit() {
        return upgrades.inputRate((long) LANE_COUNT * maxBatchPerLane * spec.baseFePerTick());
    }

    /** Returns total FE storage capacity including Energy Storage Upgrades. */
    public long energyCapacity() {
        long batch = (long) LANE_COUNT * maxBatchPerLane;
        long nominal = Math.multiplyExact(batch, spec.singleOperationReserveFe());
        long reserve = Math.addExact(Math.max(nominal, EceraConfigDefaults.GIANT_MIN_BASE_STORAGE),
                Math.multiplyExact((long) upgrades.storageUpgrades(), EceraConfigDefaults.GIANT_STORAGE_UPGRADE_BONUS));
        long power = upgradedFePerTick();
        long oneBatch = power > Long.MAX_VALUE / maxBatchPerLane ? 0 : maxBatchPerLane * power;
        return Math.max(storedFe, Math.max(reserve, oneBatch));
    }

    /** Returns current stored FE in {@code [0, energyCapacity()]}. */
    public long storedFe() {
        return storedFe;
    }

    /** Restores FE without losing surplus when an upgrade was removed before the save. */
    public void setStoredFe(long fe) {
        storedFe = Math.max(0, fe);
    }

    /** Returns storage space available for external energy. */
    public long demandedFe() {
        return energyCapacity() - storedFe;
    }

    /** Inserts whole FE and reports the amount accepted. */
    public long injectFe(long amount) {
        return receive(amount, false);
    }

    /** Simulates or commits an input without mutating an inactive preview. */
    public long receive(long amount, boolean simulate) {
        long accepted = Math.min(Math.max(0, amount), demandedFe());
        if (!simulate) storedFe += accepted;
        return accepted;
    }

    /** Returns a 16-bit menu word for the stored amount, capacity, active power or input limit. */
    public int energyWord(int word) {
        long value = switch (word >>> 2) {
            case 0 -> storedFe;
            case 1 -> energyCapacity();
            case 2 -> lastTickFeConsumed;
            case 3 -> inputLimit();
            default -> throw new IndexOutOfBoundsException(word);
        };
        return (int) (value >>> ((word & 3) * 16)) & 0xffff;
    }

    /** Reads an FE field without sign extension from short menu slots. */
    public static long readEnergy(IntUnaryOperator data, int first) {
        long result = 0;
        for (int i = 0; i < 4; i++) result |= (data.applyAsInt(first + i) & 0xffffL) << (16 * i);
        return result;
    }

    // --- Fluid Tank API (Ore Washer water & generalized addon input/output fluids) ---

    /** Returns the input fluid tank capacity in mB ({@code 0} if machine does not consume a fluid). */
    public int waterTankCapacityMb() {
        return waterTankCapacityMb;
    }

    /** Alias for {@link #waterTankCapacityMb()} for generalized input-fluid giant machines. */
    public int inputFluidTankCapacityMb() {
        return waterTankCapacityMb;
    }

    /** Returns the current stored input fluid in mB. */
    public int waterMb() {
        return waterMb;
    }

    /** Alias for {@link #waterMb()} for generalized input-fluid giant machines. */
    public int inputFluidMb() {
        return waterMb;
    }

    /** Identity of the actual liquid in the tank. A tag is only an input filter. */
    public String inputFluidId() {
        return waterMb > 0 ? inputFluidId : "";
    }

    /** Refuse to convert old, ambiguous tank contents or to create an untyped output. */
    public boolean hasResolvedFluids() {
        return (waterMb == 0 || !inputFluidId.isBlank())
                && (!spec.usesOutputFluid() || !spec.outputFluid().fluidId().isBlank());
    }

    /** Reject mixing different concrete fluids, even if they share a tag. */
    public boolean acceptsInputIdentity(String id) {
        return spec.usesInputFluid() && hasResolvedFluids()
                && id != null && !id.isBlank() && (waterMb == 0 || inputFluidId.equals(id));
    }

    /**
     * Restores a tank, including from a legacy save that only had the volume. A missing ID
     * can be inferred for a concrete spec. Retain unresolved tag-only tanks without conversion.
     */
    public void restoreInputFluid(String id, int mb) {
        waterMb = Math.max(0, Math.min(waterTankCapacityMb, mb));
        inputFluidId = waterMb == 0 ? "" : id == null ? spec.inputFluid().fluidId() : id;
    }

    /** Sets stored input fluid in mB, clamped to {@code [0, inputFluidTankCapacityMb()]}. */
    public void setWaterMb(int mb) {
        restoreInputFluid(waterMb == 0 ? null : inputFluidId, mb);
    }

    /** Alias for {@link #setWaterMb(int)}. */
    public void setInputFluidMb(int mb) {
        setWaterMb(mb);
    }

    /**
     * Fills the internal input fluid tank (water or custom addon input fluid).
     *
     * @param amountMb amount of fluid to insert in mB
     * @param simulate if {@code true}, calculates accepted amount without mutating state
     * @return accepted mB ({@code 0} for machines without an input fluid tank)
     */
    public int fillWater(int amountMb, boolean simulate) {
        return fillInputFluid(amountMb, simulate);
    }

    /** Legacy volume-only insertion is defined only for a concrete fluid specification. */
    public int fillInputFluid(int amountMb, boolean simulate) {
        return fillInputFluid(spec.inputFluid().fluidId(), amountMb, simulate);
    }

    /** Fills the tank after the platform has checked the spec's tag and component requirements. */
    public int fillInputFluid(String id, int amountMb, boolean simulate) {
        if (amountMb <= 0 || !acceptsInputIdentity(id)) return 0;
        int accepted = Math.min(waterTankCapacityMb - waterMb, amountMb);
        if (!simulate && accepted > 0) {
            inputFluidId = id;
            waterMb += accepted;
        }
        return accepted;
    }

    /**
     * Drains the internal input fluid tank.
     *
     * @param maxDrainMb maximum mB to drain
     * @param simulate   if {@code true}, calculates drained amount without mutating state
     * @return drained mB
     */
    public int drainWater(int maxDrainMb, boolean simulate) {
        return drainInputFluid(maxDrainMb, simulate);
    }

    /** Drains the generalized input fluid tank and returns drained mB. */
    public int drainInputFluid(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || waterMb <= 0 || inputFluidId.isBlank()) {
            return 0;
        }
        int drained = Math.min(waterMb, maxDrainMb);
        if (!simulate) {
            waterMb -= drained;
        }
        return drained;
    }

    /** Returns the output fluid tank capacity in mB ({@code 0} if machine produces no output fluid). */
    public int outputFluidTankCapacityMb() {
        return outputFluidTankCapacityMb;
    }

    /** Returns the current stored output fluid in mB. */
    public int outputFluidMb() {
        return outputFluidMb;
    }

    /** Sets stored output fluid in mB clamped to {@code [0, outputFluidTankCapacityMb()]}. */
    public void setOutputFluidMb(int mb) {
        this.outputFluidMb = Math.max(0, Math.min(outputFluidTankCapacityMb, mb));
    }

    /** Drains produced output fluid from the output tank and returns drained mB. */
    public int drainOutputFluid(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || outputFluidMb <= 0 || spec.outputFluid().fluidId().isBlank()) {
            return 0;
        }
        int drained = Math.min(outputFluidMb, maxDrainMb);
        if (!simulate) {
            outputFluidMb -= drained;
        }
        return drained;
    }

    /** Returns output fluid produced on the most recent tick in mB. */
    public int lastTickOutputFluidMb() {
        return lastTickOutputFluidMb;
    }

    // --- Upgrades & Derived Parameters ---

    /** Returns the active {@link GiantUpgradeProfile}. */
    public GiantUpgradeProfile upgrades() {
        return upgrades;
    }

    /**
     * Rescales progress by elapsed time and the work already paid for when changing speed.
     *
     * @param upgrades new upgrade profile
     */
    public void setUpgrades(GiantUpgradeProfile upgrades) {
        Objects.requireNonNull(upgrades, "upgrades");
        if (this.upgrades.overclockers() != upgrades.overclockers()) {
            int oldDuration = operationTicks();
            int duration = upgrades.operationTicks(spec.baseOperationTicks());
            long oldCost = upgradedFePerTick();
            long cost = upgrades.fePerTickPerOp(spec.baseFePerTick());
            for (int lane = 0; lane < LANE_COUNT; lane++) {
                if (progress[lane] == 0) continue;
                long byTime = (long) progress[lane] * duration / oldDuration;
                var paid = java.math.BigInteger.valueOf(oldCost)
                        .multiply(java.math.BigInteger.valueOf(progress[lane]));
                var byEnergy = paid.divide(java.math.BigInteger.valueOf(Math.max(1, cost)));
                progress[lane] = byEnergy.min(java.math.BigInteger.valueOf(byTime)).intValueExact();
            }
        }
        this.upgrades = upgrades;
    }

    /** Returns upgraded operation duration in ticks per lane cycle. */
    public int operationTicks() {
        return upgrades.operationTicks(spec.baseOperationTicks());
    }

    /** Returns upgraded FE/t per single active operation. */
    public long upgradedFePerTick() {
        return upgrades.fePerTickPerOp(spec.baseFePerTick());
    }

    // --- Lane & Telemetry Accessors ---

    /** Returns the machine specification. */
    public GiantMachineSpec spec() {
        return spec;
    }

    /** Returns the mutable 8-corner {@link GiantPortPermissions} table. */
    public GiantPortPermissions portPermissions() {
        return portPermissions;
    }

    /** Returns current tick progress of {@code lane} ({@code 0..operationTicks()}). */
    public int laneProgress(int lane) {
        checkLaneIndex(lane);
        return progress[lane];
    }

    /** Returns current locked batch size of {@code lane} ({@code 0..3}). */
    public int laneBatchSize(int lane) {
        checkLaneIndex(lane);
        return batchSize[lane];
    }

    /** Returns {@code true} if {@code lane} actively advanced during the last tick. */
    public boolean isLaneActive(int lane) {
        checkLaneIndex(lane);
        return laneActive[lane];
    }

    /**
     * Scales a lane's progress to an integer GUI micro-progress bar length.
     *
     * @param lane      lane index ({@code 0..8})
     * @param barLength pixel length
     * @return scaled pixel count in {@code [0, barLength]}
     */
    public int scaledLaneProgress(int lane, int barLength) {
        checkLaneIndex(lane);
        if (barLength <= 0 || batchSize[lane] <= 0) {
            return 0;
        }
        int opTicks = operationTicks();
        return Math.min(barLength, (progress[lane] * barLength) / opTicks);
    }

    /** Returns total FE consumed across all advancing lanes during the last tick. */
    public long lastTickFeConsumed() {
        return lastTickFeConsumed;
    }

    /** Returns sum of batch sizes across all lanes that advanced during the last tick ({@code 0..27}). */
    public int lastActiveTotalBatch() {
        return lastActiveTotalBatch;
    }

    /** Returns {@code true} if any lane was active on the most recent tick. */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns {@code true} if automatic even distribution of placed/inserted items across the 9
     * input slots is currently enabled (defaults to {@code false}).
     */
    public boolean isAutoSpreadInputs() {
        return autoSpreadInputs;
    }

    /** Enables or disables automatic even distribution across the 9 input slots. */
    public void setAutoSpreadInputs(boolean enabled) {
        this.autoSpreadInputs = enabled;
    }

    /** Toggles automatic input distribution and returns the new state. */
    public boolean toggleAutoSpreadInputs() {
        this.autoSpreadInputs = !this.autoSpreadInputs;
        return this.autoSpreadInputs;
    }

    /**
     * Restores persisted lane progress and batch arrays from NBT/serialization.
     *
     * @param savedProgress  array of length 9
     * @param savedBatchSize array of length 9
     */
    public void restoreLanes(int[] savedProgress, int[] savedBatchSize) {
        Objects.requireNonNull(savedProgress, "savedProgress");
        Objects.requireNonNull(savedBatchSize, "savedBatchSize");
        if (savedProgress.length != LANE_COUNT || savedBatchSize.length != LANE_COUNT) {
            throw new IllegalArgumentException("Lane arrays must have length " + LANE_COUNT);
        }
        int opTicks = operationTicks();
        for (int i = 0; i < LANE_COUNT; i++) {
            int b = Math.max(0, Math.min(maxBatchPerLane, savedBatchSize[i]));
            recipeKeys[i] = null;
            batchSize[i] = b;
            progress[i] = b > 0 ? Math.max(0, Math.min(opTicks, savedProgress[i])) : 0;
            laneActive[i] = false;
        }
    }

    /** Returns the original recipe identity for an in-progress lane. */
    public String recipeKey(int lane) {
        return batchSize[lane] > 0 && recipeKeys[lane] != null ? recipeKeys[lane] : "";
    }

    /** Restores the saved recipe identity when present in a 4.x save. */
    public void restoreRecipeKey(int lane, String key) {
        recipeKeys[lane] = key == null || key.isEmpty() ? null : key;
    }

    /** Returns defensive copies of all 9 lane progress values. */
    public int[] copyLaneProgress() {
        return Arrays.copyOf(progress, LANE_COUNT);
    }

    /** Returns defensive copies of all 9 lane batch sizes. */
    public int[] copyLaneBatchSizes() {
        return Arrays.copyOf(batchSize, LANE_COUNT);
    }

    private static int clampBatch(int value, int upperBound) {
        return Math.max(0, Math.min(upperBound, value));
    }

    private static void checkLaneIndex(int lane) {
        if (lane < 0 || lane >= LANE_COUNT) {
            throw new IndexOutOfBoundsException("lane must be in 0..8, got " + lane);
        }
    }
}
