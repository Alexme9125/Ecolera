package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.common.kinetic.KineticDynamo;
import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.rules.WorldRules;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Uses the existing rotor simulation but routes its shaft exclusively to an internal dynamo. */
public final class IntegratedKineticBlockEntity extends AdvancedKineticBlockEntity
        implements WorldPowerPort, EuBuffer {
    private static final EnergyGraph.Ports OUTPUT =
            new EnergyGraph.Ports(Set.of(), Set.of(Face.values()), false);
    private final KineticMachineTier model;
    final KineticDynamo dynamo;

    IntegratedKineticBlockEntity(BlockPos pos, BlockState state, KineticMachineTier model) {
        super(pos, state);
        this.model = model;
        this.dynamo = new KineticDynamo(model);
    }

    @Override
    public void serverTick(ServerLevel level) {
        if (WorldRules.blocked(getBlockState()) || ranThisTick(level)) return;
        super.serverTick(level);
        if (dynamo.generate(level.getGameTime(), super.currentKineticOutput()) > 0) setChanged();
    }

    int generation() {
        return level == null || WorldRules.blocked(getBlockState()) ? 0 : dynamo.generation(level.getGameTime());
    }

    @Override
    public boolean isKineticSource() {
        return false;
    }

    @Override
    public int currentKineticOutput() {
        return 0;
    }

    @Override
    public int maxKineticOutput() {
        return 0;
    }

    @Override
    public int eceraDrawKinetic(ServerLevel level, Direction side, int maxKu) {
        return 0;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel && !WorldRules.blocked(getBlockState())) WorldEnergy.connect(this);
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
    public boolean ranThisTick(ServerLevel level) {
        return dynamo.sampled(level.getGameTime());
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return OUTPUT;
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
        return WorldRules.blocked(getBlockState()) ? 0 : model.ratedFe();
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
        return new EuBuffer.Reading(dynamo.stored(), model.capacityFe());
    }
}
