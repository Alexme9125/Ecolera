package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.CultureIncubatorEngine;
import com.ecolera.ecera.common.gas.GasMachineOutcome;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.giant.EceraDataReader;
import com.ecolera.ecera.giant.EceraDataWriter;
import com.ecolera.ecera.giant.EceraFluidTankView;
import com.ecolera.ecera.giant.EceraUpgradeHelper;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantGasPlatform;
import com.ecolera.ecera.solar.EceraDataSync;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.energy.graph.EnergyGraph;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Culture Incubator ({@code ecera:culture_incubator}): LV Tier 1; converts {@code 1 bone_meal or
 * rotten_flesh + 100 mB water + 200 EU / 100t -> 100 mB ecera:culture_medium}, plus custom recipes
 * registered in {@link GasProcessRegistry}.
 */
public class CultureIncubatorBlockEntity extends GasMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer, EceraTelemetryProvider {

    public static final int SLOT_BONEMEAL = 0;
    public static final int SLOT_WATER_CELL_IN = 1;
    public static final int SLOT_WATER_CELL_OUT = 2;
    public static final int SLOT_CULTURE_CELL_IN = 3;
    public static final int SLOT_CULTURE_CELL_OUT = 4;
    public static final int SLOT_BATTERY = 5;
    public static final int UPGRADE_START = 6;
    public static final int UPGRADE_COUNT = 4;
    public static final int INVENTORY_SIZE = 10;

    private static final int[] ALL_AUTOMATED_SLOTS = {0, 1, 2, 3, 4, 5};
    private static final int[] EMPTY_SLOTS = new int[0];
    private static final int[] INPUT_SLOTS = {SLOT_BONEMEAL};
    private static final int[] OUTPUT_SLOTS = {SLOT_WATER_CELL_OUT, SLOT_CULTURE_CELL_OUT};
    private static final EnergyGraph.Ports SINK_PORTS =
            new EnergyGraph.Ports(Set.of(CapabilityFacade.Face.values()), Set.of(), false);

    private final CultureIncubatorEngine engine = new CultureIncubatorEngine();

    public CultureIncubatorBlockEntity(BlockPos pos, BlockState state) {
        this(GiantGasModule.CULTURE_INCUBATOR_BE.get(), pos, state);
    }

