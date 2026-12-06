package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.giant.GiantUpgradeProfile;

/**
 * Pure-Java state machine for the Gas Furnace ({@code ecera:gas_furnace}) and addon gas furnaces.
 *
 * <p>Smelts any furnace recipe without EU, consuming per-fuel {@code furnaceMbPerItem} (defaulting
 * to {@value #GAS_PER_ITEM_MB} mB) of any {@link GasFuelDefinition} per smelted item while strictly
 * preserving the original stored {@code fluidId}. Overclockers shorten smelting duration using
 * {@code 0.7^n} scaling while preserving exact total fuel consumption per item via integer
 * cumulative metering.
 */
public class GasFurnaceEngine {

    /** Default gas consumed per smelted item in mB. */
    public static final int GAS_PER_ITEM_MB = EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM;

    /** Default base smelting time in ticks per item (before overclockers). */
    public static final int BASE_SMELT_TICKS = EceraConfigDefaults.GAS_FURNACE_BASE_TICKS;

    /** Default gas fuel tank capacity in mB. */
    public static final int GAS_TANK_CAPACITY_MB = EceraConfigDefaults.GAS_FURNACE_TANK_CAPACITY_MB;

    private final int tankCapacityMb;
    private GasFuelDefinition currentFuelDef;
    private String storedFluidId = "";
    private int gasPerItemMb;
    private int baseSmeltTicks;
    private int gasMb;
    private int overclockers;
    private int progress;
    private int gasSpentOnCurrentItem;
    private boolean active;

    /** Creates a default Gas Furnace engine (16,000 mB tank, 50 mB/item, 100 base ticks). */
    public GasFurnaceEngine() {
        this(GAS_TANK_CAPACITY_MB, GAS_PER_ITEM_MB, BASE_SMELT_TICKS);
    }

    /**
     * Creates a parameterized Gas Furnace engine for custom/higher-tier addon furnaces.
     *
     * @param tankCapacityMb      internal gas tank capacity in mB ({@code > 0})
     * @param defaultGasPerItemMb default gas consumed per smelted item in mB ({@code >= 1})
     * @param baseSmeltTicks      base smelting duration in ticks ({@code >= 1})
     */
    public GasFurnaceEngine(int tankCapacityMb, int defaultGasPerItemMb, int baseSmeltTicks) {
        if (tankCapacityMb <= 0) {
            throw new IllegalArgumentException("tankCapacityMb must be > 0");
        }
        this.tankCapacityMb = tankCapacityMb;
        this.gasPerItemMb = Math.max(1, defaultGasPerItemMb);
        this.baseSmeltTicks = Math.max(1, baseSmeltTicks);
    }

    /** Returns this engine's configured gas tank capacity in mB. */
    public int tankCapacityMb() {
        return tankCapacityMb;
    }

    /** Configures runtime default gas cost per smelted item and base smelting duration. */
    public void configure(int gasPerItemMb, int baseSmeltTicks) {
        this.gasPerItemMb = Math.max(1, gasPerItemMb);
        this.baseSmeltTicks = Math.max(1, baseSmeltTicks);
        this.gasSpentOnCurrentItem = Math.min(this.gasSpentOnCurrentItem, effectiveGasPerItemMb());
        this.progress = Math.min(this.progress, operationTicks());
    }

    /** Returns configured default gas consumed per smelted item in mB. */
    public int gasPerItemMb() {
        return gasPerItemMb;
    }

    /**
     * Returns the effective mB per smelted item accounting for the currently stored fuel's
     * {@link GasFuelDefinition#furnaceMbPerItem()}.
     */
    public int effectiveGasPerItemMb() {
        if (currentFuelDef == null) {
            return gasPerItemMb;
        }
        return currentFuelDef.resolvedFurnaceMbPerItem(gasPerItemMb);
    }

    /** Returns configured base smelting time in ticks before overclockers. */
    public int baseSmeltTicks() {
        return baseSmeltTicks;
    }

