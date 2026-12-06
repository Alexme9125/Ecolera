package com.ecolera.ecera.giant;

import com.ecolera.ecera.common.giant.BlockFace;
import com.ecolera.ecera.common.giant.BlockPos3;
import com.ecolera.ecera.common.giant.GiantStructureValidator;
import com.ecolera.ecera.common.giant.MultiblockBounds;
import com.ecolera.ecera.common.giant.MultiblockGeometry;
import com.machinera.mhera.logistics.TransportBlock;
import com.machinera.mhera.power.WorldEnergy;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Coordinates automatic 3x3x3 formation and safe, zero-loss dissolution of Giant Machines using
 * {@link MultiblockGeometry}.
 */
public final class GiantMultiblockController {

    private static final ThreadLocal<Set<BlockPos>> ACTIVE_DISSOLUTIONS =
            ThreadLocal.withInitial(HashSet::new);

    private GiantMultiblockController() {}

    public static BlockPos3 toPos3(BlockPos pos) {
        return new BlockPos3(pos.getX(), pos.getY(), pos.getZ());
    }

    public static BlockPos toBlockPos(BlockPos3 pos) {
        return new BlockPos(pos.x(), pos.y(), pos.z());
    }

    public static BlockFace toBlockFace(Direction dir) {
        return switch (dir) {
            case DOWN -> BlockFace.DOWN;
            case UP -> BlockFace.UP;
            case NORTH -> BlockFace.NORTH;
            case SOUTH -> BlockFace.SOUTH;
            case WEST -> BlockFace.WEST;
            case EAST -> BlockFace.EAST;
        };
    }

    public static Direction toDirection(BlockFace face) {
        return switch (face) {
            case DOWN -> Direction.DOWN;
            case UP -> Direction.UP;
            case NORTH -> Direction.NORTH;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
            case EAST -> Direction.EAST;
        };
    }

    /**
     * Checks whether the newly placed unformed unit at {@code origin} completes a valid 3x3x3
     * structure for {@code type} (homogeneous 27-block cube by default, or custom heterogeneous
     * layout via {@link GiantMachineType#structureValidator()}), and if so forms the multiblock.
     */
    public static boolean tryForm(
            ServerLevel level, BlockPos origin, GiantMachineType type, Direction structureFacing) {
        Direction horizontalFacing =
                structureFacing.getAxis().isHorizontal() ? structureFacing : Direction.NORTH;
        BlockFace blockFace = toBlockFace(horizontalFacing);
        var found =
                type.isHomogeneousStructure()
                        ? MultiblockGeometry.find3x3x3(
                                toPos3(origin),
                                candidate -> {
                                    BlockPos p = toBlockPos(candidate);
                                    if (!level.hasChunkAt(p)) {
                                        return false;
                                    }
                                    BlockState st = level.getBlockState(p);
                                    return st.getBlock() instanceof GiantUnitBlock unit
                                            && unit.machineType() == type
                                            && !st.getValue(GiantUnitBlock.FORMED);
                                })
                        : findHeterogeneous3x3x3(level, origin, type, blockFace);
        if (found.isEmpty()) {
            return false;
        }
        MultiblockBounds bounds = found.get();
        BlockPos corePos = toBlockPos(bounds.core());
        BlockPos frontPos = toBlockPos(bounds.frontCenter(blockFace));

        // Step 1: update all GiantUnitBlock members and bind every GiantUnitBlockEntity to corePos.
        // Passive structural casings in heterogeneous multiblocks remain intact.
        for (BlockPos3 p3 : bounds.allPositions()) {
            BlockPos pos = toBlockPos(p3);
            BlockState current = level.getBlockState(pos);
            if (!(current.getBlock() instanceof GiantUnitBlock)) {
                continue;
            }
            GiantBlockRole role =
                    pos.equals(frontPos)
                            ? GiantBlockRole.FRONT
                            : GiantBlockRole.fromBoundsRole(bounds.roleOf(p3));
            BlockState formedState =
                    current.setValue(GiantUnitBlock.FACING, horizontalFacing)
                            .setValue(GiantUnitBlock.FORMED, true)
                            .setValue(GiantUnitBlock.ACTIVE, false)
                            .setValue(GiantUnitBlock.ROLE, role)
                            .setValue(GiantUnitBlock.PORT_MODE, GiantPortVisual.FULL);
            level.setBlock(pos, formedState, Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof GiantUnitBlockEntity be) {
                be.bindFormed(corePos, horizontalFacing, role);
            }
        }

        // Step 2: attach all formed BEs to Machinera EnergyNetwork and refresh corner pipes/caps.
        for (BlockPos3 p3 : bounds.allPositions()) {
            BlockPos pos = toBlockPos(p3);
            if (level.getBlockEntity(pos) instanceof GiantUnitBlockEntity be && be.isFormed()) {
                WorldEnergy.connect(be);
                be.invalidateCapabilities();
                if (be.role() == GiantBlockRole.CORNER) {
                    TransportBlock.refreshConnections(level, pos);
                }
            }
        }
        return true;
    }

