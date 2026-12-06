package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.giant.GiantUpgradeProfile;
import com.ecolera.ecera.common.solar.SkyCondition;
import com.ecolera.ecera.common.solar.SolarTier;

import java.util.Objects;

/**
 * Pure-Java state machine for the Water Gas Machine ({@code ecc2:water_gas_machine}).
 *
 * <p>Process: {@code 100 mB water + 1 coal_dust + 1,000 EU / 200 ticks -> 1,000 mB ecc2:water_gas}.
 * Powered by a built-in top solar panel generating {@value #SOLAR_EU_PER_TICK} EU/t base during
 * clear daytime (upgradable by up to {@value #SOLAR_UPGRADE_MAX_EFFECTIVE} PV Power Upgrades at
 * {@code +1.5 EU/t} each for up to {@code 5.0 EU/t} daytime self-sufficiency) and/or an LV (Tier 1)
 * grid connection, with 8,000 mB water and water gas tanks and standard IC2 upgrades.
 */
public class WaterGasEngine {

    public static final int SOLAR_EU_PER_TICK = EceraConfigDefaults.WATER_GAS_SOLAR_EU_PER_TICK;
    public static final double SOLAR_UPGRADE_BONUS_EU_PER_TICK =
            EceraConfigDefaults.WATER_GAS_SOLAR_UPGRADE_BONUS_EU_PER_TICK;
    public static final int SOLAR_UPGRADE_MAX_EFFECTIVE =
            EceraConfigDefaults.WATER_GAS_SOLAR_UPGRADE_MAX_EFFECTIVE;
    public static final int BASE_EU_PER_OP = EceraConfigDefaults.WATER_GAS_EU_PER_OP;
    public static final int BASE_TICKS_PER_OP = EceraConfigDefaults.WATER_GAS_TICKS_PER_OP;
    public static final int BASE_EU_PER_TICK = BASE_EU_PER_OP / BASE_TICKS_PER_OP; // 5 EU/t
    public static final int WATER_PER_OP_MB = EceraConfigDefaults.WATER_GAS_WATER_PER_OP_MB;
    public static final int GAS_OUTPUT_PER_OP_MB = EceraConfigDefaults.WATER_GAS_OUTPUT_PER_OP_MB;
    public static final int WATER_TANK_CAPACITY_MB = EceraConfigDefaults.WATER_GAS_TANK_CAPACITY_MB;
    public static final int GAS_TANK_CAPACITY_MB = EceraConfigDefaults.WATER_GAS_TANK_CAPACITY_MB;
    public static final int BASE_INPUT_TIER = EceraConfigDefaults.WATER_GAS_INPUT_TIER;
    public static final int BASE_EU_CAPACITY = EceraConfigDefaults.WATER_GAS_BASE_EU_CAPACITY;

    private GiantUpgradeProfile upgrades = GiantUpgradeProfile.NONE;
    private double baseSolarEuPerTick = SOLAR_EU_PER_TICK;
    private int solarPowerUpgrades;
    private double customSolarBonusEuPerTick;
    private int currentOpTicks = BASE_TICKS_PER_OP;
    private double storedEu;
    private int waterMb;
    private int waterGasMb;
    private int progress;
    private SkyCondition skyCondition = SkyCondition.NONE;
    private boolean solarActive;
    private boolean active;

    /** Returns the configured base built-in top solar EU/t output rounded to an integer. */
    public int solarEuPerTick() {
        return (int) Math.round(baseSolarEuPerTick);
    }

    /** Configures the base built-in top solar EU/t output ({@code >= 0}). */
    public void setSolarEuPerTick(int solarEuPerTick) {
        this.baseSolarEuPerTick = Math.max(0, solarEuPerTick);
    }

    /** Returns the base built-in top solar EU/t output before PV Power Upgrades. */
    public double baseSolarEuPerTick() {
        return baseSolarEuPerTick;
    }

    /** Configures the base built-in top solar EU/t output ({@code >= 0.0}). */
    public void setBaseSolarEuPerTick(double baseSolarEuPerTick) {
        if (!Double.isFinite(baseSolarEuPerTick) || baseSolarEuPerTick <= 0.0) {
            this.baseSolarEuPerTick = 0.0;
        } else {
            this.baseSolarEuPerTick = baseSolarEuPerTick;
        }
    }

    /** Returns the installed count of PV Power Upgrades ({@code >= 0}). */
    public int solarPowerUpgrades() {
        return solarPowerUpgrades;
    }

    /** Sets the installed count of PV Power Upgrades ({@code >= 0}). */
    public void setSolarPowerUpgrades(int solarPowerUpgrades) {
        this.solarPowerUpgrades = Math.max(0, solarPowerUpgrades);
    }