    /**
     * Advances the Gas Furnace by one tick.
     *
     * @param hasSmeltableInput whether a valid smeltable input is present
     * @param canAcceptOutput   whether the output slot can accept the smelted result
     * @return {@link GasMachineOutcome} for this tick; on {@link GasMachineOutcome#COMPLETED},
     *         the caller must consume 1 input item and insert 1 smelted output
     */
    public GasMachineOutcome tick(boolean hasSmeltableInput, boolean canAcceptOutput) {
        if (!hasSmeltableInput) {
            progress = 0;
            gasSpentOnCurrentItem = 0;
            active = false;
            return GasMachineOutcome.IDLE;
        }

        if (!canAcceptOutput) {
            active = false;
            return GasMachineOutcome.OUTPUT_FULL;
        }

        int opTicks = operationTicks();
        int itemGasCost = effectiveGasPerItemMb();
        int nextProgress = progress + 1;
        int targetSpent = nextProgress >= opTicks
                ? itemGasCost
                : (int) (((long) nextProgress * itemGasCost + opTicks - 1L) / opTicks);
        int neededThisTick = Math.max(0, targetSpent - gasSpentOnCurrentItem);

        if (neededThisTick > gasMb || (progress == 0 && gasMb <= 0 && gasSpentOnCurrentItem < itemGasCost)) {
            active = false;
            return GasMachineOutcome.NO_POWER;
        }

        if (neededThisTick > 0) {
            gasMb -= neededThisTick;
            gasSpentOnCurrentItem += neededThisTick;
            if (gasMb == 0) {
                currentFuelDef = null;
                storedFluidId = "";
            }
        }

        progress = nextProgress;
        active = true;

        if (progress >= opTicks) {
            progress = 0;
            gasSpentOnCurrentItem = 0;
            return GasMachineOutcome.COMPLETED;
        }
        return GasMachineOutcome.WORKING;
    }

    /**
     * Fills a legacy built-in {@link GasFuelSpec} into the furnace tank.
     */
    public int fillGas(GasFuelSpec fuel, int amountMb, boolean simulate) {
        if (fuel == null) {
            return 0;
        }
        return fillGas(fuel.toDefinition(), fuel.fluidId(), amountMb, simulate);
    }

    /**
     * Fills a {@link ResolvedGasFuel} into the furnace tank while preserving its original fluid ID.
     */
    public int fillGas(ResolvedGasFuel resolved, int amountMb, boolean simulate) {
        if (resolved == null) {
            return 0;
        }
        return fillGas(resolved.definition(), resolved.fluidId(), amountMb, simulate);
    }

    /**
     * Fills gas fuel into the furnace tank while strictly preserving {@code actualFluidId}.
     * Refuses mixing different fluid IDs while non-empty.
     *
     * @param fuel          matched fuel definition
     * @param actualFluidId exact original fluid registry ID
     * @param amountMb      volume to insert in mB
     * @param simulate      if {@code true}, returns accepted mB without mutating state
     * @return accepted mB
     */
    public int fillGas(
            GasFuelDefinition fuel, String actualFluidId, int amountMb, boolean simulate) {
        if (fuel == null || amountMb <= 0) {
            return 0;
        }
        String effectiveFluidId =
                (actualFluidId == null || actualFluidId.isBlank())
                        ? (fuel.fluidId().isEmpty() ? fuel.id() : fuel.fluidId())
                        : actualFluidId.trim();
        if (gasMb > 0 && !storedFluidId.isEmpty() && !storedFluidId.equals(effectiveFluidId)) {
            return 0;
        }
        int accepted = Math.min(tankCapacityMb - gasMb, amountMb);
        if (!simulate && accepted > 0) {
            currentFuelDef = fuel;
            storedFluidId = effectiveFluidId;
            gasMb += accepted;
        }
        return accepted;
    }

