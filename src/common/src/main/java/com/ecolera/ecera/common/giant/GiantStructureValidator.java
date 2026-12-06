package com.ecolera.ecera.common.giant;

import java.util.Objects;
import java.util.function.Function;

/**
 * Pluggable 3x3x3 multiblock structure validator for Giant Machines.
 *
 * <p>Built-in Giant Machines use {@link #homogeneous(String)} (all 27 blocks must share the same
 * unit block ID). Third-party addons may supply custom validators supporting heterogeneous
 * 3x3x3 layouts (e.g. specialized casings, coils, vents, or distinct controller/core blocks).
 */
@FunctionalInterface
public interface GiantStructureValidator {

    /**
     * Validates whether the 27 coordinates inside {@code bounds} satisfy the multiblock layout.
     *
     * @param bounds    validated 3x3x3 bounding box and bottom-center core coordinate
     * @param facing    outward front face of the multiblock (may be {@code null} when facing-agnostic)
     * @param blockIdAt returns the full block registry ID (e.g. {@code "ecera:giant_macerator_unit"})
     *                  at a world coordinate, or {@code ""} / {@code null} if unloaded/ineligible
     * @return {@code true} iff all 27 blocks conform to this structure
     */
    boolean validate(
            MultiblockBounds bounds,
            BlockFace facing,
            Function<BlockPos3, String> blockIdAt);

    /**
     * Returns {@code true} if this validator expects all 27 blocks to be identical homogeneous unit
     * blocks (allowing fast homogeneous shortcuts).
     */
    default boolean isHomogeneous() {
        return false;
    }

    /**
     * Creates the standard 27-block homogeneous validator requiring every block inside the 3x3x3
     * cube to have block ID {@code requiredBlockId}.
     */
    static GiantStructureValidator homogeneous(String requiredBlockId) {
        Objects.requireNonNull(requiredBlockId, "requiredBlockId");
        if (requiredBlockId.isBlank()) {
            throw new IllegalArgumentException("requiredBlockId must not be blank");
        }
        return new HomogeneousValidator(requiredBlockId);
    }

    /** Default 27-block homogeneous validator. */
    final class HomogeneousValidator implements GiantStructureValidator {

        private final String requiredBlockId;

        HomogeneousValidator(String requiredBlockId) {
            this.requiredBlockId = requiredBlockId;
        }

        public String requiredBlockId() {
            return requiredBlockId;
        }

        @Override
        public boolean isHomogeneous() {
            return true;
        }

        @Override
        public boolean validate(
                MultiblockBounds bounds,
                BlockFace facing,
                Function<BlockPos3, String> blockIdAt) {
            Objects.requireNonNull(bounds, "bounds");
            Objects.requireNonNull(blockIdAt, "blockIdAt");
            for (BlockPos3 pos : bounds.allPositions()) {
                if (!requiredBlockId.equals(blockIdAt.apply(pos))) {
                    return false;
                }
            }
            return true;
        }
    }
}
