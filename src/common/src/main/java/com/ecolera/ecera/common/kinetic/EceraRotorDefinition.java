package com.ecolera.ecera.common.kinetic;

import java.util.Objects;

/**
 * Open, immutable specification for any kinetic rotor supported by Ecolera's Advanced Wind and
 * Water Kinetic Generators.
 *
 * <p>Unlike {@link RotorSpec}, this definition supports arbitrary third-party item IDs and full
 * {@code namespace:path} 3D blade textures (not restricted to the {@code mhera} namespace).
 *
 * @param id              unique namespaced rotor definition ID (e.g. {@code "mhera:carbon_rotor"})
 * @param itemId          full namespaced item registry ID (e.g. {@code "myaddon:titanium_rotor"})
 * @param rating          efficiency rating percentage (e.g. {@code 70..200})
 * @param windDiameter    wind rotor diameter in blocks (e.g. {@code 5..15})
 * @param waterDiameter   water rotor diameter in blocks (e.g. {@code 4..12})
 * @param bladeWidth      3D model blade width in pixels (e.g. {@code 8..16})
 * @param maxDurability   max durability in running seconds at 1.0x wear ({@code 0} = unbreakable)
 * @param maxSafeWind     maximum safe wind strength in MCW ({@code 0} = no over-wind penalty)
 * @param waterAllowed    whether this rotor may be installed in Water Kinetic Generators
 * @param textureLocation full {@code namespace:path} texture location for 3D blade rendering
 */
public record EceraRotorDefinition(
        String id,
        String itemId,
        int rating,
        int windDiameter,
        int waterDiameter,
        int bladeWidth,
        int maxDurability,
        int maxSafeWind,
        boolean waterAllowed,
        String textureLocation
) {

    public EceraRotorDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(textureLocation, "textureLocation");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (itemId.isBlank()) {
            throw new IllegalArgumentException("itemId must not be blank");
        }
        if (rating <= 0) {
            throw new IllegalArgumentException("rating must be > 0");
        }
        if (windDiameter <= 0) {
            throw new IllegalArgumentException("windDiameter must be > 0");
        }
        if (waterDiameter <= 0) {
            throw new IllegalArgumentException("waterDiameter must be > 0");
        }
        if (bladeWidth <= 0) {
            throw new IllegalArgumentException("bladeWidth must be > 0");
        }
        if (maxDurability < 0) {
            throw new IllegalArgumentException("maxDurability must be >= 0");
        }
        if (maxSafeWind < 0) {
            throw new IllegalArgumentException("maxSafeWind must be >= 0");
        }
        if (textureLocation.isBlank()) {
            throw new IllegalArgumentException("textureLocation must not be blank");
        }
        id = id.trim();
        itemId = itemId.trim();
        textureLocation = textureLocation.trim();
    }

    /** Returns nominal continuous operating lifespan in hours at 1.0x wear. */
    public double nominalLifespanHours() {
        return maxDurability / 3600.0;
    }

    /** Computes remaining durability percentage in {@code [0.0, 100.0]}. */
    public double remainingPercent(int remainingDurability) {
        if (maxDurability <= 0) {
            return 100.0;
        }
        if (remainingDurability <= 0) {
            return 0.0;
        }
        if (remainingDurability >= maxDurability) {
            return 100.0;
        }
        return (remainingDurability * 100.0) / maxDurability;
    }

    /** Estimates remaining real-time hours at a given wear multiplier. */
    public double estimatedRemainingHours(int remainingDurability, double wearMultiplier) {
        if (maxDurability <= 0 || remainingDurability <= 0 || wearMultiplier <= 0.0 || !Double.isFinite(wearMultiplier)) {
            return 0.0;
        }
        int clamped = Math.min(remainingDurability, maxDurability);
        return (clamped / wearMultiplier) / 3600.0;
    }

    /** Tests whether wind strength exceeds this rotor's maximum safe MCW limit. */
    public boolean isOverWind(double windStrengthMcw) {
        return maxSafeWind > 0 && Double.isFinite(windStrengthMcw) && windStrengthMcw > maxSafeWind;
    }

    /** Returns the diameter in blocks for either wind or water kinetic generators. */
    public int diameter(boolean water) {
        return water ? waterDiameter : windDiameter;
    }

    /** Returns the namespace portion of {@link #textureLocation()} (defaults to {@code "minecraft"}). */
    public String textureNamespace() {
        int colon = textureLocation.indexOf(':');
        return colon > 0 ? textureLocation.substring(0, colon) : "minecraft";
    }

    /** Returns the path portion of {@link #textureLocation()}. */
    public String texturePath() {
        int colon = textureLocation.indexOf(':');
        return colon >= 0 ? textureLocation.substring(colon + 1) : textureLocation;
    }

    /** Returns the matching legacy {@link RotorSpec}, or {@code null} for custom addon rotors. */
    public RotorSpec legacySpec() {
        return RotorSpec.byItemId(itemId).orElse(null);
    }
}
