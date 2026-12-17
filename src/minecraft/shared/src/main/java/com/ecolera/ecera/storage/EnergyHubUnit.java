package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.giant.BlockFace;
import com.ecolera.ecera.common.giant.PortAccessMode;
import com.ecolera.ecera.common.storage.ItemPortSettings;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.WorldPowerStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;

/** Eight directional sockets share the core's balance. Only the four corners expose FE. */
final class EnergyHubUnit extends StorageUnit implements WorldPowerStorage {
    private BlockState cachedState;
    private EnergyGraph.Ports cachedPorts;

    EnergyHubUnit(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    private static PortAccessMode mode(BlockState state, Direction side) {
        var port =
                ItemPortSettings.at(
                        state.getValue(StorageBlock.PART), BlockFace.valueOf(side.name()));
        return port == null
                ? PortAccessMode.BLOCKED
                : PortAccessMode.byCode(state.getValue(CompressorBlock.property(port)));
    }

    static boolean connects(BlockState state, Direction side) {
        if (side != null) return mode(state, side).connects();
        for (var face : Direction.Plane.HORIZONTAL) if (mode(state, face).connects()) return true;
        return false;
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        var state = getBlockState();
        if (state != cachedState) {
            var inputs = EnumSet.noneOf(Face.class);
            var outputs = EnumSet.noneOf(Face.class);
            for (var side : Direction.Plane.HORIZONTAL) {
                var access = mode(state, side);
                var face = Face.valueOf(side.name());
                if (access.allowsInput()) inputs.add(face);
                if (access.allowsOutput()) outputs.add(face);
            }
            cachedPorts = new EnergyGraph.Ports(inputs, outputs, false);
            cachedState = state;
        }
        return cachedPorts;
    }

    @Override
    public long faceLimit(Direction side, boolean input) {
        var c = core();
        var port = corner(side);
        if (c == null || port == null) return 0;
        var access = c.hub.modes.get(port);
        return (input ? access.allowsInput() : access.allowsOutput()) ? c.hub.rate() : 0;
    }

    @Override
    public long maxReceive() {
        var c = core();
        return c == null ? 0 : ItemPortSettings.COUNT * c.hub.rate();
    }

    @Override
    public long maxExtract() {
        return maxReceive();
    }

    @Override
    public long feCapacity() {
        var c = core();
        return c == null ? 0 : c.hub.bank.capacity();
    }

    @Override
    public long feStored() {
        var c = core();
        return c == null ? 0 : c.hub.bank.stored();
    }

    @Override
    public long receiveFe(long amount, boolean simulate) {
        var c = core();
        if (c == null) return 0;
        long moved = c.hub.bank.receive(Math.min(amount, maxReceive()), simulate);
        if (!simulate && moved > 0) c.setChanged();
        return moved;
    }

    @Override
    public long extractFe(long amount, boolean simulate) {
        var c = core();
        if (c == null) return 0;
        long moved = c.hub.bank.extract(Math.min(amount, maxExtract()), simulate);
        if (!simulate && moved > 0) c.setChanged();
        return moved;
    }

    @Override
    public double offer() {
        return Math.min(feStored(), maxExtract());
    }

    @Override
    public double draw(double requested) {
        return Double.isFinite(requested) ? extractFe((long) requested, false) : 0;
    }

    @Override
    public int availableStoredEnergy() {
        return (int) Math.min(Integer.MAX_VALUE, feStored());
    }

    @Override
    public boolean exchangeStoredEnergy(int delta, boolean simulate) {
        var c = core();
        if (c == null) return false;
        var bank = c.hub.bank;
        if (delta < -bank.stored() || delta > bank.capacity() - bank.stored()) return false;
        if (!simulate && delta != 0) {
            if (delta < 0) bank.extract(-(long) delta, false);
            else bank.receive(delta, false);
            c.setChanged();
        }
        return true;
    }
}
