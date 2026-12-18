package com.ecolera.ecera.giant;

import com.ecolera.ecera.api.EceraMachineUpgrade;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.giant.BlockFace;
import com.ecolera.ecera.common.giant.BlockPos3;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.GiantInputDistributor;
import com.ecolera.ecera.common.giant.GiantMachineEngine;
import com.ecolera.ecera.common.giant.GiantMachineKind;
import com.ecolera.ecera.common.giant.GiantPortPermissions;
import com.ecolera.ecera.common.giant.GiantStructureValidator;
import com.ecolera.ecera.common.giant.MultiblockBounds;
import com.ecolera.ecera.common.giant.MultiblockGeometry;
import com.ecolera.ecera.common.giant.PortAccessMode;
import com.ecolera.ecera.config.EceraConfig;
import com.ecolera.ecera.gas.GasUpgradeAutomation;
import com.machinera.mhera.access.MachineAccessTarget;
import com.machinera.mhera.content.ProcessingUpgrades;
import com.machinera.mhera.content.UpgradeIds;
import com.machinera.mhera.energy.graph.EnergyGraph;
import com.machinera.mhera.logistics.TransportBlock;
import com.machinera.mhera.platform.CapabilityFacade;
import com.machinera.mhera.power.EuBuffer;
import com.machinera.mhera.power.WorldEnergy;
import com.machinera.mhera.power.WorldPowerPort;
import com.machinera.mhera.world.MachineAutomation;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Unified BlockEntity for 3x3x3 Giant Machines (bottom-center core + 26 proxy units).
 *
 * <p>Implements 9-lane x 3-operation independent parallel processing via {@link GiantMachineEngine},
 * HV Tier 3 base power with IC2 upgrade scaling, FE power intake on ALL 27 exterior surfaces, and
 * 8 configurable horizontal lower-corner I/O ports governed by {@code GiantPortPermissions}.
 */
