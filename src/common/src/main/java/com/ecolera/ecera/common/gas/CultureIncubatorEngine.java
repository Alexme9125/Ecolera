package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.giant.GiantUpgradeProfile;
import com.ecolera.ecera.common.solar.SolarTier;

import java.util.Objects;

/**
 * Pure-Java state machine for the Culture Incubator ({@code ecc2:culture_incubator}).
 *
 * <p>Process: {@code 1 bonemeal or rotten flesh + 100 mB water + 200 EU / 100 ticks -> 100 mB ecc2:culture_medium}
 * (LV Tier 1 input, 8,000 mB water & culture medium tanks, standard IC2 upgrades).
 */
public class CultureIncubatorEngine {

    public static final int BASE_EU_PER_OP = EceraConfigDefaults.CULTURE_INCUBATOR_EU_PER_OP;
    public static final int BASE_TICKS_PER_OP = EceraConfigDefaults.CULTURE_INCUBATOR_TICKS_PER_OP;
    public static final int BASE_EU_PER_TICK = BASE_EU_PER_OP / BASE_TICKS_PER_OP; // 2 EU/t
    public static final int WATER_PER_OP_MB = EceraConfigDefaults.CULTURE_INCUBATOR_WATER_PER_OP_MB;
    public static final int CULTURE_OUTPUT_PER_OP_MB = EceraConfigDefaults.CULTURE_INCUBATOR_OUTPUT_PER_OP_MB;
    public static final int WATER_TANK_CAPACITY_MB = EceraConfigDefaults.CULTURE_INCUBATOR_TANK_CAPACITY_MB;
    public static final int CULTURE_TANK_CAPACITY_MB = EceraConfigDefaults.CULTURE_INCUBATOR_TANK_CAPACITY_MB;
    public static final int BASE_INPUT_TIER = EceraConfigDefaults.CULTURE_INCUBATOR_INPUT_TIER;
    public static final int BASE_EU_CAPACITY = EceraConfigDefaults.CULTURE_INCUBATOR_BASE_EU_CAPACITY;
    public static final String DEFAULT_INPUT_FLUID_ID = EceraIds.MINECRAFT_WATER_ID;
    public static final String DEFAULT_OUTPUT_FLUID_ID = EceraIds.CULTURE_MEDIUM_ID;

    private GiantUpgradeProfile upgrades = GiantUpgradeProfile.NONE;
    private int currentBaseTicks = BASE_TICKS_PER_OP;
    private int currentOpTicks = BASE_TICKS_PER_OP;
    private double storedEu;
    private int waterMb;
    private String inputFluidId = "";
    private int cultureMb;
    private String outputFluidId = "";
    private int progress;
    private boolean active;

    /**
     * Advances the Culture Incubator by one tick.
     *
     * @param hasBonemeal whether at least 1 bonemeal is present in the input slot
     * @return {@link GasMachineOutcome}; on {@link GasMachineOutcome#COMPLETED}, caller must consume 1 bonemeal
     */
    public GasMachineOutcome tick(boolean hasBonemeal) {
        return tickCustom(
                hasBonemeal,
                WATER_PER_OP_MB,
                CULTURE_OUTPUT_PER_OP_MB,
                BASE_EU_PER_TICK,
                BASE_TICKS_PER_OP);
    }

    /** Advances the Culture Incubator by one tick using custom recipe parameters from {@link GasProcessRegistry}. */
    public GasMachineOutcome tickCustom(
            boolean hasInput,
            int waterCostMb,
            int cultureOutputMb,
            double baseEuPerTick,
            int baseTicks) {
        return tickCustom(
                hasInput,
                waterCostMb,
                cultureOutputMb,
                baseEuPerTick,
                baseTicks,
                DEFAULT_OUTPUT_FLUID_ID);
    }

