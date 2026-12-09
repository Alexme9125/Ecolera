package com.ecolera.ecera.gas;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasMachineOutcome;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.gas.WaterGasEngine;
import com.ecolera.ecera.config.EceraConfig;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.access.MachinePortCache;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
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
 * Water Gas Machine BlockEntity: {@code 100 mB water + 1 coal dust + 1000 EU / 200t -> 1000 mB
 * ecc2:water_gas}, with integrated 2 EU/t top solar + LV grid input + 4 IC2 upgrade slots.
 */
public class WaterGasMachineBlockEntity extends BlockEntity
        implements GasMachineBlock.TickableMachine,
                WorldPowerPort,
                EuBuffer,
                MachineAccessTarget,
                MenuProvider,
                EceraTelemetryProvider {

    public static final int SLOT_COAL_DUST = 0;
    public static final int SLOT_WATER_IN = 1;
    public static final int SLOT_WATER_OUT = 2;
    public static final int SLOT_GAS_IN = 3;
    public static final int SLOT_GAS_OUT = 4;
    public static final int SLOT_BATTERY = 5;
    public static final int SLOT_UPGRADE_START = 6;
    public static final int TOTAL_SLOTS = 10;

    private static final TagKey<Item> COAL_DUST_TAG =
            ItemTags.create(new ResourceLocation("forge", EceraIds.COMMON_TAG_DUSTS_COAL));

    private final WaterGasEngine engine = new WaterGasEngine();
    private final MachinePortCache portCache = new MachinePortCache(this);
    private long lastTick = Long.MIN_VALUE;

    private final ItemStackHandler inventory =
            new ItemStackHandler(TOTAL_SLOTS) {
                @Override
                public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                    return switch (slot) {
                        case SLOT_COAL_DUST -> isAcceptedInput(stack);
                        case SLOT_WATER_IN, SLOT_GAS_IN ->
                                FluidUtil.getFluidHandler(EceraBridgePlatform.copyWithCount(stack, 1))
                                        .isPresent();
                        case SLOT_BATTERY -> EceraEnergyHelper.canDischarge(stack, engine.inputTier());
                        case 6, 7, 8, 9 -> isAcceptedUpgrade(stack);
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
                    if (slot != SLOT_COAL_DUST && slot != SLOT_WATER_IN && slot != SLOT_GAS_IN && slot != SLOT_BATTERY) {
                        return stack;
                    }
                    return inventory.insertItem(slot, stack, simulate);
                }

                @Override
                public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
                    if (slot != SLOT_WATER_OUT && slot != SLOT_GAS_OUT) {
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

    private final IFluidHandler dualFluidHandler =
            new IFluidHandler() {
                @Override
                public int getTanks() {
                    return 2;
                }

                @Override
                public @NotNull FluidStack getFluidInTank(int tank) {
                    if (tank == 0) {
                        String inId = engine.inputFluidId();
                        return engine.waterMb() > 0 && !inId.isEmpty()
                                ? EceraBridgePlatform.fluidStack(inId, engine.waterMb())
                                : FluidStack.EMPTY;
                    }
                    String outId = engine.outputFluidId();
                    return engine.waterGasMb() > 0 && !outId.isEmpty()
                            ? EceraBridgePlatform.fluidStack(outId, engine.waterGasMb())
                            : FluidStack.EMPTY;
                }

                @Override
                public int getTankCapacity(int tank) {
                    return tank == 0
                            ? WaterGasEngine.WATER_TANK_CAPACITY_MB
                            : WaterGasEngine.GAS_TANK_CAPACITY_MB;
                }

                @Override
                public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
                    if (stack.isEmpty()) {
                        return false;
                    }
                    String fid = EceraBridgePlatform.fluidId(stack);
                    if (tank == 0) {
                        return acceptsInputFluid(fid);
                    }
                    String outId = engine.outputFluidId();
                    return outId.isEmpty() ? EceraIds.WATER_GAS_ID.equals(fid) : outId.equals(fid);
                }

                @Override
                public int fill(FluidStack resource, FluidAction action) {
                    if (resource.isEmpty()) {
                        return 0;
                    }
                    String fid = EceraBridgePlatform.fluidId(resource);
                    if (!acceptsInputFluid(fid)) {
                        return 0;
                    }
                    int accepted =
                            engine.fillInputFluid(fid, resource.getAmount(), action.simulate());
                    if (accepted > 0 && action.execute()) {
                        setChanged();
                    }
                    return accepted;
                }

                @Override
                public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
                    String outId = engine.outputFluidId();
                    if (resource.isEmpty()
                            || outId.isEmpty()
                            || !outId.equals(EceraBridgePlatform.fluidId(resource))) {
                        return FluidStack.EMPTY;
                    }
                    return drain(resource.getAmount(), action);
                }

                @Override
                public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
                    String outId = engine.outputFluidId();
                    if (outId.isEmpty()) {
                        return FluidStack.EMPTY;
                    }
                    int drained = engine.drainOutputFluid(maxDrain, action.simulate());
                    if (drained > 0 && action.execute()) {
                        setChanged();
                    }
                    return drained > 0
                            ? EceraBridgePlatform.fluidStack(outId, drained)
                            : FluidStack.EMPTY;
                }
            };

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    int eu = (int) Math.floor(engine.storedEu());
                    int cap = (int) Math.floor(engine.energyCapacity());
                    return switch (index) {
                        case 0 -> eu & 0xFFFF;
                        case 1 -> (eu >>> 16) & 0xFFFF;
                        case 2 -> cap & 0xFFFF;
                        case 3 -> (cap >>> 16) & 0xFFFF;
                        case 4 -> engine.waterMb();
                        case 5 -> engine.waterGasMb();
                        case 6 -> engine.scaledProgress(24);
                        case 7 -> (engine.isSolarActive() ? 1 : 0) | (engine.isActive() ? 2 : 0);
                        case 8 -> (int) Math.round(engine.effectiveSolarEuPerTick() * 10.0);
                        case 9 -> EceraBridgePlatform.fluidRegistryId(engine.inputFluidId());
                        case 10 -> EceraBridgePlatform.fluidRegistryId(engine.outputFluidId());
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return 11;
                }
            };

    private static final int[] UPGRADE_IN_SLOTS = {SLOT_COAL_DUST};
    private static final int[] UPGRADE_OUT_SLOTS = {SLOT_WATER_OUT, SLOT_GAS_OUT};

    public WaterGasMachineBlockEntity(BlockPos pos, BlockState state) {
        this(GasRegistry.WATER_GAS_MACHINE_BE.get(), pos, state);
    }

    /** Extensible constructor for addon subclasses supplying a custom {@link BlockEntityType}. */
    public WaterGasMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        engine.setSolarEuPerTick(EceraConfig.waterGasSolarEuPerTick());
    }

    public static boolean isCoalDust(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        String id = EceraBridgePlatform.itemId(stack);
        return "mhera:coal_dust".equals(id) || stack.is(COAL_DUST_TAG);
    }

    /** Returns {@code true} if {@code stack} is coal dust or matches any registered Water Gas recipe. */
    public static boolean isAcceptedInput(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (isCoalDust(stack)) {
            return true;
        }
        return GasProcessRegistry.DEFAULT.acceptsInputItem(
                GasProcessMachine.WATER_GAS_MACHINE,
                EceraBridgePlatform.itemId(stack),
                0,
                tag -> EceraBridgePlatform.hasItemTag(stack, tag));
    }

    public static boolean isAcceptedInputFluid(String fluidId) {
        return EceraBridgePlatform.acceptsProcessInputFluid(
                        GasProcessMachine.WATER_GAS_MACHINE, fluidId)
                || EceraBridgePlatform.isWaterFluid(EceraBridgePlatform.findFluid(fluidId));
    }

    private boolean acceptsInputFluid(String fluidId) {
        if (!isAcceptedInputFluid(fluidId)) {
            return false;
        }
        return engine.waterMb() <= 0 || engine.inputFluidId().equals(fluidId);
    }

    private static GasProcessRecipe matchProcessRecipe(ItemStack stack, String inputFluidId) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        var inputFluid = EceraBridgePlatform.findFluid(inputFluidId);
        var found =
                GasProcessRegistry.DEFAULT.match(
                        GasProcessMachine.WATER_GAS_MACHINE,
                        EceraBridgePlatform.itemId(stack),
                        stack.getCount(),
                        0,
                        tag -> EceraBridgePlatform.hasItemTag(stack, tag),
                        inputFluidId,
                        "forge",
                        tag -> EceraBridgePlatform.hasFluidTag(inputFluid, tag));
        if (found.isPresent()) {
            return found.get();
        }
        if (isCoalDust(stack) && EceraBridgePlatform.isWaterFluid(inputFluid)) {
            return GasProcessRegistry.DEFAULT
                    .byId(GasProcessRegistry.DEFAULT_WATER_GAS.id())
                    .orElse(GasProcessRegistry.DEFAULT_WATER_GAS);
        }
        return null;
    }

    /** Returns {@code true} if {@code stack} is a Water Gas Machine PV Power Upgrade. */
    public static boolean isPvPowerUpgrade(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && EceraIds.PV_POWER_UPGRADE_ID.equals(EceraBridgePlatform.itemId(stack));
    }

    /** Returns {@code true} if {@code stack} is an accepted upgrade for the Water Gas Machine. */
    public static boolean isAcceptedUpgrade(ItemStack stack) {
        return EceraEnergyHelper.isUpgradeItem(stack, true, true, true);
    }

    /** Counts installed PV Power Upgrades across {@code upgrades}. */
    public static int countPvPowerUpgrades(List<ItemStack> upgrades) {
        int total = 0;
        for (ItemStack stack : upgrades) {
            if (isPvPowerUpgrade(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public WaterGasEngine engine() {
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
        engine.setSolarEuPerTick(EceraConfig.waterGasSolarEuPerTick());
        List<ItemStack> upgrades = collectUpgrades();
        engine.setUpgrades(EceraEnergyHelper.readUpgradeProfile(upgrades));
        engine.setSolarPowerUpgrades(countPvPowerUpgrades(upgrades));
        engine.setCustomSolarBonusEuPerTick(
                EceraEnergyHelper.customPvSolarBonusEuPerTick(upgrades));

        // Discharge battery
        ItemStack battery = inventory.getStackInSlot(SLOT_BATTERY);
        if (!battery.isEmpty() && engine.demandedEu() > 0.0) {
            double drawn =
                    EceraEnergyHelper.dischargeStack(
                            battery,
                            Math.min(engine.maxInputPacket(), engine.demandedEu()),
                            engine.energyCapacity(),
                            engine.inputTier());
            if (drawn > 0.0) {
                engine.injectEu(drawn);
                setChanged();
            }
        }

        // Service input fluid cell & output fluid cell slots
        if (GasContainerHelper.drainItemIntoTank(
                inventory,
                SLOT_WATER_IN,
                SLOT_WATER_OUT,
                WaterGasEngine.WATER_TANK_CAPACITY_MB - engine.waterMb(),
                fs -> acceptsInputFluid(EceraBridgePlatform.fluidId(fs)),
                fs ->
                        engine.fillInputFluid(
                                EceraBridgePlatform.fluidId(fs), fs.getAmount(), false))) {
            setChanged();
        }
        FluidStack outFluid =
                engine.waterGasMb() > 0
                        ? EceraBridgePlatform.fluidStack(
                                engine.outputFluidId(), engine.waterGasMb())
                        : FluidStack.EMPTY;
        if (!outFluid.isEmpty()
                && GasContainerHelper.fillItemFromTank(
                        inventory,
                        SLOT_GAS_IN,
                        SLOT_GAS_OUT,
                        outFluid,
                        filled -> engine.drainOutputFluid(filled, false))) {
            setChanged();
        }

        BlockPos above = worldPosition.above();
        boolean hasSky = serverLevel.dimensionType().hasSkyLight();
        boolean seesSky = hasSky && serverLevel.canSeeSky(above);
        boolean isDay = serverLevel.isDay();
        boolean isRaining = serverLevel.isRaining() || serverLevel.isThundering();
        Biome biome = serverLevel.getBiome(above).value();
        boolean canRain = ForgeCompat.biomeCanPrecipitate(biome, above);

        boolean runAllowed = GasUpgradeAutomation.isRunAllowed(serverLevel, worldPosition, upgrades);
        ItemStack inputStack = inventory.getStackInSlot(SLOT_COAL_DUST);
        GasProcessRecipe matched = matchProcessRecipe(inputStack, engine.inputFluidId());
        GasMachineOutcome outcome;
        if (matched != null) {
            outcome =
                    engine.tickCustom(
                            runAllowed,
                            matched.inputFluidMb(),
                            matched.outputFluidMb(),
                            matched.baseEuPerTick(),
                            matched.ticks(),
                            matched.outputFluidId(),
                            hasSky,
                            seesSky,
                            isDay,
                            isRaining,
                            canRain);
        } else {
            outcome = engine.tick(false, hasSky, seesSky, isDay, isRaining, canRain);
        }
        if (outcome == GasMachineOutcome.COMPLETED && matched != null) {
            inventory.extractItem(SLOT_COAL_DUST, matched.inputCount(), false);
            setChanged();
        } else if (outcome == GasMachineOutcome.WORKING || engine.isSolarActive()) {
            setChanged();
        }

        if ((lastTick & 3L) == 0L && !upgrades.isEmpty()) {
            boolean moved =
                    GasUpgradeAutomation.executeItemUpgrades(
                            serverLevel,
                            this,
                            inventory,
                            upgrades,
                            UPGRADE_IN_SLOTS,
                            UPGRADE_OUT_SLOTS,
                            WaterGasMachineBlockEntity::isAcceptedInput);
            moved |=
                    GasUpgradeAutomation.executeFluidUpgrades(
                            serverLevel,
                            this,
                            upgrades,
                            fs -> acceptsInputFluid(EceraBridgePlatform.fluidId(fs)),
                            () -> WaterGasEngine.WATER_TANK_CAPACITY_MB - engine.waterMb(),
                            fs ->
                                    engine.fillInputFluid(
                                            EceraBridgePlatform.fluidId(fs), fs.getAmount(), false),
                            () ->
                                    engine.waterGasMb() > 0
                                            ? EceraBridgePlatform.fluidStack(
                                                    engine.outputFluidId(), engine.waterGasMb())
                                            : FluidStack.EMPTY,
                            drained -> engine.drainOutputFluid(drained, false));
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
        List<ItemStack> upgrades = collectUpgrades();
        engine.setUpgrades(EceraEnergyHelper.readUpgradeProfile(upgrades));
        engine.setSolarPowerUpgrades(countPvPowerUpgrades(upgrades));
        engine.setCustomSolarBonusEuPerTick(
                EceraEnergyHelper.customPvSolarBonusEuPerTick(upgrades));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            refreshUpgrades();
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
        return FluidUtil.interactWithFluidHandler(player, hand, dualFluidHandler);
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
            return portCache.fluid(side, () -> dualFluidHandler).cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public boolean ranThisTick(ServerLevel level) {
        return lastTick == level.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        return EceraEnergyHelper.ALL_INPUT_PORTS;
    }

    @Override
    public double receive(double amount) {
        if (!Double.isFinite(amount) || amount <= 0.0) {
            return 0.0;
        }
        double rem = engine.injectEu(amount);
        double accepted = Math.max(0.0, amount - rem);
        if (accepted > 0.0) {
            setChanged();
        }
        return accepted;
    }

    @Override
    public double packetLimit() {
        return engine.maxInputPacket();
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        return new EuBuffer.Reading(engine.storedEu(), engine.energyCapacity());
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putDouble("StoredEu", engine.storedEu());
        tag.putInt("WaterMb", engine.waterMb());
        tag.putString("InputFluidId", engine.inputFluidId());
        tag.putInt("WaterGasMb", engine.waterGasMb());
        tag.putString("OutputFluidId", engine.outputFluidId());
        tag.putInt("Progress", engine.progress());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(tag.getCompound("Inventory"));
        }
        refreshUpgrades();
        engine.setStoredEu(tag.getDouble("StoredEu"));
        engine.setInputFluid(tag.getString("InputFluidId"), tag.getInt("WaterMb"));
        engine.setOutputFluid(tag.getString("OutputFluidId"), tag.getInt("WaterGasMb"));
        engine.setProgress(tag.getInt("Progress"));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.ecera.water_gas_machine");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new WaterGasMachineMenu(containerId, playerInv, this, syncData);
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, @Nullable Direction hitSide) {
        tag.putLong("Eu", (long) Math.floor(engine.storedEu()));
        tag.putLong("EuMax", (long) Math.floor(engine.energyCapacity()));
        tag.putBoolean("Solar", engine.isSolarActive());
        tag.putInt("SolarDeci", (int) Math.round(engine.effectiveSolarEuPerTick() * 10.0));
        tag.putInt("F1Amt", engine.waterMb());
        tag.putInt("F1Cap", WaterGasEngine.WATER_TANK_CAPACITY_MB);
        tag.putString("F1Id", engine.inputFluidId());
        tag.putInt("F2Amt", engine.waterGasMb());
        tag.putInt("F2Cap", WaterGasEngine.GAS_TANK_CAPACITY_MB);
        tag.putString("F2Id", engine.outputFluidId());
    }

    @Override
    public void appendEceraClientTelemetry(
            CompoundTag tag, @Nullable Direction hitSide, Consumer<Component> out) {
        if (tag.contains("Solar")) {
            boolean solarActive = tag.getBoolean("Solar");
            int solarDeci =
                    tag.contains("SolarDeci")
                            ? tag.getInt("SolarDeci")
                            : WaterGasEngine.SOLAR_EU_PER_TICK * 10;
            out.accept(
                    (solarActive
                                    ? Component.translatable(
                                            "gui.ecera.gas.solar_active",
                                            WaterGasEngine.formatSolarRateDeci(solarDeci))
                                    : Component.translatable("gui.ecera.gas.solar_inactive"))
                            .withStyle(solarActive ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        }
        if (tag.contains("F1Cap")) {
            String f1Id = tag.getString("F1Id");
            Component f1Label =
                    f1Id.isEmpty()
                            ? Component.translatable("gui.ecera.gas.water")
                            : EceraBridgePlatform.fluidLabel(f1Id);
            out.accept(
                    Component.translatable(
                            "jade.ecera.fluid",
                            f1Label,
                            tag.getInt("F1Amt"),
                            tag.getInt("F1Cap")));
        }
        if (tag.contains("F2Cap")) {
            String f2Id = tag.getString("F2Id");
            Component f2Label =
                    f2Id.isEmpty()
                            ? Component.translatable("gui.ecera.gas.water_gas")
                            : EceraBridgePlatform.fluidLabel(f2Id);
            out.accept(
                    Component.translatable(
                            "jade.ecera.fluid",
                            f2Label,
                            tag.getInt("F2Amt"),
                            tag.getInt("F2Cap")));
        }
    }

    @Override
    public void appendEceraServerTelemetry(@Nullable Direction hitSide, Consumer<Component> out) {
        boolean solarActive = engine.isSolarActive();
        out.accept(
                (solarActive
                                ? Component.translatable(
                                        "gui.ecera.gas.solar_active",
                                        WaterGasEngine.formatSolarRate(
                                                engine.effectiveSolarEuPerTick()))
                                : Component.translatable("gui.ecera.gas.solar_inactive"))
                        .withStyle(solarActive ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        Component inLabel =
                engine.inputFluidId().isEmpty()
                        ? Component.translatable("gui.ecera.gas.water")
                        : EceraBridgePlatform.fluidLabel(engine.inputFluidId());
        Component outLabel =
                engine.outputFluidId().isEmpty()
                        ? Component.translatable("gui.ecera.gas.water_gas")
                        : EceraBridgePlatform.fluidLabel(engine.outputFluidId());
        out.accept(
                Component.translatable(
                        "top.ecera.fluid",
                        inLabel,
                        engine.waterMb(),
                        WaterGasEngine.WATER_TANK_CAPACITY_MB));
        out.accept(
                Component.translatable(
                        "top.ecera.fluid",
                        outLabel,
                        engine.waterGasMb(),
                        WaterGasEngine.GAS_TANK_CAPACITY_MB));
    }
}