    /** Returns additive daytime solar EU/t contributed by custom addon PV upgrades. */
    public double customSolarBonusEuPerTick() {
        return customSolarBonusEuPerTick;
    }

    /** Sets additive daytime solar EU/t contributed by custom addon PV upgrades ({@code >= 0}). */
    public void setCustomSolarBonusEuPerTick(double bonusEuPerTick) {
        this.customSolarBonusEuPerTick =
                (!Double.isFinite(bonusEuPerTick) || bonusEuPerTick <= 0.0) ? 0.0 : bonusEuPerTick;
    }

    /**
     * Returns effective daytime top PV output in EU/t:
     * {@code baseSolarEuPerTick + 1.5 * min(2, solarPowerUpgrades) + customSolarBonusEuPerTick}.
     */
    public double effectiveSolarEuPerTick() {
        int effectiveUpgrades = Math.min(SOLAR_UPGRADE_MAX_EFFECTIVE, solarPowerUpgrades);
        return baseSolarEuPerTick
                + SOLAR_UPGRADE_BONUS_EU_PER_TICK * effectiveUpgrades
                + customSolarBonusEuPerTick;
    }

    /**
     * Formats a deci-EU/t solar rate for display ({@code 20 -> "2"}, {@code 35 -> "3.5"},
     * {@code 50 -> "5"}).
     */
    public static String formatSolarRateDeci(int deciEuPerTick) {
        int clamped = Math.max(0, deciEuPerTick);
        if (clamped % 10 == 0) {
            return Integer.toString(clamped / 10);
        }
        return (clamped / 10) + "." + (clamped % 10);
    }

    /** Formats a solar EU/t rate for display ({@code 2.0 -> "2"}, {@code 3.5 -> "3.5"}). */
    public static String formatSolarRate(double euPerTick) {
        if (!Double.isFinite(euPerTick) || euPerTick <= 0.0) {
            return "0";
        }
        return formatSolarRateDeci((int) Math.round(euPerTick * 10.0));
    }

    /**
     * Advances the Water Gas Machine by one tick.
     *
     * @param hasCoalDust whether at least 1 coal dust is available in the input slot
     * @param hasSky      whether the dimension has sky light
     * @param seesSky     whether the top solar array sees unobstructed sky
     * @param isDay       whether the world is currently daytime
     * @param isRaining   whether global precipitation is active
     * @param canRain     whether the local biome can rain
     * @return {@link GasMachineOutcome} for this tick; on {@link GasMachineOutcome#COMPLETED},
     *         the caller must consume 1 coal dust
     */
    public GasMachineOutcome tick(
            boolean hasCoalDust,
            boolean hasSky,
            boolean seesSky,
            boolean isDay,
            boolean isRaining,
            boolean canRain
    ) {
        return tickCustom(
                hasCoalDust,
                WATER_PER_OP_MB,
                GAS_OUTPUT_PER_OP_MB,
                BASE_EU_PER_TICK,
                BASE_TICKS_PER_OP,
                hasSky,
                seesSky,
                isDay,
                isRaining,
                canRain);
    }

    /**
     * Advances the Water Gas Machine by one tick using custom recipe parameters from
     * {@link GasProcessRegistry}.
     */
    public GasMachineOutcome tickCustom(
            boolean hasInput,
            int waterCostMb,
            int gasOutputMb,
            double baseEuPerTick,
            int baseTicks,
            boolean hasSky,
            boolean seesSky,
            boolean isDay,
            boolean isRaining,
            boolean canRain
    ) {
        this.skyCondition = SkyCondition.evaluate(hasSky, seesSky, isDay, isRaining, canRain);
        double solarOutput = effectiveSolarEuPerTick();
        this.solarActive = this.skyCondition.isFullSun() && solarOutput > 0.0;
        if (this.solarActive) {
            this.storedEu = Math.min(energyCapacity(), this.storedEu + solarOutput);
        }

        int safeWaterCost = Math.max(0, waterCostMb);
        int safeGasOutput = Math.max(0, gasOutputMb);
        int safeBaseTicks = Math.max(1, baseTicks);
        this.currentOpTicks = upgrades.operationTicks(safeBaseTicks);

        if (!hasInput || waterMb < safeWaterCost) {
            progress = 0;
            active = false;
            return GasMachineOutcome.IDLE;
        }

        if (waterGasMb + safeGasOutput > GAS_TANK_CAPACITY_MB) {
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
            waterMb -= safeWaterCost;
            waterGasMb += safeGasOutput;
            return GasMachineOutcome.COMPLETED;
        }
        return GasMachineOutcome.WORKING;
    }

    // --- Energy API ---

    /** Returns effective IC2 input tier (Tier 1 LV + transformer upgrades). */
    public int inputTier() {
        return upgrades.effectiveTier(BASE_INPUT_TIER);
    }