    /** Advances the Culture Incubator by one tick using custom recipe parameters and dynamic output fluid ID. */
    public GasMachineOutcome tickCustom(
            boolean hasInput,
            int waterCostMb,
            int cultureOutputMb,
            double baseEuPerTick,
            int baseTicks,
            String targetOutputFluidId) {
        int safeWater = Math.max(0, waterCostMb);
        int safeOut = Math.max(0, cultureOutputMb);
        int safeBaseTicks = Math.max(1, baseTicks);
        String resolvedOutputId =
                (targetOutputFluidId == null || targetOutputFluidId.isBlank())
                        ? DEFAULT_OUTPUT_FLUID_ID
                        : targetOutputFluidId.trim();
        this.currentBaseTicks = safeBaseTicks;
        this.currentOpTicks = upgrades.operationTicks(safeBaseTicks);

        if (!hasInput || waterMb < safeWater) {
            progress = 0;
            active = false;
            return GasMachineOutcome.IDLE;
        }

        if ((cultureMb > 0 && !outputFluidId().equals(resolvedOutputId))
                || cultureMb + safeOut > CULTURE_TANK_CAPACITY_MB) {
            active = false;
            return GasMachineOutcome.OUTPUT_FULL;
        }

        double cost = upgrades.euPerTickPerOp(Math.max(0.0, baseEuPerTick));
        if (storedEu + 1e-12 < cost) {
            active = false;
            return GasMachineOutcome.NO_POWER;
        }

        storedEu = Math.max(0.0, storedEu - cost);
        progress++;
        active = true;

        if (progress >= this.currentOpTicks) {
            progress = 0;
            waterMb = Math.max(0, waterMb - safeWater);
            if (waterMb == 0) {
                inputFluidId = "";
            }
            cultureMb += safeOut;
            if (cultureMb > 0) {
                outputFluidId = resolvedOutputId;
            }
            return GasMachineOutcome.COMPLETED;
        }
        return GasMachineOutcome.WORKING;
    }

    // --- Energy API ---

    public int inputTier() {
        return upgrades.effectiveTier(BASE_INPUT_TIER);
    }

    public double maxInputPacket() {
        return SolarTier.packetSize(inputTier());
    }

    public double energyCapacity() {
        return upgrades.energyCapacity(BASE_EU_CAPACITY);
    }

    public double storedEu() {
        return storedEu;
    }

    public void setStoredEu(double eu) {
        if (!Double.isFinite(eu) || eu <= 0.0) {
            this.storedEu = 0.0;
        } else {
            this.storedEu = Math.min(energyCapacity(), eu);
        }
    }

    public double demandedEu() {
        return Math.max(0.0, energyCapacity() - storedEu);
    }

    /** Injects EU and returns exact unaccepted remainder. */
    public double injectEu(double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double accepted = Math.min(amount, demandedEu());
        storedEu = Math.min(energyCapacity(), storedEu + accepted);
        return amount - accepted;
    }

    // --- Tank API ---

    public int waterMb() {
        return waterMb;
    }

    public int inputMb() {
        return waterMb;
    }

    public String inputFluidId() {
        if (waterMb <= 0) {
            return "";
        }
        return inputFluidId.isEmpty() ? DEFAULT_INPUT_FLUID_ID : inputFluidId;
    }

    public void setWaterMb(int mb) {
        setInputFluid(this.inputFluidId, mb);
    }

    public void setInputFluid(String fluidId, int mb) {
        int clamped = Math.max(0, Math.min(WATER_TANK_CAPACITY_MB, mb));
        this.waterMb = clamped;
        if (clamped <= 0) {
            this.inputFluidId = "";
        } else {
            this.inputFluidId =
                    (fluidId == null || fluidId.isBlank()) ? DEFAULT_INPUT_FLUID_ID : fluidId.trim();
        }
    }

    public int fillWater(int amountMb, boolean simulate) {
        return fillInputFluid(DEFAULT_INPUT_FLUID_ID, amountMb, simulate);
    }

