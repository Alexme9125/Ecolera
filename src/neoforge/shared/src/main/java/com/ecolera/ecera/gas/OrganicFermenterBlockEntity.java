package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasMachineOutcome;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.gas.OrganicFermenterEngine;
import com.ecolera.ecera.config.EceraConfig;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Organic Fermenter ({@code ecera:organic_fermenter}): LV Tier 1; ferments {@code 50 mB
 * ecera:culture_medium + any edible item (nutrition H > 0) + 200 EU / 100t -> 30 * H mB mhera:biogas},
 * plus explicit custom recipes registered in {@link GasProcessRegistry}.
 */
public class OrganicFermenterBlockEntity extends GasMachineBlockEntityBase
        implements WorldPowerPort, EuBuffer, EceraTelemetryProvider {

    public static final int SLOT_FOOD_INPUT = 0;
    public static final int SLOT_CONTAINER_RETURN = 1;
    public static final int SLOT_CULTURE_CELL_IN = 2;
    public static final int SLOT_CULTURE_CELL_OUT = 3;
    public static final int SLOT_BIOGAS_CELL_IN = 4;
    public static final int SLOT_BIOGAS_CELL_OUT = 5;
    public static final int SLOT_BATTERY = 6;
    public static final int UPGRADE_START = 7;
    public static final int UPGRADE_COUNT = 4;
    public static final int INVENTORY_SIZE = 11;

    private static final int[] ALL_AUTOMATED_SLOTS = {0, 1, 2, 3, 4, 5, 6};
    private static final int[] EMPTY_SLOTS = new int[0];
    private static final int[] INPUT_SLOTS = {SLOT_FOOD_INPUT};
    private static final int[] OUTPUT_SLOTS = {
        SLOT_CONTAINER_RETURN, SLOT_CULTURE_CELL_OUT, SLOT_BIOGAS_CELL_OUT
    };
    private static final EnergyGraph.Ports SINK_PORTS =
            new EnergyGraph.Ports(Set.of(CapabilityFacade.Face.values()), Set.of(), false);

    private final OrganicFermenterEngine engine = new OrganicFermenterEngine();

    public OrganicFermenterBlockEntity(BlockPos pos, BlockState state) {
        this(GiantGasModule.ORGANIC_FERMENTER_BE.get(), pos, state);
    }

    /** Extensible constructor for addon subclasses supplying a custom {@link BlockEntityType}. */
    public OrganicFermenterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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

        // Drain culture medium containers 2 -> 3
        changed |=
                drainContainerSlot(
                        SLOT_CULTURE_CELL_IN,
                        SLOT_CULTURE_CELL_OUT,
                        GiantGasPlatform::isCultureMediumFluid,
                        OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB - engine.cultureMb(),
                        (fid, amt) -> engine.fillCulture(amt, false));

        // Fill biogas containers 4 -> 5 (ic2:fluid_cell -> mhera:biogas_cell, bucket -> ic2:biogas_bucket)
        changed |=
                fillContainerSlot(
                        SLOT_BIOGAS_CELL_IN,
                        SLOT_BIOGAS_CELL_OUT,
                        EceraIds.MHERA_BIOGAS_ID,
                        engine.biogasMb(),
                        amt -> engine.drainBiogas(amt, false));

        // Ferment food or explicit custom GasProcessRegistry recipe + culture_medium -> biogas
        engine.configure(
                EceraConfig.organicFermenterBiogasPerHunger(),
                EceraConfig.organicFermenterCulturePerOp());
        boolean redstoneBlocked =
                EceraUpgradeHelper.hasRedstoneInverter(upgrades)
                        && !level.hasNeighborSignal(worldPosition);
        ItemStack food = items.get(SLOT_FOOD_INPUT);
        int nutrition = redstoneBlocked ? 0 : GiantGasPlatform.foodNutrition(food);
        GasProcessRecipe customRecipe = redstoneBlocked ? null : matchExplicitRecipe(food, nutrition);
        ItemStack remainder =
                (nutrition > 0 || customRecipe != null)
                        ? GiantGasPlatform.foodContainerRemainder(food)
                        : ItemStack.EMPTY;
        boolean canAcceptRemainder =
                remainder.isEmpty() || canMergeIntoSlot(SLOT_CONTAINER_RETURN, remainder);

        GasMachineOutcome outcome;
        int consumeCount = 1;
        if (customRecipe != null) {
            consumeCount = customRecipe.inputCount();
            int yieldMb =
                    customRecipe.resolveOutputMb(
                            nutrition, OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB);
            outcome =
                    engine.tickCustom(
                            true,
                            Math.max(1, Math.abs(customRecipe.id().hashCode())),
                            yieldMb,
                            customRecipe.inputFluidMb(),
                            customRecipe.baseEuPerTick(),
                            customRecipe.ticks(),
                            canAcceptRemainder);
        } else {
            outcome = engine.tick(nutrition, canAcceptRemainder);
        }
        if (outcome == GasMachineOutcome.COMPLETED) {
            food.shrink(consumeCount);
            if (!remainder.isEmpty()) {
                mergeIntoSlot(SLOT_CONTAINER_RETURN, remainder);
            }
            changed = true;
        } else if (outcome == GasMachineOutcome.WORKING) {
            changed = true;
        }

        // Execute item & fluid upgrades
        var endpoints = sixSideEndpoints();
        changed |=
                EceraUpgradeHelper.executeItemUpgrades(
                        level,
                        upgrades,
                        endpoints,
                        this,
                        INPUT_SLOTS,
                        OUTPUT_SLOTS,
                        OrganicFermenterBlockEntity::isAcceptedInput);
        changed |=
                EceraUpgradeHelper.executeFluidUpgrades(
                        level,
                        upgrades,
                        endpoints,
                        GiantGasPlatform::isCultureMediumFluid,
                        (fid, amt) -> engine.fillCulture(amt, false),
                        () -> OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB - engine.cultureMb(),
                        () -> EceraIds.MHERA_BIOGAS_ID,
                        engine::biogasMb,
                        amt -> engine.drainBiogas(amt, false));

        syncActiveState(level, state, engine.isActive());
        if (changed) {
            setChanged();
        }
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
                    return engine.cultureMb() > 0 ? EceraIds.CULTURE_MEDIUM_ID : "";
                }
                if (tank == 1) {
                    return engine.biogasMb() > 0 ? EceraIds.MHERA_BIOGAS_ID : "";
                }
                return "";
            }

            @Override
            public int fluidAmount(int tank) {
                return tank == 0 ? engine.cultureMb() : tank == 1 ? engine.biogasMb() : 0;
            }

            @Override
            public int tankCapacity(int tank) {
                return tank == 0
                        ? OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB
                        : tank == 1 ? OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB : 0;
            }

            @Override
            public boolean acceptsFluid(int tank, String fluidId) {
                return tank == 0 && GiantGasPlatform.isCultureMediumFluid(fluidId);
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
                if ((tank != -1 && tank != 0) || !GiantGasPlatform.isCultureMediumFluid(fluidId)) {
                    return 0;
                }
                return engine.fillCulture(amount, simulate);
            }

            @Override
            public int drainFluid(int tank, String fluidId, int maxDrain, boolean simulate) {
                if (tank != -1 && tank != 1) {
                    return 0;
                }
                if (!fluidId.isEmpty() && !EceraIds.MHERA_BIOGAS_ID.equals(fluidId)) {
                    return 0;
                }
                return engine.drainBiogas(maxDrain, simulate);
            }

            @Override
            public String defaultDrainFluidId() {
                return engine.biogasMb() > 0 ? EceraIds.MHERA_BIOGAS_ID : "";
            }

            @Override
            public void restoreSnapshot(Snapshot snapshot) {
                if (snapshot.amounts().length >= 2) {
                    engine.setCultureMb(snapshot.amounts()[0]);
                    engine.setBiogasMb(snapshot.amounts()[1]);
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

    public static boolean isAcceptedInput(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        int nutrition = GiantGasPlatform.foodNutrition(stack);
        if (nutrition > 0) {
            return true;
        }
        return GasProcessRegistry.DEFAULT.acceptsInputItem(
                GasProcessMachine.ORGANIC_FERMENTER,
                GiantGasPlatform.itemId(stack),
                nutrition,
                tag -> GiantGasPlatform.hasItemTag(stack, tag));
    }

    private static GasProcessRecipe matchExplicitRecipe(ItemStack stack, int nutrition) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return GasProcessRegistry.DEFAULT
                .matchItem(
                        GasProcessMachine.ORGANIC_FERMENTER,
                        GiantGasPlatform.itemId(stack),
                        stack.getCount(),
                        nutrition,
                        tag -> GiantGasPlatform.hasItemTag(stack, tag))
                .filter(recipe -> !recipe.isFoodNutritionRecipe())
                .orElse(null);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_FOOD_INPUT -> isAcceptedInput(stack);
            case SLOT_CULTURE_CELL_IN ->
                    GiantGasPlatform.isDrainableContainer(
                            stack, GiantGasPlatform::isCultureMediumFluid);
            case SLOT_BIOGAS_CELL_IN ->
                    GiantGasPlatform.isFillableContainer(stack, EceraIds.MHERA_BIOGAS_ID);
            case SLOT_BATTERY ->
                    EuItems.canDischarge(stack, engine.inputTier())
                            || GiantGasPlatform.isRedstoneDust(stack);
            case 7, 8, 9, 10 -> EceraUpgradeHelper.isAcceptedUpgrade(stack, true, true);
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
        return (slot == SLOT_FOOD_INPUT
                        || slot == SLOT_CULTURE_CELL_IN
                        || slot == SLOT_BIOGAS_CELL_IN)
                && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return MachineAccess.allowsOutput(this, side)
                && (slot == SLOT_CONTAINER_RETURN
                        || slot == SLOT_CULTURE_CELL_OUT
                        || slot == SLOT_BIOGAS_CELL_OUT);
    }

    @Override
    public int automationLimit(int slot, ItemStack stack) {
        return slot == SLOT_BATTERY ? EuItems.powerSlotLimit(stack) : stack.getMaxStackSize();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.organic_fermenter");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new OrganicFermenterMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveState(EceraDataWriter out) {
        out.putItems("ecera_items", items);
        out.putDouble("ecera_eu", engine.storedEu());
        out.putInt("ecera_culture", engine.cultureMb());
        out.putInt("ecera_biogas", engine.biogasMb());
        out.putInt("ecera_progress", engine.progress());
        out.putInt("ecera_nutrition", engine.activeNutrition());
    }

    @Override
    protected void loadState(EceraDataReader in) {
        in.loadItems("ecera_items", items);
        engine.setUpgrades(
                EceraUpgradeHelper.readProfile(
                        items.subList(UPGRADE_START, UPGRADE_START + UPGRADE_COUNT)));
        engine.setStoredEu(in.getDouble("ecera_eu", 0.0));
        engine.setCultureMb(in.getInt("ecera_culture", 0));
        engine.setBiogasMb(in.getInt("ecera_biogas", 0));
        engine.setProgress(in.getInt("ecera_progress", 0));
        engine.setActiveNutrition(in.getInt("ecera_nutrition", 0));
    }

    // ---- Public Getters ----

    public OrganicFermenterEngine engine() {
        return engine;
    }

    public int cultureMb() {
        return engine.cultureMb();
    }

    public int biogasMb() {
        return engine.biogasMb();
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
                engine.cultureMb() > 0
                        ? new FluidContents(
                                GiantGasPlatform.fluidDisplayName(EceraIds.CULTURE_MEDIUM_ID),
                                engine.cultureMb(),
                                OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB)
                        : FluidContents.empty(OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB),
                engine.biogasMb() > 0
                        ? new FluidContents(
                                GiantGasPlatform.fluidDisplayName(EceraIds.MHERA_BIOGAS_ID),
                                engine.biogasMb(),
                                OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB)
                        : FluidContents.empty(OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB));
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction hitSide) {
        tag.putLong("Eu", Math.round(storedEu()));
        tag.putLong("EuMax", Math.round(energyCapacity()));
        tag.putInt("F1Amt", cultureMb());
        tag.putInt("F1Cap", OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB);
        tag.putInt("F2Amt", biogasMb());
        tag.putInt("F2Cap", OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB);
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
                tag.getInt("F1Cap", OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB),
                tag.getInt("F2Amt", 0),
                tag.getInt("F2Cap", OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB),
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
                cultureMb(),
                OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB,
                biogasMb(),
                OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB,
                EceraTelemetryFormat.progressPercent(progress(), operationTicks()));
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            long eu,
            long euMax,
            int cultureMb,
            int cultureCap,
            int biogasMb,
            int biogasCap,
            int progressPct) {
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.fluid" : "top.ecera.fluid",
                        Component.translatable("gui.ecera.gas.culture_medium"),
                        EceraDataSync.formatInt(cultureMb),
                        EceraDataSync.formatInt(cultureCap)));
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.fluid" : "top.ecera.fluid",
                        Component.translatable("gui.ecera.gas.biogas"),
                        EceraDataSync.formatInt(biogasMb),
                        EceraDataSync.formatInt(biogasCap)));
        if (progressPct > 0) {
            out.accept(
                    Component.translatable(
                            jade ? "jade.ecera.progress" : "top.ecera.progress", progressPct));
        }
    }
}