    /** Extensible constructor for addon subclasses supplying a custom {@link BlockEntityType}. */
    public CultureIncubatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, INVENTORY_SIZE);
    }

    @Override
    protected void serverTick(ServerLevel level, BlockState state) {
        lastTick = level.getServer().getTickCount();
        boolean changed = false;

        var upgrades = items.subList(UPGRADE_START, UPGRADE_START + UPGRADE_COUNT);
        var profile = EceraUpgradeHelper.readProfile(upgrades);
        if (!profile.equals(engine.upgrades())) {
            engine.setUpgrades(profile);
            changed = true;
        }

        // Battery discharge slot
        ItemStack battery = items.get(SLOT_BATTERY);
        if (!battery.isEmpty() && engine.demandedEu() > 0.0) {
            double drawn =
                    EuItems.discharge(
                            battery, engine.demandedEu(), engine.energyCapacity(), engine.inputTier());
            if (drawn > 0.0) {
                engine.injectEu(drawn);
                changed = true;
            } else if (GiantGasPlatform.isRedstoneDust(battery) && engine.demandedEu() >= 800.0) {
                engine.injectEu(800.0);
                battery.shrink(1);
                changed = true;
            }
        }

        // Drain water containers 1 -> 2
        changed |=
                drainContainerSlot(
                        SLOT_WATER_CELL_IN,
                        SLOT_WATER_CELL_OUT,
                        GiantGasPlatform::isWaterFluid,
                        CultureIncubatorEngine.WATER_TANK_CAPACITY_MB - engine.waterMb(),
                        (fid, amt) -> engine.fillWater(amt, false));

        // Fill culture medium containers 3 -> 4 (supports both ic2:fluid_cell and ic2:empty_cell!)
        changed |=
                fillContainerSlot(
                        SLOT_CULTURE_CELL_IN,
                        SLOT_CULTURE_CELL_OUT,
                        EceraIds.CULTURE_MEDIUM_ID,
                        engine.cultureMb(),
                        amt -> engine.drainCulture(amt, false));

        // Process nutrient + water -> culture_medium via GasProcessRegistry
        boolean redstoneBlocked =
                EceraUpgradeHelper.hasRedstoneInverter(upgrades)
                        && !level.hasNeighborSignal(worldPosition);
        ItemStack inputStack = items.get(SLOT_BONEMEAL);
        GasProcessRecipe matched = matchProcessRecipe(inputStack);
        GasMachineOutcome outcome;
        if (matched != null) {
            outcome =
                    engine.tickCustom(
                            !redstoneBlocked,
                            matched.inputFluidMb(),
                            matched.outputFluidMb(),
                            matched.baseEuPerTick(),
                            matched.ticks());
        } else {
            outcome = engine.tick(false);
        }
        if (outcome == GasMachineOutcome.COMPLETED && matched != null) {
            inputStack.shrink(matched.inputCount());
            changed = true;
        } else if (outcome == GasMachineOutcome.WORKING) {
            changed = true;
        }

        // Execute IC2 item & fluid upgrades
        var endpoints = sixSideEndpoints();
        changed |=
                EceraUpgradeHelper.executeItemUpgrades(
                        level,
                        upgrades,
                        endpoints,
                        this,
                        INPUT_SLOTS,
                        OUTPUT_SLOTS,
                        CultureIncubatorBlockEntity::isNutrientInput);
        changed |=
                EceraUpgradeHelper.executeFluidUpgrades(
                        level,
                        upgrades,
                        endpoints,
                        GiantGasPlatform::isWaterFluid,
                        (fid, amt) -> engine.fillWater(amt, false),
                        () -> CultureIncubatorEngine.WATER_TANK_CAPACITY_MB - engine.waterMb(),
                        () -> EceraIds.CULTURE_MEDIUM_ID,
                        engine::cultureMb,
                        amt -> engine.drainCulture(amt, false));

        syncActiveState(level, state, engine.isActive());
        if (changed) {
            setChanged();
        }
    }

    /**
     * Returns {@code true} if {@code stack} is an accepted nutrient input ({@code #ecc2:culture_nutrients},
     * Bone Meal, or Rotten Flesh).
     */
    public static boolean isNutrientInput(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (GiantGasPlatform.hasItemTag(stack, EceraIds.TAG_CULTURE_NUTRIENTS)
                || stack.is(Items.BONE_MEAL)
                || stack.is(Items.ROTTEN_FLESH)) {
            return true;
        }
        return GasProcessRegistry.DEFAULT.acceptsInputItem(
                GasProcessMachine.CULTURE_INCUBATOR,
                GiantGasPlatform.itemId(stack),
                0,
                tag -> GiantGasPlatform.hasItemTag(stack, tag));
    }

    private static GasProcessRecipe matchProcessRecipe(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        var found =
                GasProcessRegistry.DEFAULT.matchItem(
                        GasProcessMachine.CULTURE_INCUBATOR,
                        GiantGasPlatform.itemId(stack),
                        stack.getCount(),
                        0,
                        tag -> GiantGasPlatform.hasItemTag(stack, tag));
        if (found.isPresent()) {
            return found.get();
        }
        if (stack.is(Items.BONE_MEAL) || stack.is(Items.ROTTEN_FLESH)) {
            return GasProcessRegistry.DEFAULT
                    .byId(GasProcessRegistry.DEFAULT_CULTURE_INCUBATOR.id())
                    .orElse(GasProcessRegistry.DEFAULT_CULTURE_INCUBATOR);
        }
        return null;
    }

    // ---- WorldPowerPort & EuBuffer ----

    @Override
    public EnergyGraph.Ports energyPorts() {
        return SINK_PORTS;
    }

    @Override
    public boolean ranThisTick(ServerLevel level) {
        return !isRemoved() && lastTick == level.getServer().getTickCount();
    }

    @Override
    public boolean source() {
        return false;
    }

    @Override
    public double packetLimit() {
        return engine.maxInputPacket();
    }

    @Override
    public double receive(double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double remainder = engine.injectEu(amount);
        double accepted = Math.max(0.0, amount - remainder);
        if (accepted > 0.0) {
            setChanged();
        }
        return accepted;
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(engine.storedEu(), engine.energyCapacity());
    }

    // ---- Fluid & Item Capabilities ----

    @Override
    public EceraFluidTankView fluidCapabilityTank(Direction side) {
        return new EceraFluidTankView() {
            @Override
            public int tankCount() {
                return 2;
            }

            @Override
            public String fluidId(int tank) {
                if (tank == 0) {
                    return engine.waterMb() > 0 ? EceraIds.MINECRAFT_WATER_ID : "";
                }
                if (tank == 1) {
                    return engine.cultureMb() > 0 ? EceraIds.CULTURE_MEDIUM_ID : "";
                }
                return "";
            }

            @Override
            public int fluidAmount(int tank) {
                return tank == 0 ? engine.waterMb() : tank == 1 ? engine.cultureMb() : 0;
            }

            @Override
            public int tankCapacity(int tank) {
                return tank == 0
                        ? CultureIncubatorEngine.WATER_TANK_CAPACITY_MB
                        : tank == 1 ? CultureIncubatorEngine.CULTURE_TANK_CAPACITY_MB : 0;
            }

            @Override
            public boolean acceptsFluid(int tank, String fluidId) {
                return tank == 0 && GiantGasPlatform.isWaterFluid(fluidId);
            }

            @Override
            public boolean allowsInput() {
                return true;
            }

            @Override
            public boolean allowsOutput() {
                return true;
            }

            @Override
            public int fillFluid(int tank, String fluidId, int amount, boolean simulate) {
                if ((tank != -1 && tank != 0) || !GiantGasPlatform.isWaterFluid(fluidId)) {
                    return 0;
                }
                return engine.fillWater(amount, simulate);
            }

            @Override
            public int drainFluid(int tank, String fluidId, int maxDrain, boolean simulate) {
                if (tank != -1 && tank != 1) {
                    return 0;
                }
                if (!fluidId.isEmpty() && !EceraIds.CULTURE_MEDIUM_ID.equals(fluidId)) {
                    return 0;
                }
                return engine.drainCulture(maxDrain, simulate);
            }

            @Override
            public String defaultDrainFluidId() {
                return engine.cultureMb() > 0 ? EceraIds.CULTURE_MEDIUM_ID : "";
            }

            @Override
            public void restoreSnapshot(Snapshot snapshot) {
                if (snapshot.amounts().length >= 2) {
                    engine.setWaterMb(snapshot.amounts()[0]);
                    engine.setCultureMb(snapshot.amounts()[1]);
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
            case SLOT_BONEMEAL -> isNutrientInput(stack);
            case SLOT_WATER_CELL_IN ->
                    GiantGasPlatform.isDrainableContainer(stack, GiantGasPlatform::isWaterFluid);
            case SLOT_CULTURE_CELL_IN ->
                    GiantGasPlatform.isFillableContainer(stack, EceraIds.CULTURE_MEDIUM_ID);
            case SLOT_BATTERY ->
                    EuItems.canDischarge(stack, engine.inputTier())
                            || GiantGasPlatform.isRedstoneDust(stack);
            case 6, 7, 8, 9 -> EceraUpgradeHelper.isAcceptedUpgrade(stack, true, true);
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (!MachineAccess.allowsInput(this, side)) {
            return false;
        }
        if (slot == SLOT_BATTERY) {
            return EuItems.canSupplyCharge(stack, engine.inputTier())
                    || GiantGasPlatform.isRedstoneDust(stack);
        }
        return (slot == SLOT_BONEMEAL
                        || slot == SLOT_WATER_CELL_IN
                        || slot == SLOT_CULTURE_CELL_IN)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return MachineAccess.allowsOutput(this, side)
                && (slot == SLOT_WATER_CELL_OUT || slot == SLOT_CULTURE_CELL_OUT);
    }

    @Override
    public int automationLimit(int slot, ItemStack stack) {
        return slot == SLOT_BATTERY ? EuItems.powerSlotLimit(stack) : stack.getMaxStackSize();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.culture_incubator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CultureIncubatorMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveState(EceraDataWriter out) {
        out.putItems("ecera_items", items);
        out.putDouble("ecera_eu", engine.storedEu());
        out.putInt("ecera_water", engine.waterMb());
        out.putInt("ecera_culture", engine.cultureMb());
        out.putInt("ecera_progress", engine.progress());
    }

    @Override
    protected void loadState(EceraDataReader in) {
        in.loadItems("ecera_items", items);
        engine.setUpgrades(
                EceraUpgradeHelper.readProfile(
                        items.subList(UPGRADE_START, UPGRADE_START + UPGRADE_COUNT)));
        engine.setStoredEu(in.getDouble("ecera_eu", 0.0));
        engine.setWaterMb(in.getInt("ecera_water", 0));
        engine.setCultureMb(in.getInt("ecera_culture", 0));
        engine.setProgress(in.getInt("ecera_progress", 0));
    }

    // ---- Public Getters ----

    public CultureIncubatorEngine engine() {
        return engine;
    }

    public int waterMb() {
        return engine.waterMb();
    }

    public int cultureMb() {
        return engine.cultureMb();
    }

    public double storedEu() {
        return engine.storedEu();
    }

    public double energyCapacity() {
        return engine.energyCapacity();
    }

    public int progress() {
        return engine.progress();
    }

    public int operationTicks() {
        return engine.operationTicks();
    }

    @Override
    public List<FluidContents> fluidContents() {
        return List.of(
                engine.waterMb() > 0
                        ? new FluidContents(
                                GiantGasPlatform.fluidDisplayName(EceraIds.MINECRAFT_WATER_ID),
                                engine.waterMb(),
                                CultureIncubatorEngine.WATER_TANK_CAPACITY_MB)
                        : FluidContents.empty(CultureIncubatorEngine.WATER_TANK_CAPACITY_MB),
                engine.cultureMb() > 0
                        ? new FluidContents(
                                GiantGasPlatform.fluidDisplayName(EceraIds.CULTURE_MEDIUM_ID),
                                engine.cultureMb(),
                                CultureIncubatorEngine.CULTURE_TANK_CAPACITY_MB)
                        : FluidContents.empty(CultureIncubatorEngine.CULTURE_TANK_CAPACITY_MB));
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction hitSide) {
        tag.putLong("Eu", Math.round(storedEu()));
        tag.putLong("EuMax", Math.round(energyCapacity()));
        tag.putInt("F1Amt", waterMb());
        tag.putInt("F1Cap", CultureIncubatorEngine.WATER_TANK_CAPACITY_MB);
        tag.putInt("F2Amt", cultureMb());
        tag.putInt("F2Cap", CultureIncubatorEngine.CULTURE_TANK_CAPACITY_MB);
        tag.putInt("Prog", EceraTelemetryFormat.progressPercent(progress(), operationTicks()));
    }

    @Override
    public void appendEceraClientTelemetry(
            EceraTelemetryReader tag, Direction hitSide, Consumer<Component> out) {
        emitTelemetry(
                out,
                true,
                tag.getLong("Eu", 0L),
                tag.getLong("EuMax", 0L),
                tag.getInt("F1Amt", 0),
                tag.getInt("F1Cap", CultureIncubatorEngine.WATER_TANK_CAPACITY_MB),
                tag.getInt("F2Amt", 0),
                tag.getInt("F2Cap", CultureIncubatorEngine.CULTURE_TANK_CAPACITY_MB),
                tag.getInt("Prog", 0));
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
                Math.round(storedEu()),
                Math.round(energyCapacity()),
                waterMb(),
                CultureIncubatorEngine.WATER_TANK_CAPACITY_MB,
                cultureMb(),
                CultureIncubatorEngine.CULTURE_TANK_CAPACITY_MB,
                EceraTelemetryFormat.progressPercent(progress(), operationTicks()));
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            long eu,
            long euMax,
            int waterMb,
            int waterCap,
            int cultureMb,
            int cultureCap,
            int progressPct) {
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.fluid" : "top.ecera.fluid",
                        Component.translatable("gui.ecera.gas.water"),
                        EceraDataSync.formatInt(waterMb),
                        EceraDataSync.formatInt(waterCap)));
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.fluid" : "top.ecera.fluid",
                        Component.translatable("gui.ecera.gas.culture_medium"),
                        EceraDataSync.formatInt(cultureMb),
                        EceraDataSync.formatInt(cultureCap)));
        if (progressPct > 0) {
            out.accept(
                    Component.translatable(
                            jade ? "jade.ecera.progress" : "top.ecera.progress", progressPct));
        }
    }
}
