package com.ecolera.ecera.giant;

import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.GiantMachineEngine;
import com.ecolera.ecera.common.giant.GiantPortPermissions;
import com.ecolera.ecera.common.giant.PortAccessMode;
import com.machinera.mhera.power.FeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for all 3x3x3 Giant Machines, pixel-aligned to {@code assets-gen/gui_coordinates.json}
 * ({@code giant_machine.png}, 256x236).
 */
public final class GiantMachineMenu extends EceraMenuBase {

    // Data slot layout (32 synced 16-bit slots):
    // 0..8   : lane progress scaled 0..1000
    // 9..17  : lane batch size 0..3
    // 18..19 : stored FE (low16, high16)
    // 20..21 : energy capacity (low16, high16)
    // 22     : active total batch M (0..27)
    // 23..24 : last tick FE draw * 10 (low16, high16)
    // 25     : input tier (1..14)
    // 26..27 : water mB (low16, high16)
    // 28..29 : water capacity mB (low16, high16)
    // 30     : packed 16-bit GiantPortPermissions
    // 31     : flags bit0=usesInputFluid, bit1=active, bit2=autoSpreadInputs, bit3=isFluidRecycler
    // 32     : input fluid registry ID (0 when none)
    // 50..51 : fluid recycler destroyedFluidMb (low16, high16)
    // 52..53 : fluid recycler lastTickFluidDestroyedMb (low16, high16)
    private static final int DATA_COUNT = 54;

    private static final int[][] INPUT_COORDS = {
        {13, 25}, {33, 25}, {53, 25},
        {13, 49}, {33, 49}, {53, 49},
        {13, 73}, {33, 73}, {53, 73}
    };

    private static final int[][] OUTPUT_COORDS = {
        {157, 25}, {177, 25}, {197, 25},
        {157, 49}, {177, 49}, {197, 49},
        {157, 73}, {177, 73}, {197, 73}
    };

    private static final int[][] UPGRADE_COORDS = {
        {226, 25}, {226, 45}, {226, 65}, {226, 85}
    };

    private final Container container;
    private final ContainerData data;
    private final BlockPos corePos;
    private final boolean initialUsesWater;
    private final boolean initialFluidRecycler;
    private final GiantUnitBlockEntity serverCore;

    public GiantMachineMenu(int containerId, Inventory playerInventory, GiantUnitBlockEntity core) {
        this(
                containerId,
                playerInventory,
                core.coreInventory(),
                createServerData(core),
                core.getBlockPos(),
                core.usesInputFluid(),
                core.isFluidRecycler(),
                core);
    }

