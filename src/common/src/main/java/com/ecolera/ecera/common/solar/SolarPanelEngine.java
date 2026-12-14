package com.ecolera.ecera.common.solar;

import com.ecolera.ecera.common.config.EceraConfigDefaults;

import java.util.List;
import java.util.Objects;

/**
 * Pure-Java state machine for high-tier solar panel generators.
 *
 * <p>Key guarantees:
 * <ul>
 *     <li>Refreshes sky visibility every {@code checkSkyInterval} ticks (default 128), starting on tick 0.</li>
 *     <li>Clamps internal {@code storage} strictly to {@code [0, maxStorage]} (fixes negative storage bugs).</li>
 *     <li>Charges internal charging slots BEFORE offering remaining FE to the power grid.</li>
 *     <li>{@link #offeredEnergy()} equals {@code min(storage, SolarTier.outputLimit(tier))}.</li>
 * </ul>
 */
public class SolarPanelEngine {

    private final int dayPower;
    private final int nightPower;
    private final long maxStorage;
    private final int tier;
    private final int checkSkyInterval;

    private double storage;
    private double tickDischargedFe;
    private SkyCondition skyCondition = SkyCondition.NONE;
    private int currentGenerating;
    private int tickCounter;

    /**
     * Creates a panel engine with default settings from any {@link SolarTierSpec} (built-in or addon).
     *
     * @param tier solar tier specification
     */
    public SolarPanelEngine(SolarTierSpec tier) {
        this(
                Objects.requireNonNull(tier, "tier").defaultDayPower(),
                tier.defaultNightPower(),
                tier.defaultMaxStorage(),
                tier.defaultTier(),
                EceraConfigDefaults.SOLAR_SKY_CHECK_INTERVAL_TICKS
        );
    }

    /**
     * Creates a panel engine with default settings from the given {@link SolarTier}.
     *
     * @param tier preset solar tier
     */
    public SolarPanelEngine(SolarTier tier) {
        this((SolarTierSpec) tier);
    }

    /**
     * Creates a panel engine with custom configured power, storage, and output tier,
     * using the default 128-tick sky refresh cadence.
     *
     * @param dayPower   daytime FE/t ({@code >= 0})
     * @param nightPower nighttime/rain FE/t ({@code >= 0})
     * @param maxStorage maximum internal FE storage ({@code >= 0})
     * @param tier       IC2 voltage output tier ({@code >= 1})
     */
    public SolarPanelEngine(int dayPower, int nightPower, long maxStorage, int tier) {
        this(dayPower, nightPower, maxStorage, tier, EceraConfigDefaults.SOLAR_SKY_CHECK_INTERVAL_TICKS);
    }

    /**
     * Creates a panel engine with custom parameters and sky check interval.
     *
     * @param dayPower         daytime FE/t ({@code >= 0})
     * @param nightPower       nighttime/rain FE/t ({@code >= 0})
     * @param maxStorage       maximum internal FE storage ({@code >= 0})
     * @param tier             IC2 voltage output tier ({@code >= 1})
     * @param checkSkyInterval ticks between sky checks ({@code >= 1})
     */
    public SolarPanelEngine(int dayPower, int nightPower, long maxStorage, int tier, int checkSkyInterval) {
        if (dayPower < 0) {
            throw new IllegalArgumentException("dayPower must be >= 0");
        }
        if (nightPower < 0) {
            throw new IllegalArgumentException("nightPower must be >= 0");
        }
        if (maxStorage < 0) {
            throw new IllegalArgumentException("maxStorage must be >= 0");
        }
        if (tier < 1) {
            throw new IllegalArgumentException("tier must be >= 1");
        }
        if (checkSkyInterval < 1) {
            throw new IllegalArgumentException("checkSkyInterval must be >= 1");
        }
        this.dayPower = dayPower;
        this.nightPower = nightPower;
        this.maxStorage = maxStorage;
        this.tier = tier;
        this.checkSkyInterval = checkSkyInterval;
    }

    /**
     * Advances the solar panel by one tick without charging slots.
     *
     * @param hasSky    whether the dimension has a sky
     * @param seesSky   whether the block can see the sky
     * @param isDay     whether the world is currently daytime
     * @param isRaining whether rain is active globally
     * @param canRain   whether the biome can experience rain
     */
    public void tick(boolean hasSky, boolean seesSky, boolean isDay, boolean isRaining, boolean canRain) {
        tick(hasSky, seesSky, isDay, isRaining, canRain, List.of());
    }

    /**
     * Advances the solar panel by one tick, refreshing sky state on tick 0 and every
     * {@code checkSkyInterval} ticks, generating FE, and charging item slots prior to grid export.
     *
     * @param hasSky      whether the dimension has a sky
     * @param seesSky     whether the block can see the sky
     * @param isDay       whether the world is currently daytime
     * @param isRaining   whether rain is active globally
     * @param canRain     whether the biome can experience rain
     * @param chargeSinks ordered charging slots to feed before grid export
     * @return total FE transferred to charging slots during this tick
     */
    public double tick(
            boolean hasSky,
            boolean seesSky,
            boolean isDay,
            boolean isRaining,
            boolean canRain,
            List<? extends ChargeSink> chargeSinks
    ) {
        this.tickDischargedFe = 0.0;
        if (tickCounter == 0) {
            refreshSky(hasSky, seesSky, isDay, isRaining, canRain);
        }
        tickCounter = (tickCounter + 1) % checkSkyInterval;

        if (currentGenerating > 0) {
            storage = clampStorage(storage + currentGenerating);
        }

        double chargedTotal = 0.0;
        if (chargeSinks != null && !chargeSinks.isEmpty() && storage > 0.0) {
            for (ChargeSink sink : chargeSinks) {
                if (sink == null || storage <= 0.0 || remainingTickBudget() <= 0.0) {
                    continue;
                }
                chargedTotal += chargeSlot(sink);
            }
        }
        return chargedTotal;
    }

