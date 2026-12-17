package com.ecolera.ecera.dynamo;

import com.ecolera.ecera.common.kinetic.DynamoTier;
import com.ecolera.ecera.common.kinetic.ShaftBank;
import com.ecolera.ecera.rules.WorldRules;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldKineticSource;
import com.machinera.mhera.power.WorldPowerPort;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * One FE balance for grid settlement and native energy capabilities, with independent KU inputs.
 */
public final class DynamoUnit extends DynamoAdapter
        implements WorldPowerPort, EuBuffer, MenuProvider {
    private static final EnergyGraph.Ports PORTS =
            new EnergyGraph.Ports(Set.of(), Set.of(Face.values()), false);
    private static final Direction[] SIDES = Direction.values();
    final ShaftBank shafts = new ShaftBank();
    final DynamoTier tier;
    private final DynamoBlock block;
    int output;

    DynamoUnit(BlockPos pos, BlockState state) {
        super(pos, state);
        block = (DynamoBlock) state.getBlock();
        tier = block.tier;
    }

    int enabled() {
        int mask = 0;
        for (Direction side : SIDES) {
            if (block.shaft(getBlockState(), side)) mask |= 1 << side.ordinal();
        }
        return mask;
    }

    void tick(ServerLevel server) {
        if (WorldRules.blocked(getBlockState()) || isRemoved() || ranThisTick(server)) return;
        long now = server.getGameTime();
        output = dynamo.lastOutput(now);
        int generated =
                shafts.sample(
                        dynamo,
                        now,
                        enabled(),
                        (face, room) -> {
                            Direction side = SIDES[face];
                            BlockPos pos = worldPosition.relative(side);
                            if (!server.hasChunkAt(pos)
                                    || !(server.getBlockEntity(pos)
                                            instanceof WorldKineticSource source)
                                    || !source.isKineticSource()) return 0;
                            return source.drawKinetic(server, side.getOpposite(), room);
                        });
        if (generated > 0) setChanged();
        BlockState state = getBlockState();
        if (state.getValue(DynamoBlock.ACTIVE) != (generated > 0))
            server.setBlock(
                    worldPosition,
                    state.setValue(DynamoBlock.ACTIVE, generated > 0),
                    Block.UPDATE_CLIENTS);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!WorldRules.blocked(getBlockState())) WorldEnergy.connect(this);
    }

    @Override
    public void onChunkUnloaded() {
        WorldEnergy.disconnect(this);
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        WorldEnergy.disconnect(this);
        super.setRemoved();
    }

    @Override
    public boolean ranThisTick(ServerLevel server) {
        return dynamo.sampled(server.getGameTime());
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return PORTS;
    }

    @Override
    public long maxReceive() {
        return 0;
    }

    @Override
    public long receiveFe(long amount, boolean simulate) {
        return 0;
    }

    @Override
    public long maxExtract() {
        return WorldRules.blocked(getBlockState()) ? 0 : tier.rate;
    }

    @Override
    public double offer() {
        return !WorldRules.blocked(getBlockState()) && level instanceof ServerLevel server && !isRemoved()
                ? dynamo.offer(server.getGameTime())
                : 0;
    }

    @Override
    public double draw(double request) {
        if (WorldRules.blocked(getBlockState()) || !(level instanceof ServerLevel server) || isRemoved()) return 0;
        int amount = dynamo.draw(server.getGameTime(), request);
        if (amount > 0) setChanged();
        return amount;
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(dynamo.stored(), tier.capacity);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.ecera." + tier.path);
    }

    @Override
    public DynamoMenu createMenu(int id, Inventory player, Player owner) {
        return new DynamoMenu(id, player, this);
    }

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction side) {
        tag.putInt("InputKu", shafts.total());
        tag.putInt("OutputFe", output);
        tag.putInt("StoredFe", dynamo.stored());
    }
}
