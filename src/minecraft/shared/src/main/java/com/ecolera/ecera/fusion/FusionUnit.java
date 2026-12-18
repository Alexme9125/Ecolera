package com.ecolera.ecera.fusion;

import static com.ecolera.ecera.common.fusion.FusionKind.*;
import static com.ecolera.ecera.common.fusion.FusionPlant.*;

import com.ecolera.ecera.common.fusion.FusionKind;
import com.ecolera.ecera.common.fusion.FusionPlant;
import com.ecolera.ecera.rules.WorldRules;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.industrial.WorkshopPlatform;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/** The central block alone owns the inventory. Corner hubs never copy fuel, energy or steam. */
public final class FusionUnit extends FusionAdapter
        implements WorldPowerPort, WorldKineticSource, WorldHeatSource, MenuProvider {
    private static final Set<Face> ALL = Set.of(Face.values());
    private static final EnergyGraph.Ports PORT = new EnergyGraph.Ports(ALL, ALL, false);
    private static final EnergyGraph.Ports NONE = new EnergyGraph.Ports(Set.of(), Set.of(), false);
    private static final Direction[] SIDES = Direction.values();
    private final FusionUnit[] hubs;
    private FusionUnit center;
    private boolean formed;
    private long last = Long.MIN_VALUE;
    private int cursor;

    FusionUnit(BlockPos pos, BlockState state) {
        super(pos, state);
        hubs = kind == CORE ? new FusionUnit[8] : null;
    }

    FusionUnit owner() {
        if (WorldRules.disabled() || isRemoved()) return null;
        if (kind == HUB)
            return center != null && center.formed && !center.isRemoved() && center.level == level
                    ? center
                    : null;
        return kind == CORE && !formed ? null : this;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!WorldRules.disabled() && kind == HUB && level instanceof ServerLevel) WorldEnergy.connect(this);
    }

    private void leave() {
        if (kind == HUB) {
            WorldEnergy.disconnect(this);
            if (center != null) center.unlink();
        } else if (kind == CORE) unlink();
    }

    @Override
    public void onChunkUnloaded() {
        leave();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        leave();
        super.setRemoved();
    }

    private void unlink() {
        formed = false;
        for (int i = 0; i < 8; i++) {
            var h = hubs[i];
            hubs[i] = null;
            if (h != null && h.center == this) h.center = null;
        }
    }

    private boolean form(ServerLevel world) {
        int i = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -2; x <= 2; x++)
            for (int y = -2; y <= 2; y++)
                for (int z = -2; z <= 2; z++) {
                    pos.set(
                            worldPosition.getX() + x,
                            worldPosition.getY() + y,
                            worldPosition.getZ() + z);
                    if (!world.hasChunkAt(pos)) return false;
                    var expected = FusionKind.at(x, y, z);
                    BlockState state = world.getBlockState(pos);
                    if (expected == null) {
                        if (!state.isAir()) return false;
                        continue;
                    }
                    Block b = state.getBlock();
                    if (expected.machine()) {
                        if (!(b instanceof FusionBlock machine) || machine.kind != expected)
                            return false;
                        if (expected == HUB) {
                            if (!(world.getBlockEntity(pos) instanceof FusionUnit hub)
                                    || hub.isRemoved()
                                    || hub.center != null
                                            && hub.center != this
                                            && hub.owner() != null) return false;
                            hubs[i++] = hub;
                        }
                    } else if (!(b instanceof FusionBlock.Wall wall) || wall.kind != expected)
                        return false;
                }
        if (!formed) {
            formed = true;
            for (var hub : hubs) {
                hub.center = this;
                WorldEnergy.connect(hub);
                hub.refresh();
            }
        }
        return true;
    }

    private void phase(int phase) {
        var state = getBlockState();
        if (!isRemoved() && state.getValue(FusionBlock.PHASE) != phase)
            level.setBlock(
                    worldPosition, state.setValue(FusionBlock.PHASE, phase), Block.UPDATE_CLIENTS);
    }

    void tick(ServerLevel server) {
        long tick = server.getGameTime();
        if (WorldRules.disabled() || last == tick || isRemoved()) return;
        last = tick;
        if (kind == HUB) {
            if (owner() == null && tick % 20 == 0) phase(0);
            return;
        }
        if (kind == CORE) {
            if (!formed
                    && plant.phase() == OFF
                    && Math.floorMod(tick + worldPosition.asLong(), 10) != 0) return;
            if (!form(server)) {
                if (formed || plant.phase() != OFF) {
                    plant.stop();
                    setChanged();
                    for (var hub : hubs) if (hub != null && hub.center == this) hub.phase(0);
                    phase(0);
                }
                unlink();
                return;
            }
            if (plant.phase() != OFF) {
                plant.tick();
                setChanged();
            }
            int state =
                    plant.phase() == CHARGING
                            ? 1
                            : plant.phase() == RUNNING ? 2 : plant.phase() == WAITING ? 3 : 0;
            phase(state);
            for (var hub : hubs) hub.phase(state);
        } else {
            phase(plant.recent(tick) > 0 ? 2 : 0);
        }
        int before = plant.amount(2);
        if (before > 0) {
            String fluid = FusionPlant.id(plant.grade(2));
            cursor = plant.distribute(cursor, (port, offer) -> push(server, port, fluid, offer));
            if (plant.amount(2) != before) setChanged();
        }
    }

    private int push(ServerLevel server, int port, String fluid, int amount) {
        BlockPos origin = worldPosition;
        Direction face;
        if (kind == CORE) {
            var hub = hubs[port % hubs.length];
            if (hub == null || hub.owner() != this) return 0;
            origin = hub.worldPosition;
            face =
                    switch (port / hubs.length) {
                        case 0 ->
                                origin.getX() < worldPosition.getX()
                                        ? Direction.WEST
                                        : Direction.EAST;
                        case 1 ->
                                origin.getY() < worldPosition.getY()
                                        ? Direction.DOWN
                                        : Direction.UP;
                        default ->
                                origin.getZ() < worldPosition.getZ()
                                        ? Direction.NORTH
                                        : Direction.SOUTH;
                    };
        } else face = SIDES[port];
        BlockPos target = origin.relative(face);
        if (!server.hasChunkAt(target)) return 0;
        return WorkshopPlatform.pushFluid(server, target, face.getOpposite(), fluid, amount);
    }

    @Override
    public boolean ranThisTick(ServerLevel world) {
        var c = owner();
        return c != null && c.last == world.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return !WorldRules.disabled() && kind == HUB ? PORT : NONE;
    }

    @Override
    public WorldPowerPort energyOwner() {
        var c = owner();
        return c == null ? this : c;
    }

    @Override
    public long faceLimit(Direction side, boolean input) {
        return PORT_FE;
    }

    @Override
    public long maxReceive() {
        if (WorldRules.disabled()) return 0;
        return kind == CORE ? PORT_FE * 8L : kind == HUB ? PORT_FE : 0;
    }

    @Override
    public long maxExtract() {
        return maxReceive();
    }

    @Override
    public long feStored() {
        var c = owner();
        return c == null ? 0 : c.plant.energy();
    }

    @Override
    public long feCapacity() {
        return owner() != null && (kind == HUB || kind == CORE) ? CAPACITY : 0;
    }

    @Override
    public long receiveFe(long amount, boolean simulate) {
        return power(amount, false, simulate);
    }

    @Override
    public long extractFe(long amount, boolean simulate) {
        return power(amount, true, simulate);
    }

    private long power(long amount, boolean out, boolean simulate) {
        var c = owner();
        if (c == null || amount <= 0) return 0;
        int n = c.plant.transfer((int) Math.min(maxReceive(), amount), out, simulate);
        if (n > 0 && !simulate) c.setChanged();
        return n;
    }

    @Override
    public double offer() {
        return extractFe(maxExtract(), true);
    }

    @Override
    public double draw(double n) {
        return extractFe((long) n, false);
    }

    @Override
    public double receive(double n) {
        return receiveFe((long) n, false);
    }

    @Override
    public boolean isKineticSource() {
        return !WorldRules.disabled() && kind == TURBINE;
    }

    @Override
    public boolean isHeatSource() {
        return !WorldRules.disabled() && kind == EXCHANGER;
    }

    @Override
    public int maxKineticOutput() {
        return isKineticSource() ? plant.powerLimit() : 0;
    }

    @Override
    public int maxHeatOutput() {
        return isHeatSource() ? plant.powerLimit() : 0;
    }

    @Override
    public int currentHeatOutput() {
        return isHeatSource() && level != null ? plant.recent(level.getGameTime()) : 0;
    }

    @Override
    public int currentKineticOutput() {
        return isKineticSource() && level != null ? plant.recent(level.getGameTime()) : 0;
    }

    @Override
    public int pullHeat(ServerLevel world, Direction face, int limit) {
        return isHeatSource() ? produce(world, limit) : 0;
    }

    @Override
    public int drawKinetic(ServerLevel world, Direction face, int limit) {
        return isKineticSource() ? produce(world, limit) : 0;
    }

    private int produce(ServerLevel world, int limit) {
        if (isRemoved() || level != world) return 0;
        int n = plant.pull(world.getGameTime(), limit);
        if (n > 0) setChanged();
        return n;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.ecera." + (kind == HUB ? CORE : kind).path);
    }

    @Override
    public FusionMenu createMenu(int id, Inventory inventory, Player player) {
        return new FusionMenu(id, inventory, this);
    }
}
