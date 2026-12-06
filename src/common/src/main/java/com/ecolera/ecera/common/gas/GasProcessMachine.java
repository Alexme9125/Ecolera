package com.ecolera.ecera.common.gas;

import java.util.Locale;
import java.util.Optional;

/**
 * Clean-gas processing machine types supported by {@link GasProcessRegistry}.
 */
public enum GasProcessMachine {
    WATER_GAS_MACHINE("water_gas_machine"),
    CULTURE_INCUBATOR("culture_incubator"),
    ORGANIC_FERMENTER("organic_fermenter");

    private final String serializedName;

    GasProcessMachine(String serializedName) {
        this.serializedName = serializedName;
    }

    /** Returns the canonical lowercase identifier used in JSON recipes ({@code "machine"}). */
    public String serializedName() {
        return serializedName;
    }

    /** Parses a machine identifier from datapack JSON (case-insensitive, supports short aliases). */
    public static Optional<GasProcessMachine> fromName(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        int colon = normalized.indexOf(':');
        if (colon >= 0) {
            normalized = normalized.substring(colon + 1);
        }
        return switch (normalized) {
            case "water_gas_machine", "water_gas" -> Optional.of(WATER_GAS_MACHINE);
            case "culture_incubator", "culture" -> Optional.of(CULTURE_INCUBATOR);
            case "organic_fermenter", "fermenter" -> Optional.of(ORGANIC_FERMENTER);
            default -> Optional.empty();
        };
    }
}
