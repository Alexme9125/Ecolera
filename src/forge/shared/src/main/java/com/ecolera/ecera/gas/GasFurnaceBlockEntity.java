package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasFurnaceEngine;
import com.ecolera.ecera.common.gas.GasMachineOutcome;
import com.ecolera.ecera.config.EceraConfig;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.access.MachinePortCache;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.item.crafting.RecipeType;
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
 * Gas Furnace BlockEntity: smelts any vanilla smelting recipe using 50 mB Water Gas / Natural Gas
 * / Biogas per item (100 ticks base; overclocker accelerates while preserving exact 50 mB/item).
 */
public class GasFurnaceBlockEntity extends BlockEntity
        implements GasMachineBlock.TickableMachine,
                MachineAccessTarget,
                MenuProvider,
                EceraTelemetryProvider {

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_GAS_IN = 2;
    public static final int SLOT_GAS_OUT = 3;
    public static final int SLOT_UPGRADE_START = 4;
    public static final int TOTAL_SLOTS = 8;

    private final GasFurnaceEngine engine;
    private final MachinePortCache portCache = new MachinePortCache(this);

    private final ItemStackHandler inventory =
            new ItemStackHandler(TOTAL_SLOTS) {
                @Override
                public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                    return switch (slot) {
                        case SLOT_INPUT -> true;
                        case SLOT_GAS_IN ->
                                FluidUtil.getFluidHandler(EceraBridgePlatform.copyWithCount(stack, 1))
                                        .isPresent();
                        case 4, 5, 6, 7 -> EceraEnergyHelper.isUpgradeItem(stack, false, true, false);
                        default -> false;
                    };
                }

                @Override
                protected void onContentsChanged(int slot) {
                    setChanged();
                    if (slot >= SLOT_UPGRADE_START) {
                        refreshUpgrades();
                    }
                }
            };

    private final IItemHandler sidedItemHandler =
            new IItemHandler() {
                @Override
                public int getSlots() {
                    return TOTAL_SLOTS;
                }

                @Override
                public @NotNull ItemStack getStackInSlot(int slot) {
                    return inventory.getStackInSlot(slot);
                }

                @Override
                public @NotNull ItemStack insertItem(
                        int slot, @NotNull ItemStack stack, boolean simulate) {
                    if (slot != SLOT_INPUT && slot != SLOT_GAS_IN) {
                        return stack;
                    }
                    return inventory.insertItem(slot, stack, simulate);
                }

                @Override
                public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
                    if (slot != SLOT_OUTPUT && slot != SLOT_GAS_OUT) {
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
                        case 0 -> engine.gasMb();
                        case 1 -> engine.currentFuel() == null ? -1 : engine.currentFuel().ordinal();
                        case 2 -> engine.scaledProgress(24);
                        case 3 -> engine.isActive() ? 1 : 0;
                        case 4 -> EceraBridgePlatform.fluidRegistryId(engine.storedFluidId());
                        case 5 -> engine.tankCapacityMb();
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 6;
                }
            };

    private static final int[] UPGRADE_IN_SLOTS = {SLOT_INPUT};
    private static final int[] UPGRADE_OUT_SLOTS = {SLOT_OUTPUT, SLOT_GAS_OUT};

    public GasFurnaceBlockEntity(BlockPos pos, BlockState state) {
        this(GasRegistry.GAS_FURNACE_BE.get(), pos, state, new GasFurnaceEngine());
    }

    /** Extensible constructor for addon gas furnaces with custom {@link BlockEntityType} and engine. */
    public GasFurnaceBlockEntity(
            BlockEntityType<?> type, BlockPos pos, BlockState state, GasFurnaceEngine engine) {
        super(type, pos, state);
        this.engine = engine != null ? engine : new GasFurnaceEngine();
        this.engine.configure(EceraConfig.gasFurnaceGasPerItem(), EceraConfig.gasFurnaceBaseTicks());
    }

    public GasFurnaceEngine engine() {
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
        engine.configure(EceraConfig.gasFurnaceGasPerItem(), EceraConfig.gasFurnaceBaseTicks());
        List<ItemStack> upgrades = collectUpgrades();
        engine.setOverclockers(EceraEnergyHelper.readUpgradeProfile(upgrades).overclockers());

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

        boolean runAllowed = GasUpgradeAutomation.isRunAllowed(serverLevel, worldPosition, upgrades);
        ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        ItemStack result = ItemStack.EMPTY;
        if (runAllowed && !input.isEmpty()) {
            SimpleContainer probe = new SimpleContainer(1);
            probe.setItem(0, input);
            result =
                    serverLevel
                            .getRecipeManager()
                            .getRecipeFor(RecipeType.SMELTING, probe, serverLevel)
                            .map(r -> ForgeCompat.assembleRecipe(r, probe, serverLevel))
                            .orElse(ItemStack.EMPTY);
        }

        boolean hasRecipe = !result.isEmpty();
        boolean canAccept = hasRecipe && GasContainerHelper.canFitSlot(inventory, SLOT_OUTPUT, result);
        var outcome = engine.tick(hasRecipe, canAccept);
        if (outcome == GasMachineOutcome.COMPLETED && !result.isEmpty()) {
            inventory.extractItem(SLOT_INPUT, 1, false);
            GasContainerHelper.insertIntoSlot(inventory, SLOT_OUTPUT, result);
            setChanged();
        } else if (outcome == GasMachineOutcome.WORKING) {
            setChanged();
        }

        if ((serverLevel.getGameTime() & 3L) == 0L && !upgrades.isEmpty()) {
            boolean moved =
                    GasUpgradeAutomation.executeItemUpgrades(
                            serverLevel,
                            this,
                            inventory,
                            upgrades,
                            UPGRADE_IN_SLOTS,
                            UPGRADE_OUT_SLOTS,
                            stack -> {
                                SimpleContainer probe = new SimpleContainer(1);
                                probe.setItem(0, stack);
                                return serverLevel
                                        .getRecipeManager()
                                        .getRecipeFor(RecipeType.SMELTING, probe, serverLevel)
                                        .isPresent();
                            });
            moved |=
                    GasUpgradeAutomation.executeFluidUpgrades(
                            serverLevel,
                            this,
                            upgrades,
                            fs ->
                                    GasContainerHelper.resolvedFuelOf(fs)
                                            .map(r -> engine.fillGas(r, fs.getAmount(), true) > 0)
                                            .orElse(false),
                            () -> engine.tankCapacityMb() - engine.gasMb(),
                            fs ->
                                    GasContainerHelper.resolvedFuelOf(fs)
                                            .ifPresent(
                                                    r -> engine.fillGas(r, fs.getAmount(), false)),
                            null,
                            null);
            if (moved) {
                setChanged();
            }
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

    private List<ItemStack> collectUpgrades() {
        List<ItemStack> upgrades = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            ItemStack u = inventory.getStackInSlot(SLOT_UPGRADE_START + i);
            if (!u.isEmpty()) {
                upgrades.add(u);
            }
        }
        return upgrades;
    }

    private void refreshUpgrades() {
        engine.setOverclockers(EceraEnergyHelper.readUpgradeProfile(collectUpgrades()).overclockers());
    }

    @Override
    public void setRemoved() {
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
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putInt("GasMb", engine.gasMb());
        tag.putInt("FuelOrd", engine.currentFuel() == null ? -1 : engine.currentFuel().ordinal());
        tag.putString("FuelFluid", engine.storedFluidId());
        GasFuelDefinition def = engine.currentFuelDefinition();
        tag.putString("FuelDef", def == null ? "" : def.id());
        tag.putInt("Progress", engine.progress());
        tag.putInt("GasSpent", engine.gasSpentOnCurrentItem());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(tag.getCompound("Inventory"));
        }
        refreshUpgrades();
        String savedFluid = tag.contains("FuelFluid") ? tag.getString("FuelFluid") : "";
        String savedDef = tag.contains("FuelDef") ? tag.getString("FuelDef") : "";
        if (!savedFluid.isEmpty() || !savedDef.isEmpty()) {
            GasFuelDefinition def = GasFuelRegistry.DEFAULT.resolveOrFallback(savedFluid, savedDef);
            engine.restoreState(
                    def,
                    savedFluid,
                    tag.getInt("GasMb"),
                    tag.getInt("Progress"),
                    tag.getInt("GasSpent"));
        } else {
            int ord = tag.contains("FuelOrd") ? tag.getInt("FuelOrd") : -1;
            GasFuelSpec[] vals = GasFuelSpec.values();
            GasFuelSpec fuel = ord >= 0 && ord < vals.length ? vals[ord] : null;
            engine.restoreState(
                    fuel, tag.getInt("GasMb"), tag.getInt("Progress"), tag.getInt("GasSpent"));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.gas_furnace");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new GasFurnaceMenu(containerId, playerInv, this, syncData);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, @Nullable Direction hitSide) {
        GasFuelDefinition def = engine.currentFuelDefinition();
        tag.putString("FuelFluidId", engine.gasMb() > 0 ? engine.storedFluidId() : "");
        tag.putString("FuelDefId", def == null ? "" : def.id());
        tag.putInt("F1Amt", engine.gasMb());
        tag.putInt("F1Cap", engine.tankCapacityMb());
    }

    @Override
    public void appendEceraClientTelemetry(
            CompoundTag tag, @Nullable Direction hitSide, Consumer<Component> out) {
        if (!tag.contains("F1Cap")) {
            return;
        }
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

    @Override
    public void appendEceraServerTelemetry(@Nullable Direction hitSide, Consumer<Component> out) {
        Component label =
                engine.gasMb() > 0
                        ? EceraBridgePlatform.fuelDisplayName(
                                engine.currentFuelDefinition(), engine.storedFluidId())
                        : Component.translatable("gui.ecera.gas.empty");
        out.accept(
                Component.translatable(
                        "top.ecera.fluid", label, engine.gasMb(), engine.tankCapacityMb()));
    }
}