    /**
     * Drains gas fuel from the furnace tank.
     *
     * @param maxDrainMb maximum mB to drain
     * @param simulate   if {@code true}, returns drained mB without mutating state
     * @return drained mB
     */
    public int drainGas(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || gasMb <= 0) {
            return 0;
        }
        int drained = Math.min(gasMb, maxDrainMb);
        if (!simulate) {
            gasMb -= drained;
            if (gasMb == 0) {
                currentFuelDef = null;
                storedFluidId = "";
            }
        }
        return drained;
    }

    /**
     * Returns the legacy {@link GasFuelSpec} if the stored fluid is one of the 3 built-in fluids,
     * or {@code null} when empty or storing a third-party/custom fuel.
     */
    public GasFuelSpec currentFuel() {
        if (currentFuelDef == null || gasMb <= 0) {
            return null;
        }
        if (!storedFluidId.isEmpty()) {
            return GasFuelSpec.byFluidId(storedFluidId).orElse(null);
        }
        return currentFuelDef.legacySpec();
    }

    /** Returns the currently stored {@link GasFuelDefinition}, or {@code null} when tank is empty. */
    public GasFuelDefinition currentFuelDefinition() {
        return gasMb > 0 ? currentFuelDef : null;
    }

    /**
     * Returns the exact original fluid registry ID stored in the tank (or empty string if empty).
     * Never silently overwritten with {@code ecera:water_gas}.
     */
    public String storedFluidId() {
        return gasMb > 0 ? storedFluidId : "";
    }

    /** Returns stored gas volume in mB ({@code 0..tankCapacityMb()}). */
    public int gasMb() {
        return gasMb;
    }

    /** Returns the installed Overclocker Upgrade count ({@code >= 0}). */
    public int overclockers() {
        return overclockers;
    }

    /** Sets the installed Overclocker Upgrade count ({@code >= 0}). */
    public void setOverclockers(int overclockers) {
        if (overclockers < 0) {
            throw new IllegalArgumentException("overclockers must be >= 0");
        }
        this.overclockers = overclockers;
    }

    /** Returns upgraded smelting duration in ticks: {@code max(1, round(baseSmeltTicks * 0.7^overclockers))}. */
    public int operationTicks() {
        if (overclockers == 0) {
            return baseSmeltTicks;
        }
        double scaled = baseSmeltTicks * Math.pow(GiantUpgradeProfile.OVERCLOCKER_TIME_FACTOR, overclockers);
        return Math.max(1, (int) Math.round(scaled));
    }

    /** Returns current tick progress on the active item. */
    public int progress() {
        return progress;
    }

    /** Returns cumulative gas (in mB) already spent on the current in-progress item. */
    public int gasSpentOnCurrentItem() {
        return gasSpentOnCurrentItem;
    }

    /** Returns {@code true} if the furnace actively smelted on the most recent tick. */
    public boolean isActive() {
        return active;
    }

    /** Scales smelting progress to GUI pixel gauge length in {@code [0, barLength]}. */
    public int scaledProgress(int barLength) {
        if (barLength <= 0 || progress <= 0) {
            return 0;
        }
        return Math.min(barLength, (progress * barLength) / operationTicks());
    }

    /** Restores persisted furnace state using a legacy {@link GasFuelSpec}. */
    public void restoreState(GasFuelSpec fuel, int gasMb, int progress, int gasSpentOnCurrentItem) {
        restoreState(
                fuel == null ? null : fuel.toDefinition(),
                fuel == null ? "" : fuel.fluidId(),
                gasMb,
                progress,
                gasSpentOnCurrentItem);
    }

    /** Restores persisted furnace state preserving the exact saved {@code actualFluidId}. */
    public void restoreState(
            GasFuelDefinition fuel,
            String actualFluidId,
            int gasMb,
            int progress,
            int gasSpentOnCurrentItem) {
        int clampedGas = Math.max(0, Math.min(tankCapacityMb, gasMb));
        String effectiveFluidId =
                (actualFluidId == null || actualFluidId.isBlank())
                        ? (fuel != null ? (fuel.fluidId().isEmpty() ? fuel.id() : fuel.fluidId()) : "")
                        : actualFluidId.trim();
        if (fuel != null && clampedGas > 0) {
            this.gasMb = clampedGas;
            this.currentFuelDef = fuel;
            this.storedFluidId = effectiveFluidId;
        } else {
            this.gasMb = 0;
            this.currentFuelDef = null;
            this.storedFluidId = "";
        }
        this.progress = Math.max(0, Math.min(operationTicks(), progress));
        this.gasSpentOnCurrentItem = Math.max(0, Math.min(effectiveGasPerItemMb(), gasSpentOnCurrentItem));
        this.active = false;
    }
}