    /** Returns maximum single-packet EU input voltage. */
    public double maxInputPacket() {
        return SolarTier.packetSize(inputTier());
    }

    /** Returns total internal EU buffer capacity. */
    public double energyCapacity() {
        return upgrades.energyCapacity(BASE_EU_CAPACITY);
    }

    /** Returns current stored EU. */
    public double storedEu() {
        return storedEu;
    }

    /** Sets stored EU clamped to {@code [0, energyCapacity()]}. */
    public void setStoredEu(double eu) {
        if (!Double.isFinite(eu) || eu <= 0.0) {
            this.storedEu = 0.0;
        } else {
            this.storedEu = Math.min(energyCapacity(), eu);
        }
    }

    /** Returns remaining EU buffer space. */
    public double demandedEu() {
        return Math.max(0.0, energyCapacity() - storedEu);
    }

    /**
     * Injects EU from the power grid and returns the exact unaccepted remainder.
     *
     * @param amount offered EU
     * @return unaccepted remainder EU
     */
    public double injectEu(double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double accepted = Math.min(amount, demandedEu());
        storedEu = Math.min(energyCapacity(), storedEu + accepted);
        return amount - accepted;
    }

    // --- Tank API ---

    /** Returns stored water in mB ({@code 0..8,000}). */
    public int waterMb() {
        return waterMb;
    }

    /** Sets stored water in mB clamped to {@code [0, 8,000]}. */
    public void setWaterMb(int mb) {
        this.waterMb = Math.max(0, Math.min(WATER_TANK_CAPACITY_MB, mb));
    }

    /** Inserts water into the input tank and returns accepted mB. */
    public int fillWater(int amountMb, boolean simulate) {
        if (amountMb <= 0) {
            return 0;
        }
        int accepted = Math.min(WATER_TANK_CAPACITY_MB - waterMb, amountMb);
        if (!simulate) {
            waterMb += accepted;
        }
        return accepted;
    }

    /** Drains water from the input tank and returns drained mB. */
    public int drainWater(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || waterMb <= 0) {
            return 0;
        }
        int drained = Math.min(waterMb, maxDrainMb);
        if (!simulate) {
            waterMb -= drained;
        }
        return drained;
    }

    /** Returns stored water gas in mB ({@code 0..8,000}). */
    public int waterGasMb() {
        return waterGasMb;
    }

    /** Sets stored water gas in mB clamped to {@code [0, 8,000]}. */
    public void setWaterGasMb(int mb) {
        this.waterGasMb = Math.max(0, Math.min(GAS_TANK_CAPACITY_MB, mb));
    }

    /** Drains produced water gas from the output tank and returns drained mB. */
    public int drainWaterGas(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || waterGasMb <= 0) {
            return 0;
        }
        int drained = Math.min(waterGasMb, maxDrainMb);
        if (!simulate) {
            waterGasMb -= drained;
        }
        return drained;
    }

    // --- Upgrades & Status ---

    public GiantUpgradeProfile upgrades() {
        return upgrades;
    }

    public void setUpgrades(GiantUpgradeProfile upgrades) {
        this.upgrades = Objects.requireNonNull(upgrades, "upgrades");
        this.currentOpTicks = this.upgrades.operationTicks(BASE_TICKS_PER_OP);
        this.storedEu = Math.min(this.storedEu, energyCapacity());
    }

    /** Returns upgraded operation duration in ticks. */
    public int operationTicks() {
        return upgrades.operationTicks(BASE_TICKS_PER_OP);
    }

    /** Returns upgraded EU/t cost while processing. */
    public double euPerTick() {
        return upgrades.euPerTickPerOp(BASE_EU_PER_TICK);
    }

    /** Returns current tick progress ({@code 0..operationTicks()}). */
    public int progress() {
        return progress;
    }

    /** Sets current tick progress clamped to {@code [0, operationTicks()]}. */
    public void setProgress(int progress) {
        this.progress = Math.max(0, Math.min(operationTicks(), progress));
    }

    /** Returns the last evaluated sky condition of the top solar panel. */
    public SkyCondition skyCondition() {
        return skyCondition;
    }

    /** Returns {@code true} if the integrated top solar panel generated EU on the last tick. */
    public boolean isSolarActive() {
        return solarActive;
    }

    /** Returns {@code true} if the machine actively processed on the last tick. */
    public boolean isActive() {
        return active;
    }

    /** Scales progress to GUI pixels in {@code [0, barLength]}. */
    public int scaledProgress(int barLength) {
        if (barLength <= 0 || progress <= 0) {
            return 0;
        }
        int denom = Math.max(1, currentOpTicks);
        return Math.min(barLength, (progress * barLength) / denom);
    }
}
