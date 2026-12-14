package com.ecolera.ecera.solar;

import com.ecolera.ecera.bridge.EceraEnergyHelper;
import com.ecolera.ecera.common.solar.SkyCondition;
import com.ecolera.ecera.common.solar.SolarTier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;

/** Menu for the 4 ASP 2 Solar Panels aligned to {@code assets-gen/gui_coordinates.json}. */
public final class SolarPanelMenu extends AbstractContainerMenu {

    private static final int CHARGE_SLOTS = SolarPanelBlockEntity.CHARGE_SLOT_COUNT;
    private static final int[] SLOT_X = {62, 80, 98, 116};
    private static final int SLOT_Y = 63;

    private final BlockPos pos;
    private final ContainerData data;

    public SolarPanelMenu(int id, Inventory playerInv, FriendlyByteBuf buf) {
        this(
                id,
                playerInv,
                buf.readBlockPos(),
                new ItemStackHandler(SolarPanelBlockEntity.INVENTORY_SIZE) {
                    @Override
                    public int getSlotLimit(int slot) {
                        return slot == SolarPanelBlockEntity.SLOT_IO ? 4 : 1;
                    }

                    @Override
                    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                        return slot == SolarPanelBlockEntity.SLOT_IO ? SolarPanelBlockEntity.isIoUpgrade(stack) : EceraEnergyHelper.acceptsCharge(stack, 14, true);
                    }
                },
                new SimpleContainerData(12));
    }

    public SolarPanelMenu(
            int id, Inventory playerInv, SolarPanelBlockEntity panel, ContainerData data) {
        this(id, playerInv, panel.getBlockPos(), panel.chargeSlots(), data);
    }

    private SolarPanelMenu(
            int id,
            Inventory playerInv,
            BlockPos pos,
            IItemHandler handler,
            ContainerData data) {
        super(SolarKineticRegistry.SOLAR_PANEL_MENU.get(), id);
        this.pos = pos;
        this.data = data;
        addDataSlots(data);

        for (int i = 0; i < CHARGE_SLOTS; i++) {
            addSlot(new SlotItemHandler(handler, i, SLOT_X[i], SLOT_Y));
        }

        addSlot(new SlotItemHandler(handler, SolarPanelBlockEntity.SLOT_IO, 152, 63));

        // Player inventory (top-left item at 17, 86; hotbar at 17, 144)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 17 + col * 18, 86 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 17 + col * 18, 144));
        }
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

    public long maxStorageFe() {
        return Math.max(1L, readLong(4));
    }

    public int generatingFe() {
        return (data.get(8) & 0xffff) | ((data.get(9) & 0xffff) << 16);
    }

    public SkyCondition skyCondition() {
        int ord = data.get(11);
        SkyCondition[] values = SkyCondition.values();
        return ord >= 0 && ord < values.length ? values[ord] : SkyCondition.NONE;
    }

    public int tier() {
        return Math.max(1, data.get(10));
    }

    public int maxOutputFe() {
        return (int) SolarTier.outputLimit(tier()) * (1 << (2 * Math.min(4, slots.get(SolarPanelBlockEntity.SLOT_IO).getItem().getCount())));
    }

    public int scaledEnergy(int barWidth) {
        long stored = storedFe();
        long max = maxStorageFe();
        return (int) Math.min(barWidth, (stored * barWidth) / max);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machineSlots = SolarPanelBlockEntity.INVENTORY_SIZE;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(stack, 0, machineSlots, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
