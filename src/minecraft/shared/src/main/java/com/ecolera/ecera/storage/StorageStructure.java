package com.ecolera.ecera.storage;

import static com.ecolera.ecera.storage.StorageBlock.*;

import com.ecolera.ecera.common.giant.BlockPos3;
import com.ecolera.ecera.common.giant.MultiblockGeometry;
import com.machinera.mhera.logistics.TransportBlock;
import com.machinera.mhera.power.WorldEnergy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

/** Only touches loaded chunks. Membership comes entirely from the relative block state. */
final class StorageStructure {
    private StorageStructure() {}

    static void form(ServerLevel world, BlockPos origin, StorageBlock block) {
        var bounds =
                MultiblockGeometry.find3x3x3(
                        new BlockPos3(origin.getX(), origin.getY(), origin.getZ()),
                        point -> {
                            var p = new BlockPos(point.x(), point.y(), point.z());
                            if (!world.hasChunkAt(p)) return false;
                            var state = world.getBlockState(p);
                            return state.is(block)
                                    && state.getValue(PART) == 0
                                    && world.getBlockEntity(p) instanceof StorageUnit;
                        });
        if (bounds.isEmpty()) return;
        var p = bounds.get().core();
        var center = new BlockPos(p.x(), p.y(), p.z());
        StorageUnit core = (StorageUnit) world.getBlockEntity(center);
        StorageUnit saved = null;
        for (BlockPos pos : members(center)) {
            StorageUnit unit = (StorageUnit) world.getBlockEntity(pos);
            if (unit.occupied()) {
                if (saved != null) return; // Never merge two independently occupied structures.
                saved = unit;
            }
        }
        if (saved != null && saved != core) saved.moveTo(core);
        core.prepare();
        for (BlockPos pos : members(center)) {
            world.setBlock(
                    pos,
                    block.defaultBlockState().setValue(PART, part(center, pos)),
                    Block.UPDATE_CLIENTS);
        }
        core.ready = true;
        for (BlockPos pos : members(center)) {
            if (world.getBlockEntity(pos) instanceof StorageUnit unit) {
                unit.refreshPorts();
                if (!block.kind.tank()) WorldEnergy.connect(unit);
                TransportBlock.refreshConnections(world, pos);
            }
        }
        core.syncVisual();
    }

    private static Iterable<BlockPos> members(BlockPos center) {
        return BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 2, 1));
    }

    static boolean intact(ServerLevel world, StorageUnit core) {
        var center = core.getBlockPos();
        for (BlockPos pos : members(center)) {
            if (!world.hasChunkAt(pos)) return false;
            var state = world.getBlockState(pos);
            if (!state.is(core.getBlockState().getBlock())
                    || state.getValue(PART) != part(center, pos)) return false;
        }
        return true;
    }

    static void recover(ServerLevel world, StorageUnit unit) {
        int id = unit.getBlockState().getValue(PART);
        if (id == 0) return;
        var core = unit.linked();
        if (core != null && core.ready) return;
        var center = center(unit.getBlockPos(), id);
        for (BlockPos pos : members(center)) if (!world.hasChunkAt(pos)) return;
        if (core == null || !intact(world, core)) dissolve(world, unit, false);
        else core.ready = true;
    }

    /** Keep the ledger in a surviving frame until repair. Never spawn a mass of item entities. */
    static void dissolve(ServerLevel world, StorageUnit broken, boolean removed) {
        int id = broken.getBlockState().getValue(PART);
        var here = broken.getBlockPos();
        var center = id == 0 ? here : center(here, id);
        var block = broken.getBlockState().getBlock();
        if (id == 0 && !broken.occupied()) return;
        if (removed && broken.occupied()) {
            for (BlockPos pos : members(center)) {
                if (pos.equals(here) || !world.hasChunkAt(pos)) continue;
                if (world.getBlockEntity(pos) instanceof StorageUnit next
                        && next.getBlockState().is(block)
                        && !next.occupied()
                        && next.getBlockState().getValue(PART)
                                == (id == 0 ? 0 : part(center, pos))) {
                    broken.moveTo(next);
                    break;
                }
            }
        }
        if (id == 0) return;
        broken.ready = false;
        for (BlockPos pos : members(center)) {
            if ((removed && pos.equals(here)) || !world.hasChunkAt(pos)) continue;
            var state = world.getBlockState(pos);
            if (!state.is(block) || state.getValue(PART) != part(center, pos)) continue;
            if (world.getBlockEntity(pos) instanceof StorageUnit unit) {
                unit.ready = false;
                unit.powered = false;
                if (!unit.kind.tank()) WorldEnergy.disconnect(unit);
                world.setBlock(pos, state.setValue(PART, 0), Block.UPDATE_CLIENTS);
                unit.refreshPorts();
                TransportBlock.refreshConnections(world, pos);
            }
        }
    }
}
