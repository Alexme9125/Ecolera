package com.ecolera.ecera.solar;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.solar.QuantumGeneratorEngine;
import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.config.EceraConfig;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.platform.CapabilityFacade.Face;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block entity for the creative {@code ecc2:quantum_generator}.
 *
 * <p>Emits exact multi-packet EU across all six faces with a no-op {@link #draw(double)} (creative
 * infinite source) and redstone-inverted active control.
 */
public class QuantumGeneratorBlockEntity extends EceraSaveBlockEntity
        implements WorldPowerPort, EuBuffer, MenuProvider, EceraTelemetryProvider {

    private static final Set<Face> ALL_FACES = Set.of(Face.values());
    private static final EnergyGraph.Ports SOURCE_PORTS =
            new EnergyGraph.Ports(Set.of(), ALL_FACES, false);

    private final QuantumGeneratorEngine engine;
    private long lastTickedGameTime = Long.MIN_VALUE;

    public QuantumGeneratorBlockEntity(BlockPos pos, BlockState state) {
        this(SolarKineticModule.QUANTUM_GENERATOR_BE.get(), pos, state);
    }

    public QuantumGeneratorBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.engine =
                new QuantumGeneratorEngine(
                        EceraConfig.quantumGeneratorDefaultProduction(),
                        EceraConfig.quantumGeneratorDefaultTier());
    }

    /** Server tick maintaining redstone-inverted active state and power-grid participation. */
    public void serverTick(ServerLevel level) {
        lastTickedGameTime = level.getGameTime();
        syncRedstone(level);
    }

    /** Evaluates redstone power and synchronizes both engine and blockstate {@code active}. */
    public void syncRedstone(Level level) {
        boolean powered = level.hasNeighborSignal(worldPosition);
        boolean wasActive = engine.isActive();
        engine.updateRedstone(powered);
        boolean nowActive = engine.isActive();
        BlockState state = getBlockState();
        if (state.hasProperty(QuantumGeneratorBlock.ACTIVE)
                && state.getValue(QuantumGeneratorBlock.ACTIVE) != nowActive) {
            level.setBlock(
                    worldPosition,
                    state.setValue(QuantumGeneratorBlock.ACTIVE, nowActive),
                    Block.UPDATE_ALL);
        }
        if (wasActive != nowActive) {
            setChanged();
        }
    }

    /** Applies a validated GUI button event (0..5, 10..15, 20..25). */
    public boolean handleButtonEvent(int eventId) {
        if (engine.handleButtonEvent(eventId)) {
            setChanged();
            return true;
        }
        return false;
    }

    // ---- Public getters for Menus, Jade, and TOP ----

    public QuantumGeneratorEngine getEngine() {
        return engine;
    }

    public int getProduction() {
        return engine.production();
    }

    public int getTier() {
        return engine.tier();
    }

    public boolean isActive() {
        return engine.isActive();
    }

    public int getPacketCount() {
        return engine.packetCount();
    }

    public double getOfferedPerPacket() {
        return engine.offeredPerPacket();
    }

    // ---- WorldPowerPort & EuBuffer ----

    @Override
    public void onLoad() {
        super.onLoad();
        // Defer redstone / blockstate synchronization to the first serverTick() so chunk loading
        // never mutates world blockstates or queries neighbor chunks mid-load.
        WorldEnergy.connect(this);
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
        return lastTickedGameTime == level.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return SOURCE_PORTS;
    }

    @Override
    public boolean source() {
        return true;
    }

    @Override
    public int packetsPerTick() {
        return engine.packetCount();
    }

    @Override
    public double offer() {
        return engine.offeredPerPacket();
    }

    @Override
    public double draw(double amount) {
        // Creative generator never depletes.
        return amount;
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        double prod = engine.production();
        return new EuBuffer.Reading(engine.isActive() ? prod : 0.0, Math.max(1.0, prod));
    }

    // ---- Persistence ----

    @Override
    protected void saveEcera(EceraTagIO.Writer out) {
        out.putInt("production", engine.production());
        out.putInt("tier", engine.tier());
        out.putBoolean("active", engine.isActive());
    }

    @Override
    protected void loadEcera(EceraTagIO.Reader in) {
        engine.setProduction(
                in.getInt("production", EceraConfig.quantumGeneratorDefaultProduction()));
        engine.setTier(in.getInt("tier", EceraConfig.quantumGeneratorDefaultTier()));
        engine.updateRedstone(!in.getBoolean("active", true));
    }

    // ---- MenuProvider ----

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.quantum_generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new QuantumGeneratorMenu(containerId, playerInv, this);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction hitSide) {
        tag.putBoolean("Active", isActive());
        tag.putInt("Prod", getProduction());
        tag.putInt("Tier", getTier());
        tag.putInt("Packets", getPacketCount());
        tag.putDouble("PerPacket", getOfferedPerPacket());
    }

    @Override
    public void appendEceraClientTelemetry(
            EceraTelemetryReader tag, Direction hitSide, Consumer<Component> out) {
        emitTelemetry(
                out,
                true,
                tag.getBoolean("Active", false),
                tag.getInt("Prod", 0),
                tag.getInt("Tier", 1),
                tag.getInt("Packets", 1),
                tag.getDouble("PerPacket", 0.0));
    }

    @Override
    public boolean hasDirectServerTelemetry() {
        return true;
    }

    @Override
    public void appendEceraServerTelemetry(Direction hitSide, Consumer<Component> out) {
        emitTelemetry(
                out,
                false,
                isActive(),
                getProduction(),
                getTier(),
                getPacketCount(),
                getOfferedPerPacket());
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            boolean active,
            int production,
            int tier,
            int packets,
            double perPacket) {
        out.accept(
                Component.translatable(
                                active
                                        ? "gui.ecera.quantum_generator.active"
                                        : "gui.ecera.quantum_generator.stopped")
                        .withStyle(active ? ChatFormatting.GREEN : ChatFormatting.RED));
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.generating" : "top.ecera.generating",
                        EceraDataSync.formatInt(active ? production : 0)));
        Component tierText =
                tier >= 6
                        ? Component.translatable("gui.ecera.quantum_generator.tier_max")
                        : Component.literal(String.valueOf(tier));
        long packetCap = Math.round(SolarTier.packetSize(tier));
        out.accept(
                Component.translatable(
                                "gui.ecera.quantum_generator.tier",
                                tierText,
                                EceraDataSync.formatInt(packetCap))
                        .withStyle(ChatFormatting.AQUA));
        String perPacketStr =
                perPacket == Math.rint(perPacket)
                        ? EceraDataSync.formatInt(Math.round(perPacket))
                        : String.format(Locale.ROOT, "%.1f", perPacket);
        out.accept(
                Component.translatable(
                                "gui.ecera.quantum_generator.packets", packets, perPacketStr)
                        .withStyle(ChatFormatting.GRAY));
    }
}
