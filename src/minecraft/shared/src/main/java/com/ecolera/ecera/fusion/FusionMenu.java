package com.ecolera.ecera.fusion;

import static com.ecolera.ecera.common.fusion.FusionPlant.*;

import com.ecolera.ecera.common.fusion.FusionKind;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Synchronizes a control hub or heat machine with legacy signed-short menu packets. */
public final class FusionMenu extends AbstractContainerMenu {
    static final int KIND = 0,
            STAGE = 1,
            ENERGY = 2,
            LASER = 3,
            RATE = 4,
            HIGH = 5,
            EXPORT = 6,
            REASON = 7,
            ID = 8,
            VOLUME = 11,
            LIMIT = 14,
            BURN = 17;
    static final int START_BUTTON = 0, MODE = 1, RETURN = 2, SWAP = 3, THROTTLE = SWAP + 3;
    private final SimpleContainerData fields = new SimpleContainerData(2 * (BURN + 1));
    private final FusionUnit unit;

    FusionMenu(int id, Inventory inventory, FusionUnit unit) {
        super(FusionRegistry.MENU.get(), id);
        this.unit = unit;
        for (int i = 0; i < 27; i++)
            addSlot(new Slot(inventory, i + 9, 45 + 18 * (i % 9), 160 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 45 + 18 * i, 218));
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
        var owner = unit.owner();
        if (owner == null) return;
        var p = owner.plant;
        put(KIND, p.kind.ordinal());
        put(STAGE, p.phase());
        put(ENERGY, p.energy());
        put(LASER, p.laser());
        put(HIGH, p.high() ? 1 : 0);
        put(EXPORT, p.export() ? 1 : 0);
        put(REASON, p.missing());
        put(BURN, p.burnPercent());
        put(RATE, p.kind == FusionKind.CORE ? p.rate() : p.recent(owner.getLevel().getGameTime()));
        for (int i = 0; i < 3; i++) {
            put(ID + i, p.grade(i));
            put(VOLUME + i, p.amount(i));
            put(LIMIT + i, p.capacity(i));
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int action) {
        if (unit == null || !stillValid(player) || player.isSpectator()) return false;
        var owner = unit.owner();
        if (owner == null) return false;
        var p = owner.plant;
        if (action >= SWAP && action < SWAP + 3) {
            ItemStack old = getCarried();
            if (old.isEmpty() || old.getCount() != 1) return false;
            var next = unit.cursor(old.copy(), action - SWAP);
            if (next == null) return false;
            setCarried(next);
        } else if (p.kind != FusionKind.CORE) return false;
        else if (action == START_BUTTON) {
            if (p.phase() != OFF) p.stop();
            else if (!p.ignite()) return false;
        } else if (action == MODE) {
            if (!p.toggleMode()) return false;
        } else if (action == RETURN) {
            if (!p.toggleExport()) return false;
        } else if (action >= THROTTLE && action < THROTTLE + 5) {
            if (!p.setBurnPercent(100 - (action - THROTTLE) * 20)) return false;
        } else return false;
        owner.setChanged();
        broadcastChanges();
        return true;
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
        return unit.owner() != null
                && !unit.isRemoved()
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