    public int fillInputFluid(String fluidId, int amountMb, boolean simulate) {
        if (amountMb <= 0 || fluidId == null || fluidId.isBlank()) {
            return 0;
        }
        String normalized = fluidId.trim();
        if (waterMb > 0 && !inputFluidId().equals(normalized)) {
            return 0;
        }
        int accepted = Math.min(WATER_TANK_CAPACITY_MB - waterMb, amountMb);
        if (!simulate && accepted > 0) {
            waterMb += accepted;
            inputFluidId = normalized;
        }
        return accepted;
    }

    public int drainWater(int maxDrainMb, boolean simulate) {
        return drainInputFluid(maxDrainMb, simulate);
    }

    public int drainInputFluid(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || waterMb <= 0) {
            return 0;
        }
        int drained = Math.min(waterMb, maxDrainMb);
        if (!simulate) {
            waterMb -= drained;
            if (waterMb <= 0) {
                waterMb = 0;
                inputFluidId = "";
            }
        }
        return drained;
    }

    public int drainInputFluid(String expectedFluidId, int maxDrainMb, boolean simulate) {
        if (waterMb <= 0 || expectedFluidId == null || !inputFluidId().equals(expectedFluidId.trim())) {
            return 0;
        }
        return drainInputFluid(maxDrainMb, simulate);
    }

    public int cultureMb() {
        return cultureMb;
    }

    public int outputMb() {
        return cultureMb;
    }

    public String outputFluidId() {
        if (cultureMb <= 0) {
            return "";
        }
        return outputFluidId.isEmpty() ? DEFAULT_OUTPUT_FLUID_ID : outputFluidId;
    }

    public void setCultureMb(int mb) {
        setOutputFluid(this.outputFluidId, mb);
    }

    public void setOutputFluid(String fluidId, int mb) {
        int clamped = Math.max(0, Math.min(CULTURE_TANK_CAPACITY_MB, mb));
        this.cultureMb = clamped;
        if (clamped <= 0) {
            this.outputFluidId = "";
        } else {
            this.outputFluidId =
                    (fluidId == null || fluidId.isBlank()) ? DEFAULT_OUTPUT_FLUID_ID : fluidId.trim();
        }
    }

    public int drainCulture(int maxDrainMb, boolean simulate) {
        return drainOutputFluid(maxDrainMb, simulate);
    }

    public int drainOutputFluid(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || cultureMb <= 0) {
            return 0;
        }
        int drained = Math.min(cultureMb, maxDrainMb);
        if (!simulate) {
            cultureMb -= drained;
            if (cultureMb <= 0) {
                cultureMb = 0;
                outputFluidId = "";
            }
        }
        return drained;
    }

    public int drainOutputFluid(String expectedFluidId, int maxDrainMb, boolean simulate) {
        if (cultureMb <= 0 || expectedFluidId == null || !outputFluidId().equals(expectedFluidId.trim())) {
            return 0;
        }
        return drainOutputFluid(maxDrainMb, simulate);
    }

    // --- Upgrades & Status ---

    public GiantUpgradeProfile upgrades() {
        return upgrades;
    }

    public void setUpgrades(GiantUpgradeProfile upgrades) {
        this.upgrades = Objects.requireNonNull(upgrades, "upgrades");
        this.currentOpTicks = this.upgrades.operationTicks(currentBaseTicks);
        this.storedEu = Math.min(this.storedEu, energyCapacity());
    }

    public int operationTicks() {
        return currentOpTicks;
    }

    public double euPerTick() {
        return upgrades.euPerTickPerOp(BASE_EU_PER_TICK);
    }

    public int progress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = Math.max(0, Math.min(operationTicks(), progress));
    }

    public boolean isActive() {
        return active;
    }

    public int scaledProgress(int barLength) {
        if (barLength <= 0 || progress <= 0) {
            return 0;
        }
        int denom = Math.max(1, currentOpTicks);
        return Math.min(barLength, (progress * barLength) / denom);
    }
}
