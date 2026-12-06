package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasFurnaceEngine;
import com.ecolera.ecera.common.gas.GasMachineOutcome;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.giant.EceraDataReader;
import com.ecolera.ecera.giant.EceraDataWriter;
import com.ecolera.ecera.giant.EceraFluidTankView;
import com.ecolera.ecera.giant.EceraUpgradeHelper;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantGasPlatform;
import com.ecolera.ecera.solar.EceraDataSync;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.logistics.FluidContents;
import java.util.List;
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
 * Gas Furnace ({@code ecera:gas_furnace}): pure gas-driven smelting (no EU required) consuming
 * per-fuel {@code furnaceMbPerItem} (default 50 mB) of any registered combustible gas fuel per
 * smelted item while strictly preserving the original stored {@code fluidId}.
 */
public class GasFurnaceBlockEntity extends GasMachineBlockEntityBase
        implements EceraTelemetryProvider {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_GAS_CELL_IN = 2;
    public static final int SLOT_GAS_CELL_OUT = 3;
    public static final int UPGRADE_START = 4;
    public static final int UPGRADE_COUNT = 4;
    public static final int INVENTORY_SIZE = 8;

    private static final int[] ALL_AUTOMATED_SLOTS = {0, 1, 2, 3};
    private static final int[] EMPTY_SLOTS = new int[0];
    private static final int[] INPUT_SLOTS = {SLOT_INPUT};
    private static final int[] OUTPUT_SLOTS = {SLOT_OUTPUT, SLOT_GAS_CELL_OUT};

    private final GasFurnaceEngine engine;

    public GasFurnaceBlockEntity(BlockPos pos, BlockState state) {
        this(GiantGasModule.GAS_FURNACE_BE.get(), pos, state, new GasFurnaceEngine());
    }

    /** Extensible constructor for addon gas furnaces with custom {@link BlockEntityType} and engine. */
    public GasFurnaceBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state, GasFurnaceEngine engine) {
        super(type, pos, state, INVENTORY_SIZE);
        this.engine = engine != null ? engine : new GasFurnaceEngine();
    }

    @Override
    protected void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        engine.configure(EceraConfig.gasFurnaceGasPerItem(), EceraConfig.gasFurnaceBaseTicks());

        var upgrades = items.subList(UPGRADE_START, UPGRADE_START + UPGRADE_COUNT);
        int oc = EceraUpgradeHelper.readProfile(upgrades).overclockers();
        if (oc != engine.overclockers()) {
            engine.setOverclockers(oc);
            changed = true;
        }

        // Drain gas cell / bucket from slot 2 -> 3 preserving original fluidId
        changed |=
                drainContainerSlot(
                        SLOT_GAS_CELL_IN,
                        SLOT_GAS_CELL_OUT,
                        this::acceptsGasFluid,
                        engine.tankCapacityMb() - engine.gasMb(),
                        (fid, amt) ->
                                GiantGasPlatform.resolveGasFuelDefinition(fid)
                                        .ifPresent(resolved -> engine.fillGas(resolved, amt, false)));

        // Resolve vanilla smelting recipe
        ItemStack input = items.get(SLOT_INPUT);
        boolean redstoneBlocked =
                EceraUpgradeHelper.hasRedstoneInverter(upgrades)
                        && !level.hasNeighborSignal(worldPosition);
        ItemStack result =
                redstoneBlocked || input.isEmpty()
                        ? ItemStack.EMPTY
                        : GiantGasPlatform.smeltingResult(level, input);
        boolean hasRecipe = !result.isEmpty();
        boolean canAcceptOut = hasRecipe && canMergeIntoSlot(SLOT_OUTPUT, result);

        GasMachineOutcome outcome = engine.tick(hasRecipe, canAcceptOut);
        if (outcome == GasMachineOutcome.COMPLETED) {
            input.shrink(1);
            mergeIntoSlot(SLOT_OUTPUT, result);
            changed = true;
        } else if (outcome == GasMachineOutcome.WORKING) {
            changed = true;
        }

        // Item & fluid upgrades
        var endpoints = sixSideEndpoints();
        changed |=
                EceraUpgradeHelper.executeItemUpgrades(
                        level,
                        upgrades,
                        endpoints,
                        this,
                        INPUT_SLOTS,
                        OUTPUT_SLOTS,
                        stack -> !GiantGasPlatform.smeltingResult(level, stack).isEmpty());
        changed |=
                EceraUpgradeHelper.executeFluidUpgrades(
                        level,
                        upgrades,
                        endpoints,
                        this::acceptsGasFluid,
                        (fid, amt) ->
                                GiantGasPlatform.resolveGasFuelDefinition(fid)
                                        .map(resolved -> engine.fillGas(resolved, amt, false))
                                        .orElse(0),
                        () -> engine.tankCapacityMb() - engine.gasMb(),
                        null,
                        null,
                        null);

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
        return engine.gasMb() <= 0 || currentFluidId.isEmpty() || currentFluidId.equals(fluidId);
    }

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
                    engine.restoreState(
                            def,
                            fid,
                            snapshot.amounts()[0],
                            engine.progress(),
                            engine.gasSpentOnCurrentItem());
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
            case SLOT_INPUT ->
                    !(getLevel() instanceof ServerLevel server)
                            || !GiantGasPlatform.smeltingResult(server, stack).isEmpty();
            case SLOT_GAS_CELL_IN ->
                    GiantGasPlatform.isDrainableContainer(stack, this::acceptsGasFluid);
            case 4, 5, 6, 7 -> EceraUpgradeHelper.isAcceptedUpgrade(stack, false, true);
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return MachineAccess.allowsInput(this, side)
                && (slot == SLOT_INPUT || slot == SLOT_GAS_CELL_IN)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return MachineAccess.allowsOutput(this, side)
                && (slot == SLOT_OUTPUT || slot == SLOT_GAS_CELL_OUT);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.gas_furnace");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new GasFurnaceMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveState(EceraDataWriter out) {
        out.putItems("ecera_items", items);
        out.putString("ecera_fuel", engine.storedFluidId());
        GasFuelDefinition def = engine.currentFuelDefinition();
        out.putString("ecera_fuel_def", def == null ? "" : def.id());
        out.putInt("ecera_gas", engine.gasMb());
        out.putInt("ecera_progress", engine.progress());
        out.putInt("ecera_spent", engine.gasSpentOnCurrentItem());
    }

    @Override
    protected void loadState(EceraDataReader in) {
        in.loadItems("ecera_items", items);
        engine.configure(EceraConfig.gasFurnaceGasPerItem(), EceraConfig.gasFurnaceBaseTicks());
        engine.setOverclockers(
                EceraUpgradeHelper.readProfile(
                                items.subList(UPGRADE_START, UPGRADE_START + UPGRADE_COUNT))
                        .overclockers());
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
                in.getInt("ecera_progress", 0),
                in.getInt("ecera_spent", 0));
    }

    // ---- Public Getters ----

    public GasFurnaceEngine engine() {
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

    public int gasMb() {
        return engine.gasMb();
    }

    public int progress() {
        return engine.progress();
    }

    public int operationTicks() {
        return engine.operationTicks();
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
        tag.putString("FuelKey", EceraTelemetryFormat.legacyFuelKey(currentFuel()));
        tag.putString("FuelFluidId", gasMb() > 0 ? storedFluidId() : "");
        tag.putString("FuelDefId", def == null ? "" : def.id());
        tag.putInt("F1Amt", gasMb());
        tag.putInt("F1Cap", tankCapacityMb());
        tag.putInt("Prog", EceraTelemetryFormat.progressPercent(progress(), operationTicks()));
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
                label,
                tag.getInt("F1Amt", 0),
                tag.getInt("F1Cap", GasFurnaceEngine.GAS_TANK_CAPACITY_MB),
                tag.getInt("Prog", 0));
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
                label,
                gasMb(),
                tankCapacityMb(),
                EceraTelemetryFormat.progressPercent(progress(), operationTicks()));
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            Component fuelLabel,
            int gasMb,
            int gasCap,
            int progressPct) {
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.fluid" : "top.ecera.fluid",
                        fuelLabel,
                        EceraDataSync.formatInt(gasMb),
                        EceraDataSync.formatInt(gasCap)));
        if (progressPct > 0) {
            out.accept(
                    Component.translatable(
                            jade ? "jade.ecera.progress" : "top.ecera.progress", progressPct));
        }
    }
}