public class GiantMachineBlockEntity extends BlockEntity
        implements WorldPowerPort,
                EuBuffer,
                MachineAccessTarget,
                MenuProvider,
                EceraTelemetryProvider {

    private static final Logger LOG = LoggerFactory.getLogger(GiantMachineBlockEntity.class);

    public static final int INPUT_START = 0;
    public static final int INPUT_COUNT = 9;
    public static final int OUTPUT_START = 9;
    public static final int OUTPUT_COUNT = 9;
    public static final int BATTERY_SLOT = 18;
    public static final int UPGRADE_START = 19;
    public static final int UPGRADE_COUNT = 4;
    public static final int WASHER_IN_SLOT = 23;
    public static final int WASHER_OUT_SLOT = 24;
    public static final int TOTAL_SLOTS = 25;

    public static final int SYNC_DATA_COUNT = 52;

    private static final int[] INPUT_SLOTS = IntStream.range(INPUT_START, INPUT_START + INPUT_COUNT).toArray();
    private static final int[] FLUID_RECYCLER_CONTAINER_IN_SLOTS = {WASHER_IN_SLOT};
    private static final int[] OUTPUT_SLOTS_STANDARD =
            IntStream.range(OUTPUT_START, OUTPUT_START + OUTPUT_COUNT).toArray();
    private static final int[] OUTPUT_SLOTS_WASHER = {9, 10, 11, 12, 13, 14, 15, 16, 17, WASHER_OUT_SLOT};

    private final GiantMachineType machineType;
    private final GiantMachineEngine engine;
    private CompoundTag inputTag;

    private boolean formed;
    private boolean isCore;
    private BlockPos corePos = BlockPos.ZERO;
    private Direction structureFacing = Direction.NORTH;
    private boolean dissolving;
    private boolean pendingPortVisualSync;
    private boolean pendingInputSpread;
    private boolean spreading;
    private long lastTick = Long.MIN_VALUE;

    private final Map<Direction, LazyOptional<IItemHandler>> itemPortCaps =
            new EnumMap<>(Direction.class);
    private final Map<Direction, LazyOptional<IFluidHandler>> fluidPortCaps =
            new EnumMap<>(Direction.class);

    private final ItemStackHandler inventory =
            new ItemStackHandler(TOTAL_SLOTS) {
                @Override
                public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                    if (slot >= INPUT_START && slot < INPUT_START + INPUT_COUNT) {
                        return !isFluidRecycler() && machineType.recipeAdapter().acceptsInput(stack);
                    }
                    if (slot == BATTERY_SLOT) {
                        return EceraEnergyHelper.canDischarge(stack, engine.inputTier());
                    }
                    if (slot >= UPGRADE_START && slot < UPGRADE_START + UPGRADE_COUNT) {
                        return EceraEnergyHelper.isUpgradeItem(stack, true, usesAnyFluid(), false);
                    }
                    if (slot == WASHER_IN_SLOT) {
                        return usesInputFluid() && hasMatchingInputFluid(stack);
                    }
                    return false;
                }

                @Override
                protected void onContentsChanged(int slot) {
                    if (spreading) {
                        return;
                    }
                    setChanged();
                    if (slot >= UPGRADE_START && slot < UPGRADE_START + UPGRADE_COUNT) {
                        refreshUpgrades();
                    }
                }
            };

    private final ContainerData syncData =
            new ContainerData() {
                @Override
                public int get(int index) {
                    if (index >= 32 && index < 48) return engine.energyWord(index - 32);
                    int water = engine.waterMb();
                    int waterCap = configuredWaterCapacity();
                    if (index >= 12 && index < 21) {
                        return engine.scaledLaneProgress(index - 12, 100);
                    }
                    if (index >= 21 && index < 30) {
                        return engine.laneBatchSize(index - 21);
                    }
                    return switch (index) {
                        case 4 -> engine.lastActiveTotalBatch();
                        case 6 -> engine.inputTier();
                        case 7 -> water & 0xFFFF;
                        case 8 -> (water >>> 16) & 0xFFFF;
                        case 9 -> waterCap & 0xFFFF;
                        case 10 -> (waterCap >>> 16) & 0xFFFF;
                        case 11 -> engine.portPermissions().packed() & 0xFFFF;
                        case 30 ->
                                (usesInputFluid() ? 1 : 0)
                                        | (engine.isAutoSpreadInputs() ? 2 : 0)
                                        | (isFluidRecycler() ? 4 : 0)
                                        | (engine.isActive() ? 8 : 0);
                        case 31 ->
                                usesInputFluid()
                                        ? EceraBridgePlatform.fluidRegistryId(inputFluidId())
                                        : 0;
                        case 48 ->
                                (int) Math.min(Integer.MAX_VALUE, engine.destroyedFluidMb())
                                        & 0xFFFF;
                        case 49 ->
                                ((int) Math.min(Integer.MAX_VALUE, engine.destroyedFluidMb())
                                                >>> 16)
                                        & 0xFFFF;
                        case 50 -> engine.lastTickFluidDestroyedMb() & 0xFFFF;
                        case 51 -> (engine.lastTickFluidDestroyedMb() >>> 16) & 0xFFFF;
                        default -> 0;
                    };
                }

                @Override
                public void set(int index, int value) {}

                @Override
                public int getCount() {
                    return SYNC_DATA_COUNT;
                }
            };

    public GiantMachineBlockEntity(BlockPos pos, BlockState state) {
        this(
                GiantRegistry.GIANT_MACHINE_BE.get(),
                pos,
                state,
                state.getBlock() instanceof GiantMachineBlock block
                        ? block.machineType()
                        : GiantMachineType.MACERATOR);
    }

    public GiantMachineBlockEntity(BlockPos pos, BlockState state, GiantMachineKind kind) {
        this(
                GiantRegistry.GIANT_MACHINE_BE.get(),
                pos,
                state,
                GiantMachineType.byKind(kind));
    }

    public GiantMachineBlockEntity(BlockPos pos, BlockState state, GiantMachineType machineType) {
        this(GiantRegistry.GIANT_MACHINE_BE.get(), pos, state, machineType);
    }

    public GiantMachineBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState state,
            GiantMachineType machineType) {
        super(type, pos, state);
        this.machineType = machineType != null ? machineType : GiantMachineType.MACERATOR;
        this.engine = new GiantMachineEngine(this.machineType.effectiveSpec());
        applyConfigToEngine();
    }

    private void applyConfigToEngine() {
        engine.setMaxBatchPerLane(EceraConfig.giantMaxBatchPerLane());
        if (machineType.isBuiltIn()) {
            engine.setBaseTier(EceraConfig.giantBaseTier());
            if (machineType.spec().usesWater()) {
                engine.setWaterTankCapacityMb(EceraConfig.giantWasherWaterCapacity());
            } else if (machineType.spec().isFluidRecycler()) {
                engine.setInputFluidTankCapacityMb(EceraConfig.giantFluidRecyclerTankCapacity());
            }
        }
    }

    public GiantMachineType machineType() {
        return machineType;
    }

    public @Nullable GiantMachineKind kind() {
        return machineType.legacyKind();
    }

    public boolean usesInputFluid() {
        return machineType.spec().usesInputFluid();
    }

    public boolean usesOutputFluid() {
        return machineType.spec().usesOutputFluid();
    }

    public boolean usesAnyFluid() {
        return usesInputFluid() || usesOutputFluid();
    }

    public boolean isFluidRecycler() {
        return machineType.spec().isFluidRecycler();
    }

    public String inputFluidId() {
        var inSpec = machineType.spec().inputFluid();
        if (!inSpec.isPresent()) {
            return "";
        }
        return engine.inputFluidMb() > 0 ? engine.inputFluidId() : inSpec.fluidId();
    }

    public String outputFluidId() {
        var outSpec = machineType.spec().outputFluid();
        return outSpec.isPresent() ? outSpec.fluidId() : "";
    }

    public boolean matchesInputFluid(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Fluid fluid = stack.getFluid();
        if (!engine.acceptsInputIdentity(EceraBridgePlatform.fluidId(fluid))
                || (engine.inputFluidMb() > 0 && !java.util.Objects.equals(inputTag, stack.getTag()))) {
            return false;
        }
        return machineType
                .spec()
                .inputFluid()
                .matchesFluid(
                        EceraBridgePlatform.fluidId(fluid),
                        "forge",
                        tag -> EceraBridgePlatform.hasFluidTag(fluid, tag));
    }

    private int fillInput(FluidStack stack, boolean simulate) {
        if (!matchesInputFluid(stack)) return 0;
        boolean first = engine.inputFluidMb() == 0;
        int accepted = engine.fillInputFluid(
                EceraBridgePlatform.fluidId(stack), stack.getAmount(), simulate);
        if (first && accepted > 0 && !simulate) {
            inputTag = stack.hasTag() ? stack.getTag().copy() : null;
        }
        return accepted;
    }

    private FluidStack storedInput() {
        var stack = EceraBridgePlatform.fluidStack(engine.inputFluidId(), engine.inputFluidMb());
        if (!stack.isEmpty() && inputTag != null) stack.setTag(inputTag.copy());
        return stack;
    }

    private FluidStack drainTank(boolean output, int maxDrain, IFluidHandler.FluidAction action) {
        var result = output
                ? EceraBridgePlatform.fluidStack(outputFluidId(), engine.outputFluidMb())
                : storedInput();
        if (result.isEmpty()) return FluidStack.EMPTY;
        int amount = output
                ? engine.drainOutputFluid(maxDrain, action.simulate())
                : engine.drainInputFluid(maxDrain, action.simulate());
        if (amount <= 0) return FluidStack.EMPTY;
        result.setAmount(amount);
        if (action.execute()) {
            if (!output && engine.inputFluidMb() == 0) {
                inputTag = null;
            }
            setChanged();
        }
        return result;
    }

    public GiantMachineEngine engine() {
        return engine;
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    public boolean isFormed() {
        return formed;
    }

    public boolean isCore() {
        return formed && isCore;
    }

    public Direction structureFacing() {
        return structureFacing;
    }

    public int configuredWaterCapacity() {
        return usesInputFluid() ? engine.inputFluidTankCapacityMb() : 0;
    }

    /** Resolves the core BlockEntity for either the core itself or any of the 26 proxy blocks. */
    public @Nullable GiantMachineBlockEntity resolveCore() {
        if (!formed) {
            return null;
        }
        if (isCore) {
            return this;
        }
        if (level != null
                && level.hasChunkAt(corePos)
                && level.getBlockEntity(corePos) instanceof GiantMachineBlockEntity be
                && be.isCore
                && be.formed
                && be.machineType == this.machineType) {
            return be;
        }
        return null;
    }

    /** Cycles one of the 8 lower-corner port permissions (Full -> Input -> Output -> Blocked). */
    public void cycleCornerPort(GiantCornerPort port) {
        if (!isCore()) {
            return;
        }
        engine.portPermissions().cycle(port);
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            refreshAllCorners(serverLevel);
        }
    }

    /** Returns {@code true} if automatic 9-slot input spreading is enabled on this machine. */
    public boolean isAutoSpreadInputs() {
        GiantMachineBlockEntity core = resolveCore();
        return core != null ? core.engine.isAutoSpreadInputs() : engine.isAutoSpreadInputs();
    }

    /** Toggles automatic 9-slot input spreading on the core; turning ON schedules immediate spread. */
    public boolean toggleAutoSpread() {
        GiantMachineBlockEntity core = resolveCore();
        if (core == null || !core.isCore() || core.dissolving || core.isRemoved()) {
            return false;
        }
        boolean enabled = core.engine.toggleAutoSpreadInputs();
        core.pendingInputSpread = enabled;
        core.setChanged();
        return enabled;
    }

    /** Marks a deferred input spread to run at the start of the next CORE server tick. */
    public void markPendingInputSpread() {
        GiantMachineBlockEntity core = resolveCore();
        if (core == null
                || !core.isCore()
                || core.dissolving
                || core.isRemoved()
                || core.spreading
                || !core.engine.isAutoSpreadInputs()) {
            return;
        }
        core.pendingInputSpread = true;
    }

    /** Captures a defensive snapshot of the 9 input slots for server-side click-insertion detection. */
    ItemStack[] copyInputSlots() {
        ItemStack[] snapshot = new ItemStack[INPUT_COUNT];
        for (int i = 0; i < INPUT_COUNT; i++) {
            ItemStack s = inventory.getStackInSlot(INPUT_START + i);
            snapshot[i] = s.isEmpty() ? ItemStack.EMPTY : s.copy();
        }
        return snapshot;
    }

    /**
     * Returns {@code true} iff any distinct item key (exact item + NBT tags) has a strictly higher
     * total count in slots {@code 0..8} now than in {@code before}.
     */
    boolean hasInputIncreased(ItemStack[] before) {
        if (before == null || before.length != INPUT_COUNT) {
            return false;
        }
        List<ItemStack> checkedKeys = new ArrayList<>(INPUT_COUNT);
        for (int i = 0; i < INPUT_COUNT; i++) {
            ItemStack cur = inventory.getStackInSlot(INPUT_START + i);
            if (cur.isEmpty() || containsSameKey(checkedKeys, cur)) {
                continue;
            }
            checkedKeys.add(cur);
            long afterSum = 0L;
            long beforeSum = 0L;
            for (int j = 0; j < INPUT_COUNT; j++) {
                ItemStack a = inventory.getStackInSlot(INPUT_START + j);
                if (!a.isEmpty() && ItemStack.isSameItemSameTags(a, cur)) {
                    afterSum += a.getCount();
                }
                ItemStack b = before[j];
                if (b != null && !b.isEmpty() && ItemStack.isSameItemSameTags(b, cur)) {
                    beforeSum += b.getCount();
                }
            }
            if (afterSum > beforeSum) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsSameKey(List<ItemStack> keys, ItemStack candidate) {
        for (ItemStack existing : keys) {
            if (ItemStack.isSameItemSameTags(existing, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static int findOrAddGroup(List<ItemStack> templates, ItemStack stack) {
        for (int i = 0; i < templates.size(); i++) {
            if (ItemStack.isSameItemSameTags(templates.get(i), stack)) {
                return i;
            }
        }
        templates.add(stack);
        return templates.size() - 1;
    }

    private int resolveRecipeMinUnit(ItemStack stack) {
        try {
            return machineType.recipeAdapter().recipeInputCount(stack);
        } catch (Throwable failure) {
            LOG.debug(
                    "Falling back to minUnit=1 during giant machine auto-spread lookup: {}",
                    failure.getMessage());
            return 1;
        }
    }

    private boolean spreadInputsNow() {
        if (!(level instanceof ServerLevel)
                || level.isClientSide
                || !isCore()
                || dissolving
                || isRemoved()
                || spreading
                || !engine.isAutoSpreadInputs()) {
            return false;
        }
        spreading = true;
        try {
            List<ItemStack> groupTemplates = new ArrayList<>(INPUT_COUNT);
            GiantInputDistributor.SlotInput[] slotInputs =
                    new GiantInputDistributor.SlotInput[INPUT_COUNT];
            int[] beforeGroups = new int[INPUT_COUNT];
            int[] beforeCounts = new int[INPUT_COUNT];
            int[] slotCaps = new int[INPUT_COUNT];

            for (int i = 0; i < INPUT_COUNT; i++) {
                int slotLimit = Math.max(1, inventory.getSlotLimit(INPUT_START + i));
                ItemStack stack = inventory.getStackInSlot(INPUT_START + i);
                if (stack.isEmpty()) {
                    slotInputs[i] = GiantInputDistributor.SlotInput.empty();
                    beforeGroups[i] = GiantInputDistributor.EMPTY_GROUP;
                    beforeCounts[i] = 0;
                    slotCaps[i] = slotLimit;
                    continue;
                }
                int gk = findOrAddGroup(groupTemplates, stack);
                int cap = Math.max(1, Math.min(slotLimit, stack.getMaxStackSize()));
                int minUnit = resolveRecipeMinUnit(stack);
                slotInputs[i] =
                        new GiantInputDistributor.SlotInput(gk, stack.getCount(), cap, minUnit);
                beforeGroups[i] = gk;
                beforeCounts[i] = stack.getCount();
                slotCaps[i] = cap;
            }

            GiantInputDistributor.PlanResult plan = GiantInputDistributor.plan(slotInputs);
            if (!plan.changed()) {
                return false;
            }

            long[] beforeSums = new long[groupTemplates.size()];
            long[] afterSums = new long[groupTemplates.size()];
            for (int i = 0; i < INPUT_COUNT; i++) {
                if (beforeGroups[i] >= 0) {
                    beforeSums[beforeGroups[i]] += beforeCounts[i];
                }
            }

            ItemStack[] plannedStacks = new ItemStack[INPUT_COUNT];
            for (int i = 0; i < INPUT_COUNT; i++) {
                GiantInputDistributor.SlotOutput out = plan.outputs()[i];
                if (out == null || out.isEmpty()) {
                    plannedStacks[i] = ItemStack.EMPTY;
                    continue;
                }
                int gk = out.groupKey();
                if (gk < 0 || gk >= groupTemplates.size() || out.count() <= 0) {
                    LOG.warn("Aborting giant auto-spread: invalid planned output at slot {}", i);
                    return false;
                }
                boolean frozenOversized =
                        beforeGroups[i] == gk
                                && beforeCounts[i] == out.count()
                                && beforeCounts[i] > slotCaps[i];
                if (frozenOversized) {
                    ItemStack original = inventory.getStackInSlot(INPUT_START + i);
                    plannedStacks[i] = original;
                    afterSums[gk] += original.getCount();
                    continue;
                }
                ItemStack template = groupTemplates.get(gk);
                int slotLimit = Math.max(1, inventory.getSlotLimit(INPUT_START + i));
                int cap = Math.max(1, Math.min(slotLimit, template.getMaxStackSize()));
                if (out.count() > cap) {
                    LOG.warn(
                            "Aborting giant auto-spread: planned count {} exceeds cap {} at slot {}",
                            out.count(),
                            cap,
                            i);
                    return false;
                }
                ItemStack fresh = EceraBridgePlatform.copyWithCount(template, out.count());
                plannedStacks[i] = fresh;
                afterSums[gk] += fresh.getCount();
            }

            for (int g = 0; g < groupTemplates.size(); g++) {
                if (beforeSums[g] != afterSums[g]) {
                    LOG.warn(
                            "Aborting giant auto-spread: conservation check failed for group {} ({} != {})",
                            g,
                            beforeSums[g],
                            afterSums[g]);
                    return false;
                }
            }

            for (int i = 0; i < INPUT_COUNT; i++) {
                inventory.setStackInSlot(INPUT_START + i, plannedStacks[i]);
            }
            return true;
        } finally {
            spreading = false;
        }
    }

    private void refreshAllCorners(ServerLevel serverLevel) {
        BlockFace facing = toBlockFace(structureFacing);
        GiantPortPermissions perms = engine.portPermissions();
        Map<BlockPos, List<PortAccessMode>> cornerModes = new LinkedHashMap<>(4);
        for (GiantCornerPort port : GiantCornerPort.values()) {
            BlockPos3 offset = port.cornerOffset(facing);
            BlockPos cornerPos = worldPosition.offset(offset.x(), offset.y(), offset.z());
            cornerModes.computeIfAbsent(cornerPos, ignored -> new ArrayList<>(2)).add(perms.get(port));
        }
        for (var entry : cornerModes.entrySet()) {
            BlockPos cornerPos = entry.getKey();
            if (!serverLevel.hasChunkAt(cornerPos)) {
                continue;
            }
            List<PortAccessMode> modes = entry.getValue();
            PortAccessMode first = modes.isEmpty() ? PortAccessMode.BLOCKED : modes.get(0);
            PortAccessMode second = modes.size() > 1 ? modes.get(1) : first;
            GiantPortVisual visual = GiantPortVisual.combine(first, second);
            BlockState cornerState = serverLevel.getBlockState(cornerPos);
            if (cornerState.getBlock() instanceof GiantMachineBlock
                    && cornerState.getValue(GiantMachineBlock.FORMED)
                    && cornerState.getValue(GiantMachineBlock.ROLE) == GiantUnitRole.CORNER
                    && cornerState.getValue(GiantMachineBlock.PORT_MODE) != visual) {
                serverLevel.setBlock(
                        cornerPos,
                        cornerState.setValue(GiantMachineBlock.PORT_MODE, visual),
                        Block.UPDATE_CLIENTS);
            }
            if (serverLevel.getBlockEntity(cornerPos) instanceof GiantMachineBlockEntity cornerBe) {
                cornerBe.invalidateCornerCaps();
                TransportBlock.refreshConnections(serverLevel, cornerPos);
            }
            serverLevel.updateNeighborsAt(cornerPos, getBlockState().getBlock());
        }
    }

    private void invalidateCornerCaps() {
        List<LazyOptional<IItemHandler>> itemsCopy = List.copyOf(itemPortCaps.values());
        List<LazyOptional<IFluidHandler>> fluidsCopy = List.copyOf(fluidPortCaps.values());
        itemPortCaps.clear();
        fluidPortCaps.clear();
        itemsCopy.forEach(LazyOptional::invalidate);
        fluidsCopy.forEach(LazyOptional::invalidate);
    }

    /**
     * Resets an orphaned formed non-core block when its core's chunk is loaded and the core is
     * missing or no longer formed for this kind.
     */
    public boolean tryRecoverOrphan(ServerLevel serverLevel, BlockState state) {
        if (!formed || isCore) {
            return false;
        }
        if (!serverLevel.hasChunkAt(corePos)) {
            return false;
        }
        if (resolveCore() != null) {
            return false;
        }
        WorldEnergy.disconnect(this);
        formed = false;
        isCore = false;
        corePos = BlockPos.ZERO;
        pendingInputSpread = false;
        invalidateCornerCaps();
        setChanged();
        if (state.getBlock() instanceof GiantMachineBlock) {
            BlockState reset =
                    state.setValue(GiantMachineBlock.FORMED, Boolean.FALSE)
                            .setValue(GiantMachineBlock.ACTIVE, Boolean.FALSE)
                            .setValue(GiantMachineBlock.ROLE, GiantUnitRole.UNFORMED)
                            .setValue(GiantMachineBlock.PORT_MODE, GiantPortVisual.FULL);
            serverLevel.setBlock(worldPosition, reset, Block.UPDATE_ALL);
            serverLevel.sendBlockUpdated(worldPosition, state, reset, Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /** Backward-compatible overload accepting a built-in {@link GiantMachineKind}. */
    public static boolean tryFormMultiblock(
            ServerLevel level, BlockPos origin, GiantMachineKind kind, Direction facing) {
        return tryFormMultiblock(level, origin, GiantMachineType.byKind(kind), facing);
    }

    /** Attempts to detect and form a valid 3x3x3 structure containing {@code origin}. */
    public static boolean tryFormMultiblock(
            ServerLevel level, BlockPos origin, GiantMachineType type, Direction facing) {
        Direction horizontalFacing =
                facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        BlockFace blockFace = toBlockFace(horizontalFacing);
        Optional<MultiblockBounds> found =
                type.isHomogeneousStructure()
                        ? MultiblockGeometry.find3x3x3(
                                new BlockPos3(origin.getX(), origin.getY(), origin.getZ()),
                                p -> {
                                    BlockPos bp = new BlockPos(p.x(), p.y(), p.z());
                                    if (!level.hasChunkAt(bp)) {
                                        return false;
                                    }
                                    BlockState st = level.getBlockState(bp);
                                    if (!(st.getBlock() instanceof GiantMachineBlock gb)
                                            || gb.machineType() != type) {
                                        return false;
                                    }
                                    return !st.getValue(GiantMachineBlock.FORMED);
                                })
                        : findHeterogeneous3x3x3(level, origin, type, blockFace);
        if (found.isEmpty()) {
            return false;
        }
        MultiblockBounds bounds = found.get();
        BlockPos coreWorldPos =
                new BlockPos(bounds.core().x(), bounds.core().y(), bounds.core().z());
        BlockPos3 frontPos3 = bounds.frontCenter(blockFace);
        BlockPos frontWorldPos = new BlockPos(frontPos3.x(), frontPos3.y(), frontPos3.z());

        // Pass 1: mark every GiantMachineBlock unit formed before reconnecting WorldEnergy.
        for (BlockPos3 p : bounds.allPositions()) {
            BlockPos bp = new BlockPos(p.x(), p.y(), p.z());
            BlockState current = level.getBlockState(bp);
            if (!(current.getBlock() instanceof GiantMachineBlock)) {
                continue;
            }
            GiantUnitRole role =
                    bp.equals(frontWorldPos)
                            ? GiantUnitRole.FRONT
                            : GiantUnitRole.fromBoundsRole(bounds.roleOf(p));
            BlockState updated =
                    current.setValue(GiantMachineBlock.FACING, horizontalFacing)
                            .setValue(GiantMachineBlock.FORMED, Boolean.TRUE)
                            .setValue(GiantMachineBlock.ACTIVE, Boolean.FALSE)
                            .setValue(GiantMachineBlock.ROLE, role)
                            .setValue(GiantMachineBlock.PORT_MODE, GiantPortVisual.FULL);
            level.setBlock(bp, updated, Block.UPDATE_ALL);
            if (level.getBlockEntity(bp) instanceof GiantMachineBlockEntity unit) {
                unit.formed = true;
                unit.isCore = bp.equals(coreWorldPos);
                unit.corePos = coreWorldPos;
                unit.structureFacing = horizontalFacing;
                unit.pendingInputSpread = false;
                unit.invalidateCornerCaps();
                unit.setChanged();
                level.sendBlockUpdated(bp, current, updated, Block.UPDATE_CLIENTS);
            }
        }
        // Pass 2: refresh Machinera energy graph ports now that all formed units and core are ready.
        for (BlockPos3 p : bounds.allPositions()) {
            BlockPos bp = new BlockPos(p.x(), p.y(), p.z());
            if (level.getBlockEntity(bp) instanceof GiantMachineBlockEntity unit && unit.formed) {
                unit.energyCache.invalidate();
                WorldEnergy.disconnect(unit);
                WorldEnergy.connect(unit);
            }
        }
        if (level.getBlockEntity(coreWorldPos) instanceof GiantMachineBlockEntity core) {
            core.refreshAllCorners(level);
        }
        return true;
    }

    private static Optional<MultiblockBounds> findHeterogeneous3x3x3(
            ServerLevel level, BlockPos origin, GiantMachineType type, BlockFace facing) {
        GiantStructureValidator baseValidator = type.structureValidator();
        GiantStructureValidator wrapped =
                (bounds, face, idAt) -> {
                    BlockPos cPos =
                            new BlockPos(bounds.core().x(), bounds.core().y(), bounds.core().z());
                    if (!level.hasChunkAt(cPos)) {
                        return false;
                    }
                    BlockState cState = level.getBlockState(cPos);
                    if (!(cState.getBlock() instanceof GiantMachineBlock coreBlock)
                            || coreBlock.machineType() != type
                            || cState.getValue(GiantMachineBlock.FORMED)) {
                        return false;
                    }
                    return baseValidator.validate(bounds, face, idAt);
                };
        return MultiblockGeometry.find3x3x3(
                new BlockPos3(origin.getX(), origin.getY(), origin.getZ()),
                facing,
                p -> {
                    BlockPos bp = new BlockPos(p.x(), p.y(), p.z());
                    if (!level.hasChunkAt(bp)) {
                        return "";
                    }
                    BlockState st = level.getBlockState(bp);
                    if (st.getBlock() instanceof GiantMachineBlock
                            && st.getValue(GiantMachineBlock.FORMED)) {
                        return "";
                    }
                    return EceraBridgePlatform.blockId(st.getBlock());
                },
                wrapped);
    }

    /** Safely dissolves the 3x3x3 multiblock when any block is broken, dropping all stored items. */
    public void dissolveOnBreak(ServerLevel level) {
        if (!formed || dissolving) {
            return;
        }
        GiantMachineBlockEntity core = resolveCore();
        if (core == null || core.dissolving) {
            return;
        }
        core.dissolving = true;
        core.pendingInputSpread = false;
        BlockPos coreWorld = core.worldPosition;
        MultiblockBounds bounds =
                MultiblockGeometry.boundsFromCore(
                        new BlockPos3(coreWorld.getX(), coreWorld.getY(), coreWorld.getZ()));

        // Drop all inventory & upgrades safely at core location.
        SimpleContainer drops = new SimpleContainer(TOTAL_SLOTS);
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            drops.setItem(i, core.inventory.getStackInSlot(i));
            core.inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
        Containers.dropContents(level, coreWorld, drops);

        for (BlockPos3 p : bounds.allPositions()) {
            BlockPos bp = new BlockPos(p.x(), p.y(), p.z());
            if (bp.equals(worldPosition) || !level.hasChunkAt(bp)) {
                continue;
            }
            if (level.getBlockEntity(bp) instanceof GiantMachineBlockEntity unit) {
                unit.energyCache.invalidate();
                WorldEnergy.disconnect(unit);
                unit.formed = false;
                unit.isCore = false;
                unit.corePos = BlockPos.ZERO;
                unit.invalidateCornerCaps();
                unit.setChanged();
            }
            BlockState st = level.getBlockState(bp);
            if (st.getBlock() instanceof GiantMachineBlock) {
                BlockState reset =
                        st.setValue(GiantMachineBlock.FORMED, Boolean.FALSE)
                                .setValue(GiantMachineBlock.ACTIVE, Boolean.FALSE)
                                .setValue(GiantMachineBlock.ROLE, GiantUnitRole.UNFORMED)
                                .setValue(GiantMachineBlock.PORT_MODE, GiantPortVisual.FULL);
                level.setBlock(bp, reset, Block.UPDATE_ALL);
                level.sendBlockUpdated(bp, st, reset, Block.UPDATE_CLIENTS);
                TransportBlock.refreshConnections(level, bp);
            }
        }
        WorldEnergy.disconnect(core);
        core.invalidateCornerCaps();
        core.formed = false;
        core.isCore = false;
        core.dissolving = false;
    }

    // ---- Server Tick ----

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        long now = serverLevel.getGameTime();
        if (!isCore()) {
            if (formed && (now % 20L) == 0L) {
                tryRecoverOrphan(serverLevel, getBlockState());
            }
            return;
        }
        lastTick = now;
        if (pendingPortVisualSync) {
            pendingPortVisualSync = false;
            refreshAllCorners(serverLevel);
            BlockState curState = getBlockState();
            boolean curActive =
                    curState.hasProperty(GiantMachineBlock.ACTIVE)
                            && curState.getValue(GiantMachineBlock.ACTIVE);
            syncFrontDisplay(serverLevel, curActive);
        }
        if ((now % 20L) == 0L && !verifyStructureIntegrity(serverLevel)) {
            dissolveOnBreak(serverLevel);
            return;
        }
        refreshUpgrades();

        // Flush deferred auto-spread across slots 0..8 BEFORE lane processing so all parallel
        // lanes activate immediately on this tick.
        if (pendingInputSpread) {
            pendingInputSpread = false;
            if (engine.isAutoSpreadInputs() && spreadInputsNow()) {
                setChanged();
            }
        }

        // Discharge battery slot into FE buffer
        ItemStack battery = inventory.getStackInSlot(BATTERY_SLOT);
        if (!battery.isEmpty() && engine.demandedFe() > 0.0) {
            long drawn = com.machinera.mhera.power.FeTransfer.discharge(this, battery, maxReceive());
            if (drawn > 0) {
                setChanged();
            }
        }

        // Drain input fluid container slot into internal tank (Ore Washer water or addon input fluid)
        if (usesInputFluid()) {
            serviceWasherWaterContainer();
        }

        // Optional redstone inverter upgrade pause check
        List<ItemStack> upgrades = upgradeList();
        boolean runAllowed = GasUpgradeAutomation.isRunAllowed(serverLevel, worldPosition, upgrades)
                && (engine.inputFluidMb() == 0 || matchesInputFluid(storedInput()))
                && (!usesOutputFluid() || EceraBridgePlatform.fluidExists(outputFluidId()));

        boolean nowActive = false;
        if (!runAllowed) {
            engine.idleTick();
        } else if (isFluidRecycler()) {
            var summary =
                    engine.tickFluidRecycler(this::availableScrapRoom, this::emitScrap);
            if (engine.inputFluidMb() == 0) {
                inputTag = null;
            }
            nowActive = summary.isActive();
            if (summary.feConsumed() > 0L
                    || summary.fluidDestroyedMb() > 0
                    || summary.scrapProduced() > 0) {
                setChanged();
            }
        } else {
            var summary =
                    engine.tick(
                            new GiantMachineEngine.LaneHandler() {
                                @Override
                                public String recipeKey(int lane) {
                                    ItemStack input = inventory.getStackInSlot(INPUT_START + lane);
                                    var match = machineType.recipeAdapter().resolve(input);
                                    if (match == null) return "";
                                    StringBuilder key = new StringBuilder(EceraBridgePlatform.itemId(input));
                                    key.append('*').append(match.inputCount()).append('/').append(match.recycler());
                                    for (var output : match.outputs()) {
                                        key.append('|').append(EceraBridgePlatform.itemId(output)).append('*').append(output.getCount());
                                    }
                                    return key.toString();
                                }

                                @Override
                                public int availableInputBatch(int lane, int maxBatch) {
                                    return computeLaneInputBatch(lane, maxBatch);
                                }

                                @Override
                                public int availableBatch(int lane, int maxBatch) {
                                    return computeLaneAvailableBatch(lane, maxBatch);
                                }

                                @Override
                                public void completeOperations(int lane, int completedOps) {
                                    executeLaneCompletion(serverLevel, lane, completedOps);
                                }
                            });
            if (engine.inputFluidMb() == 0) {
                inputTag = null;
            }
            nowActive = summary.isActive();
            if (summary.feConsumed() > 0.0
                    || summary.completedOps() > 0
                    || summary.waterConsumedMb() > 0
                    || engine.lastTickOutputFluidMb() > 0) {
                setChanged();
            }
        }

        // Run IC2 ejector/puller upgrades through enabled lower-corner ports every 4 ticks
        if ((lastTick & 3L) == 0L && !upgrades.isEmpty()) {
            serviceCornerUpgradeAutomation(serverLevel, upgrades);
        }

        // Sync active visual state on core block and front-center exterior display block (with legacy heal)
        BlockState state = getBlockState();
        if (state.hasProperty(GiantMachineBlock.ACTIVE)
                && state.getValue(GiantMachineBlock.ACTIVE) != nowActive) {
            serverLevel.setBlock(
                    worldPosition,
                    state.setValue(GiantMachineBlock.ACTIVE, nowActive),
                    Block.UPDATE_CLIENTS);
        }
        syncFrontDisplay(serverLevel, nowActive);
    }

    /**
     * Syncs {@link GiantMachineBlock#ACTIVE} onto the front-center exterior display block at
     * {@code corePos.relative(structureFacing).above()}, and auto-heals legacy formed saves where
     * that block still holds {@link GiantUnitRole#SHELL}.
     */
    private void syncFrontDisplay(ServerLevel serverLevel, boolean nowActive) {
        BlockPos frontPos = worldPosition.relative(structureFacing).above();
        if (!serverLevel.hasChunkAt(frontPos)) {
            return;
        }
        BlockState frontState = serverLevel.getBlockState(frontPos);
        if (!(frontState.getBlock() instanceof GiantMachineBlock gb)
                || gb.machineType() != machineType
                || !frontState.getValue(GiantMachineBlock.FORMED)) {
            return;
        }
        GiantUnitRole frontRole = frontState.getValue(GiantMachineBlock.ROLE);
        boolean needsRoleUpgrade = frontRole == GiantUnitRole.SHELL;
        if (!needsRoleUpgrade && frontRole != GiantUnitRole.FRONT) {
            return;
        }
        boolean needsFacingSync = frontState.getValue(GiantMachineBlock.FACING) != structureFacing;
        boolean needsActiveSync = frontState.getValue(GiantMachineBlock.ACTIVE) != nowActive;
        if (needsRoleUpgrade || needsFacingSync || needsActiveSync) {
            BlockState updated =
                    frontState
                            .setValue(GiantMachineBlock.ROLE, GiantUnitRole.FRONT)
                            .setValue(GiantMachineBlock.FACING, structureFacing)
                            .setValue(GiantMachineBlock.ACTIVE, nowActive);
            serverLevel.setBlock(frontPos, updated, Block.UPDATE_CLIENTS);
        }
    }

    private boolean verifyStructureIntegrity(ServerLevel serverLevel) {
        MultiblockBounds bounds =
                MultiblockGeometry.boundsFromCore(
                        new BlockPos3(
                                worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()));
        if (machineType.isHomogeneousStructure()) {
            for (BlockPos3 p : bounds.allPositions()) {
                BlockPos bp = new BlockPos(p.x(), p.y(), p.z());
                if (!serverLevel.hasChunkAt(bp)) {
                    continue;
                }
                BlockState st = serverLevel.getBlockState(bp);
                if (!(st.getBlock() instanceof GiantMachineBlock gb)
                        || gb.machineType() != machineType
                        || !st.getValue(GiantMachineBlock.FORMED)) {
                    return false;
                }
            }
            return true;
        }
        for (BlockPos3 p : bounds.allPositions()) {
            if (!serverLevel.hasChunkAt(new BlockPos(p.x(), p.y(), p.z()))) {
                return true;
            }
        }
        boolean valid =
                machineType
                        .structureValidator()
                        .validate(
                                bounds,
                                toBlockFace(structureFacing),
                                p -> {
                                    BlockPos bp = new BlockPos(p.x(), p.y(), p.z());
                                    return EceraBridgePlatform.blockId(
                                            serverLevel.getBlockState(bp).getBlock());
                                });
        if (!valid) {
            return false;
        }
        for (BlockPos3 p : bounds.allPositions()) {
            BlockPos bp = new BlockPos(p.x(), p.y(), p.z());
            BlockState st = serverLevel.getBlockState(bp);
            if (st.getBlock() instanceof GiantMachineBlock gb
                    && gb.machineType() == machineType
                    && !st.getValue(GiantMachineBlock.FORMED)) {
                return false;
            }
        }
        return true;
    }

    private int computeLaneInputBatch(int lane, int maxBatch) {
        ItemStack input = inventory.getStackInSlot(INPUT_START + lane);
        if (input.isEmpty()) {
            return 0;
        }
        GiantRecipeAdapter.ResolvedRecipe recipe = machineType.recipeAdapter().resolve(input);
        if (recipe == null) {
            return 0;
        }
        int byInput = input.getCount() / recipe.inputCount();
        return Math.max(0, Math.min(maxBatch, byInput));
    }

    private int computeLaneAvailableBatch(int lane, int maxBatch) {
        ItemStack input = inventory.getStackInSlot(INPUT_START + lane);
        if (input.isEmpty()) {
            return 0;
        }
        GiantRecipeAdapter.ResolvedRecipe recipe = machineType.recipeAdapter().resolve(input);
        if (recipe == null) {
            return 0;
        }
        int byInput = input.getCount() / recipe.inputCount();
        int cap = Math.min(maxBatch, byInput);
        if (cap <= 0) {
            return 0;
        }
        // Verify output grid can accept all outputs for the batch
        for (int tryBatch = cap; tryBatch >= 1; tryBatch--) {
            if (canFitOutputsForBatch(recipe.outputs(), tryBatch)) {
                return tryBatch;
            }
        }
        return 0;
    }

    private void executeLaneCompletion(ServerLevel level, int lane, int completedOps) {
        ItemStack input = inventory.getStackInSlot(INPUT_START + lane);
        GiantRecipeAdapter.ResolvedRecipe recipe = machineType.recipeAdapter().resolve(input);
        if (recipe == null) {
            return;
        }
        int consume = recipe.inputCount() * completedOps;
        if (input.getCount() < consume) {
            return;
        }
        inventory.extractItem(INPUT_START + lane, consume, false);

        if (recipe.recycler()) {
            int scrapCount = 0;
            for (int op = 0; op < completedOps; op++) {
                if (engine.rollRecyclerScrap(level.random::nextInt)) {
                    scrapCount++;
                }
            }
            if (scrapCount > 0 && !recipe.outputs().isEmpty()) {
                ItemStack scrap = recipe.outputs().get(0).copy();
                scrap.setCount(scrapCount);
                insertIntoOutputGrid(scrap, false);
            }
        } else {
            for (ItemStack template : recipe.outputs()) {
                int remaining = template.getCount() * completedOps;
                while (remaining > 0) {
                    int chunk = Math.min(remaining, template.getMaxStackSize());
                    ItemStack drop = template.copy();
                    drop.setCount(chunk);
                    insertIntoOutputGrid(drop, false);
                    remaining -= chunk;
                }
            }
        }
    }

    private boolean canFitOutputsForBatch(List<ItemStack> templates, int batch) {
        // Simulate insertion across a snapshot of the 9 output slots
        ItemStack[] sim = new ItemStack[OUTPUT_COUNT];
        for (int i = 0; i < OUTPUT_COUNT; i++) {
            sim[i] = inventory.getStackInSlot(OUTPUT_START + i).copy();
        }
        for (ItemStack tpl : templates) {
            int remaining = tpl.getCount() * batch;
            for (int i = 0; i < OUTPUT_COUNT && remaining > 0; i++) {
                if (!sim[i].isEmpty() && ItemStack.isSameItemSameTags(sim[i], tpl)) {
                    int space = sim[i].getMaxStackSize() - sim[i].getCount();
                    int add = Math.min(space, remaining);
                    sim[i].grow(add);
                    remaining -= add;
                }
            }
            for (int i = 0; i < OUTPUT_COUNT && remaining > 0; i++) {
                if (sim[i].isEmpty()) {
                    int add = Math.min(tpl.getMaxStackSize(), remaining);
                    sim[i] = tpl.copy();
                    sim[i].setCount(add);
                    remaining -= add;
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    private int availableScrapRoom() {
        Item scrap = EceraBridgePlatform.findItem(EceraIds.MHERA_SCRAP);
        if (scrap == null) {
            return 0;
        }
        ItemStack template = new ItemStack(scrap, 1);
        int maxStack = Math.max(1, template.getMaxStackSize());
        int room = 0;
        for (int i = 0; i < OUTPUT_COUNT; i++) {
            ItemStack existing = inventory.getStackInSlot(OUTPUT_START + i);
            if (existing.isEmpty()) {
                room += maxStack;
            } else if (ItemStack.isSameItemSameTags(existing, template)
                    && existing.getCount() < maxStack) {
                room += maxStack - existing.getCount();
            }
        }
        return room;
    }

    private void emitScrap(int count) {
        if (count <= 0) {
            return;
        }
        Item scrap = EceraBridgePlatform.findItem(EceraIds.MHERA_SCRAP);
        if (scrap == null) {
            return;
        }
        ItemStack template = new ItemStack(scrap, 1);
        int maxStack = Math.max(1, template.getMaxStackSize());
        int remaining = count;
        while (remaining > 0) {
            int chunk = Math.min(remaining, maxStack);
            ItemStack drop = template.copy();
            drop.setCount(chunk);
            insertIntoOutputGrid(drop, false);
            remaining -= chunk;
        }
    }

    private ItemStack insertIntoOutputGrid(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();
        // First merge into matching stacks, then empty slots.
        // Bypass inventory.insertItem() because output slots intentionally return false from
        // isItemValid() to reject external player/pipe insertions.
        for (int pass = 0; pass < 2 && !remaining.isEmpty(); pass++) {
            for (int i = 0; i < OUTPUT_COUNT && !remaining.isEmpty(); i++) {
                int slot = OUTPUT_START + i;
                ItemStack cur = inventory.getStackInSlot(slot);
                int slotLimit = Math.min(inventory.getSlotLimit(slot), remaining.getMaxStackSize());
                if (pass == 0) {
                    if (cur.isEmpty() || !ItemStack.isSameItemSameTags(cur, remaining)) {
                        continue;
                    }
                    int space = slotLimit - cur.getCount();
                    if (space <= 0) {
                        continue;
                    }
                    int add = Math.min(space, remaining.getCount());
                    if (!simulate) {
                        ItemStack merged = cur.copy();
                        merged.grow(add);
                        inventory.setStackInSlot(slot, merged);
                    }
                    remaining.shrink(add);
                } else {
                    if (!cur.isEmpty()) {
                        continue;
                    }
                    int add = Math.min(slotLimit, remaining.getCount());
                    if (add <= 0) {
                        continue;
                    }
                    if (!simulate) {
                        ItemStack placed = remaining.copy();
                        placed.setCount(add);
                        inventory.setStackInSlot(slot, placed);
                    }
                    remaining.shrink(add);
                }
            }
        }
        return remaining;
    }

    private void serviceWasherWaterContainer() {
        ItemStack inStack = inventory.getStackInSlot(WASHER_IN_SLOT);
        if (inStack.isEmpty()) {
            return;
        }
        int room = configuredWaterCapacity() - engine.waterMb();
        if (room <= 0) {
            return;
        }
        ItemStack single = EceraBridgePlatform.copyWithCount(inStack, 1);
        FluidUtil.getFluidHandler(single)
                .ifPresent(
                        handler -> {
                            FluidStack sim =
                                    handler.drain(room, IFluidHandler.FluidAction.SIMULATE);
                            if (sim.isEmpty() || !matchesInputFluid(sim)) {
                                return;
                            }
                            FluidStack drained =
                                    handler.drain(sim, IFluidHandler.FluidAction.EXECUTE);
                            if (drained.isEmpty()) {
                                return;
                            }
                            ItemStack emptyContainer = handler.getContainer();
                            if (!canFitReturnSlot(emptyContainer)) {
                                return;
                            }
                            if (fillInput(drained, true) != drained.getAmount()) return;
                            fillInput(drained, false);
                            inventory.extractItem(WASHER_IN_SLOT, 1, false);
                            placeInReturnSlot(emptyContainer);
                            setChanged();
                        });
    }

    private boolean canFitReturnSlot(ItemStack remainder) {
        if (remainder.isEmpty()) {
            return true;
        }
        ItemStack cur = inventory.getStackInSlot(WASHER_OUT_SLOT);
        if (cur.isEmpty()) {
            return remainder.getCount() <= remainder.getMaxStackSize();
        }
        return ItemStack.isSameItemSameTags(cur, remainder)
                && cur.getCount() + remainder.getCount() <= cur.getMaxStackSize();
    }

    private void placeInReturnSlot(ItemStack remainder) {
        if (remainder.isEmpty()) {
            return;
        }
        ItemStack cur = inventory.getStackInSlot(WASHER_OUT_SLOT);
        if (cur.isEmpty()) {
            inventory.setStackInSlot(WASHER_OUT_SLOT, remainder.copy());
        } else {
            cur.grow(remainder.getCount());
            inventory.setStackInSlot(WASHER_OUT_SLOT, cur);
        }
    }

    private void serviceCornerUpgradeAutomation(ServerLevel level, List<ItemStack> upgrades) {
        BlockFace structFace = toBlockFace(structureFacing);
        int[] outSlots = usesInputFluid() ? OUTPUT_SLOTS_WASHER : OUTPUT_SLOTS_STANDARD;
        for (ItemStack u : upgrades) {
            if (u.isEmpty()) {
                continue;
            }
            boolean isItemEject;
            boolean isItemPull;
            boolean isFluidPull;
            boolean isFluidEject;
            List<Direction> allowedFaces;
            int itemLimit;
            int fluidBudget;
            if (u.getItem() instanceof EceraMachineUpgrade custom) {
                isItemEject = custom.isItemEjector(u);
                isItemPull = custom.isItemPuller(u);
                isFluidPull = custom.isFluidPuller(u);
                isFluidEject = custom.isFluidEjector(u);
                if (!isItemEject && !isItemPull && !isFluidPull && !isFluidEject) {
                    continue;
                }
                List<Direction> customFaces = custom.allowedFaces(u);
                allowedFaces = customFaces != null ? customFaces : List.of(Direction.values());
                itemLimit = Math.max(1, custom.itemTransferLimit(u));
                fluidBudget = Math.max(1, custom.fluidTransferBudgetMb(u));
            } else {
                String id = EceraBridgePlatform.itemId(u);
                isItemEject =
                        UpgradeIds.EJECTOR.equals(id)
                                || UpgradeIds.ADVANCED_EJECTOR.equals(id);
                isItemPull =
                        UpgradeIds.PULLING.equals(id)
                                || UpgradeIds.ADVANCED_PULLING.equals(id);
                isFluidPull = UpgradeIds.FLUID_PULLING.equals(id);
                isFluidEject = UpgradeIds.FLUID_EJECTOR.equals(id);
                if (!isItemEject && !isItemPull && !isFluidPull && !isFluidEject) {
                    continue;
                }
                allowedFaces = MachineAutomation.faces(u);
                itemLimit = Math.max(1, ProcessingUpgrades.transferLimit(u.getCount()));
                fluidBudget = Math.max(1_000, u.getCount() * 1_000);
            }
            for (GiantCornerPort port : GiantCornerPort.values()) {
                PortAccessMode mode = engine.portPermissions().get(port);
                if (!mode.connects()) {
                    continue;
                }
                Direction outDir = toDirection(port.worldFace(structFace));
                if (!allowedFaces.contains(outDir)) {
                    continue;
                }
                BlockPos3 offset = port.cornerOffset(structFace);
                BlockPos neighborPos =
                        worldPosition.offset(offset.x(), offset.y(), offset.z()).relative(outDir);
                if (!level.hasChunkAt(neighborPos)) {
                    continue;
                }
                BlockEntity neighbor = level.getBlockEntity(neighborPos);
                if (neighbor == null) {
                    continue;
                }
                if (isItemEject && mode.allowsOutput()) {
                    var target =
                            neighbor.getCapability(
                                            ForgeCapabilities.ITEM_HANDLER, outDir.getOpposite())
                                    .resolve();
                    if (target.isPresent()
                            && GasUpgradeAutomation.ejectItems(
                                    inventory, outSlots, target.get(), itemLimit)) {
                        setChanged();
                        break;
                    }
                }
                if (isItemPull && mode.allowsInput()) {
                    var source =
                            neighbor.getCapability(
                                            ForgeCapabilities.ITEM_HANDLER, outDir.getOpposite())
                                    .resolve();
                    int[] inSlots =
                            isFluidRecycler() ? FLUID_RECYCLER_CONTAINER_IN_SLOTS : INPUT_SLOTS;
                    if (source.isPresent()
                            && GasUpgradeAutomation.pullItems(
                                    inventory,
                                    inSlots,
                                    source.get(),
                                    itemLimit,
                                    isFluidRecycler()
                                            ? this::hasMatchingInputFluid
                                            : s -> machineType.recipeAdapter().acceptsInput(s))) {
                        if (!isFluidRecycler()) {
                            markPendingInputSpread();
                        }
                        setChanged();
                        break;
                    }
                }
                if (isFluidPull && usesInputFluid() && mode.allowsInput()) {
                    var fluidCap =
                            neighbor.getCapability(
                                            ForgeCapabilities.FLUID_HANDLER, outDir.getOpposite())
                                    .resolve();
                    if (fluidCap.isPresent()) {
                        int room = configuredWaterCapacity() - engine.inputFluidMb();
                        if (room > 0) {
                            int requestAmt = Math.min(fluidBudget, room);
                            FluidStack sim;
                            if (engine.inputFluidMb() > 0) {
                                FluidStack wanted = storedInput();
                                wanted.setAmount(requestAmt);
                                sim =
                                        fluidCap.get()
                                                .drain(wanted, IFluidHandler.FluidAction.SIMULATE);
                            } else {
                                sim =
                                        fluidCap.get()
                                                .drain(
                                                        requestAmt,
                                                        IFluidHandler.FluidAction.SIMULATE);
                            }
                            if (!sim.isEmpty() && matchesInputFluid(sim)) {
                                FluidStack drained =
                                        fluidCap.get()
                                                .drain(sim, IFluidHandler.FluidAction.EXECUTE);
                                if (!drained.isEmpty()) {
                                    int accepted = fillInput(drained, false);
                                    if (accepted < drained.getAmount()) {
                                        drained.shrink(accepted);
                                        fluidCap.get().fill(drained, IFluidHandler.FluidAction.EXECUTE);
                                    }
                                    if (accepted > 0) setChanged();
                                    break;
                                }
                            }
                        }
                    }
                }
                if (isFluidEject
                        && usesOutputFluid()
                        && mode.allowsOutput()
                        && engine.outputFluidMb() > 0) {
                    var fluidCap =
                            neighbor.getCapability(
                                            ForgeCapabilities.FLUID_HANDLER, outDir.getOpposite())
                                    .resolve();
                    if (fluidCap.isPresent()) {
                        FluidStack offer =
                                EceraBridgePlatform.fluidStack(
                                        outputFluidId(),
                                        Math.min(fluidBudget, engine.outputFluidMb()));
                        if (!offer.isEmpty()) {
                            int accepted =
                                    fluidCap.get().fill(offer, IFluidHandler.FluidAction.EXECUTE);
                            if (accepted > 0) {
                                engine.drainOutputFluid(accepted, false);
                                setChanged();
                                break;
                            }
                        }
                    }
                }
            }
        }
    }

    private List<ItemStack> upgradeList() {
        List<ItemStack> list = new ArrayList<>(UPGRADE_COUNT);
        for (int i = 0; i < UPGRADE_COUNT; i++) {
            ItemStack u = inventory.getStackInSlot(UPGRADE_START + i);
            if (!u.isEmpty()) {
                list.add(u);
            }
        }
        return list;
    }

    private void refreshUpgrades() {
        applyConfigToEngine();
        engine.setUpgrades(EceraEnergyHelper.readUpgradeProfile(upgradeList()));
    }

    private boolean hasMatchingInputFluid(ItemStack stack) {
        return FluidUtil.getFluidContained(stack).map(this::matchesInputFluid).orElse(false);
    }

    // ---- Corner Port Lookup & Sided Capabilities ----

    /** Resolves which of the 8 lower-corner ports this block + face represents, if any. */
    public Optional<GiantCornerPort> cornerPortForSide(@Nullable Direction side) {
        if (!formed || side == null || !side.getAxis().isHorizontal()) {
            return Optional.empty();
        }
        GiantMachineBlockEntity core = resolveCore();
        if (core == null) {
            return Optional.empty();
        }
        int dx = worldPosition.getX() - core.worldPosition.getX();
        int dy = worldPosition.getY() - core.worldPosition.getY();
        int dz = worldPosition.getZ() - core.worldPosition.getZ();
        return GiantCornerPort.fromOffsetAndFace(
                toBlockFace(core.structureFacing), dx, dy, dz, toBlockFace(side));
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(
            @NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) return energyCache.energy(side).cast();
        if (!formed || side == null) {
            return super.getCapability(cap, side);
        }
        GiantMachineBlockEntity core = resolveCore();
        if (core == null) {
            return super.getCapability(cap, side);
        }
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            var portOpt = cornerPortForSide(side);
            if (portOpt.isEmpty()) {
                return LazyOptional.empty();
            }
            PortAccessMode mode = core.engine.portPermissions().get(portOpt.get());
            if (!mode.connects()) {
                return LazyOptional.empty();
            }
            return itemPortCaps
                    .computeIfAbsent(
                            side,
                            ignored ->
                                    LazyOptional.of(
                                            () ->
                                                    core.createPortItemHandler(
                                                            mode.allowsInput(),
                                                            mode.allowsOutput())))
                    .cast();
        }
        if (cap == ForgeCapabilities.FLUID_HANDLER && core.usesAnyFluid()) {
            var portOpt = cornerPortForSide(side);
            if (portOpt.isEmpty()) {
                return LazyOptional.empty();
            }
            PortAccessMode mode = core.engine.portPermissions().get(portOpt.get());
            if (!mode.connects()) {
                return LazyOptional.empty();
            }
            boolean allowOut = !core.isFluidRecycler() && mode.allowsOutput();
            return fluidPortCaps
                    .computeIfAbsent(
                            side,
                            ignored ->
                                    LazyOptional.of(
                                            () ->
                                                    core.createPortFluidHandler(
                                                            mode.allowsInput(), allowOut)))
                    .cast();
        }
        return super.getCapability(cap, side);
    }

    private IItemHandler createPortItemHandler(boolean allowIn, boolean allowOut) {
        return new IItemHandler() {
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
                if (!allowIn) {
                    return stack;
                }
                boolean legalInput =
                        (!isFluidRecycler()
                                        && slot >= INPUT_START
                                        && slot < INPUT_START + INPUT_COUNT)
                                || slot == BATTERY_SLOT
                                || (usesInputFluid() && slot == WASHER_IN_SLOT);
                if (!legalInput) {
                    return stack;
                }
                int offered = stack.getCount();
                ItemStack remainder = inventory.insertItem(slot, stack, simulate);
                if (!simulate
                        && slot >= INPUT_START
                        && slot < INPUT_START + INPUT_COUNT
                        && offered > 0
                        && remainder.getCount() < offered) {
                    markPendingInputSpread();
                }
                return remainder;
            }

            @Override
            public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (!allowOut) {
                    return ItemStack.EMPTY;
                }
                boolean legalOutput =
                        (slot >= OUTPUT_START && slot < OUTPUT_START + OUTPUT_COUNT)
                                || (usesInputFluid() && slot == WASHER_OUT_SLOT);
                if (!legalOutput) {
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
                return allowIn && inventory.isItemValid(slot, stack);
            }
        };
    }

    private IFluidHandler createPortFluidHandler(boolean allowIn, boolean allowOut) {
        final boolean hasIn = usesInputFluid();
        final boolean hasOut = usesOutputFluid();
        final int inIdx = hasIn ? 0 : -1;
        final int outIdx = hasOut ? (hasIn ? 1 : 0) : -1;
        final int count = (hasIn ? 1 : 0) + (hasOut ? 1 : 0);
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return count;
            }

            @Override
            public @NotNull FluidStack getFluidInTank(int tank) {
                if (tank == inIdx && engine.inputFluidMb() > 0) {
                    return storedInput();
                }
                if (tank == outIdx && engine.outputFluidMb() > 0) {
                    return EceraBridgePlatform.fluidStack(outputFluidId(), engine.outputFluidMb());
                }
                return FluidStack.EMPTY;
            }

            @Override
            public int getTankCapacity(int tank) {
                if (tank == inIdx) {
                    return configuredWaterCapacity();
                }
                if (tank == outIdx) {
                    return engine.outputFluidTankCapacityMb();
                }
                return 0;
            }

            @Override
            public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
                return hasIn && tank == inIdx && matchesInputFluid(stack);
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (!allowIn || !hasIn) return 0;
                int accepted = fillInput(resource, action.simulate());
                if (accepted > 0 && action.execute()) setChanged();
                return accepted;
            }

            @Override
            public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
                if (!allowOut || resource.isEmpty()) return FluidStack.EMPTY;
                if (hasOut && engine.outputFluidMb() > 0 && resource.isFluidEqual(getFluidInTank(outIdx))) {
                    return drainTank(true, resource.getAmount(), action);
                }
                if (hasIn && engine.inputFluidMb() > 0 && resource.isFluidEqual(storedInput())) {
                    return drainTank(false, resource.getAmount(), action);
                }
                return FluidStack.EMPTY;
            }

            @Override
            public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
                if (!allowOut || maxDrain <= 0) return FluidStack.EMPTY;
                if (hasOut && engine.outputFluidMb() > 0) return drainTank(true, maxDrain, action);
                return hasIn ? drainTank(false, maxDrain, action) : FluidStack.EMPTY;
            }
        };
    }

    @Override
    public boolean exchangeHeldFluid(Player player, InteractionHand hand, Direction side) {
        var portOpt = cornerPortForSide(side);
        if (portOpt.isEmpty()) {
            return false;
        }
        GiantMachineBlockEntity core = resolveCore();
        if (core == null || !core.usesAnyFluid()) {
            return false;
        }
        PortAccessMode mode = core.engine.portPermissions().get(portOpt.get());
        boolean allowIn = core.usesInputFluid() && mode.allowsInput();
        boolean allowOut = core.usesOutputFluid() && mode.allowsOutput();
        if (!allowIn && !allowOut) {
            return false;
        }
        IFluidHandler handler = core.createPortFluidHandler(allowIn, allowOut);
        return FluidUtil.interactWithFluidHandler(player, hand, handler);
    }

    @Override
    public BlockEntity accessController() {
        GiantMachineBlockEntity core = resolveCore();
        return core != null ? core : this;
    }

    // ---- WorldEnergy / WorldPowerPort / EuBuffer (delegated from all 27 exterior blocks!) ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            if (isCore) {
                refreshUpgrades();
            }
            if (formed) {
                WorldEnergy.connect(this);
            }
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
        invalidateCornerCaps();
        super.setRemoved();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCache.invalidate();
        invalidateCornerCaps();
    }

    @Override
    public boolean ranThisTick(ServerLevel level) {
        GiantMachineBlockEntity core = resolveCore();
        return core != null && core.lastTick == level.getGameTime();
    }

    @Override
    public EnergyGraph.Ports energyPorts() {
        if (!formed || resolveCore() == null) {
            return EceraEnergyHelper.NO_PORTS;
        }
        MultiblockBounds bounds =
                MultiblockGeometry.boundsFromCore(
                        new BlockPos3(corePos.getX(), corePos.getY(), corePos.getZ()));
        BlockPos3 here =
                new BlockPos3(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        var inputs = EnumSet.noneOf(CapabilityFacade.Face.class);
        for (Direction dir : Direction.values()) {
            if (bounds.isExteriorFace(here, toBlockFace(dir))) {
                inputs.add(EceraEnergyHelper.toFace(dir));
            }
        }
        return inputs.isEmpty()
                ? EceraEnergyHelper.NO_PORTS
                : new EnergyGraph.Ports(inputs, Set.of(), false);
    }

    @Override
    public double receive(double amount) {
        return Double.isFinite(amount) ? receiveFe((long) amount, false) : 0;
    }

    @Override
    public long feStored() {
        var core = resolveCore();
        return core == null ? 0 : core.engine.storedFe();
    }

    @Override
    public long feCapacity() {
        var core = resolveCore();
        return core == null ? 0 : core.engine.energyCapacity();
    }

    @Override
    public long receiveFe(long amount, boolean simulate) {
        var core = resolveCore();
        if (core == null) return 0;
        long accepted = core.engine.receive(amount, simulate);
        if (accepted > 0 && !simulate) core.setChanged();
        return accepted;
    }

    @Override
    public EuBuffer.Reading bufferedEu() {
        GiantMachineBlockEntity core = resolveCore();
        if (core == null) {
            return new EuBuffer.Reading(0.0, 0.0);
        }
        return new EuBuffer.Reading(core.engine.storedFe(), core.engine.energyCapacity());
    }

    // ---- NBT & MenuProvider ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Formed", formed);
        tag.putBoolean("IsCore", isCore);
        tag.putInt("CoreX", corePos.getX());
        tag.putInt("CoreY", corePos.getY());
        tag.putInt("CoreZ", corePos.getZ());
        tag.putInt("Facing", structureFacing.get2DDataValue());
        if (isCore) {
            tag.put("Inventory", inventory.serializeNBT());
            tag.putLong("fe", engine.storedFe());
            tag.putInt("WaterMb", engine.inputFluidMb());
            if (engine.inputFluidMb() > 0) {
                tag.putString("InputFluidId", engine.inputFluidId());
                if (inputTag != null) tag.put("InputFluidTag", inputTag.copy());
            }
            if (usesOutputFluid()) {
                tag.putInt("OutputFluidMb", engine.outputFluidMb());
            }
            if (isFluidRecycler()) {
                tag.putLong("DestroyedFluidMb", engine.destroyedFluidMb());
            }
            tag.putInt("PortPerms", engine.portPermissions().packed());
            tag.putBoolean("AutoSpread", engine.isAutoSpreadInputs());
            tag.putIntArray("LaneProgress", engine.copyLaneProgress());
            tag.putIntArray("LaneBatch", engine.copyLaneBatchSizes());
            for (int lane = 0; lane < GiantMachineEngine.LANE_COUNT; lane++) {
                String key = engine.recipeKey(lane);
                if (!key.isEmpty()) tag.putString("recipe_key_" + lane, key);
            }
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        formed = tag.getBoolean("Formed");
        isCore = tag.getBoolean("IsCore");
        corePos = new BlockPos(tag.getInt("CoreX"), tag.getInt("CoreY"), tag.getInt("CoreZ"));
        structureFacing = Direction.from2DDataValue(tag.getInt("Facing"));
        if (isCore) {
            if (tag.contains("Inventory")) {
                inventory.deserializeNBT(tag.getCompound("Inventory"));
            }
            refreshUpgrades();
            engine.setStoredFe(tag.getLong("fe"));
            engine.restoreInputFluid(tag.contains("InputFluidId") ? tag.getString("InputFluidId") : null,
                    tag.getInt("WaterMb"));
            inputTag = tag.contains("InputFluidTag") ? tag.getCompound("InputFluidTag").copy() : null;
            if (usesOutputFluid()) {
                engine.setOutputFluidMb(tag.getInt("OutputFluidMb"));
            }
            if (isFluidRecycler()) {
                engine.setDestroyedFluidMb(tag.getLong("DestroyedFluidMb"));
            }
            if (tag.contains("PortPerms")) {
                engine.portPermissions().setPacked(tag.getInt("PortPerms"));
            }
            engine.setAutoSpreadInputs(tag.getBoolean("AutoSpread"));
            pendingInputSpread = false;
            pendingPortVisualSync = true;
            int[] prog = tag.getIntArray("LaneProgress");
            int[] batch = tag.getIntArray("LaneBatch");
            if (prog.length == GiantMachineEngine.LANE_COUNT
                    && batch.length == GiantMachineEngine.LANE_COUNT) {
                engine.restoreLanes(prog, batch);
                for (int lane = 0; lane < GiantMachineEngine.LANE_COUNT; lane++) {
                    engine.restoreRecipeKey(lane, tag.getString("recipe_key_" + lane));
                }
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.putBoolean("Formed", formed);
        tag.putBoolean("IsCore", isCore);
        tag.putInt("CoreX", corePos.getX());
        tag.putInt("CoreY", corePos.getY());
        tag.putInt("CoreZ", corePos.getZ());
        tag.putInt("Facing", structureFacing.get2DDataValue());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        formed = tag.getBoolean("Formed");
        isCore = tag.getBoolean("IsCore");
        corePos = new BlockPos(tag.getInt("CoreX"), tag.getInt("CoreY"), tag.getInt("CoreZ"));
        structureFacing = Direction.from2DDataValue(tag.getInt("Facing"));
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(machineType.containerTitleKey());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new GiantMachineMenu(containerId, playerInv, this, syncData);
    }

    // ---- Direction / BlockFace conversions ----

    public static BlockFace toBlockFace(Direction dir) {
        return switch (dir) {
            case DOWN -> BlockFace.DOWN;
            case UP -> BlockFace.UP;
            case NORTH -> BlockFace.NORTH;
            case SOUTH -> BlockFace.SOUTH;
            case WEST -> BlockFace.WEST;
            case EAST -> BlockFace.EAST;
        };
    }

    public static Direction toDirection(BlockFace face) {
        return switch (face) {
            case DOWN -> Direction.DOWN;
            case UP -> Direction.UP;
            case NORTH -> Direction.NORTH;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
            case EAST -> Direction.EAST;
        };
    }

    // ---- EceraTelemetryProvider ----

    @Override
    public void writeEceraTelemetry(CompoundTag tag, @Nullable Direction hitSide) {
        GiantMachineBlockEntity core = resolveCore();
        if (core == null) {
            return;
        }
        tag.putLong("Fe", core.engine.storedFe());
        tag.putLong("FeMax", core.engine.energyCapacity());
        tag.putInt("GiantOps", core.engine.lastActiveTotalBatch());
        tag.putLong("GiantDraw", core.engine.lastTickFeConsumed());
        tag.putInt("PortPacked", core.engine.portPermissions().packed());
        if (core.isFluidRecycler()) {
            tag.putBoolean("IsFluidRecycler", true);
            tag.putInt("FluidDestroyedRate", core.engine.lastTickFluidDestroyedMb());
            tag.putLong("DestroyedAccum", core.engine.destroyedFluidMb());
            tag.putInt("ScrapThreshold", core.machineType.spec().fluidScrapThresholdMb());
        }
        if (core.usesInputFluid()) {
            tag.putString("InFluidId", core.inputFluidId());
            tag.putInt("InFluidAmt", core.engine.inputFluidMb());
            tag.putInt("InFluidCap", core.configuredWaterCapacity());
        }
        if (core.usesOutputFluid()) {
            tag.putString("OutFluidId", core.outputFluidId());
            tag.putInt("OutFluidAmt", core.engine.outputFluidMb());
            tag.putInt("OutFluidCap", core.engine.outputFluidTankCapacityMb());
        }
    }

    @Override
    public void appendEceraClientTelemetry(
            CompoundTag tag, @Nullable Direction hitSide, Consumer<Component> out) {
        boolean fluidRecycler = tag.getBoolean("IsFluidRecycler");
        if (fluidRecycler) {
            out.accept(
                    Component.translatable(
                            "jade.ecera.giant_fluid_recycler",
                            tag.getInt("FluidDestroyedRate"),
                            tag.getLong("GiantDraw")));
            out.accept(
                    Component.translatable(
                            "jade.ecera.giant_scrap_progress",
                            tag.getLong("DestroyedAccum"),
                            tag.getInt("ScrapThreshold")));
        } else if (tag.contains("GiantOps")) {
            out.accept(
                    Component.translatable(
                            "jade.ecera.giant_lanes",
                            tag.getInt("GiantOps"),
                            tag.getLong("GiantDraw")));
        }
        if (hitSide != null && tag.contains("PortPacked")) {
            cornerPortForSide(hitSide)
                    .ifPresent(
                            port -> {
                                PortAccessMode pm =
                                        new GiantPortPermissions(tag.getInt("PortPacked"))
                                                .get(port);
                                out.accept(
                                        Component.translatable(
                                                "jade.ecera.giant_port",
                                                EceraBridgePlatform.portName(port),
                                                EceraBridgePlatform.modeName(pm)));
                            });
        }
        if (tag.contains("InFluidId")) {
            String fid = tag.getString("InFluidId");
            int amt = tag.getInt("InFluidAmt");
            Component label =
                    (fid == null || fid.isEmpty() || (fluidRecycler && amt <= 0))
                            ? Component.translatable("gui.ecera.gas.empty")
                            : EceraIds.MINECRAFT_WATER_ID.equals(fid)
                                    ? Component.translatable("gui.ecera.gas.water")
                                    : EceraBridgePlatform.fluidDisplayName(fid);
            out.accept(
                    Component.translatable(
                            "jade.ecera.fluid",
                            label,
                            amt,
                            tag.getInt("InFluidCap")));
        }
        if (tag.contains("OutFluidId")) {
            String fid = tag.getString("OutFluidId");
            out.accept(
                    Component.translatable(
                            "jade.ecera.fluid",
                            EceraBridgePlatform.fluidDisplayName(fid),
                            tag.getInt("OutFluidAmt"),
                            tag.getInt("OutFluidCap")));
        }
    }

    @Override
    public void appendEceraServerTelemetry(@Nullable Direction hitSide, Consumer<Component> out) {
        GiantMachineBlockEntity core = resolveCore();
        if (core == null) {
            return;
        }
        var e = core.engine;
        if (core.isFluidRecycler()) {
            out.accept(
                    Component.translatable(
                            "top.ecera.giant_fluid_recycler", e.lastTickFluidDestroyedMb()));
            out.accept(
                    Component.translatable(
                            "top.ecera.giant_scrap_progress",
                            e.destroyedFluidMb(),
                            core.machineType.spec().fluidScrapThresholdMb()));
        } else {
            out.accept(Component.translatable("top.ecera.giant_lanes", e.lastActiveTotalBatch()));
        }
        if (core.usesInputFluid()) {
            String fid = core.inputFluidId();
            int amt = e.inputFluidMb();
            Component label =
                    (fid == null || fid.isEmpty() || (core.isFluidRecycler() && amt <= 0))
                            ? Component.translatable("gui.ecera.gas.empty")
                            : EceraIds.MINECRAFT_WATER_ID.equals(fid)
                                    ? Component.translatable("gui.ecera.gas.water")
                                    : EceraBridgePlatform.fluidDisplayName(fid);
            out.accept(
                    Component.translatable(
                            "top.ecera.fluid",
                            label,
                            amt,
                            core.configuredWaterCapacity()));
        }
        if (core.usesOutputFluid()) {
            out.accept(
                    Component.translatable(
                            "top.ecera.fluid",
                            EceraBridgePlatform.fluidDisplayName(core.outputFluidId()),
                            e.outputFluidMb(),
                            e.outputFluidTankCapacityMb()));
        }
        if (hitSide != null) {
            cornerPortForSide(hitSide)
                    .ifPresent(
                            port -> {
                                PortAccessMode pm = e.portPermissions().get(port);
                                out.accept(
                                        Component.translatable(
                                                "top.ecera.giant_port",
                                                EceraBridgePlatform.portName(port),
                                                EceraBridgePlatform.modeName(pm)));
                            });
        }
    }

    private final com.machinera.mhera.access.MachinePortCache energyCache =
            new com.machinera.mhera.access.MachinePortCache(this);

    @Override
    public WorldPowerPort energyOwner() {
        var core = resolveCore();
        return core == null ? this : core;
    }

    @Override
    public long maxReceive() {
        var core = resolveCore();
        return core == null ? 0 : core.engine.inputLimit();
    }

    @Override
    public long maxExtract() { return 0; }
}
