package com.ecolera.ecera.common.giant;

import com.ecolera.ecera.common.config.EceraIds;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Generalized fluid tank and per-operation consumption/production specification for a 3x3x3
 * Giant Machine.
 *
 * <p>Replaces the legacy water-only assumption so addon giant machines can consume or produce
 * arbitrary fluids (e.g. coolant, lubricant, sulfuric acid, biogas) via exact fluid ID or tag.
 *
 * @param fluidId        canonical fluid registry ID (e.g. {@code "minecraft:water"}), empty when unused
 * @param fluidTag       optional fluid tag ID without leading {@code '#'} (e.g. {@code "c:coolant"}), empty when unused
 * @param tankCapacityMb internal tank capacity in mB ({@code 0} when unused)
 * @param perOperationMb mB consumed (input) or produced (output) per single operation ({@code 0} when unused)
 */
public record GiantFluidSpec(
        String fluidId,
        String fluidTag,
        int tankCapacityMb,
        int perOperationMb
) {

    /** Sentinel indicating a Giant Machine does not use a fluid tank on this channel. */
    public static final GiantFluidSpec NONE = new GiantFluidSpec("", "", 0, 0);

    /** Wildcard tag token matching any non-empty registered fluid. */
    public static final String ANY_FLUID_WILDCARD = "*";

    public GiantFluidSpec {
        fluidId = fluidId == null ? "" : fluidId.trim();
        fluidTag = normalizeTag(fluidTag);
        if (tankCapacityMb < 0) {
            throw new IllegalArgumentException("tankCapacityMb must be >= 0");
        }
        if (perOperationMb < 0) {
            throw new IllegalArgumentException("perOperationMb must be >= 0");
        }
        if (perOperationMb > 0 && tankCapacityMb < perOperationMb) {
            throw new IllegalArgumentException("tankCapacityMb must be >= perOperationMb");
        }
    }

    /** Creates a standard water fluid specification compatible with the Giant Ore Washing Plant. */
    public static GiantFluidSpec water(int tankCapacityMb, int perOperationMb) {
        if (tankCapacityMb <= 0 || perOperationMb <= 0) {
            return NONE;
        }
        return new GiantFluidSpec(EceraIds.MINECRAFT_WATER_ID, "minecraft:water", tankCapacityMb, perOperationMb);
    }

    /** Creates a wildcard fluid specification accepting any non-empty fluid (e.g. Giant Fluid Recycler). */
    public static GiantFluidSpec any(int tankCapacityMb, int perOperationMb) {
        if (tankCapacityMb <= 0 || perOperationMb <= 0) {
            return NONE;
        }
        return new GiantFluidSpec("", ANY_FLUID_WILDCARD, tankCapacityMb, perOperationMb);
    }

    /** Returns {@code true} if this fluid channel is active. */
    public boolean isPresent() {
        return tankCapacityMb > 0 && perOperationMb > 0 && (!fluidId.isEmpty() || !fluidTag.isEmpty());
    }

    /** Returns {@code true} if this fluid spec accepts any non-empty registered fluid. */
    public boolean isAnyFluid() {
        return isPresent() && ANY_FLUID_WILDCARD.equals(fluidTag);
    }

    /** Returns {@code true} if this fluid spec represents vanilla/tagged water. */
    public boolean isWater() {
        return isPresent() && EceraIds.MINECRAFT_WATER_ID.equals(fluidId);
    }

    /** Returns a copy with an overridden tank capacity (clamped to {@code >= perOperationMb}). */
    public GiantFluidSpec withTankCapacityMb(int newCapacityMb) {
        if (!isPresent()) {
            return NONE;
        }
        return new GiantFluidSpec(fluidId, fluidTag, Math.max(perOperationMb, newCapacityMb), perOperationMb);
    }

    /**
     * Tests whether {@code candidateFluidId} satisfies this fluid specification via exact fluid ID
     * or optional fluid tag.
     */
    public boolean matchesFluid(
            String candidateFluidId, String commonTagNamespace, Predicate<String> hasFluidTag) {
        if (!isPresent() || candidateFluidId == null || candidateFluidId.isEmpty()) {
            return false;
        }
        if (isAnyFluid()) {
            return true;
        }
        if (!fluidId.isEmpty() && fluidId.equals(candidateFluidId)) {
            return true;
        }
        if (hasFluidTag != null) {
            if (!fluidTag.isEmpty() && hasFluidTag.test(fluidTag)) {
                return true;
            }
            if (isWater() && commonTagNamespace != null && !commonTagNamespace.isEmpty()) {
                return hasFluidTag.test("minecraft:water")
                        || hasFluidTag.test(EceraIds.commonTag(commonTagNamespace, EceraIds.COMMON_TAG_WATER));
            }
        }
        return false;
    }

    private static String normalizeTag(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        return trimmed.startsWith("#") ? trimmed.substring(1).trim() : trimmed;
    }
}
