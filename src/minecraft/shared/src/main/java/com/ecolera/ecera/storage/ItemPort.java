package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.storage.ItemPortSettings;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/**
 * A live view of goods only. Slot zero is an empty intake on input-capable faces. Each output slot
 * exposes at most one legal stack of a single identity, never a box or the ledger sample. Retained
 * handlers recheck the physical face and the current core on every access.
 */
class ItemPort {
    private final StorageUnit unit;
    private final Direction side;
    private final GiantCornerPort port;

    ItemPort(StorageUnit unit, Direction side, GiantCornerPort port) {
        this.unit = unit;
        this.side = side;
        this.port = port;
    }

    final StorageUnit owner() {
        return unit.corner(side) == port ? unit.core() : null;
    }

    public int getSlots() {
        var c = owner();
        if (c == null) return 0;
        var rules = c.ledger.ports;
        var mode = rules.modes().get(port);
        int inputs = mode.allowsInput() ? 1 : 0;
        if (!mode.allowsOutput()) return inputs;
        return inputs
                + (rules.filteredOutput(port)
                        ? ItemPortSettings.PER_DIRECTION
                        : c.ledger.entries.size(false));
    }

    private int outputIndex(StorageUnit c, int slot) {
        var rules = c.ledger.ports;
        var mode = rules.modes().get(port);
        if (!mode.allowsOutput() || slot < 0) return -1;
        int row = slot - (mode.allowsInput() ? 1 : 0);
        if (row < 0) return -1;
        if (!rules.filteredOutput(port)) return row;
        if (row >= ItemPortSettings.PER_DIRECTION) return -1;
        var key = rules.filter(port, ItemPortSettings.PER_DIRECTION + row);
        return key == null ? -1 : c.ledger.entries.itemIndex(key);
    }

    public ItemStack getStackInSlot(int slot) {
        return extractItem(slot, Integer.MAX_VALUE, true);
    }

    public int getSlotLimit(int slot) {
        return slot >= 0 && slot < getSlots() ? 64 : 0;
    }

    public boolean isItemValid(int slot, ItemStack stack) {
        var c = owner();
        return c != null
                && slot == 0
                && !stack.isEmpty()
                && c.ledger.ports.allows(port, false, new ItemLedger.Key(stack));
    }

    final int insert(int slot, ItemStack stack, int amount, boolean simulate) {
        if (!isItemValid(slot, stack) || amount <= 0) return 0;
        var c = owner();
        if (!c.powered) return 0;
        return c.ledger.add(c, false, stack, amount, simulate);
    }

    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        int moved = insert(slot, stack, stack.getCount(), simulate);
        if (moved <= 0) return stack;
        if (!simulate) owner().setChanged();
        if (moved == stack.getCount()) return ItemStack.EMPTY;
        var remainder = stack.copy();
        remainder.shrink(moved);
        return remainder;
    }

    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        var result = take(slot, amount, simulate);
        if (!simulate && !result.isEmpty()) owner().setChanged();
        return result;
    }

    final ItemStack take(int slot, int amount, boolean simulate) {
        var c = owner();
        if (c == null || amount <= 0) return ItemStack.EMPTY;
        int index = outputIndex(c, slot);
        var entry = c.ledger.entries.row(false, index);
        if (entry == null) return ItemStack.EMPTY;
        int count =
                Math.min(Math.min(amount, entry.count()), entry.key().sample().getMaxStackSize());
        if (!simulate) count = c.ledger.entries.take(false, index, count);
        return entry.key().copy(count);
    }
}