    /**
     * Forces an immediate sky visibility check without altering the tick counter.
     *
     * @param hasSky    whether the dimension has a sky
     * @param seesSky   whether the block can see the sky
     * @param isDay     whether the world is currently daytime
     * @param isRaining whether rain is active globally
     * @param canRain   whether the biome can experience rain
     * @return updated {@link SkyCondition}
     */
    public SkyCondition refreshSky(boolean hasSky, boolean seesSky, boolean isDay, boolean isRaining, boolean canRain) {
        this.skyCondition = SkyCondition.evaluate(hasSky, seesSky, isDay, isRaining, canRain);
        this.currentGenerating = this.skyCondition.generationFor(dayPower, nightPower);
        return this.skyCondition;
    }

    /**
     * Charges a single electric item slot using up to {@link #offeredEnergy()} at this panel's tier,
     * consuming from the shared per-tick discharge budget ({@link #outputLimit()}).
     *
     * @param sink target charging slot
     * @return actual FE transferred and deducted from storage
     */
    public double chargeSlot(ChargeSink sink) {
        Objects.requireNonNull(sink, "sink");
        double offer = offeredEnergy();
        if (offer <= 0.0) {
            return 0.0;
        }
        double rawAccepted = sink.charge(offer, tier);
        double accepted = sanitizeTransfer(rawAccepted, offer);
        storage = clampStorage(storage - accepted);
        tickDischargedFe = Math.min(outputLimit(), tickDischargedFe + accepted);
        return accepted;
    }

    /**
     * Returns the maximum FE available for grid emission this tick, bounded by both internal storage
     * and the remaining shared per-tick discharge budget ({@code outputLimit(tier) - tickDischargedFe}).
     */
    public double offeredEnergy() {
        return Math.min(storage, remainingTickBudget());
    }

    /**
     * Draws energy from internal storage for the power grid. Storage is strictly clamped {@code >= 0}.
     *
     * @param amount requested FE
     * @return actual FE drawn
     */
    public double drawEnergy(double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double drawn = Math.min(offeredEnergy(), amount);
        storage = clampStorage(storage - drawn);
        tickDischargedFe = Math.min(outputLimit(), tickDischargedFe + drawn);
        return drawn;
    }

    private double remainingTickBudget() {
        return Math.max(0.0, outputLimit() - tickDischargedFe);
    }

    private int ioUpgrades;

    /** Updates the shared cable and charging-slot rate. Generation is independent of this count. */
    public void setIoUpgrades(int count) {
        ioUpgrades = Math.min(4, Math.max(0, count));
    }

    /** Returns the maximum aggregate output in FE per tick. */
    public double outputLimit() {
        return SolarTier.outputLimit(tier) * (1L << (2 * ioUpgrades));
    }

    /** Returns current stored FE, always in {@code [0, maxStorage]}. */
    public double storage() {
        return storage;
    }

    /**
     * Sets stored FE (for NBT deserialization), clamped strictly to {@code [0, maxStorage]}.
     *
     * @param fe stored FE value
     */
    public void setStorage(double fe) {
        this.storage = clampStorage(fe);
        this.tickDischargedFe = 0.0;
    }

    /** Returns the configured daytime FE/t. */
    public int dayPower() {
        return dayPower;
    }

    /** Returns the configured nighttime/rain FE/t. */
    public int nightPower() {
        return nightPower;
    }

    /** Returns the maximum FE storage capacity. */
    public long maxStorage() {
        return maxStorage;
    }

    /** Returns the IC2 voltage output tier. */
    public int tier() {
        return tier;
    }

    /** Returns the sky check interval in ticks. */
    public int checkSkyInterval() {
        return checkSkyInterval;
    }

    /** Returns the last evaluated {@link SkyCondition}. */
    public SkyCondition skyCondition() {
        return skyCondition;
    }

    /**
     * Restores the cached {@link SkyCondition} (for client sync or NBT load) and updates generation rate.
     *
     * @param condition sky condition
     */
    public void setSkyCondition(SkyCondition condition) {
        this.skyCondition = Objects.requireNonNull(condition, "condition");
        this.currentGenerating = this.skyCondition.generationFor(dayPower, nightPower);
    }

    /** Returns the current generation rate in FE/t. */
    public int currentGenerating() {
        return currentGenerating;
    }

    /** Returns the current sky refresh tick counter in {@code [0, checkSkyInterval - 1]}. */
    public int tickCounter() {
        return tickCounter;
    }

    /**
     * Sets the sky refresh tick counter, normalized into {@code [0, checkSkyInterval - 1]}.
     *
     * @param tickCounter tick counter value
     */
    public void setTickCounter(int tickCounter) {
        this.tickCounter = Math.floorMod(tickCounter, checkSkyInterval);
    }

    /**
     * Scales stored energy to an integer pixel gauge length for GUIs.
     *
     * @param barLength maximum bar length in pixels
     * @return scaled value in {@code [0, barLength]}
     */
    public int scaledEnergy(int barLength) {
        if (barLength <= 0 || maxStorage <= 0 || storage <= 0.0) {
            return 0;
        }
        return (int) Math.min(barLength, Math.floor((storage / maxStorage) * barLength));
    }

    private double clampStorage(double value) {
        if (!Double.isFinite(value) || value <= 0.0) {
            return 0.0;
        }
        return Math.min(maxStorage, value);
    }

    private static double sanitizeTransfer(double accepted, double maxAllowed) {
        if (!Double.isFinite(accepted) || accepted <= 0.0) {
            return 0.0;
        }
        return Math.min(accepted, maxAllowed);
    }
}
