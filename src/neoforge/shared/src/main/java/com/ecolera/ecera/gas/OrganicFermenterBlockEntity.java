package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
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
 * Organic Fermenter ({@code ecera:organic_fermenter}): LV Tier 1; ferments {@code 50 mB
 * ecera:culture_medium + any edible item (nutrition H > 0) + 800 FE / 100t -> 30 * H mB mhera:biogas},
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
        if (!battery.isEmpty() && engine.demandedFe() > 0.0) {
            long drawn = com.machinera.mhera.power.FeTransfer.discharge(this, battery, maxReceive());
            if (drawn > 0) {
                changed = true;
            } else if (GiantGasPlatform.isRedstoneDust(battery) && engine.demandedFe() >= 3_200.0) {
                engine.injectFe(3_200.0);
                battery.shrink(1);
                changed = true;
            }
        }

        // Drain input fluid containers 2 -> 3
        changed |=
                drainContainerSlot(
                        SLOT_CULTURE_CELL_IN,
                        SLOT_CULTURE_CELL_OUT,
                        this::acceptsInputFluid,
                        OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB - engine.cultureMb(),
                        (fid, amt) -> engine.fillInputFluid(fid, amt, false));

        // Fill output fluid containers 4 -> 5
        changed |=
                fillContainerSlot(
                        SLOT_BIOGAS_CELL_IN,
                        SLOT_BIOGAS_CELL_OUT,
                        engine.outputFluidId(),
                        engine.biogasMb(),
                        amt -> engine.drainOutputFluid(amt, false));

        // Ferment food or explicit custom GasProcessRegistry recipe with dynamic fluids
        engine.configure(
                EceraConfig.organicFermenterBiogasPerHunger(),
                EceraConfig.organicFermenterCulturePerOp());
        boolean redstoneBlocked =
                EceraUpgradeHelper.hasRedstoneInverter(upgrades)
                        && !level.hasNeighborSignal(worldPosition);
        ItemStack food = items.get(SLOT_FOOD_INPUT);
        int nutrition = redstoneBlocked ? 0 : GiantGasPlatform.foodNutrition(food);
        String currentInputFluid = engine.inputFluidId();
        GasProcessRecipe matchedRecipe =
                redstoneBlocked ? null : matchProcessRecipe(food, nutrition, currentInputFluid);
        int consumeCount = matchedRecipe == null ? 0 : matchedRecipe.inputCount();
        ItemStack remainder = matchedRecipe == null ? ItemStack.EMPTY
                : GiantGasPlatform.foodContainerRemainder(food.copyWithCount(1));
        boolean canAcceptRemainder = true;
        if (!remainder.isEmpty()) {
            int space = Math.min(remainder.getMaxStackSize(), getMaxStackSize(remainder))
                    - items.get(SLOT_CONTAINER_RETURN).getCount();
            int count = OrganicFermenterEngine.containerReturnCount(
                    consumeCount, remainder.getCount(), space);
            canAcceptRemainder = count > 0;
            if (canAcceptRemainder) {
                remainder = remainder.copyWithCount(count);
                canAcceptRemainder = canMergeIntoSlot(SLOT_CONTAINER_RETURN, remainder);
            }
        }

        GasMachineOutcome outcome;
        if (matchedRecipe != null) {
            if (matchedRecipe.isFoodNutritionRecipe()
                    && GasProcessRegistry.DEFAULT_ORGANIC_FERMENTER.id().equals(matchedRecipe.id())) {
                outcome = engine.tick(nutrition, canAcceptRemainder);
            } else {
                int yieldMb =
                        matchedRecipe.resolveOutputMb(
                                nutrition, OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB);
                int fingerprint =
                        Math.max(1, Math.abs((matchedRecipe.id() + "|" + nutrition).hashCode()));
                outcome =
                        engine.tickCustom(
                                true,
                                fingerprint,
                                yieldMb,
                                matchedRecipe.inputFluidMb(),
                                matchedRecipe.baseFePerTick(),
                                matchedRecipe.ticks(),
                                matchedRecipe.outputFluidId(),
                                canAcceptRemainder);
            }
        } else {
            outcome = engine.tick(0, canAcceptRemainder);
        }
        if (outcome == GasMachineOutcome.COMPLETED && matchedRecipe != null) {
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
                        this::acceptsInputFluid,
                        (fid, amt) -> engine.fillInputFluid(fid, amt, false),
                        () -> OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB - engine.cultureMb(),
                        engine::outputFluidId,
                        engine::biogasMb,
                        amt -> engine.drainOutputFluid(amt, false));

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
    public double receive(double amount) {
        if (amount <= 0.0 || !Double.isFinite(amount)) {
            return 0.0;
        }
        double remainder = engine.injectFe(amount);
        double accepted = Math.max(0.0, amount - remainder);
        if (accepted > 0.0) {
            setChanged();
        }
        return accepted;
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(engine.storedFe(), engine.energyCapacity());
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
                    return engine.inputFluidId();
                }
                if (tank == 1) {
                    return engine.outputFluidId();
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
                return tank == 0 && acceptsInputFluid(fluidId);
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
                if ((tank != -1 && tank != 0) || !acceptsInputFluid(fluidId)) {
                    return 0;
                }
                return engine.fillInputFluid(fluidId, amount, simulate);
            }

            @Override
            public int drainFluid(int tank, String fluidId, int maxDrain, boolean simulate) {
                if (tank != -1 && tank != 1) {
                    return 0;
                }
                String outId = engine.outputFluidId();
                if (outId.isEmpty() || (!fluidId.isEmpty() && !outId.equals(fluidId))) {
                    return 0;
                }
                return engine.drainOutputFluid(maxDrain, simulate);
            }

            @Override
            public String defaultDrainFluidId() {
                return engine.outputFluidId();
            }

            @Override
            public void restoreSnapshot(Snapshot snapshot) {
                if (snapshot.amounts().length >= 2) {
                    String inId = snapshot.fluidIds().length > 0 ? snapshot.fluidIds()[0] : "";
                    String outId = snapshot.fluidIds().length > 1 ? snapshot.fluidIds()[1] : "";
                    engine.setInputFluid(inId, snapshot.amounts()[0]);
                    engine.setOutputFluid(outId, snapshot.amounts()[1]);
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

    public static boolean isAcceptedInputFluid(String fluidId) {
        return GiantGasPlatform.acceptsProcessInputFluid(
                        GasProcessMachine.ORGANIC_FERMENTER, fluidId)
                || GiantGasPlatform.isCultureMediumFluid(fluidId);
    }

    private boolean acceptsInputFluid(String fluidId) {
        if (!isAcceptedInputFluid(fluidId)) {
            return false;
        }
        return engine.cultureMb() <= 0 || engine.inputFluidId().equals(fluidId);
    }

    private static GasProcessRecipe matchProcessRecipe(
            ItemStack stack, int nutrition, String inputFluidId) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return GasProcessRegistry.DEFAULT
                .match(
                        GasProcessMachine.ORGANIC_FERMENTER,
                        GiantGasPlatform.itemId(stack),
                        stack.getCount(),
                        nutrition,
                        tag -> GiantGasPlatform.hasItemTag(stack, tag),
                        inputFluidId,
                        "c",
                        tag -> GiantGasPlatform.hasFluidTag(inputFluidId, tag))
                .orElse(null);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_FOOD_INPUT -> isAcceptedInput(stack);
            case SLOT_CULTURE_CELL_IN ->
                    GiantGasPlatform.isDrainableContainer(
                            stack, OrganicFermenterBlockEntity::isAcceptedInputFluid);
            case SLOT_BIOGAS_CELL_IN ->
                    GiantGasPlatform.isFillableProcessOutputContainer(
                            stack, GasProcessMachine.ORGANIC_FERMENTER, engine.outputFluidId());
            case SLOT_BATTERY ->
                    FeItems.canDischarge(stack)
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
            return FeItems.canSupply(stack)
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
        out.putLong("fe", (long) engine.storedFe());
        out.putInt("ecera_culture", engine.cultureMb());
        out.putString("ecera_input_fluid", engine.inputFluidId());
        out.putInt("ecera_biogas", engine.biogasMb());
        out.putString("ecera_output_fluid", engine.outputFluidId());
        out.putInt("ecera_progress", engine.progress());
        out.putInt("ecera_nutrition", engine.activeNutrition());
    }

    @Override
    protected void loadState(EceraDataReader in) {
        in.loadItems("ecera_items", items);
        engine.setUpgrades(
                EceraUpgradeHelper.readProfile(
                        items.subList(UPGRADE_START, UPGRADE_START + UPGRADE_COUNT)));
        engine.setStoredEu(in.getLong("fe", 0L));
        engine.setInputFluid(in.getString("ecera_input_fluid", ""), in.getInt("ecera_culture", 0));
        engine.setOutputFluid(in.getString("ecera_output_fluid", ""), in.getInt("ecera_biogas", 0));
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

    public String inputFluidId() {
        return engine.inputFluidId();
    }

    public int biogasMb() {
        return engine.biogasMb();
    }

    public String outputFluidId() {
        return engine.outputFluidId();
    }

    public double storedFe() {
        return engine.storedFe();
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
        String inId = engine.inputFluidId();
        String outId = engine.outputFluidId();
        return List.of(
                engine.cultureMb() > 0 && !inId.isEmpty()
                        ? new FluidContents(
                                GiantGasPlatform.fluidDisplayName(inId),
                                engine.cultureMb(),
                                OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB)
                        : FluidContents.empty(OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB),
                engine.biogasMb() > 0 && !outId.isEmpty()
                        ? new FluidContents(
                                GiantGasPlatform.fluidDisplayName(outId),
                                engine.biogasMb(),
                                OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB)
                        : FluidContents.empty(OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB));
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, Direction hitSide) {
        tag.putLong("Fe", Math.round(storedFe()));
        tag.putLong("FeMax", Math.round(energyCapacity()));
        tag.putInt("F1Amt", cultureMb());
        tag.putInt("F1Cap", OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB);
        tag.putString("F1Id", inputFluidId());
        tag.putInt("F2Amt", biogasMb());
        tag.putInt("F2Cap", OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB);
        tag.putString("F2Id", outputFluidId());
        tag.putInt("Prog", EceraTelemetryFormat.progressPercent(progress(), operationTicks()));
    }

    @Override
    public void appendEceraClientTelemetry(
            EceraTelemetryReader tag, Direction hitSide, Consumer<Component> out) {
        emitTelemetry(
                out,
                true,
                tag.getLong("Fe", 0L),
                tag.getLong("FeMax", 0L),
                tag.getString("F1Id", ""),
                tag.getInt("F1Amt", 0),
                tag.getInt("F1Cap", OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB),
                tag.getString("F2Id", ""),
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
                Math.round(storedFe()),
                Math.round(energyCapacity()),
                inputFluidId(),
                cultureMb(),
                OrganicFermenterEngine.CULTURE_TANK_CAPACITY_MB,
                outputFluidId(),
                biogasMb(),
                OrganicFermenterEngine.BIOGAS_TANK_CAPACITY_MB,
                EceraTelemetryFormat.progressPercent(progress(), operationTicks()));
    }

    private static void emitTelemetry(
            Consumer<Component> out,
            boolean jade,
            long fe,
            long feMax,
            String inputFluidId,
            int cultureMb,
            int cultureCap,
            String outputFluidId,
            int biogasMb,
            int biogasCap,
            int progressPct) {
        Component inLabel =
                inputFluidId.isEmpty()
                        ? Component.translatable("gui.ecera.gas.culture_medium")
                        : EceraTelemetryFormat.fluidLabel(inputFluidId);
        Component outLabel =
                outputFluidId.isEmpty()
                        ? Component.translatable("gui.ecera.gas.biogas")
                        : EceraTelemetryFormat.fluidLabel(outputFluidId);
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.fluid" : "top.ecera.fluid",
                        inLabel,
                        EceraDataSync.formatInt(cultureMb),
                        EceraDataSync.formatInt(cultureCap)));
        out.accept(
                Component.translatable(
                        jade ? "jade.ecera.fluid" : "top.ecera.fluid",
                        outLabel,
                        EceraDataSync.formatInt(biogasMb),
                        EceraDataSync.formatInt(biogasCap)));
        if (progressPct > 0) {
            out.accept(
                    Component.translatable(
                            jade ? "jade.ecera.progress" : "top.ecera.progress", progressPct));
        }
    }

    @Override
    public long maxReceive() { return (long) engine.inputLimit(); }

    @Override
    public long maxExtract() { return 0; }
}
