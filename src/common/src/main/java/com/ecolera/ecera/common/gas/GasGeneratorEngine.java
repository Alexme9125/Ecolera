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
 * {@code #ecera:gas_fuel}) from a parameterized tank into a parameterized EU buffer while strictly
 * preserving the original stored {@code fluidId} and preventing tank mixing between distinct fluids.
 * Uses exact combustion chamber accounting ({@code pendingEu}) so zero EU is lost across fractional
 * mB/t burn rates.
 */
public class GasGeneratorEngine {

    /** Default gas fuel tank capacity in mB. */
    public static final int GAS_TANK_CAPACITY_MB = EceraConfigDefaults.GAS_GENERATOR_TANK_CAPACITY_MB;

    /** Default internal EU storage buffer capacity. */
    public static final double EU_CAPACITY = EceraConfigDefaults.GAS_GENERATOR_EU_CAPACITY;

    /** Default output voltage tier (Tier 2 = MV = 128 EU/t packet limit). */
    public static final int OUTPUT_TIER = EceraConfigDefaults.GAS_GENERATOR_OUTPUT_TIER;

    private static final double EPSILON = 1e-12;

    private record FuelRates(int euPerBucket, int euPerTick) {}

    private final int tankCapacityMb;
    private final double euCapacity;
    private final int outputTier;
    private final Map<String, FuelRates> fuelOverrides = new HashMap<>();

    private GasFuelDefinition currentFuelDef;
    private String storedFluidId = "";
    private int gasMb;
    private double pendingEu;
    private double storedEu;
    private double lastTickGeneratedEu;
    private boolean active;

    /** Creates a default Gas Generator engine (16,000 mB tank, 16,000 EU buffer, Tier 2 MV). */
    public GasGeneratorEngine() {
        this(GAS_TANK_CAPACITY_MB, EU_CAPACITY, OUTPUT_TIER);
    }

    /**
     * Creates a parameterized Gas Generator engine for custom/higher-tier addon generators.
     *
     * @param tankCapacityMb internal gas tank capacity in mB ({@code > 0})
     * @param euCapacity     internal EU buffer capacity ({@code > 0})
     * @param outputTier     output voltage tier ({@code >= 1})
     */
    public GasGeneratorEngine(int tankCapacityMb, double euCapacity, int outputTier) {
        if (tankCapacityMb <= 0) {
            throw new IllegalArgumentException("tankCapacityMb must be > 0");
        }
        if (!Double.isFinite(euCapacity) || euCapacity <= 0.0) {
            throw new IllegalArgumentException("euCapacity must be finite and > 0");
        }
        if (outputTier < 1) {
            throw new IllegalArgumentException("outputTier must be >= 1");
        }
        this.tankCapacityMb = tankCapacityMb;
        this.euCapacity = euCapacity;
        this.outputTier = outputTier;
    }

    /** Returns this engine's configured gas tank capacity in mB. */
    public int tankCapacityMb() {
        return tankCapacityMb;
    }

    /** Returns this engine's configured EU buffer capacity. */
    public double euCapacity() {
        return euCapacity;
    }

    /** Returns this engine's configured output voltage tier. */
    public int outputTier() {
        return outputTier;
    }

    /** Overrides the EU/bucket energy density and EU/t burn rate for a legacy {@link GasFuelSpec}. */
    public void configureFuel(GasFuelSpec fuel, int euPerBucket, int euPerTick) {
        Objects.requireNonNull(fuel, "fuel");
        configureFuel(fuel.toDefinition().id(), euPerBucket, euPerTick);
    }

    /** Overrides the EU/bucket energy density and EU/t burn rate for any fuel definition ID. */
    public void configureFuel(String definitionId, int euPerBucket, int euPerTick) {
        Objects.requireNonNull(definitionId, "definitionId");
        fuelOverrides.put(
                definitionId,
                new FuelRates(Math.max(1, euPerBucket), Math.max(1, euPerTick)));
    }

    /** Returns the configured EU per 1,000 mB bucket for a legacy {@link GasFuelSpec}. */
    public int euPerBucket(GasFuelSpec fuel) {
        Objects.requireNonNull(fuel, "fuel");
        return euPerBucket(fuel.toDefinition());
    }

    /** Returns the configured EU per 1,000 mB bucket for any {@link GasFuelDefinition}. */
    public int euPerBucket(GasFuelDefinition fuel) {
        Objects.requireNonNull(fuel, "fuel");
        FuelRates override = fuelOverrides.get(fuel.id());
        if (override != null) {
            return override.euPerBucket();
        }
        if (!fuel.fluidId().isEmpty()) {
            FuelRates byFluid = fuelOverrides.get(fuel.fluidId());
            if (byFluid != null) {
                return byFluid.euPerBucket();
            }
        }
        return fuel.euPerBucket();
    }

    /** Returns the configured EU/t output rate for a legacy {@link GasFuelSpec}. */
    public int euPerTick(GasFuelSpec fuel) {
        Objects.requireNonNull(fuel, "fuel");
        return euPerTick(fuel.toDefinition());
    }

    /** Returns the configured EU/t output rate for any {@link GasFuelDefinition}. */
    public int euPerTick(GasFuelDefinition fuel) {
        Objects.requireNonNull(fuel, "fuel");
        FuelRates override = fuelOverrides.get(fuel.id());
        if (override != null) {
            return override.euPerTick();
        }
        if (!fuel.fluidId().isEmpty()) {
            FuelRates byFluid = fuelOverrides.get(fuel.fluidId());
            if (byFluid != null) {
                return byFluid.euPerTick();
            }
        }
        return fuel.euPerTick();
    }

    /** Returns the configured exact EU per 1 mB for a legacy {@link GasFuelSpec}. */
    public double euPerMb(GasFuelSpec fuel) {
        return euPerBucket(fuel) / 1_000.0;
    }

    /** Returns the configured exact EU per 1 mB for any {@link GasFuelDefinition}. */
    public double euPerMb(GasFuelDefinition fuel) {
        return euPerBucket(fuel) / 1_000.0;
    }

    /**
     * Advances the Gas Generator by one tick without charging an internal battery slot.
     *
     * @return EU generated during this tick
     */
    public double tick() {
        return tick(null);
    }

    /**
     * Advances the Gas Generator by one tick: burns fuel into the EU buffer (only up to available
     * buffer room) and optionally charges the internal charging slot prior to grid draw.
     *
     * @param chargeSlot optional electric item charging slot (may be {@code null})
     * @return EU generated from fuel combustion during this tick
     */
    public double tick(ChargeSink chargeSlot) {
        double generated = 0.0;
        if (currentFuelDef != null && storedEu < euCapacity - EPSILON) {
            double euPerMb = euPerMb(currentFuelDef);
            double totalAvailableEu = pendingEu + gasMb * euPerMb;
            double room = euCapacity - storedEu;
            double desiredEu = Math.min(euPerTick(currentFuelDef), room);
            double actualEu = Math.min(desiredEu, totalAvailableEu);

            if (actualEu > EPSILON) {
                if (pendingEu + EPSILON < actualEu) {
                    double deficitEu = actualEu - pendingEu;
                    int mbNeeded = (int) Math.ceil((deficitEu / euPerMb) - EPSILON);
                    mbNeeded = Math.min(mbNeeded, gasMb);
                    gasMb -= mbNeeded;
                    pendingEu += mbNeeded * euPerMb;
                }
                pendingEu = Math.max(0.0, pendingEu - actualEu);
                if (pendingEu < EPSILON) {
                    pendingEu = 0.0;
                }
                storedEu = Math.min(euCapacity, storedEu + actualEu);
                generated = actualEu;
            }

            if (gasMb == 0 && pendingEu <= EPSILON) {
                pendingEu = 0.0;
                currentFuelDef = null;
                storedFluidId = "";
            }
        }

        this.lastTickGeneratedEu = generated;
        this.active = generated > EPSILON;

        if (chargeSlot != null && storedEu > 0.0) {
            chargeSlot(chargeSlot);
        }
        return generated;
    }

    /**
     * Charges an electric item slot using up to {@link #offeredEnergy()} at {@link #outputTier()}.
     *
     * @param sink target charging slot
     * @return actual EU transferred
     */
    public double chargeSlot(ChargeSink sink) {
        Objects.requireNonNull(sink, "sink");
        double offer = offeredEnergy();
        if (offer <= 0.0) {
            return 0.0;
        }
        double raw = sink.charge(offer, outputTier);
        double accepted = (!Double.isFinite(raw) || raw <= 0.0) ? 0.0 : Math.min(raw, offer);
        storedEu = Math.max(0.0, storedEu - accepted);
        return accepted;
    }

    /** Returns this generator's single-packet EU output limit for {@link #outputTier()}. */
    public double packetSize() {
        return SolarTier.packetSize(outputTier);
    }

    /** Returns EU available for grid emission this tick: {@code min(storedEu, packetSize())}. */
    public double offeredEnergy() {
        return Math.min(storedEu, packetSize());
    }

    /**
     * Draws energy for the power grid, strictly clamping storage {@code >= 0}.
     *
     * @param amount requested EU
     * @return actual EU drawn
     */
    public double drawEnergy(double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double drawn = Math.min(storedEu, amount);
        storedEu = Math.max(0.0, storedEu - drawn);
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
        boolean hasFuel = gasMb > 0 || pendingEu > EPSILON;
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
            if (gasMb == 0 && pendingEu <= EPSILON) {
                pendingEu = 0.0;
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
        return (gasMb > 0 || pendingEu > EPSILON) ? storedFluidId : "";
    }

    /** Returns integer gas volume remaining in the tank ({@code 0..tankCapacityMb()}). */
    public int gasMb() {
        return gasMb;
    }

    /** Returns remaining combustion-chamber EU from the last drawn mB (for exact persistence). */
    public double pendingEu() {
        return pendingEu;
    }

    /** Returns remaining fractional mB in the combustion chamber in {@code [0.0, 1.0)}. */
    public double fractionalMbRemaining() {
        if (currentFuelDef == null || pendingEu <= 0.0) {
            return 0.0;
        }
        return pendingEu / euPerMb(currentFuelDef);
    }

    /** Returns total remaining EU potential across both tank and combustion chamber. */
    public double totalRemainingPotentialEu() {
        if (currentFuelDef == null) {
            return 0.0;
        }
        return pendingEu + gasMb * euPerMb(currentFuelDef);
    }

    /** Returns current EU stored in the internal buffer. */
    public double storedEu() {
        return storedEu;
    }

    /** Sets stored EU clamped to {@code [0, euCapacity()]}. */
    public void setStoredEu(double eu) {
        if (!Double.isFinite(eu) || eu <= 0.0) {
            this.storedEu = 0.0;
        } else {
            this.storedEu = Math.min(euCapacity, eu);
        }
    }

    /** Returns EU produced from gas combustion on the most recent tick. */
    public double lastTickGeneratedEu() {
        return lastTickGeneratedEu;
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
     * preserving any combustion-chamber {@code pendingEu} and exact {@code actualFluidId}.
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
            if (this.pendingEu <= EPSILON) {
                this.pendingEu = 0.0;
                this.currentFuelDef = null;
                this.storedFluidId = "";
            }
        }
    }

    /**
     * Restores persisted generator state using a legacy {@link GasFuelSpec}.
     */
    public void restoreState(GasFuelSpec fuel, int gasMb, double pendingEu, double storedEu) {
        restoreState(
                fuel == null ? null : fuel.toDefinition(),
                fuel == null ? "" : fuel.fluidId(),
                gasMb,
                pendingEu,
                storedEu);
    }

    /**
     * Restores persisted generator state from NBT/serialization while preserving the exact saved
     * {@code actualFluidId}.
     */
    public void restoreState(
            GasFuelDefinition fuel,
            String actualFluidId,
            int gasMb,
            double pendingEu,
            double storedEu) {
        setStoredEu(storedEu);
        int clampedGas = Math.max(0, Math.min(tankCapacityMb, gasMb));
        double clampedPending = (fuel != null && Double.isFinite(pendingEu) && pendingEu > 0.0)
                ? Math.min(pendingEu, euPerMb(fuel))
                : 0.0;
        String effectiveFluidId =
                (actualFluidId == null || actualFluidId.isBlank())
                        ? (fuel != null ? (fuel.fluidId().isEmpty() ? fuel.id() : fuel.fluidId()) : "")
                        : actualFluidId.trim();
        if (fuel != null && (clampedGas > 0 || clampedPending > EPSILON)) {
            this.currentFuelDef = fuel;
            this.storedFluidId = effectiveFluidId;
            this.gasMb = clampedGas;
            this.pendingEu = clampedPending;
        } else {
            this.currentFuelDef = null;
            this.storedFluidId = "";
            this.gasMb = 0;
            this.pendingEu = 0.0;
        }
        this.lastTickGeneratedEu = 0.0;
        this.active = false;
    }
}
