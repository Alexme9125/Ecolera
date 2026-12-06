package com.ecolera.ecera.common.gas;

import java.util.Objects;

/**
 * Result of resolving an arbitrary fluid ID against {@link GasFuelRegistry}.
 *
 * <p>Unlike the legacy enum-only lookup, {@link #fluidId()} <strong>always</strong> preserves the
 * exact fluid registry ID of the fluid being inserted or stored, so third-party fluids matched via
 * {@code #ecera:gas_fuel} or a custom tag are never silently rewritten to {@code ecera:water_gas}.
 *
 * @param definition matched combustible fuel definition supplying burn/smelt rates
 * @param fluidId    exact original fluid registry ID (non-blank)
 */
public record ResolvedGasFuel(GasFuelDefinition definition, String fluidId) {

    public ResolvedGasFuel {
        Objects.requireNonNull(definition, "definition");
        Objects.requireNonNull(fluidId, "fluidId");
        if (fluidId.isBlank()) {
            throw new IllegalArgumentException("fluidId must not be blank");
        }
    }

    /**
     * Returns the legacy {@link GasFuelSpec} if the actual stored fluid matches one of the three
     * built-in fluids, or {@code null} for third-party/custom fluids.
     */
    public GasFuelSpec legacySpec() {
        return GasFuelSpec.byFluidId(fluidId).orElse(null);
    }

    /** Returns the fuel definition ID (e.g. {@code "ecera:water_gas"} or addon ID). */
    public String definitionId() {
        return definition.id();
    }
}
