package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.common.solar.QuantumGeneratorEngine;
import com.ecolera.ecera.config.EceraConfig;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** BlockEntity for the creative multi-packet Quantum Generator (redstone-inverted, Tier 1..6 MAX). */
public class QuantumGeneratorBlockEntity extends BlockEntity
        implements WorldPowerPort, MenuProvider, EceraTelemetryProvider {

    private final QuantumGeneratorEngine engine;
    private long lastTick = Long.MIN_VALUE;

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    int prod = engine.production();
                    return switch (index) {
                        case 0 -> prod & 0xFFFF;
                        case 1 -> (prod >>> 16) & 0xFFFF;
                        case 2 -> engine.isActive() ? 1 : 0;
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 3;
                }
            };

    public QuantumGeneratorBlockEntity(BlockPos pos, BlockState state) {
        this(SolarKineticRegistry.QUANTUM_GENERATOR_BE.get(), pos, state);
    }

    public QuantumGeneratorBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.engine =
                new QuantumGeneratorEngine(
                        EceraConfig.quantumGeneratorDefaultProduction());
    }

    public QuantumGeneratorEngine engine() {
        return engine;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        lastTick = serverLevel.getGameTime();
        refreshRedstone();
    }

    public void refreshRedstone() {
        if (level == null || level.isClientSide) {
            return;
        }
        boolean powered = level.hasNeighborSignal(worldPosition);
        boolean wasActive = engine.isActive();
        engine.updateRedstone(powered);
        BlockState state = getBlockState();
        if (state.hasProperty(QuantumGeneratorBlock.ACTIVE)
                && state.getValue(QuantumGeneratorBlock.ACTIVE) != engine.isActive()) {
            level.setBlock(
                    worldPosition,
                    state.setValue(QuantumGeneratorBlock.ACTIVE, engine.isActive()),
                    Block.UPDATE_CLIENTS);
        }
        if (wasActive != engine.isActive()) {
            setChanged();
        }
    }

    public void handleButtonEvent(int buttonId) {
        if (engine.handleButtonEvent(buttonId)) {
            setChanged();
        }
    }

    // ---- WorldEnergy / WorldPowerPort ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            // Defer neighbor redstone sampling to first serverTick() to avoid chunk-load recursion.
            WorldEnergy.connect(this);
        }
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
        return lastTick == level.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return EceraEnergyHelper.ALL_OUTPUT_PORTS;
    }

    @Override
    public boolean source() {
        return true;
    }

    @Override
    public long feStored() { return engine.totalOfferedEnergy(); }

    @Override
    public long feCapacity() { return engine.production(); }

    @Override
    public long maxExtract() { return engine.totalOfferedEnergy(); }

    @Override
    public long maxReceive() { return 0; }

    @Override
    public double offer() {
        return engine.totalOfferedEnergy();
    }


    @Override
    public double draw(double amount) {
        if (!engine.isActive() || amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        return Math.min(Math.floor(amount), engine.totalOfferedEnergy());
    }


    // ---- NBT & MenuProvider ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("production_fe", engine.production());
        tag.putBoolean("Active", engine.isActive());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("production_fe")) {
            engine.setProduction(tag.getInt("production_fe"));
        }
        if (tag.contains("Active")) {
            engine.updateRedstone(!tag.getBoolean("Active"));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.quantum_generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new QuantumGeneratorMenu(containerId, playerInv, worldPosition, syncData);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, @Nullable Direction hitSide) {
        tag.putInt("Gen", engine.isActive() ? engine.production() : 0);
    }

    @Override
    public void appendEceraClientTelemetry(
            CompoundTag tag, @Nullable Direction hitSide, Consumer<Component> out) {
        if (tag.contains("Gen")) {
            out.accept(Component.translatable("jade.ecera.generating", tag.getInt("Gen")));
        }
    }

    @Override
    public void appendEceraServerTelemetry(@Nullable Direction hitSide, Consumer<Component> out) {
        out.accept(
                Component.translatable(
                        "top.ecera.generating", engine.isActive() ? engine.production() : 0));
    }

    @Override
    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(
            net.minecraftforge.common.capabilities.Capability<T> cap, net.minecraft.core.Direction side) {
        if (cap == net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY) {
            return energyCache.energy(side).cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCache.invalidate();
    }

    private final com.machinera.mhera.access.MachinePortCache energyCache =
            new com.machinera.mhera.access.MachinePortCache(this);
}
