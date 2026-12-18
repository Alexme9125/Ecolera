package com.ecolera.ecera.common.giant;

import com.ecolera.ecera.common.config.EceraConfigDefaults;

import java.util.Objects;

/**
 * Extensible immutable specification describing a 3x3x3 Giant Machine type.
 *
 * <p>Third-party addons or future Ecolera expansions can construct custom {@code GiantMachineSpec}
 * instances—including arbitrary input and/or output fluid specifications ({@link GiantFluidSpec})
 * beyond water—and register them in {@link GiantMachineRegistry} without modifying engine code.
 */
public final class GiantMachineSpec {

    private final String id;
    private final String unitBlockPath;
    private final String sourceMachineId;
    private final int baseOperationTicks;
    private final int baseFePerTick;
    private final int baseTier;
    private final int waterTankCapacityMb;
    private final int waterPerOperationMb;
    private final int scrapChanceDenominator;
    private final int fluidScrapThresholdMb;
    private final GiantFluidSpec inputFluid;
    private final GiantFluidSpec outputFluid;

    /**
     * Backward-compatible 9-argument constructor preserving exact compatibility with water-based
     * or dry Giant Machines.
     */
    public GiantMachineSpec(
            String id,
            String unitBlockPath,
            String sourceMachineId,
            int baseOperationTicks,
            int baseFePerTick,
            int baseTier,
            int waterTankCapacityMb,
            int waterPerOperationMb,
            int scrapChanceDenominator
    ) {
        this(
                id,
                unitBlockPath,
                sourceMachineId,
                baseOperationTicks,
                baseFePerTick,
                baseTier,
                waterTankCapacityMb,
                waterPerOperationMb,
                scrapChanceDenominator,
                0,
                (waterTankCapacityMb > 0 && waterPerOperationMb > 0)
                        ? GiantFluidSpec.water(waterTankCapacityMb, waterPerOperationMb)
                        : GiantFluidSpec.NONE,
                GiantFluidSpec.NONE
        );
    }

    /**
     * Generalized constructor supporting arbitrary input and/or output fluid specifications.
     */
    public GiantMachineSpec(
            String id,
            String unitBlockPath,
            String sourceMachineId,
            int baseOperationTicks,
            int baseFePerTick,
            int baseTier,
            int scrapChanceDenominator,
            GiantFluidSpec inputFluid,
            GiantFluidSpec outputFluid
    ) {
        this(
                id,
                unitBlockPath,
                sourceMachineId,
                baseOperationTicks,
                baseFePerTick,
                baseTier,
                scrapChanceDenominator,
                0,
                inputFluid,
                outputFluid
        );
    }

    /**
     * Full constructor supporting generalized input/output fluid specs and continuous fluid-recycling
     * machines that emit one Scrap per {@code fluidScrapThresholdMb} mB actually destroyed.
     */
    public GiantMachineSpec(
            String id,
            String unitBlockPath,
            String sourceMachineId,
            int baseOperationTicks,
            int baseFePerTick,
            int baseTier,
            int scrapChanceDenominator,
            int fluidScrapThresholdMb,
            GiantFluidSpec inputFluid,
            GiantFluidSpec outputFluid
    ) {
        this(
                id,
                unitBlockPath,
                sourceMachineId,
                baseOperationTicks,
                baseFePerTick,
                baseTier,
                (inputFluid != null && inputFluid.isPresent()) ? inputFluid.tankCapacityMb() : 0,
                (inputFluid != null && inputFluid.isPresent()) ? inputFluid.perOperationMb() : 0,
                scrapChanceDenominator,
                fluidScrapThresholdMb,
                inputFluid,
                outputFluid
        );
    }

