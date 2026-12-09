package com.ecolera.ecera.common.gas;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Combustible gas fuels supported by the Gas Furnace and Gas Generator.
 */
public enum GasFuelSpec {

    /** Water Gas ({@code ecc2:water_gas}): 10,000 EU per 1,000 mB (10 EU/mB) at 32 EU/t. */
    WATER_GAS(
            EceraIds.WATER_GAS_ID,
            EceraIds.COMMON_TAG_WATER_GAS,
            EceraConfigDefaults.WATER_GAS_EU_PER_BUCKET,
            EceraConfigDefaults.WATER_GAS_GEN_EU_PER_TICK
    ),

    /** Natural Gas ({@code ecc2:natural_gas}): 10,000 EU per 1,000 mB (10 EU/mB) at 64 EU/t. */
    NATURAL_GAS(
            EceraIds.NATURAL_GAS_ID,
            EceraIds.COMMON_TAG_NATURAL_GAS,
            EceraConfigDefaults.NATURAL_GAS_EU_PER_BUCKET,
            EceraConfigDefaults.NATURAL_GAS_GEN_EU_PER_TICK
    ),

    /** Machinera Biogas ({@code mhera:biogas}): 16,000 EU per 1,000 mB (16 EU/mB) at 32 EU/t. */
    BIOGAS(
            EceraIds.MHERA_BIOGAS_ID,
            EceraIds.COMMON_TAG_BIOGAS,
            EceraConfigDefaults.BIOGAS_EU_PER_BUCKET,
            EceraConfigDefaults.BIOGAS_GEN_EU_PER_TICK
    ),

    /** Machinera Hydrogen ({@code mhera:hydrogen}): 6,000 EU per 1,000 mB (6 EU/mB) at 64 EU/t. */
    HYDROGEN(
            EceraIds.MHERA_HYDROGEN_ID,
            EceraIds.COMMON_TAG_HYDROGEN,
            EceraConfigDefaults.HYDROGEN_EU_PER_BUCKET,
            EceraConfigDefaults.HYDROGEN_GEN_EU_PER_TICK
    );

    private static final Map<String, GasFuelSpec> BY_FLUID_ID;

    static {
        Map<String, GasFuelSpec> map = new HashMap<>();
        for (GasFuelSpec spec : values()) {
            map.put(spec.fluidId, spec);
        }
        BY_FLUID_ID = Collections.unmodifiableMap(map);
    }

    private final String fluidId;
    private final String commonTagPath;
    private final int euPerBucket;
    private final int euPerTick;

    GasFuelSpec(String fluidId, String commonTagPath, int euPerBucket, int euPerTick) {
        this.fluidId = fluidId;
        this.commonTagPath = commonTagPath;
        this.euPerBucket = euPerBucket;
        this.euPerTick = euPerTick;
    }

    /** Returns the full fluid resource ID (e.g. {@code "ecera:water_gas"} or {@code "mhera:biogas"}). */
    public String fluidId() {
        return fluidId;
    }

    /** Returns the platform-neutral common fluid tag path (e.g. {@code "water_gas"}). */
    public String commonTagPath() {
        return commonTagPath;
    }

    /** Returns total EU generated per 1,000 mB (1 bucket) of this gas. */
    public int euPerBucket() {
        return euPerBucket;
    }

    /** Returns nominal generator output rate in EU/t when burning this gas. */
    public int euPerTick() {
        return euPerTick;
    }

    /** Returns exact EU generated per 1 mB of gas ({@code euPerBucket / 1000.0}). */
    public double euPerMb() {
        return euPerBucket / 1000.0;
    }

    /** Returns nominal mB consumed per tick at full generator output ({@code euPerTick / euPerMb()}). */
    public double mbPerTick() {
        return euPerTick / euPerMb();
    }

    /** Returns the localization key for this built-in fuel's display name. */
    public String displayNameKey() {
        return switch (this) {
            case WATER_GAS -> "gui.ecera.gas.water_gas";
            case NATURAL_GAS -> "gui.ecera.gas.natural_gas";
            case BIOGAS -> "gui.ecera.gas.biogas";
            case HYDROGEN -> "gui.ecera.gas.hydrogen";
        };
    }

    /** Returns the immutable {@link GasFuelDefinition} corresponding to this built-in fuel. */
    public GasFuelDefinition toDefinition() {
        return switch (this) {
            case WATER_GAS -> GasFuelRegistry.WATER_GAS;
            case NATURAL_GAS -> GasFuelRegistry.NATURAL_GAS;
            case BIOGAS -> GasFuelRegistry.BIOGAS;
            case HYDROGEN -> GasFuelRegistry.HYDROGEN;
        };
    }

    /**
     * Resolves an arbitrary fluid ID through {@link GasFuelRegistry#DEFAULT}, strictly preserving
     * the original fluid ID for third-party {@code #ecera:gas_fuel} and addon fluids.
     */
    public static Optional<ResolvedGasFuel> resolvePreservingFluidId(
            String fluidId, String commonNamespace, Predicate<String> hasFluidTag) {
        return GasFuelRegistry.DEFAULT.resolve(fluidId, commonNamespace, hasFluidTag);
    }

    /**
     * Looks up a {@link GasFuelSpec} by its full fluid resource ID.
     *
     * @param fluidId full namespaced fluid ID
     * @return matching fuel spec, or {@link Optional#empty()} if not a supported gas fuel
     */
    public static Optional<GasFuelSpec> byFluidId(String fluidId) {
        if (fluidId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_FLUID_ID.get(fluidId));
    }

    /**
     * Resolves a {@link GasFuelSpec} by exact fluid ID first, then by common fluid tag
     * ({@code water_gas}, {@code natural_gas}, {@code biogas}), and finally falls back to
     * {@link #WATER_GAS} if the fluid belongs to {@code ecc2:gas_fuel}.
     *
     * @param fluidId full namespaced fluid ID
     * @param commonNamespace platform common tag namespace ({@code "c"} or {@code "forge"})
     * @param hasFluidTag predicate evaluated against full tag IDs (without leading {@code '#'})
     * @return matching fuel spec, or {@link Optional#empty()} if not a supported gas fuel
     */
    public static Optional<GasFuelSpec> resolve(
            String fluidId, String commonNamespace, Predicate<String> hasFluidTag) {
        Optional<GasFuelSpec> exact = byFluidId(fluidId);
        if (exact.isPresent()) {
            return exact;
        }
        if (hasFluidTag == null || commonNamespace == null || commonNamespace.isEmpty()) {
            return Optional.empty();
        }
        for (GasFuelSpec spec : values()) {
            if (hasFluidTag.test(EceraIds.commonTag(commonNamespace, spec.commonTagPath))) {
                return Optional.of(spec);
            }
        }
        if (hasFluidTag.test(EceraIds.TAG_GAS_FUEL)) {
            return Optional.of(WATER_GAS);
        }
        return Optional.empty();
    }
}
