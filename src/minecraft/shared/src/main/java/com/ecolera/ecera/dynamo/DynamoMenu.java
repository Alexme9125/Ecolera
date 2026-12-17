package com.ecolera.ecera.dynamo;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Live KU per shaft, delivered FE and buffer readings, split across vanilla signed shorts. */
public final class DynamoMenu extends AbstractContainerMenu {
    static final int WIDTH = 228, HEIGHT = 230;
    private static final int LEFT = 34, ROWS = HEIGHT - 82;
    static final int INPUT = 0, OUTPUT = 1, STORED = 2, CAPACITY = 3, RATE = 4, MASK = 5, SHAFT = 6;
    private final SimpleContainerData fields = new SimpleContainerData(2 * (SHAFT + 6));
    private final DynamoUnit unit;

    DynamoMenu(int id, Inventory inventory, DynamoUnit unit) {
        super(DynamoRegistry.MENU.get(), id);
        this.unit = unit;
        for (int i = 0; i < 27; i++)
            addSlot(new Slot(inventory, i + 9, LEFT + 18 * (i % 9), ROWS + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, LEFT + 18 * i, ROWS + 58));
        addDataSlots(fields);
        refresh();
    }

    private void put(int index, int value) {
        fields.set(2 * index, value & 65535);
        fields.set(2 * index + 1, value >>> 16);
    }

    int get(int index) {
        return (fields.get(2 * index) & 65535) | (fields.get(2 * index + 1) << 16);
    }

    private void refresh() {
        if (unit == null) return;
        put(INPUT, unit.shafts.total());
        put(OUTPUT, unit.output);
        put(STORED, unit.dynamo.stored());
        put(CAPACITY, unit.tier.capacity);
        put(RATE, unit.tier.rate);
        put(MASK, unit.enabled());
        for (int i = 0; i < 6; i++) put(SHAFT + i, unit.shafts.input(i));
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        if (unit == null) return true;
        var p = unit.getBlockPos();
        return !unit.isRemoved()
                && unit.getLevel() != null
                && unit.getLevel().getBlockEntity(p) == unit
                && player.distanceToSqr(p.getX() + .5, p.getY() + .5, p.getZ() + .5) <= 64;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= 36) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (!(index < 27
                ? moveItemStackTo(stack, 27, 36, false)
                : moveItemStackTo(stack, 0, 27, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