    private GiantMachineSpec(
            String id,
            String unitBlockPath,
            String sourceMachineId,
            int baseOperationTicks,
            int baseFePerTick,
            int baseTier,
            int waterTankCapacityMb,
            int waterPerOperationMb,
            int scrapChanceDenominator,
            int fluidScrapThresholdMb,
            GiantFluidSpec inputFluid,
            GiantFluidSpec outputFluid
    ) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(unitBlockPath, "unitBlockPath");
        Objects.requireNonNull(sourceMachineId, "sourceMachineId");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (unitBlockPath.isBlank()) {
            throw new IllegalArgumentException("unitBlockPath must not be blank");
        }
        if (sourceMachineId.isBlank()) {
            throw new IllegalArgumentException("sourceMachineId must not be blank");
        }
        if (baseOperationTicks <= 0) {
            throw new IllegalArgumentException("baseOperationTicks must be > 0");
        }
        if (baseFePerTick <= 0) {
            throw new IllegalArgumentException("baseFePerTick must be > 0");
        }
        if (baseTier < 1) {
            throw new IllegalArgumentException("baseTier must be >= 1");
        }
        if (waterTankCapacityMb < 0) {
            throw new IllegalArgumentException("waterTankCapacityMb must be >= 0");
        }
        if (waterPerOperationMb < 0) {
            throw new IllegalArgumentException("waterPerOperationMb must be >= 0");
        }
        if (waterPerOperationMb > 0 && waterTankCapacityMb < waterPerOperationMb) {
            throw new IllegalArgumentException("waterTankCapacityMb must be >= waterPerOperationMb");
        }
        if (scrapChanceDenominator < 0) {
            throw new IllegalArgumentException("scrapChanceDenominator must be >= 0");
        }
        if (fluidScrapThresholdMb < 0) {
            throw new IllegalArgumentException("fluidScrapThresholdMb must be >= 0");
        }
        this.id = id;
        this.unitBlockPath = unitBlockPath;
        this.sourceMachineId = sourceMachineId;
        this.baseOperationTicks = baseOperationTicks;
        this.baseFePerTick = baseFePerTick;
        this.baseTier = baseTier;
        this.inputFluid = inputFluid == null ? GiantFluidSpec.NONE : inputFluid;
        this.outputFluid = outputFluid == null ? GiantFluidSpec.NONE : outputFluid;
        if (fluidScrapThresholdMb > 0 && !this.inputFluid.isPresent()) {
            throw new IllegalArgumentException("fluidScrapThresholdMb requires an input fluid spec");
        }
        this.waterTankCapacityMb = this.inputFluid.isPresent() ? this.inputFluid.tankCapacityMb() : waterTankCapacityMb;
        this.waterPerOperationMb = this.inputFluid.isPresent() ? this.inputFluid.perOperationMb() : waterPerOperationMb;
        this.scrapChanceDenominator = scrapChanceDenominator;
        this.fluidScrapThresholdMb = fluidScrapThresholdMb;
    }

    public String id() {
        return id;
    }

    public String unitBlockPath() {
        return unitBlockPath;
    }

    public String sourceMachineId() {
        return sourceMachineId;
    }

    public int baseOperationTicks() {
        return baseOperationTicks;
    }

    /** Shared base input limit in FE per tick for all exposed faces of the structure. */
    public long baseInputLimit(int maxBatchPerLane) {
        return Math.max(4096L, Math.multiplyExact(64L * EceraConfigDefaults.GIANT_LANE_COUNT * maxBatchPerLane, baseFePerTick));
    }

    public int baseFePerTick() {
        return baseFePerTick;
    }

    public int baseTier() {
        return baseTier;
    }

    /** Returns the input fluid tank capacity in mB ({@code 0} if machine does not consume a fluid). */
    public int waterTankCapacityMb() {
        return waterTankCapacityMb;
    }

    /** Returns the input fluid consumed per operation in mB ({@code 0} if unused). */
    public int waterPerOperationMb() {
        return waterPerOperationMb;
    }

    public int scrapChanceDenominator() {
        return scrapChanceDenominator;
    }

    /**
     * Returns the cumulative fluid volume (in mB) required to emit one Scrap for a
     * continuous fluid-recycling giant machine, or {@code 0} for standard item-lane machines.
     */
    public int fluidScrapThresholdMb() {
        return fluidScrapThresholdMb;
    }

    /** Returns {@code true} if this giant machine continuously destroys fluid into Scrap. */
    public boolean isFluidRecycler() {
        return fluidScrapThresholdMb > 0;
    }

    /** Returns the generalized input fluid specification ({@link GiantFluidSpec#NONE} if unused). */
    public GiantFluidSpec inputFluid() {
        return inputFluid;
    }

    /** Returns the generalized output fluid specification ({@link GiantFluidSpec#NONE} if unused). */
    public GiantFluidSpec outputFluid() {
        return outputFluid;
    }

    /** Returns {@code true} if this giant machine consumes any input fluid per operation. */
    public boolean usesInputFluid() {
        return inputFluid.isPresent();
    }

    /** Returns {@code true} if this giant machine produces an output fluid per operation. */
    public boolean usesOutputFluid() {
        return outputFluid.isPresent();
    }

    /**
     * Returns {@code true} if this giant machine consumes an input fluid (historically water).
     * For non-water custom fluid giant machines, use {@link #usesInputFluid()} and
     * {@link #inputFluid()} to inspect the exact fluid ID/tag.
     */
    public boolean usesWater() {
        return inputFluid.isPresent() && inputFluid.isWater();
    }

    /** Returns {@code true} if this giant machine produces probabilistic recycler scrap. */
    public boolean isRecycler() {
        return scrapChanceDenominator > 0;
    }

    /** Returns a copy of this spec with overridden input and/or output fluid specs. */
    public GiantMachineSpec withFluids(GiantFluidSpec newInputFluid, GiantFluidSpec newOutputFluid) {
        return new GiantMachineSpec(
                id,
                unitBlockPath,
                sourceMachineId,
                baseOperationTicks,
                baseFePerTick,
                baseTier,
                scrapChanceDenominator,
                fluidScrapThresholdMb,
                newInputFluid,
                newOutputFluid);
    }

    /**
     * Returns a copy of this spec applying built-in global config overrides for {@code baseTier}
     * and (for water-using machines only) {@code waterTankCapacityMb}.
     */
    public GiantMachineSpec withBuiltInConfigOverrides(int configuredBaseTier, int configuredWaterCapacity) {
        return withBuiltInConfigOverrides(configuredBaseTier, configuredWaterCapacity, waterTankCapacityMb);
    }

    /**
     * Returns a copy of this spec applying built-in global config overrides for {@code baseTier},
     * water tank capacity (Ore Washer), and fluid recycler tank capacity (Giant Fluid Recycler).
     */
    public GiantMachineSpec withBuiltInConfigOverrides(
            int configuredBaseTier,
            int configuredWaterCapacity,
            int configuredFluidRecyclerCapacity
    ) {
        GiantFluidSpec effectiveIn;
        if (inputFluid.isWater()) {
            effectiveIn = inputFluid.withTankCapacityMb(configuredWaterCapacity);
        } else if (isFluidRecycler() && inputFluid.isPresent()) {
            effectiveIn = inputFluid.withTankCapacityMb(configuredFluidRecyclerCapacity);
        } else {
            effectiveIn = inputFluid;
        }
        return new GiantMachineSpec(
                id,
                unitBlockPath,
                sourceMachineId,
                baseOperationTicks,
                baseFePerTick,
                Math.max(1, configuredBaseTier),
                scrapChanceDenominator,
                fluidScrapThresholdMb,
                effectiveIn,
                outputFluid);
    }

    /** Returns total FE required for a single un-upgraded operation ({@code baseOperationTicks * baseFePerTick}). */
    public int singleOperationReserveFe() {
        return Math.multiplyExact(baseOperationTicks, baseFePerTick);
    }

    /**
     * Returns base internal FE storage capacity before Energy Storage Upgrades:
     * {@code max(128_000, 27 * singleOperationReserveFe())}.
     */
    public int baseEnergyCapacity() {
        long fullParallelReserve = (long) EceraConfigDefaults.GIANT_LANE_COUNT
                * EceraConfigDefaults.GIANT_MAX_BATCH_PER_LANE
                * singleOperationReserveFe();
        return Math.toIntExact(Math.max(EceraConfigDefaults.GIANT_MIN_BASE_STORAGE, fullParallelReserve));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GiantMachineSpec other)) {
            return false;
        }
        return baseOperationTicks == other.baseOperationTicks
                && baseFePerTick == other.baseFePerTick
                && baseTier == other.baseTier
                && waterTankCapacityMb == other.waterTankCapacityMb
                && waterPerOperationMb == other.waterPerOperationMb
                && scrapChanceDenominator == other.scrapChanceDenominator
                && fluidScrapThresholdMb == other.fluidScrapThresholdMb
                && id.equals(other.id)
                && unitBlockPath.equals(other.unitBlockPath)
                && sourceMachineId.equals(other.sourceMachineId)
                && inputFluid.equals(other.inputFluid)
                && outputFluid.equals(other.outputFluid);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                id,
                unitBlockPath,
                sourceMachineId,
                baseOperationTicks,
                baseFePerTick,
                baseTier,
                waterTankCapacityMb,
                waterPerOperationMb,
                scrapChanceDenominator,
                fluidScrapThresholdMb,
                inputFluid,
                outputFluid);
    }

    @Override
    public String toString() {
        return "GiantMachineSpec[id=" + id
                + ", unitBlockPath=" + unitBlockPath
                + ", sourceMachineId=" + sourceMachineId
                + ", baseOperationTicks=" + baseOperationTicks
                + ", baseFePerTick=" + baseFePerTick
                + ", baseTier=" + baseTier
                + ", inputFluid=" + inputFluid
                + ", outputFluid=" + outputFluid
                + ", scrapChanceDenominator=" + scrapChanceDenominator
                + ", fluidScrapThresholdMb=" + fluidScrapThresholdMb + "]";
    }
}
