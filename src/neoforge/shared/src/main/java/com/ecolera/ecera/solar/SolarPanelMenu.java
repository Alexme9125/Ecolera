package com.ecolera.ecera.solar;

import com.ecolera.ecera.common.solar.SkyCondition;
import com.ecolera.ecera.common.solar.SolarTier;
import com.machinera.mhera.gui.DeviceAccessMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for all four high-tier solar panel tiers, synchronized with 64-bit FE
 * telemetry and Machinera side-access permissions.
 */
public final class SolarPanelMenu extends DeviceAccessMenu {

    private static final int DATA_SLOTS = 12;

    private static final int[] CHARGE_SLOT_X = {62, 80, 98, 116};
    private static final int CHARGE_SLOT_Y = 63;

    private final Container container;
    private final SolarPanelBlockEntity blockEntity;
    private final SolarPanelBlockEntity filterHint;
    private final ContainerData data;

    /** Client constructor invoked by NeoForge's {@code IMenuTypeExtension}. */
    public SolarPanelMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, null, resolveClientEntity(playerInv, buf.readBlockPos()));
    }

    private static SolarPanelBlockEntity resolveClientEntity(Inventory playerInv, BlockPos pos) {
        if (playerInv.player.level().getBlockEntity(pos) instanceof SolarPanelBlockEntity panel) {
            return panel;
        }
        return null;
    }

    /** Server constructor. */
    public SolarPanelMenu(
            int containerId, Inventory playerInv, SolarPanelBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity);
    }

    private SolarPanelMenu(
            int containerId,
            Inventory playerInv,
            SolarPanelBlockEntity serverEntity,
            SolarPanelBlockEntity filterHint) {
        super(SolarKineticModule.SOLAR_PANEL_MENU.get(), containerId, playerInv, serverEntity);
        this.blockEntity = serverEntity;
        this.filterHint = filterHint;
        this.container =
                serverEntity != null
                        ? serverEntity
                        : new SimpleContainer(SolarPanelBlockEntity.INVENTORY_SIZE);
        this.data =
                serverEntity != null
                        ? new PanelData(serverEntity)
                        : new SimpleContainerData(DATA_SLOTS);

        for (int i = 0; i < SolarPanelBlockEntity.CHARGE_SLOTS; i++) {
            addSlot(
                    new Slot(this.container, i, CHARGE_SLOT_X[i], CHARGE_SLOT_Y) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return com.machinera.mhera.power.FeItems.canCharge(stack) || (filterHint != null && filterHint.acceptsChargeItem(stack));
                        }

                        @Override
                        public int getMaxStackSize() {
                            return 1;
                        }
                    });
        }

        addSlot(new Slot(this.container, SolarPanelBlockEntity.SLOT_IO, 152, 63) {
            @Override public boolean mayPlace(ItemStack stack) { return SolarPanelBlockEntity.isIoUpgrade(stack); }
            @Override public int getMaxStackSize() { return 4; }
        });

        // Player inventory matching assets-gen/gui_coordinates.json: top-left (17, 86), hotbar (17, 144)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 17 + col * 18, 86 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 17 + col * 18, 144));
        }

        addDataSlots(this.data);
        addAccessData();
    }

    private long readLong(int offset) {
        long value = 0;
        for (int word = 0; word < 4; word++) {
            value |= (long) (data.get(offset + word) & 0xffff) << (word * 16);
        }
        return value;
    }

    public long storedFe() {
        return readLong(0);
    }

    public long maxStorage() {
        return Math.max(1L, readLong(4));
    }

    public int generatingFe() {
        return (data.get(8) & 0xffff) | ((data.get(9) & 0xffff) << 16);
    }

    public int outputTier() {
        return Math.max(1, data.get(10));
    }

    public double maxOutputFe() {
        return SolarTier.outputLimit(outputTier()) * (1 << (2 * Math.min(4, slots.get(SolarPanelBlockEntity.SLOT_IO).getItem().getCount())));
    }

    public SkyCondition skyCondition() {
        int ord = data.get(11);
        var values = SkyCondition.values();
        return ord >= 0 && ord < values.length ? values[ord] : SkyCondition.NONE;
    }

    public int scaledEnergy(int barWidth) {
        long max = maxStorage();
        long stored = Math.max(0, storedFe());
        if (barWidth <= 0 || max <= 0 || stored <= 0) {
            return 0;
        }
        return (int) Math.min(barWidth, ((long) stored * barWidth) / max);
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity == null || blockEntity.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machineSlots = SolarPanelBlockEntity.INVENTORY_SIZE;
        int invEnd = machineSlots + 27;
        int hotbarEnd = invEnd + 9;

        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, hotbarEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean accepts = com.machinera.mhera.power.FeItems.canCharge(stack) || (filterHint != null && filterHint.acceptsChargeItem(stack));
            if ((accepts || SolarPanelBlockEntity.isIoUpgrade(stack)) && moveItemStackTo(stack, 0, machineSlots, false)) {
                // moved into charge slot
            } else if (index < invEnd) {
                if (!moveItemStackTo(stack, invEnd, hotbarEnd, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, machineSlots, invEnd, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    private record PanelData(SolarPanelBlockEntity entity) implements ContainerData {
        @Override
        public int get(int index) {
            long stored = (long) entity.getStoredEu();
            long max = entity.getMaxStorage();
            int gen = entity.getCurrentGenerating();
            return switch (index) {
                case 0, 1, 2, 3 -> (int) (stored >>> (16 * index)) & 0xffff;
                case 4, 5, 6, 7 -> (int) (max >>> (16 * (index - 4))) & 0xffff;
                case 8 -> EceraDataSync.lo16(gen);
                case 9 -> EceraDataSync.hi16(gen);
                case 10 -> entity.getOutputTier();
                case 11 -> entity.getSkyCondition().ordinal();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA_SLOTS;
        }
    }
}
