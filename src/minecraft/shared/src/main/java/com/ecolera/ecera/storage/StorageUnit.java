package com.ecolera.ecera.storage;

import static com.ecolera.ecera.storage.StorageBlock.*;

import com.ecolera.ecera.common.storage.SingleFluidStore;
import com.ecolera.ecera.common.storage.StorageKind;
import com.machinera.mhera.content.TransportSpec;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.platform.CapabilityFacade;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.EnumSet;
import java.util.Set;

/** One bottom-center ledger and FE balance. The other 26 units only forward live port access. */
public final class StorageUnit extends StorageAdapter implements MenuProvider, WorldPowerPort {
    private static final EnergyGraph.Ports NONE = new EnergyGraph.Ports(Set.of(), Set.of(), false);
    private static final EnergyGraph.Ports[] PORTS = makePorts();
    final StorageKind kind;
    ItemLedger ledger;
    SingleFluidStore<FluidIdentity> tank;
    int fe;
    boolean powered, ready;
    private int lastTick = Integer.MIN_VALUE;
    private int lastAmount = -1, lastFluid;
    int visibleFluid, visibleAmount;
    boolean visibleOccupied;

    public StorageUnit(BlockPos pos, BlockState state) {
        super(pos, state);
        kind = ((StorageBlock) state.getBlock()).kind;
        if (state.getValue(PART) == CORE) prepare();
    }

    int volume() {
        return Math.multiplyExact(
                TransportSpec.DEVICES.get(kind.source).capacity(), StorageKind.TANK_MULTIPLIER);
    }

    void prepare() {
        if (kind.tank()) {
            if (tank == null) tank = new SingleFluidStore<>(volume());
        } else if (ledger == null) ledger = new ItemLedger();
    }

    boolean occupied() {
        return visibleOccupied
                || (tank != null && tank.amount() > 0)
                || (ledger != null && ledger.entries.capacity() > 0);
    }

    void moveTo(StorageUnit target) {
        target.ledger = ledger;
        target.tank = tank;
        target.fe = fe;
        ledger = null;
        tank = null;
        fe = 0;
        target.setChanged();
        target.syncVisual();
        setChanged();
        if (getBlockState().getValue(PART) == 0) syncVisual();
    }

    StorageUnit linked() {
        if (level == null || isRemoved()) return null;
        int id = getBlockState().getValue(PART);
        if (id == 0) return null;
        if (id == CORE) return this;
        var center = center(worldPosition, id);
        return level.hasChunkAt(center)
                        && level.getBlockEntity(center) instanceof StorageUnit c
                        && !c.isRemoved()
                        && c.kind == kind
                        && c.getBlockState().getValue(PART) == CORE
                ? c
                : null;
    }

    StorageUnit core() {
        StorageUnit c = linked();
        return c != null && c.ready ? c : null;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world && getBlockState().getValue(PART) != 0) {
            if (!kind.tank()) WorldEnergy.connect(this);
            if (getBlockState().getValue(PART) == CORE) prepare();
            else world.scheduleTick(worldPosition, getBlockState().getBlock(), 2);
        }
    }

    @Override
    public void onChunkUnloaded() {
        if (!kind.tank()) WorldEnergy.disconnect(this);
        ready = false;
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        if (!kind.tank()) WorldEnergy.disconnect(this);
        ready = false;
        super.setRemoved();
    }

    void tick(ServerLevel world) {
        int tick = world.getServer().getTickCount();
        if (lastTick == tick) return;
        if (lastTick == Integer.MIN_VALUE || (tick + worldPosition.hashCode()) % 100 == 0) {
            ready = StorageStructure.intact(world, this);
            if (!ready) StorageStructure.recover(world, this);
        }
        lastTick = tick;
        if (!ready) return;
        if (kind.tank()) {
            if ((tick & 3) == 0 && (lastAmount != tank.amount() || lastFluid != fluidId()))
                syncVisual();
        } else {
            powered = fe >= StorageKind.FE_PER_TICK;
            if (powered) {
                fe -= StorageKind.FE_PER_TICK;
                setChanged();
            }
        }
    }

    void syncVisual() {
        if (!(level instanceof ServerLevel)) return;
        lastAmount = tank == null ? 0 : tank.amount();
        lastFluid = fluidId();
        level.sendBlockUpdated(
                worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    CompoundTag visualTag() {
        var tag = new CompoundTag();
        tag.putBoolean("Occupied", occupied());
        if (tank != null && tank.amount() > 0) {
            tag.putInt("Fluid", fluidId());
            tag.putInt("Volume", tank.amount());
        }
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(
                kind.tank() ? "block.ecera." + kind.path : "gui.ecera.storage.title");
    }

    @Override
    public StorageMenu createMenu(int id, Inventory player, Player owner) {
        return new StorageMenu(id, player, this);
    }

    @Override
    public boolean ranThisTick(ServerLevel world) {
        var core = core();
        return core != null && core.lastTick == world.getServer().getTickCount();
    }

    @Override
    public WorldPowerPort energyOwner() {
        var c = linked();
        return c == null ? this : c;
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return kind.tank() ? NONE : PORTS[getBlockState().getValue(PART)];
    }

    private static EnergyGraph.Ports[] makePorts() {
        var ports = new EnergyGraph.Ports[28];
        ports[0] = NONE;
        for (int index = 1; index <= 27; index++) {
            var center = center(BlockPos.ZERO, index);
            var inputs = EnumSet.noneOf(CapabilityFacade.Face.class);
            for (var side : Direction.values()) {
                var p = BlockPos.ZERO.relative(side);
                if (Math.abs(p.getX() - center.getX()) > 1
                        || Math.abs(p.getZ() - center.getZ()) > 1
                        || p.getY() < center.getY()
                        || p.getY() > center.getY() + 2)
                    inputs.add(CapabilityFacade.Face.valueOf(side.name()));
            }
            ports[index] = new EnergyGraph.Ports(inputs, Set.of(), false);
        }
        return ports;
    }

    @Override
    public long maxReceive() {
        return kind.tank() ? 0 : 128;
    }

    @Override
    public long maxExtract() {
        return 0;
    }

    @Override
    public long feCapacity() {
        return kind.tank() || core() == null ? 0 : StorageKind.BUFFER_FE;
    }

    @Override
    public long feStored() {
        var c = core();
        return c == null ? 0 : c.fe;
    }

    @Override
    public double receive(double amount) {
        return Double.isFinite(amount) ? receiveFe((long) amount, false) : 0;
    }

    @Override
    public long receiveFe(long amount, boolean simulate) {
        var c = core();
        if (kind.tank() || c == null || amount <= 0) return 0;
        int accepted = (int) Math.min(Math.min(amount, maxReceive()), StorageKind.BUFFER_FE - c.fe);
        if (!simulate && accepted > 0) {
            c.fe += accepted;
            c.setChanged();
        }
        return accepted;
    }
}
