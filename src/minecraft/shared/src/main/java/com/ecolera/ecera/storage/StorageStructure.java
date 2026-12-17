package com.ecolera.ecera.storage;

import static com.ecolera.ecera.storage.StorageBlock.*;

import com.ecolera.ecera.common.giant.BlockPos3;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.MultiblockGeometry;
import com.ecolera.ecera.common.storage.ItemPortSettings;
import com.ecolera.ecera.common.storage.StorageKind;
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
        assemble(world, new BlockPos(p.x(), p.y(), p.z()), block);
    }

    private static void assemble(ServerLevel world, BlockPos center, StorageBlock block) {
        StorageUnit core = (StorageUnit) world.getBlockEntity(center);
        StorageUnit saved = null;
        StorageUnit configured = null;
        for (BlockPos pos : members(center)) {
            StorageUnit unit = (StorageUnit) world.getBlockEntity(pos);
            if (unit.hasSettings()) configured = unit;
            if (unit.occupied()) {
                if (saved != null) return; // Never merge two independently occupied structures.
                saved = unit;
            }
        }
        if (saved == null) saved = configured;
        if (saved != null && saved != core) saved.moveTo(core);
        core.prepare();
        for (BlockPos pos : members(center)) {
            var state = block.defaultBlockState().setValue(PART, part(center, pos));
            if (!block.kind.tank()) state = CompressorBlock.visual(state, core.modes());
            world.setBlock(
                    pos,
                    state,
                    block.kind == StorageKind.HUB ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS);
        }
        core.ready = true;
        for (BlockPos pos : members(center)) {
            if (world.getBlockEntity(pos) instanceof StorageUnit unit) {
                unit.refreshPorts();
                if (unit.networkNode()) WorldEnergy.connect(unit);
                TransportBlock.refreshConnections(world, pos);
            }
        }
        core.syncVisual();
    }

    // A pipe may have cached a missing capability while the core chunk was still loading.
    static void activate(ServerLevel world, StorageUnit core) {
        core.ready = true;
        if (core.kind.tank()) return;
        for (var port : GiantCornerPort.values()) {
            if (ItemPortSettings.face(port).stepX() != 0) refreshCorner(world, core, port);
        }
    }

    static void refreshCorner(ServerLevel world, StorageUnit core, GiantCornerPort port) {
        var offset = ItemPortSettings.offset(port);
        var pos = core.getBlockPos().offset(offset.x(), 0, offset.z());
        if (!world.hasChunkAt(pos)
                || !(world.getBlockEntity(pos) instanceof StorageUnit unit)
                || unit.core() != core) return;
        var state = unit.getBlockState();
        var next = CompressorBlock.visual(state, core.modes());
        if (state != next) {
            world.setBlock(
                    pos,
                    next,
                    unit.kind == StorageKind.HUB ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS);
            if (unit.kind == StorageKind.HUB) WorldEnergy.connect(unit);
        }
        unit.refreshPorts();
        TransportBlock.refreshConnections(world, pos);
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
        if (core != null && intact(world, core)) {
            activate(world, core);
            return;
        }
        dissolve(world, unit, false);
        // A same-tick replacement can attempt formation before the old parts are cleared.
        // Retry only the original, fully loaded cube. Never claim an adjacent assembly.
        if (core == null || core.kind != StorageKind.HUB) return;
        var block = (StorageBlock) core.getBlockState().getBlock();
        for (BlockPos pos : members(center)) {
            var state = world.getBlockState(pos);
            if (!state.is(block)
                    || state.getValue(PART) != 0
                    || !(world.getBlockEntity(pos) instanceof StorageUnit)) return;
        }
        assemble(world, center, block);
    }

    /** Keep the ledger in a surviving frame until repair. Never spawn a mass of item entities. */
    static void dissolve(ServerLevel world, StorageUnit broken, boolean removed) {
        int id = broken.getBlockState().getValue(PART);
        var here = broken.getBlockPos();
        var center = id == 0 ? here : center(here, id);
        var block = broken.getBlockState().getBlock();
        if (id == 0 && !broken.occupied()) return;
        if (removed && (broken.occupied() || broken.hasSettings())) {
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
                if (unit.networkNode()) WorldEnergy.disconnect(unit);
                world.setBlock(
                        pos,
                        block.defaultBlockState(),
                        unit.kind == StorageKind.HUB ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS);
                unit.refreshPorts();
                TransportBlock.refreshConnections(world, pos);
            }
        }
    }
}
