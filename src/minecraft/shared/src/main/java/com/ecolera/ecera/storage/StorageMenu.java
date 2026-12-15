package com.ecolera.ecera.storage;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Server-authoritative page of read-only samples. The cursor is the only transfer buffer. */
public final class StorageMenu extends AbstractContainerMenu {
    static final int LIST = 4, GRID = 20, SAMPLES = GRID + LIST;
    static final int ITEMS = 0,
            BOXES = 1,
            TOGGLE = 2,
            PREV = 3,
            NEXT = 4,
            DEPOSIT = 5,
            EXCHANGE = 6;
    static final int TAKE = 10, TAKE_ONE = TAKE + GRID;
    static final int MODE = 0,
            PAGE = 1,
            PAGES = 2,
            USED = 3,
            LIMIT = 4,
            FE = 5,
            ACTIVE = 6,
            FLUID = 7,
            QUANTITY = 8;
    private final SimpleContainerData data = new SimpleContainerData(2 * (QUANTITY + GRID));
    private final SimpleContainer samples = new SimpleContainer(SAMPLES);
    private final StorageUnit core;
    private long shown = -1;

    StorageMenu(int id, Inventory inventory, StorageUnit core) {
        super(StorageRegistry.MENU.get(), id);
        this.core = core;
        for (int i = 0; i < SAMPLES; i++) {
            boolean gridSlot = i >= LIST;
            int cell = gridSlot ? i - LIST : i;
            int x = 13 + (gridSlot ? (cell % 5) * 46 : 0);
            int y = 61 + (gridSlot ? cell / 5 : cell) * 20;
            addSlot(
                    new Slot(samples, i, x, y) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            return false;
                        }

                        @Override
                        public boolean mayPickup(Player player) {
                            return false;
                        }

                        @Override
                        public boolean isActive() {
                            return !tank() && gridSlot == grid();
                        }
                    });
        }
        for (int i = 0; i < 27; i++)
            addSlot(new Slot(inventory, i + 9, 45 + 18 * (i % 9), 148 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 45 + 18 * i, 206));
        addDataSlots(data);
        if (core != null && core.kind.tank()) put(MODE, 4);
        refresh();
    }

    // Vanilla menu fields are signed shorts on older protocols.
    private void put(int field, int value) {
        data.set(2 * field, value & 65535);
        data.set(2 * field + 1, value >>> 16);
    }

    int get(int field) {
        return (data.get(2 * field) & 65535) | (data.get(2 * field + 1) << 16);
    }

    boolean tank() {
        return get(MODE) == 4;
    }

    boolean boxes() {
        return (get(MODE) & 1) != 0;
    }

    boolean grid() {
        return (get(MODE) & 2) != 0;
    }

    int pageSize() {
        return grid() ? GRID : LIST;
    }

    ItemStack sample(int cell) {
        return samples.getItem(cell + (grid() ? LIST : 0));
    }

    private void refresh() {
        if (core == null || core.core() != core) return;
        if (core.kind.tank()) {
            put(FLUID, core.fluidId());
            put(USED, core.tank.amount());
            put(LIMIT, core.tank.capacity());
            return;
        }
        put(FE, core.fe);
        put(ACTIVE, core.powered ? 1 : 0);
        var entries = core.ledger.entries;
        if (shown == entries.revision()) return;
        shown = entries.revision();
        put(LIMIT, entries.capacity());
        put(USED, entries.used());
        int pages = Math.max(1, (entries.size(boxes()) + pageSize() - 1) / pageSize());
        put(PAGES, pages);
        put(PAGE, Math.min(get(PAGE), pages - 1));
        for (int i = 0; i < SAMPLES; i++) {
            int cell = grid() ? i - LIST : i;
            boolean visible = cell >= 0 && cell < pageSize();
            var entry = visible ? entries.row(boxes(), get(PAGE) * pageSize() + cell) : null;
            ItemStack previous = samples.getItem(i);
            if (entry == null) {
                if (!previous.isEmpty()) samples.setItem(i, ItemStack.EMPTY);
            } else if (previous.isEmpty() || !StorageAdapter.same(previous, entry.key().sample())) {
                samples.setItem(i, entry.key().copy(1));
            }
            if (visible) put(QUANTITY + cell, entry == null ? 0 : entry.count());
        }
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        if (core == null) return true;
        var p = core.getBlockPos();
        return core.core() == core
                && core.getLevel() != null
                && core.getLevel().getBlockEntity(p) == core
                && player.distanceToSqr(p.getX() + .5, p.getY() + 1.5, p.getZ() + .5) <= 81;
    }

    @Override
    public boolean clickMenuButton(Player player, int action) {
        if (core == null || !stillValid(player)) return false;
        if (core.kind.tank()) {
            if (action != EXCHANGE || getCarried().isEmpty()) return false;
            ItemStack carried = getCarried();
            ItemStack result = core.exchangeCursor(carried);
            if (result == null) return false;
            if (carried.getCount() == 1) setCarried(result);
            else {
                carried.shrink(1);
                if (!result.isEmpty() && !player.getInventory().add(result))
                    player.drop(result, false);
            }
        } else if (action >= ITEMS && action <= NEXT) {
            if (action == PREV || action == NEXT)
                put(
                        PAGE,
                        Math.max(
                                0,
                                Math.min(get(PAGES) - 1, get(PAGE) + (action == NEXT ? 1 : -1))));
            else {
                put(MODE, action == TOGGLE ? get(MODE) ^ 2 : (get(MODE) & 2) | action);
                put(PAGE, 0);
            }
            shown = -1;
        } else if (action == DEPOSIT) {
            if (!deposit(player, getCarried())) return false;
            if (getCarried().isEmpty()) setCarried(ItemStack.EMPTY);
        } else if (action >= TAKE && action < TAKE_ONE + GRID) {
            int cell = (action - TAKE) % GRID;
            if (cell >= pageSize() || !getCarried().isEmpty()) return false;
            int index = get(PAGE) * pageSize() + cell;
            var entries = core.ledger.entries;
            var entry = entries.row(boxes(), index);
            if (entry == null
                    || sample(cell).isEmpty()
                    || !StorageAdapter.same(sample(cell), entry.key().sample())) return false;
            int requested = action >= TAKE_ONE ? 1 : entry.key().sample().getMaxStackSize();
            int moved = entries.take(boxes(), index, requested);
            if (moved == 0) {
                StorageAdapter.message(player, StorageScreenText.key("in_use"));
                return false;
            }
            setCarried(entry.key().copy(moved));
            core.setChanged();
            if (boxes() && entries.capacity() == 0) core.syncVisual();
        } else return false;
        broadcastChanges();
        return true;
    }

    private boolean deposit(Player player, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!boxes() && !core.powered) {
            StorageAdapter.message(player, StorageScreenText.key("offline"));
            return false;
        }
        boolean empty = !core.occupied();
        int count = core.ledger.add(core, boxes(), stack, stack.getCount());
        if (count == 0) {
            var entries = core.ledger.entries;
            String message =
                    boxes()
                            ? "invalid"
                            : entries.capacity() == entries.used() ? "full" : "too_large";
            StorageAdapter.message(player, StorageScreenText.key(message));
            return false;
        }
        stack.shrink(count);
        core.setChanged();
        if (empty) core.syncVisual();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (core == null
                || core.kind.tank()
                || !stillValid(player)
                || index < SAMPLES
                || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        var stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var before = stack.copy();
        if (!deposit(player, stack)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        // A following button action in the same tick must see the post-transfer sample.
        refresh();
        return before;
    }
}