    private static java.util.Optional<MultiblockBounds> findHeterogeneous3x3x3(
            ServerLevel level, BlockPos origin, GiantMachineType type, BlockFace facing) {
        GiantStructureValidator baseValidator = type.structureValidator();
        GiantStructureValidator wrapped =
                (bounds, face, idAt) -> {
                    BlockPos cPos = toBlockPos(bounds.core());
                    if (!level.hasChunkAt(cPos)) {
                        return false;
                    }
                    BlockState cState = level.getBlockState(cPos);
                    if (!(cState.getBlock() instanceof GiantUnitBlock coreUnit)
                            || coreUnit.machineType() != type
                            || cState.getValue(GiantUnitBlock.FORMED)) {
                        return false;
                    }
                    return baseValidator.validate(bounds, face, idAt);
                };
        return MultiblockGeometry.find3x3x3(
                toPos3(origin),
                facing,
                candidate -> {
                    BlockPos p = toBlockPos(candidate);
                    if (!level.hasChunkAt(p)) {
                        return "";
                    }
                    BlockState st = level.getBlockState(p);
                    if (st.getBlock() instanceof GiantUnitBlock
                            && st.getValue(GiantUnitBlock.FORMED)) {
                        return "";
                    }
                    return GiantGasPlatform.blockId(st.getBlock());
                },
                wrapped);
    }

    /**
     * Safely dissolves a formed 3x3x3 Giant Machine when any of its 27 blocks is broken, dropping
     * all stored items, upgrades, and battery cleanly once from the core and resetting the
     * remaining 26 blocks to unformed state.
     */
    public static void dissolve(
            ServerLevel level,
            BlockPos corePos,
            BlockPos brokenPos,
            GiantUnitBlockEntity brokenEntity) {
        if (corePos == null) {
            return;
        }
        Set<BlockPos> active = ACTIVE_DISSOLUTIONS.get();
        if (!active.add(corePos)) {
            return;
        }
        try {
            GiantUnitBlockEntity core =
                    corePos.equals(brokenPos)
                            ? brokenEntity
                            : (level.hasChunkAt(corePos)
                                            && level.getBlockEntity(corePos)
                                                    instanceof GiantUnitBlockEntity candidate
                                    ? candidate
                                    : null);

            if (core != null && core.markDissolvedOnce()) {
                // Drop all stored inventory contents cleanly once (inputs, outputs, battery, upgrades, washer slots).
                Containers.dropContents(level, brokenPos, core.coreInventory());
                core.clearContent();
            }

            MultiblockBounds bounds = MultiblockGeometry.boundsFromCore(toPos3(corePos));
            for (BlockPos3 p3 : bounds.allPositions()) {
                BlockPos pos = toBlockPos(p3);
                if (!level.hasChunkAt(pos)) {
                    continue;
                }
                if (pos.equals(brokenPos)) {
                    if (brokenEntity != null) {
                        WorldEnergy.disconnect(brokenEntity);
                        brokenEntity.unbindFormed();
                    }
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof GiantUnitBlock) {
                    if (level.getBlockEntity(pos) instanceof GiantUnitBlockEntity unitBe) {
                        WorldEnergy.disconnect(unitBe);
                        unitBe.unbindFormed();
                    }
                    if (state.getValue(GiantUnitBlock.FORMED)
                            || state.getValue(GiantUnitBlock.ROLE) != GiantBlockRole.UNFORMED
                            || state.getValue(GiantUnitBlock.ACTIVE)
                            || state.getValue(GiantUnitBlock.PORT_MODE) != GiantPortVisual.FULL) {
                        BlockState unformed =
                                state.setValue(GiantUnitBlock.FORMED, false)
                                        .setValue(GiantUnitBlock.ACTIVE, false)
                                        .setValue(GiantUnitBlock.ROLE, GiantBlockRole.UNFORMED)
                                        .setValue(GiantUnitBlock.PORT_MODE, GiantPortVisual.FULL);
                        level.setBlock(pos, unformed, Block.UPDATE_ALL);
                    }
                    if (level.getBlockEntity(pos) instanceof GiantUnitBlockEntity unitBe) {
                        unitBe.invalidateCapabilities();
                    }
                    TransportBlock.refreshConnections(level, pos);
                }
            }
        } finally {
            active.remove(corePos);
        }
    }
}