    public static GiantMachineMenu fromNetwork(
            int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean usesInputFluid = false;
        boolean usesAnyFluid = false;
        boolean fluidRecycler = false;

        GiantUnitBlockEntity clientBe = null;
        if (playerInventory.player.level().getBlockEntity(pos)
                instanceof GiantUnitBlockEntity be) {
            clientBe = be;
            usesInputFluid = be.usesInputFluid();
            usesAnyFluid = be.usesAnyFluid();
            fluidRecycler = be.isFluidRecycler();
        } else if (playerInventory.player.level().getBlockState(pos).getBlock()
                instanceof GiantUnitBlock unit) {
            var spec = unit.machineType().spec();
            usesInputFluid = spec.usesInputFluid();
            usesAnyFluid = spec.usesInputFluid() || spec.usesOutputFluid();
            fluidRecycler = spec.isFluidRecycler();
        }
        final boolean fluidInFlag = usesInputFluid;
        final boolean anyFluidFlag = usesAnyFluid;
        final boolean fluidRecyclerFlag = fluidRecycler;

        final GiantUnitBlockEntity resolvedClientBe = clientBe;
        SimpleContainer clientContainer =
                new SimpleContainer(GiantUnitBlockEntity.INVENTORY_SIZE) {
                    @Override
                    public boolean canPlaceItem(int slot, ItemStack stack) {
                        if (stack.isEmpty()) {
                            return false;
                        }
                        if (slot >= GiantUnitBlockEntity.INPUT_START
                                && slot
                                        < GiantUnitBlockEntity.INPUT_START
                                                + GiantUnitBlockEntity.INPUT_COUNT) {
                            return !fluidRecyclerFlag;
                        }
                        if (slot == GiantUnitBlockEntity.SLOT_BATTERY) {
                            return FeItems.canDischarge(stack)
                                    || GiantGasPlatform.isRedstoneDust(stack);
                        }
                        if (slot >= GiantUnitBlockEntity.UPGRADE_START
                                && slot
                                        < GiantUnitBlockEntity.UPGRADE_START
                                                + GiantUnitBlockEntity.UPGRADE_COUNT) {
                            return EceraUpgradeHelper.isAcceptedUpgrade(stack, true, anyFluidFlag);
                        }
                        if (slot == GiantUnitBlockEntity.SLOT_WASHER_IN) {
                            return fluidInFlag
                                    && GiantGasPlatform.isDrainableContainer(
                                            stack,
                                            resolvedClientBe != null
                                                    ? resolvedClientBe::matchesInputFluid
                                                    : (fluidRecyclerFlag
                                                            ? fid -> fid != null && !fid.isEmpty()
                                                            : GiantGasPlatform::isWaterFluid));
                        }
                        return false;
                    }
                };
        return new GiantMachineMenu(
                containerId,
                playerInventory,
                clientContainer,
                new SimpleContainerData(DATA_COUNT),
                pos,
                usesInputFluid,
                fluidRecycler,
                null);
    }

