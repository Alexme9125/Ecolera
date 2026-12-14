package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasGeneratorEngine;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.giant.EceraDataReader;
import com.ecolera.ecera.giant.EceraDataWriter;
import com.ecolera.ecera.giant.EceraFluidTankView;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantGasPlatform;
import com.ecolera.ecera.solar.EceraDataSync;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.FeItems;
import com.machinera.mhera.power.EuItems;
import com.machinera.mhera.logistics.FluidContents;
import com.machinera.mhera.platform.CapabilityFacade;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Gas Generator ({@code ecera:gas_generator}): MV Tier 2 (512 FE/t) 6-side FE generator with
 * 64,000 FE buffer, 16,000 mB gas tank, internal charging slot, and lossless combustion chamber
 * accounting. Open for addon subclassing with custom {@link GasGeneratorEngine} capacities/tiers.
 */
public class GasGeneratorBlockEntity extends GasMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer, EceraTelemetryProvider {

    /** Appended after the existing slots so pre-upgrade inventories retain their ordering. */
    public static final int SLOT_IO = 3;

    static boolean isIoUpgrade(ItemStack stack) {
        return !stack.isEmpty() && com.machinera.mhera.content.UpgradeIds.TRANSFORMER
                .equals(com.ecolera.ecera.giant.GiantGasPlatform.itemId(stack));
    }

    public static final int SLOT_GAS_CELL_IN = 0;
    public static final int SLOT_GAS_CELL_OUT = 1;
    public static final int SLOT_CHARGE = 2;
    public static final int INVENTORY_SIZE = 4;

    private static final int[] ALL_AUTOMATED_SLOTS = {0, 1, 2};
    private static final int[] EMPTY_SLOTS = new int[0];
    private static final EnergyGraph.Ports SOURCE_PORTS =
            new EnergyGraph.Ports(Set.of(), Set.of(CapabilityFacade.Face.values()), false);

    private final GasGeneratorEngine engine;

    public GasGeneratorBlockEntity(BlockPos pos, BlockState state) {
        this(GiantGasModule.GAS_GENERATOR_BE.get(), pos, state, new GasGeneratorEngine());
    }

