package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasGeneratorEngine;
import com.ecolera.ecera.config.EceraConfig;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.access.MachinePortCache;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Gas Generator BlockEntity: burns Water Gas (128 FE/t), Natural Gas (256 FE/t), or Biogas (128 FE/t)
 * from a 16,000 mB tank into a 64,000 FE MV Tier 2 buffer with 1 charging slot.
 */
public class GasGeneratorBlockEntity extends BlockEntity
        implements GasMachineBlock.TickableMachine,
                WorldPowerPort,
                EuBuffer,
                MachineAccessTarget,
                MenuProvider,
                EceraTelemetryProvider {

    /** Appended after the existing slots so pre-upgrade inventories retain their ordering. */
    public static final int SLOT_IO = 3;

    static boolean isIoUpgrade(ItemStack stack) {
        return !stack.isEmpty() && com.machinera.mhera.content.UpgradeIds.TRANSFORMER
                .equals(com.ecolera.ecera.bridge.EceraBridgePlatform.itemId(stack));
    }

    public static final int SLOT_GAS_IN = 0;
    public static final int SLOT_GAS_OUT = 1;
    public static final int SLOT_CHARGE = 2;
    public static final int TOTAL_SLOTS = 4;

    private final GasGeneratorEngine engine;
    private final MachinePortCache portCache = new MachinePortCache(this);
    private long lastTick = Long.MIN_VALUE;

    private final ItemStackHandler inventory =
            new ItemStackHandler(TOTAL_SLOTS) {
                @Override
                public int getSlotLimit(int slot) {
                    return slot == SLOT_IO ? 4 : slot == SLOT_CHARGE ? 1 : super.getSlotLimit(slot);
                }

                @Override
                public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                    return switch (slot) {
                        case SLOT_GAS_IN ->
                                FluidUtil.getFluidHandler(EceraBridgePlatform.copyWithCount(stack, 1))
                                        .isPresent();
                        case SLOT_IO -> isIoUpgrade(stack);
                        case SLOT_CHARGE ->
                                EceraEnergyHelper.acceptsCharge(
                                        stack, engine.outputTier(), false);
                        default -> false;
                    };
                }

                @Override
                protected void onContentsChanged(int slot) {
                    setChanged();
                }
            };

    private final IItemHandler sidedItemHandler =
            new IItemHandler() {
                @Override
                public int getSlots() {
                    return SLOT_IO;
                }

                @Override
                public @NotNull ItemStack getStackInSlot(int slot) {
                    return inventory.getStackInSlot(slot);
                }

                @Override
                public @NotNull ItemStack insertItem(
                        int slot, @NotNull ItemStack stack, boolean simulate) {
                    if (slot != SLOT_GAS_IN && slot != SLOT_CHARGE) {
                        return stack;
                    }
                    return inventory.insertItem(slot, stack, simulate);
                }

                @Override
                public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
                    if (slot != SLOT_GAS_OUT) {
                        return ItemStack.EMPTY;
                    }
                    return inventory.extractItem(slot, amount, simulate);
                }

                @Override
                public int getSlotLimit(int slot) {
                    return inventory.getSlotLimit(slot);
                }

                @Override
                public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                    return inventory.isItemValid(slot, stack);
                }
            };

    private final IFluidHandler gasFluidHandler =
            new IFluidHandler() {
                @Override
                public int getTanks() {
                    return 1;
                }

                @Override
                public @NotNull FluidStack getFluidInTank(int tank) {
                    String fid = engine.storedFluidId();
                    if (fid.isEmpty() || engine.gasMb() <= 0) {
                        return FluidStack.EMPTY;
                    }
                    return EceraBridgePlatform.fluidStack(fid, engine.gasMb());
                }

                @Override
                public int getTankCapacity(int tank) {
                    return engine.tankCapacityMb();
                }

                @Override
                public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
                    return GasContainerHelper.resolvedFuelOf(stack).isPresent();
                }

                @Override
                public int fill(FluidStack resource, FluidAction action) {
                    var resolved = GasContainerHelper.resolvedFuelOf(resource);
                    if (resolved.isEmpty()) {
                        return 0;
                    }
                    int accepted =
                            engine.fillGas(resolved.get(), resource.getAmount(), action.simulate());
                    if (accepted > 0 && action.execute()) {
                        setChanged();
                    }
                    return accepted;
                }

                @Override
                public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
                    String storedId = engine.storedFluidId();
                    if (storedId.isEmpty()
                            || resource.isEmpty()
                            || !storedId.equals(EceraBridgePlatform.fluidId(resource))) {
                        return FluidStack.EMPTY;
                    }
                    return drain(resource.getAmount(), action);
                }

                @Override
                public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
                    String storedId = engine.storedFluidId();
                    if (storedId.isEmpty()) {
                        return FluidStack.EMPTY;
                    }
                    int drained = engine.drainGas(maxDrain, action.simulate());
                    if (drained > 0 && action.execute()) {
                        setChanged();
                    }
                    return drained > 0
                            ? EceraBridgePlatform.fluidStack(storedId, drained)
                            : FluidStack.EMPTY;
                }
            };

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    return switch (index) {
                        case 0 -> (int) Math.floor(engine.storedFe());
                        case 1 -> engine.gasMb();
                        case 2 -> engine.currentFuel() == null ? -1 : engine.currentFuel().ordinal();
                        case 3 -> (int) Math.round(engine.lastTickGeneratedFe());
                        case 4 -> engine.isActive() ? 1 : 0;
                        case 5 -> EceraBridgePlatform.fluidRegistryId(engine.storedFluidId());
                        case 6 -> engine.tankCapacityMb();
                        case 7 -> (int) Math.min(Integer.MAX_VALUE, Math.round(engine.bufferCapacity()));
                        case 8 -> engine.outputTier();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 9;
                }
            };

    public GasGeneratorBlockEntity(BlockPos pos, BlockState state) {
        this(GasRegistry.GAS_GENERATOR_BE.get(), pos, state, new GasGeneratorEngine());
    }

    /** Extensible constructor for addon gas turbines with custom {@link BlockEntityType} and engine. */
    public GasGeneratorBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state, GasGeneratorEngine engine) {
        super(type, pos, state);
        this.engine = engine != null ? engine : new GasGeneratorEngine();
        applyFuelConfig();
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

    public GasGeneratorEngine engine() {
        return engine;
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    @Override
    public Container dropInventory() {
        SimpleContainer drops = new SimpleContainer(TOTAL_SLOTS);
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            drops.setItem(i, inventory.getStackInSlot(i));
        }
        return drops;
    }

    @Override
    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        lastTick = serverLevel.getGameTime();
        applyFuelConfig();

        if (GasContainerHelper.drainItemIntoTank(
                inventory,
                SLOT_GAS_IN,
                SLOT_GAS_OUT,
                engine.tankCapacityMb() - engine.gasMb(),
                fs ->
                        GasContainerHelper.resolvedFuelOf(fs)
                                .map(r -> engine.fillGas(r, fs.getAmount(), true) > 0)
                                .orElse(false),
                fs ->
                        GasContainerHelper.resolvedFuelOf(fs)
                                .ifPresent(r -> engine.fillGas(r, fs.getAmount(), false)))) {
            setChanged();
        }

        double before = engine.storedFe();
        var io = inventory.getStackInSlot(SLOT_IO);
        engine.setIoUpgrades(isIoUpgrade(io) ? io.getCount() : 0);
        double generated = engine.tick();
        long charged = com.machinera.mhera.power.FeTransfer.charge(this, inventory.getStackInSlot(SLOT_CHARGE), maxExtract());
        if (charged > 0 || generated > 0.0 || engine.storedFe() != before) {
            setChanged();
        }

        BlockState state = getBlockState();
        if (state.hasProperty(GasMachineBlock.ACTIVE)
                && state.getValue(GasMachineBlock.ACTIVE) != engine.isActive()) {
            serverLevel.setBlock(
                    worldPosition,
                    state.setValue(GasMachineBlock.ACTIVE, engine.isActive()),
                    Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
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
        portCache.invalidate();
        super.setRemoved();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        portCache.invalidate();
    }

    @Override
    public void invalidateMachinePorts() {
        portCache.invalidate();
    }

    @Override
    public boolean exchangeHeldFluid(Player player, InteractionHand hand, Direction side) {
        return FluidUtil.interactWithFluidHandler(player, hand, gasFluidHandler);
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(
            @NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return portCache.energy(side).cast();
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            if (side != null && !MachineAccess.connects(this, side)) {
                return LazyOptional.empty();
            }
            return portCache.item(side, () -> sidedItemHandler).cast();
        }
        if (cap == ForgeCapabilities.FLUID_HANDLER) {
            if (side != null && !MachineAccess.connects(this, side)) {
                return LazyOptional.empty();
            }
            return portCache.fluid(side, () -> gasFluidHandler).cast();
        }
        return super.getCapability(cap, side);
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
    public double offer() {
        return engine.offeredEnergy();
    }


    @Override
    public double draw(double amount) {
        double drawn = engine.drawEnergy(amount);
        if (drawn > 0.0) {
            setChanged();
        }
        return drawn;
    }


    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(engine.storedFe(), engine.bufferCapacity());
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putInt("GasMb", engine.gasMb());
        tag.putInt("FuelOrd", engine.currentFuel() == null ? -1 : engine.currentFuel().ordinal());
        tag.putString("FuelFluid", engine.storedFluidId());
        GasFuelDefinition def = engine.currentFuelDefinition();
        tag.putString("FuelDef", def == null ? "" : def.id());
        tag.putLong("pending_fe", (long) engine.pendingFe());
        tag.putLong("fe", (long) engine.storedFe());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            CompoundTag saved = tag.getCompound("Inventory").copy();
            saved.putInt("Size", TOTAL_SLOTS);
            inventory.deserializeNBT(saved);
        }
        String savedFluid = tag.contains("FuelFluid") ? tag.getString("FuelFluid") : "";
        String savedDef = tag.contains("FuelDef") ? tag.getString("FuelDef") : "";
        if (!savedFluid.isEmpty() || !savedDef.isEmpty()) {
            GasFuelDefinition def = GasFuelRegistry.DEFAULT.resolveOrFallback(savedFluid, savedDef);
            engine.restoreState(
                    def,
                    savedFluid,
                    tag.getInt("GasMb"),
                    tag.getLong("pending_fe"),
                    tag.getLong("fe"));
        } else {
            int ord = tag.contains("FuelOrd") ? tag.getInt("FuelOrd") : -1;
            GasFuelSpec[] vals = GasFuelSpec.values();
            GasFuelSpec fuel = ord >= 0 && ord < vals.length ? vals[ord] : null;
            engine.restoreState(
                    fuel,
                    tag.getInt("GasMb"),
                    tag.getLong("pending_fe"),
                    tag.getLong("fe"));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.gas_generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new GasGeneratorMenu(containerId, playerInv, this, syncData);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, @Nullable Direction hitSide) {
        GasFuelDefinition def = engine.currentFuelDefinition();
        tag.putLong("Fe", (long) Math.floor(engine.storedFe()));
        tag.putLong("FeMax", (long) Math.floor(engine.bufferCapacity()));
        tag.putInt("Gen", (int) Math.round(engine.lastTickGeneratedFe()));
        tag.putString("FuelFluidId", engine.gasMb() > 0 ? engine.storedFluidId() : "");
        tag.putString("FuelDefId", def == null ? "" : def.id());
        tag.putInt("F1Amt", engine.gasMb());
        tag.putInt("F1Cap", engine.tankCapacityMb());
    }

    @Override
    public void appendEceraClientTelemetry(
            CompoundTag tag, @Nullable Direction hitSide, Consumer<Component> out) {
        if (tag.contains("Gen")) {
            out.accept(Component.translatable("jade.ecera.generating", tag.getInt("Gen")));
        }
        if (tag.contains("F1Cap")) {
            String fid = tag.getString("FuelFluidId");
            String defId = tag.getString("FuelDefId");
            GasFuelDefinition def =
                    defId.isEmpty() ? null : GasFuelRegistry.DEFAULT.byId(defId).orElse(null);
            Component label =
                    fid.isEmpty()
                            ? Component.translatable("gui.ecera.gas.empty")
                            : EceraBridgePlatform.fuelDisplayName(def, fid);
            out.accept(
                    Component.translatable(
                            "jade.ecera.fluid", label, tag.getInt("F1Amt"), tag.getInt("F1Cap")));
        }
    }

    @Override
    public void appendEceraServerTelemetry(@Nullable Direction hitSide, Consumer<Component> out) {
        out.accept(
                Component.translatable(
                        "top.ecera.generating", (int) Math.round(engine.lastTickGeneratedFe())));
        Component label =
                engine.gasMb() > 0
                        ? EceraBridgePlatform.fuelDisplayName(
                                engine.currentFuelDefinition(), engine.storedFluidId())
                        : Component.translatable("gui.ecera.gas.empty");
        out.accept(
                Component.translatable(
                        "top.ecera.fluid", label, engine.gasMb(), engine.tankCapacityMb()));
    }

    @Override
    public long maxReceive() { return 0; }

    @Override
    public long maxExtract() { return (long) engine.outputLimit(); }
}