    private GiantMachineMenu(
            int containerId,
            Inventory playerInventory,
            Container container,
            ContainerData data,
            BlockPos corePos,
            boolean initialUsesWater,
            boolean initialFluidRecycler,
            GiantUnitBlockEntity serverCore) {
        super(GiantGasModule.GIANT_MACHINE_MENU.get(), containerId);
        this.container = container;
        this.data = data;
        this.corePos = corePos.immutable();
        this.initialUsesWater = initialUsesWater;
        this.initialFluidRecycler = initialFluidRecycler;
        this.serverCore = serverCore;

        // 0..8: 3x3 Input slots (hidden & disabled on Giant Fluid Recycler to keep slot indices stable)
        for (int i = 0; i < GiantUnitBlockEntity.INPUT_COUNT; i++) {
            final int slotIdx = GiantUnitBlockEntity.INPUT_START + i;
            int sx = initialFluidRecycler ? -2000 : INPUT_COORDS[i][0];
            int sy = initialFluidRecycler ? -2000 : INPUT_COORDS[i][1];
            addSlot(
                    new Slot(container, slotIdx, sx, sy) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return !isFluidRecycler() && container.canPlaceItem(slotIdx, stack);
                        }

                        @Override
                        public boolean mayPickup(Player player) {
                            return !isFluidRecycler();
                        }

                        @Override
                        public boolean isActive() {
                            return !isFluidRecycler();
                        }
                    });
        }

        // 9..17: 3x3 Output slots
        for (int i = 0; i < GiantUnitBlockEntity.OUTPUT_COUNT; i++) {
            final int slotIdx = GiantUnitBlockEntity.OUTPUT_START + i;
            addSlot(
                    new Slot(container, slotIdx, OUTPUT_COORDS[i][0], OUTPUT_COORDS[i][1]) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return false;
                        }
                    });
        }

        // 18: Battery discharge slot
        addSlot(
                new Slot(container, GiantUnitBlockEntity.SLOT_BATTERY, 79, 83) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return container.canPlaceItem(GiantUnitBlockEntity.SLOT_BATTERY, stack);
                    }
                });

        // 19..22: 4 IC2 Upgrade slots
        for (int i = 0; i < GiantUnitBlockEntity.UPGRADE_COUNT; i++) {
            final int slotIdx = GiantUnitBlockEntity.UPGRADE_START + i;
            addSlot(
                    new Slot(container, slotIdx, UPGRADE_COORDS[i][0], UPGRADE_COORDS[i][1]) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return container.canPlaceItem(slotIdx, stack);
                        }
                    });
        }

        // 23..24: Fluid container input & return slots (repositioned for Giant Fluid Recycler)
        int containerInX = initialFluidRecycler ? 53 : 130;
        int containerInY = initialFluidRecycler ? 25 : 106;
        int containerOutX = initialFluidRecycler ? 53 : 130;
        int containerOutY = initialFluidRecycler ? 73 : 126;
        addSlot(
                new Slot(container, GiantUnitBlockEntity.SLOT_WASHER_IN, containerInX, containerInY) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return usesWater()
                                && container.canPlaceItem(
                                        GiantUnitBlockEntity.SLOT_WASHER_IN, stack);
                    }

                    @Override
                    public boolean isActive() {
                        return usesWater();
                    }
                });
        addSlot(
                new Slot(container, GiantUnitBlockEntity.SLOT_WASHER_OUT, containerOutX, containerOutY) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }

                    @Override
                    public boolean isActive() {
                        return usesWater();
                    }
                });

        // Player inventory (48, 152) and hotbar (48, 210)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 48 + col * 18, 152 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 48 + col * 18, 210));
        }

        addDataSlots(data);
    }

    private static ContainerData createServerData(GiantUnitBlockEntity core) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                GiantMachineEngine eng = core.engine();
                if (index >= 0 && index < 9) {
                    return eng.scaledLaneProgress(index, 1000);
                }
                if (index >= 9 && index < 18) {
                    return eng.laneBatchSize(index - 9);
                }
                if (index >= 33 && index < 49) return eng.energyWord(index - 33);
                if (index == 49) return eng.maxBatchPerLane() * GiantMachineEngine.LANE_COUNT;
                return switch (index) {
                    case 22 -> eng.lastActiveTotalBatch();
                    case 25 -> eng.inputTier();
                    case 26 -> EceraSyncData.low16(eng.waterMb());
                    case 27 -> EceraSyncData.high16(eng.waterMb());
                    case 28 -> EceraSyncData.low16(eng.waterTankCapacityMb());
                    case 29 -> EceraSyncData.high16(eng.waterTankCapacityMb());
                    case 30 -> EceraSyncData.low16(eng.portPermissions().packed());
                    case 31 ->
                            (core.usesInputFluid() ? 1 : 0)
                                    | (eng.isActive() ? 2 : 0)
                                    | (eng.isAutoSpreadInputs() ? 4 : 0)
                                    | (core.isFluidRecycler() ? 8 : 0);
                    case 32 ->
                            core.usesInputFluid()
                                    ? GiantGasPlatform.fluidRegistryId(core.inputFluidId())
                                    : 0;
                    case 50 ->
                            EceraSyncData.low16(
                                    (int) Math.min(Integer.MAX_VALUE, eng.destroyedFluidMb()));
                    case 51 ->
                            EceraSyncData.high16(
                                    (int) Math.min(Integer.MAX_VALUE, eng.destroyedFluidMb()));
                    case 52 -> EceraSyncData.low16(eng.lastTickFluidDestroyedMb());
                    case 53 -> EceraSyncData.high16(eng.lastTickFluidDestroyedMb());
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    protected Object captureBeforeClick(Player player) {
        return (serverCore != null && serverCore.isAutoSpreadInputs())
                ? serverCore.copyInputSlots()
                : null;
    }

    @Override
    protected void afterMenuClick(Player player, Object captured) {
        if (serverCore != null
                && captured instanceof ItemStack[] beforeInputs
                && serverCore.hasInputIncreased(beforeInputs)) {
            serverCore.markPendingInputSpread();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machineSlots = GiantUnitBlockEntity.INVENTORY_SIZE;
        int playerEnd = slots.size();

        if (slotIndex < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, playerEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // 1. Upgrades
            if (EceraUpgradeHelper.isAcceptedUpgrade(stack, true, usesWater())) {
                if (moveItemStackTo(
                        stack,
                        GiantUnitBlockEntity.UPGRADE_START,
                        GiantUnitBlockEntity.UPGRADE_START + GiantUnitBlockEntity.UPGRADE_COUNT,
                        false)) {
                    slot.onQuickCraft(stack, copy);
                }
            }
            // 2. Fluid containers for water or addon input fluid giant machines
            if (!stack.isEmpty()
                    && usesWater()
                    && container.canPlaceItem(GiantUnitBlockEntity.SLOT_WASHER_IN, stack)) {
                moveItemStackTo(
                        stack,
                        GiantUnitBlockEntity.SLOT_WASHER_IN,
                        GiantUnitBlockEntity.SLOT_WASHER_IN + 1,
                        false);
            }
            // 3. Dischargeable batteries
            if (!stack.isEmpty()
                    && container.canPlaceItem(GiantUnitBlockEntity.SLOT_BATTERY, stack)) {
                moveItemStackTo(
                        stack,
                        GiantUnitBlockEntity.SLOT_BATTERY,
                        GiantUnitBlockEntity.SLOT_BATTERY + 1,
                        false);
            }
            // 4. 3x3 Input lanes (standard item-processing giant machines only)
            if (!stack.isEmpty() && !isFluidRecycler()) {
                int beforeInputMove = stack.getCount();
                moveItemStackTo(
                        stack,
                        GiantUnitBlockEntity.INPUT_START,
                        GiantUnitBlockEntity.INPUT_START + GiantUnitBlockEntity.INPUT_COUNT,
                        false);
                if (serverCore != null
                        && player != null
                        && !player.level().isClientSide()
                        && stack.getCount() < beforeInputMove) {
                    serverCore.markPendingInputSpread();
                }
            }
            if (stack.getCount() == copy.getCount()) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return copy;
    }

    // ---- Synced Client Telemetry ----

    public BlockPos corePos() {
        return corePos;
    }

    public int laneProgressPermille(int lane) {
        return Math.max(0, Math.min(1000, data.get(lane)));
    }

    public int laneBatch(int lane) {
        return Math.max(0, Math.min(64, data.get(9 + lane)));
    }

    public long storedFe() {
        return GiantMachineEngine.readEnergy(data::get, 33);
    }

    public long energyCapacity() {
        return Math.max(1, GiantMachineEngine.readEnergy(data::get, 37));
    }

    public int maxTotalBatch() {
        return data.get(49);
    }

    public int activeTotalBatch() {
        return Math.max(0, Math.min(GiantMachineEngine.LANE_COUNT * 64, data.get(22)));
    }

    public long feDrawPerTick() {
        return GiantMachineEngine.readEnergy(data::get, 41);
    }

    public int inputTier() {
        return Math.max(1, data.get(25));
    }

    public long inputLimit() {
        return GiantMachineEngine.readEnergy(data::get, 45);
    }

    public int waterMb() {
        return EceraSyncData.unpack32(data.get(26), data.get(27));
    }

    public int waterCapacityMb() {
        return EceraSyncData.unpack32(data.get(28), data.get(29));
    }

    public int packedPortPermissions() {
        return EceraSyncData.unpackU16(data.get(30));
    }

    public PortAccessMode portMode(GiantCornerPort port) {
        return new GiantPortPermissions(packedPortPermissions()).get(port);
    }

    public boolean usesWater() {
        int flags = data.get(31);
        return initialUsesWater || (flags & 1) != 0;
    }

    public int inputFluidRegistryId() {
        return data.get(32);
    }

    public String inputFluidId() {
        int regId = data.get(32);
        return regId > 0 ? GiantGasPlatform.fluidIdByRegistryId(regId) : "";
    }

    public boolean isMachineActive() {
        return (data.get(31) & 2) != 0;
    }

    public boolean isAutoSpreadEnabled() {
        return (data.get(31) & 4) != 0;
    }

    public boolean isFluidRecycler() {
        return initialFluidRecycler || (data.get(31) & 8) != 0;
    }

    public long destroyedFluidMb() {
        return Math.max(0L, EceraSyncData.unpack32(data.get(50), data.get(51)));
    }

    public int lastTickFluidDestroyedMb() {
        return Math.max(0, EceraSyncData.unpack32(data.get(52), data.get(53)));
    }
}