    /** Extensible constructor for addon gas turbines with custom {@link BlockEntityType} and engine. */
    public GasGeneratorBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state, GasGeneratorEngine engine) {
        super(type, pos, state, INVENTORY_SIZE);
        this.engine = engine != null ? engine : new GasGeneratorEngine();
    }

    @Override
    protected void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        applyFuelConfig();

        // Drain gas cell/bucket into tank while strictly preserving original fluidId
        changed |=
                drainContainerSlot(
                        SLOT_GAS_CELL_IN,
                        SLOT_GAS_CELL_OUT,
                        this::acceptsGasFluid,
                        engine.tankCapacityMb() - engine.gasMb(),
                        (fid, amt) ->
                                GiantGasPlatform.resolveGasFuelDefinition(fid)
                                        .ifPresent(resolved -> engine.fillGas(resolved, amt, false)));

        // Burn gas & charge internal electric item slot prior to grid draw
        ItemStack chargeItem = items.get(SLOT_CHARGE);
        var io = items.get(SLOT_IO);
        engine.setIoUpgrades(isIoUpgrade(io) ? io.getCount() : 0);
        double generated = engine.tick();
        long charged = com.machinera.mhera.power.FeTransfer.charge(this, chargeItem, maxExtract());
        if (charged > 0 || generated > 0.0) {
            changed = true;
        }

        syncActiveState(level, state, engine.isActive());
        if (changed) {
            setChanged();
        }
    }

    private boolean acceptsGasFluid(String fluidId) {
        var resolvedOpt = GiantGasPlatform.resolveGasFuelDefinition(fluidId);
        if (resolvedOpt.isEmpty()) {
            return false;
        }
        String currentFluidId = engine.storedFluidId();
        boolean hasFuel = engine.gasMb() > 0 || engine.pendingFe() > 1e-12;
        return !hasFuel || currentFluidId.isEmpty() || currentFluidId.equals(fluidId);
    }

    // ---- WorldPowerPort & EuBuffer (MV Tier 2 6-side FE SOURCE) ----

    @Override
    public EnergyGraph.Ports energyPorts() {
        return SOURCE_PORTS;
    }

    @Override
    public boolean ranThisTick(ServerLevel level) {
        return !isRemoved() && lastTick == level.getServer().getTickCount();
    }

    @Override
    public boolean source() {
        return true;
    }

    @Override
    public double offer() {
        return engine.offeredEnergy();
    }


    @Override
    public double draw(double requested) {
        double drawn = engine.drawEnergy(requested);
        if (drawn > 0.0) {
            setChanged();
        }
        return drawn;
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(engine.storedFe(), engine.bufferCapacity());
    }

    // ---- Fluid & Item Capabilities ----

    @Override
    public EceraFluidTankView fluidCapabilityTank(Direction side) {
        return new EceraFluidTankView() {
            @Override
            public int tankCount() {
                return 1;
            }

            @Override
            public String fluidId(int tank) {
                return tank == 0 && engine.gasMb() > 0 ? engine.storedFluidId() : "";
            }

            @Override
            public int fluidAmount(int tank) {
                return tank == 0 ? engine.gasMb() : 0;
            }

            @Override
            public int tankCapacity(int tank) {
                return tank == 0 ? engine.tankCapacityMb() : 0;
            }

            @Override
            public boolean acceptsFluid(int tank, String fluidId) {
                return tank == 0 && acceptsGasFluid(fluidId);
            }

            @Override
            public boolean allowsInput() {
                return true;
            }

            @Override
            public boolean allowsOutput() {
                return false;
            }

            @Override
            public int fillFluid(int tank, String fluidId, int amount, boolean simulate) {
                if (tank != -1 && tank != 0) {
                    return 0;
                }
                return GiantGasPlatform.resolveGasFuelDefinition(fluidId)
                        .map(resolved -> engine.fillGas(resolved, amount, simulate))
                        .orElse(0);
            }

            @Override
            public int drainFluid(int tank, String fluidId, int maxDrain, boolean simulate) {
                return 0;
            }

            @Override
            public void restoreSnapshot(Snapshot snapshot) {
                if (snapshot.amounts().length > 0 && snapshot.fluidIds().length > 0) {
                    String fid = snapshot.fluidIds()[0];
                    GasFuelDefinition def =
                            fid == null || fid.isEmpty()
                                    ? null
                                    : GiantGasPlatform.resolveGasFuelDefinition(fid)
                                            .map(r -> r.definition())
                                            .orElseGet(
                                                    () ->
                                                            GasFuelRegistry.DEFAULT.resolveOrFallback(
                                                                    fid, fid));
                    engine.restoreTankState(def, fid, snapshot.amounts()[0]);
                }
            }

            @Override
            public void markChanged() {
                setChanged();
            }
        };
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return MachineAccess.connects(this, side) ? ALL_AUTOMATED_SLOTS : EMPTY_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_GAS_CELL_IN ->
                    GiantGasPlatform.isDrainableContainer(stack, this::acceptsGasFluid);
            case SLOT_IO -> isIoUpgrade(stack);
                        case SLOT_CHARGE -> FeItems.canCharge(stack);
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (!MachineAccess.allowsInput(this, side)) {
            return false;
        }
        if (slot == SLOT_CHARGE) {
            return canPlaceItem(slot, stack)
                    && !FeItems.full(stack);
        }
        return slot == SLOT_GAS_CELL_IN && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (!MachineAccess.allowsOutput(this, side)) {
            return false;
        }
        if (slot == SLOT_CHARGE) {
            return FeItems.full(stack);
        }
        return slot == SLOT_GAS_CELL_OUT;
    }

    @Override
    public int automationLimit(int slot, ItemStack stack) {
        return slot == SLOT_CHARGE ? EuItems.powerSlotLimit(stack) : stack.getMaxStackSize();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.gas_generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new GasGeneratorMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveState(EceraDataWriter out) {
        out.putItems("ecera_items", items);
        out.putString("ecera_fuel", engine.storedFluidId());
        GasFuelDefinition def = engine.currentFuelDefinition();
        out.putString("ecera_fuel_def", def == null ? "" : def.id());
        out.putInt("ecera_gas", engine.gasMb());
        out.putLong("pending_fe", (long) engine.pendingFe());
        out.putLong("fe", (long) engine.storedFe());
    }

    @Override
    protected void loadState(EceraDataReader in) {
        in.loadItems("ecera_items", items);
        applyFuelConfig();
        String savedFluid = in.getString("ecera_fuel", "");
        String savedDef = in.getString("ecera_fuel_def", "");
        GasFuelDefinition def =
                savedFluid.isEmpty() && savedDef.isEmpty()
                        ? null
                        : GiantGasPlatform.resolveGasFuelDefinition(savedFluid)
                                .map(r -> r.definition())
                                .orElseGet(
                                        () ->
                                                GasFuelRegistry.DEFAULT.resolveOrFallback(
                                                        savedFluid, savedDef));
        engine.restoreState(
                def,
                savedFluid,
                in.getInt("ecera_gas", 0),
                in.getLong("pending_fe", 0L),
                in.getLong("fe", 0L));
    }

    private void applyFuelConfig() {
        engine.configureFuel(
                GasFuelSpec.WATER_GAS,
                EceraConfig.waterGasEnergyPerBucket(),
                EceraConfig.waterGasOutputFePerTick());
        engine.configureFuel(
                GasFuelSpec.NATURAL_GAS,
                EceraConfig.naturalGasEnergyPerBucket(),
                EceraConfig.naturalGasOutputFePerTick());
        engine.configureFuel(
                GasFuelSpec.BIOGAS,
                EceraConfig.biogasEnergyPerBucket(),
                EceraConfig.biogasOutputFePerTick());
    }

    // ---- Public Getters ----

    public GasGeneratorEngine engine() {
        return engine;
    }

    public GasFuelSpec currentFuel() {
        return engine.currentFuel();
    }

    public GasFuelDefinition currentFuelDefinition() {
        return engine.currentFuelDefinition();
    }

    public String storedFluidId() {
        return engine.storedFluidId();
    }

    public int tankCapacityMb() {
        return engine.tankCapacityMb();
    }

    public double bufferCapacity() {
        return engine.bufferCapacity();
    }

    public int outputTier() {
        return engine.outputTier();
    }

    public int gasMb() {
        return engine.gasMb();
    }

    public double storedFe() {
        return engine.storedFe();
    }

    public double generatingFePerTick() {
        return engine.lastTickGeneratedFe();
    }

    public boolean isMachineActive() {
        return engine.isActive();
    }

    @Override
    public List<FluidContents> fluidContents() {
        String fid = engine.storedFluidId();
        return List.of(
                engine.gasMb() > 0 && !fid.isEmpty()
                        ? new FluidContents(
                                GiantGasPlatform.fuelDisplayName(
                                        engine.currentFuelDefinition(), fid),
                                engine.gasMb(),
                                engine.tankCapacityMb())
                        : FluidContents.empty(engine.tankCapacityMb()));
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction hitSide) {
        GasFuelDefinition def = currentFuelDefinition();
        tag.putLong("Fe", Math.round(storedFe()));
        tag.putLong("FeMax", Math.round(bufferCapacity()));
        tag.putLong("Gen", Math.round(generatingFePerTick()));
        tag.putString("FuelKey", EceraTelemetryFormat.legacyFuelKey(currentFuel()));
        tag.putString("FuelFluidId", gasMb() > 0 ? storedFluidId() : "");
        tag.putString("FuelDefId", def == null ? "" : def.id());
        tag.putInt("F1Amt", gasMb());
        tag.putInt("F1Cap", tankCapacityMb());
    }

    @Override
    public void appendEceraClientTelemetry(
            EceraTelemetryReader tag, Direction hitSide, Consumer<Component> out) {
        Component label =
                EceraTelemetryFormat.gasFuelLabel(
                        tag.getString("FuelKey", "gui.ecera.gas.empty"),
                        tag.getString("FuelFluidId", ""),
                        tag.getString("FuelDefId", ""));
        emitTelemetry(
                out,
                true,
                tag.getLong("Fe", 0L),
                tag.getLong("FeMax", Math.round(GasGeneratorEngine.FE_CAPACITY)),
                tag.getLong("Gen", 0L),
                label,
                tag.getInt("F1Amt", 0),
                tag.getInt("F1Cap", GasGeneratorEngine.GAS_TANK_CAPACITY_MB));
    }

    @Override
    public boolean hasDirectServerTelemetry() {
        return true;
    }

    @Override
    public void appendEceraServerTelemetry(Direction hitSide, Consumer<Component> out) {
        Component label =
                gasMb() > 0
                        ? GiantGasPlatform.fuelDisplayName(currentFuelDefinition(), storedFluidId())
                        : Component.translatable("gui.ecera.gas.empty");
        emitTelemetry(
                out,
                false,
                Math.round(storedFe()),
                Math.round(bufferCapacity()),
                Math.round(generatingFePerTick()),
                label,
                gasMb(),
                tankCapacityMb());
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            long fe,
            long feMax,
            long genFeTick,
            Component fuelLabel,
            int gasMb,
            int gasCap) {
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.generating" : "top.ecera.generating",
                        EceraDataSync.formatInt(genFeTick)));
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.fluid" : "top.ecera.fluid",
                        fuelLabel,
                        EceraDataSync.formatInt(gasMb),
                        EceraDataSync.formatInt(gasCap)));
    }

    @Override
    public long maxReceive() { return 0; }

    @Override
    public long maxExtract() { return (long) engine.outputLimit(); }
}
