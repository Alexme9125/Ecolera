package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.solar.ChargeSink;
import com.ecolera.ecera.common.solar.SolarTier;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java state machine for the Gas Generator ({@code ecera:gas_generator}) and addon gas
 * turbines.
 *
 * <p>Burns any {@link GasFuelDefinition} (built-in, addon, datapack, or generic
 * {@code #ecera:gas_fuel}) from a parameterized tank into a parameterized FE buffer while strictly
 * preserving the original stored {@code fluidId} and preventing tank mixing between distinct fluids.
 * Uses exact combustion chamber accounting ({@code pendingFe}) so zero FE is lost across fractional
 * mB/t burn rates.
 */
public class GasGeneratorEngine {

    /** Default gas fuel tank capacity in mB. */
    public static final int GAS_TANK_CAPACITY_MB = EceraConfigDefaults.GAS_GENERATOR_TANK_CAPACITY_MB;

    /** Default internal FE storage buffer capacity. */
    public static final double FE_CAPACITY = EceraConfigDefaults.GAS_GENERATOR_FE_CAPACITY;

    /** Default output voltage tier (Tier 2 = MV = 512 FE/t packet limit). */
    public static final int OUTPUT_TIER = EceraConfigDefaults.GAS_GENERATOR_OUTPUT_TIER;

    private static final double EPSILON = 1e-12;

    private record FuelRates(int fePerBucket, int fePerTick) {}

    private final int tankCapacityMb;
    private final double bufferCapacity;
    private final int outputTier;
    private final Map<String, FuelRates> fuelOverrides = new HashMap<>();

    private GasFuelDefinition currentFuelDef;
    private String storedFluidId = "";
    private int gasMb;
    private double pendingFe;
    private double storedFe;
    private double lastTickGeneratedFe;
    private boolean active;

    /** Creates a default Gas Generator engine (16,000 mB tank, 64,000 FE buffer, Tier 2 MV). */
    public GasGeneratorEngine() {
        this(GAS_TANK_CAPACITY_MB, FE_CAPACITY, OUTPUT_TIER);
    }

    /**
     * Creates a parameterized Gas Generator engine for custom/higher-tier addon generators.
     *
     * @param tankCapacityMb internal gas tank capacity in mB ({@code > 0})
     * @param bufferCapacity     internal FE buffer capacity ({@code > 0})
     * @param outputTier     output voltage tier ({@code >= 1})
     */
    public GasGeneratorEngine(int tankCapacityMb, double bufferCapacity, int outputTier) {
        if (tankCapacityMb <= 0) {
            throw new IllegalArgumentException("tankCapacityMb must be > 0");
        }
        if (!Double.isFinite(bufferCapacity) || bufferCapacity <= 0.0) {
            throw new IllegalArgumentException("bufferCapacity must be finite and > 0");
        }
        if (outputTier < 1) {
            throw new IllegalArgumentException("outputTier must be >= 1");
        }
        this.tankCapacityMb = tankCapacityMb;
        this.bufferCapacity = bufferCapacity;
        this.outputTier = outputTier;
    }

    /** Returns this engine's configured gas tank capacity in mB. */
    public int tankCapacityMb() {
        return tankCapacityMb;
    }

    /** Returns this engine's configured FE buffer capacity. */
    public double bufferCapacity() {
        return bufferCapacity;
    }

    /** Returns this engine's configured output voltage tier. */
    public int outputTier() {
        return outputTier;
    }

    /** Overrides the FE/bucket energy density and FE/t burn rate for a legacy {@link GasFuelSpec}. */
    public void configureFuel(GasFuelSpec fuel, int fePerBucket, int fePerTick) {
        Objects.requireNonNull(fuel, "fuel");
        configureFuel(fuel.toDefinition().id(), fePerBucket, fePerTick);
    }

    /** Overrides the FE/bucket energy density and FE/t burn rate for any fuel definition ID. */
    public void configureFuel(String definitionId, int fePerBucket, int fePerTick) {
        Objects.requireNonNull(definitionId, "definitionId");
        fuelOverrides.put(
                definitionId,
                new FuelRates(Math.max(1, fePerBucket), Math.max(1, fePerTick)));
    }

    /** Returns the configured FE per 1,000 mB bucket for a legacy {@link GasFuelSpec}. */
    public int fePerBucket(GasFuelSpec fuel) {
        Objects.requireNonNull(fuel, "fuel");
        return fePerBucket(fuel.toDefinition());
    }

    /** Returns the configured FE per 1,000 mB bucket for any {@link GasFuelDefinition}. */
    public int fePerBucket(GasFuelDefinition fuel) {
        Objects.requireNonNull(fuel, "fuel");
        FuelRates override = fuelOverrides.get(fuel.id());
        if (override != null) {
            return override.fePerBucket();
        }
        if (!fuel.fluidId().isEmpty()) {
            FuelRates byFluid = fuelOverrides.get(fuel.fluidId());
            if (byFluid != null) {
                return byFluid.fePerBucket();
            }
        }
        return fuel.fePerBucket();
    }

    /** Returns the configured FE/t output rate for a legacy {@link GasFuelSpec}. */
    public int fePerTick(GasFuelSpec fuel) {
        Objects.requireNonNull(fuel, "fuel");
        return fePerTick(fuel.toDefinition());
    }

    /** Returns the configured FE/t output rate for any {@link GasFuelDefinition}. */
    public int fePerTick(GasFuelDefinition fuel) {
        Objects.requireNonNull(fuel, "fuel");
        FuelRates override = fuelOverrides.get(fuel.id());
        if (override != null) {
            return override.fePerTick();
        }
        if (!fuel.fluidId().isEmpty()) {
            FuelRates byFluid = fuelOverrides.get(fuel.fluidId());
            if (byFluid != null) {
                return byFluid.fePerTick();
            }
        }
        return fuel.fePerTick();
    }

    /** Returns the configured exact FE per 1 mB for a legacy {@link GasFuelSpec}. */
    public double fePerMb(GasFuelSpec fuel) {
        return fePerBucket(fuel) / 1_000.0;
    }

    /** Returns the configured exact FE per 1 mB for any {@link GasFuelDefinition}. */
    public double fePerMb(GasFuelDefinition fuel) {
        return fePerBucket(fuel) / 1_000.0;
    }

    /**
     * Advances the Gas Generator by one tick without charging an internal battery slot.
     *
     * @return FE generated during this tick
     */
    public double tick() {
        return tick(null);
    }

    /**
     * Advances the Gas Generator by one tick: burns fuel into the FE buffer (only up to available
     * buffer room) and optionally charges the internal charging slot prior to grid draw.
     *
     * @param chargeSlot optional electric item charging slot (may be {@code null})
     * @return FE generated from fuel combustion during this tick
     */
    public double tick(ChargeSink chargeSlot) {
        double generated = 0.0;
        if (currentFuelDef != null && storedFe < bufferCapacity - EPSILON) {
            double fePerMb = fePerMb(currentFuelDef);
            double totalAvailableFe = pendingFe + gasMb * fePerMb;
            double room = bufferCapacity - storedFe;
            double desiredFe = Math.min(fePerTick(currentFuelDef), room);
            double actualFe = Math.min(desiredFe, totalAvailableFe);

            if (actualFe > EPSILON) {
                if (pendingFe + EPSILON < actualFe) {
                    double deficitFe = actualFe - pendingFe;
                    int mbNeeded = (int) Math.ceil((deficitFe / fePerMb) - EPSILON);
                    mbNeeded = Math.min(mbNeeded, gasMb);
                    gasMb -= mbNeeded;
                    pendingFe += mbNeeded * fePerMb;
                }
                pendingFe = Math.max(0.0, pendingFe - actualFe);
                if (pendingFe < EPSILON) {
                    pendingFe = 0.0;
                }
                storedFe = Math.min(bufferCapacity, storedFe + actualFe);
                generated = actualFe;
            }

            if (gasMb == 0 && pendingFe <= EPSILON) {
                pendingFe = 0.0;
                currentFuelDef = null;
                storedFluidId = "";
            }
        }

        this.lastTickGeneratedFe = generated;
        this.active = generated > EPSILON;

        if (chargeSlot != null && storedFe > 0.0) {
            chargeSlot(chargeSlot);
        }
        return generated;
    }

    /**
     * Charges an electric item slot using up to {@link #offeredEnergy()} at {@link #outputTier()}.
     *
     * @param sink target charging slot
     * @return actual FE transferred
     */
    public double chargeSlot(ChargeSink sink) {
        Objects.requireNonNull(sink, "sink");
        double offer = offeredEnergy();
        if (offer <= 0.0) {
            return 0.0;
        }
        double raw = sink.charge(offer, outputTier);
        double accepted = (!Double.isFinite(raw) || raw <= 0.0) ? 0.0 : Math.min(raw, offer);
        storedFe = Math.max(0.0, storedFe - accepted);
        return accepted;
    }

    private int ioUpgrades;

    /** Updates the shared cable and charging-slot rate. Generation is independent of this count. */
    public void setIoUpgrades(int count) {
        ioUpgrades = Math.min(4, Math.max(0, count));
    }

    /** Returns the maximum aggregate output in FE per tick. */
    public double outputLimit() {
        return SolarTier.outputLimit(outputTier) * (1L << (2 * ioUpgrades));
    }

    /** Returns FE available for grid emission this tick: {@code min(storedFe, outputLimit())}. */
    public double offeredEnergy() {
        return Math.min(storedFe, outputLimit());
    }

    /**
     * Draws energy for the power grid, strictly clamping storage {@code >= 0}.
     *
     * @param amount requested FE
     * @return actual FE drawn
     */
    public double drawEnergy(double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double drawn = Math.min(storedFe, amount);
        storedFe = Math.max(0.0, storedFe - drawn);
        return drawn;
    }

    /**
     * Fills a legacy built-in {@link GasFuelSpec} into the tank.
     */
    public int fillGas(GasFuelSpec fuel, int amountMb, boolean simulate) {
        if (fuel == null) {
            return 0;
        }
        return fillGas(fuel.toDefinition(), fuel.fluidId(), amountMb, simulate);
    }

    /**
     * Fills a {@link ResolvedGasFuel} into the tank while strictly preserving its original fluid ID.
     */
    public int fillGas(ResolvedGasFuel resolved, int amountMb, boolean simulate) {
        if (resolved == null) {
            return 0;
        }
        return fillGas(resolved.definition(), resolved.fluidId(), amountMb, simulate);
    }

    /**
     * Fills any combustible gas fuel into the tank while strictly preserving {@code actualFluidId}.
     * Refuses mixing a different fluid while fuel or combustion-chamber energy remains.
     *
     * @param fuel          matched fuel definition supplying burn parameters
     * @param actualFluidId exact original fluid registry ID (never overwritten by fallback ID)
     * @param amountMb      volume to insert in mB
     * @param simulate      if {@code true}, computes accepted mB without mutating state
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
        boolean hasFuel = gasMb > 0 || pendingFe > EPSILON;
        if (hasFuel && !storedFluidId.isEmpty() && !storedFluidId.equals(effectiveFluidId)) {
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
     * Drains uncombusted gas from the tank.
     *
     * @param maxDrainMb maximum mB to drain
     * @param simulate   if {@code true}, computes drained mB without mutating state
     * @return drained mB
     */
    public int drainGas(int maxDrainMb, boolean simulate) {
        if (maxDrainMb <= 0 || gasMb <= 0) {
            return 0;
        }
        int drained = Math.min(gasMb, maxDrainMb);
        if (!simulate) {
            gasMb -= drained;
            if (gasMb == 0 && pendingFe <= EPSILON) {
                pendingFe = 0.0;
                currentFuelDef = null;
                storedFluidId = "";
            }
        }
        return drained;
    }

    /**
     * Returns the legacy {@link GasFuelSpec} if the active fluid is one of the 3 built-in fluids,
     * or {@code null} when empty or burning a third-party/custom fuel.
     */
    public GasFuelSpec currentFuel() {
        if (currentFuelDef == null) {
            return null;
        }
        if (!storedFluidId.isEmpty()) {
            return GasFuelSpec.byFluidId(storedFluidId).orElse(null);
        }
        return currentFuelDef.legacySpec();
    }

    /** Returns the active {@link GasFuelDefinition}, or {@code null} when completely empty. */
    public GasFuelDefinition currentFuelDefinition() {
        return currentFuelDef;
    }

    /**
     * Returns the exact original fluid registry ID currently in the tank (or empty string if empty).
     * Never silently substituted with {@code ecera:water_gas}.
     */
    public String storedFluidId() {
        return (gasMb > 0 || pendingFe > EPSILON) ? storedFluidId : "";
    }

    /** Returns integer gas volume remaining in the tank ({@code 0..tankCapacityMb()}). */
    public int gasMb() {
        return gasMb;
    }

    /** Returns remaining combustion-chamber FE from the last drawn mB (for exact persistence). */
    public double pendingFe() {
        return pendingFe;
    }

    /** Returns remaining fractional mB in the combustion chamber in {@code [0.0, 1.0)}. */
    public double fractionalMbRemaining() {
        if (currentFuelDef == null || pendingFe <= 0.0) {
            return 0.0;
        }
        return pendingFe / fePerMb(currentFuelDef);
    }

    /** Returns total remaining FE potential across both tank and combustion chamber. */
    public double totalRemainingPotentialFe() {
        if (currentFuelDef == null) {
            return 0.0;
        }
        return pendingFe + gasMb * fePerMb(currentFuelDef);
    }

    /** Returns current FE stored in the internal buffer. */
    public double storedFe() {
        return storedFe;
    }

    /** Sets stored FE clamped to {@code [0, bufferCapacity()]}. */
    public void setStoredEu(double fe) {
        if (!Double.isFinite(fe) || fe <= 0.0) {
            this.storedFe = 0.0;
        } else {
            this.storedFe = Math.min(bufferCapacity, fe);
        }
    }

    /** Returns FE produced from gas combustion on the most recent tick. */
    public double lastTickGeneratedFe() {
        return lastTickGeneratedFe;
    }

    /** Returns {@code true} if fuel was combusted on the most recent tick. */
    public boolean isActive() {
        return active;
    }

    /**
     * Restores only the fluid tank portion of state using a legacy {@link GasFuelSpec}.
     */
    public void restoreTankState(GasFuelSpec fuel, int gasMb) {
        restoreTankState(fuel == null ? null : fuel.toDefinition(), fuel == null ? "" : fuel.fluidId(), gasMb);
    }

    /**
     * Restores only the fluid tank portion of state (e.g. during Transfer API transaction rollback),
     * preserving any combustion-chamber {@code pendingFe} and exact {@code actualFluidId}.
     */
    public void restoreTankState(GasFuelDefinition fuel, String actualFluidId, int gasMb) {
        int clampedGas = Math.max(0, Math.min(tankCapacityMb, gasMb));
        String effectiveFluidId =
                (actualFluidId == null || actualFluidId.isBlank())
                        ? (fuel != null ? (fuel.fluidId().isEmpty() ? fuel.id() : fuel.fluidId()) : "")
                        : actualFluidId.trim();
        if (fuel != null && clampedGas > 0) {
            this.currentFuelDef = fuel;
            this.storedFluidId = effectiveFluidId;
            this.gasMb = clampedGas;
        } else {
            this.gasMb = 0;
            if (this.pendingFe <= EPSILON) {
                this.pendingFe = 0.0;
                this.currentFuelDef = null;
                this.storedFluidId = "";
            }
        }
    }

    /**
     * Restores persisted generator state using a legacy {@link GasFuelSpec}.
     */
    public void restoreState(GasFuelSpec fuel, int gasMb, double pendingFe, double storedFe) {
        restoreState(
                fuel == null ? null : fuel.toDefinition(),
                fuel == null ? "" : fuel.fluidId(),
                gasMb,
                pendingFe,
                storedFe);
    }

    /**
     * Restores persisted generator state from NBT/serialization while preserving the exact saved
     * {@code actualFluidId}.
     */
    public void restoreState(
            GasFuelDefinition fuel,
            String actualFluidId,
            int gasMb,
            double pendingFe,
            double storedFe) {
        setStoredEu(storedFe);
        int clampedGas = Math.max(0, Math.min(tankCapacityMb, gasMb));
        double clampedPending = (fuel != null && Double.isFinite(pendingFe) && pendingFe > 0.0)
                ? Math.min(pendingFe, fePerMb(fuel))
                : 0.0;
        String effectiveFluidId =
                (actualFluidId == null || actualFluidId.isBlank())
                        ? (fuel != null ? (fuel.fluidId().isEmpty() ? fuel.id() : fuel.fluidId()) : "")
                        : actualFluidId.trim();
        if (fuel != null && (clampedGas > 0 || clampedPending > EPSILON)) {
            this.currentFuelDef = fuel;
            this.storedFluidId = effectiveFluidId;
            this.gasMb = clampedGas;
            this.pendingFe = clampedPending;
        } else {
            this.currentFuelDef = null;
            this.storedFluidId = "";
            this.gasMb = 0;
            this.pendingFe = 0.0;
        }
        this.lastTickGeneratedFe = 0.0;
        this.active = false;
    }
}
