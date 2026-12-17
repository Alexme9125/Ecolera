package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.PortAccessMode;
import com.ecolera.ecera.common.storage.BatteryBank;
import com.ecolera.ecera.common.storage.CountedInventory;
import com.ecolera.ecera.common.storage.ItemPortSettings;
import com.ecolera.ecera.common.storage.StorageKind;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;

/** Server-authoritative page of read-only samples. The cursor is the only transfer buffer. */
public final class StorageMenu extends AbstractContainerMenu {
    static final int LIST = 4, GRID = 20, SAMPLES = GRID + LIST;
    static final int ITEMS = 0,
            BOXES = 1,
            TOGGLE = 2,
            PREV = 3,
            NEXT = 4,
            DEPOSIT = 5,
            EXCHANGE = 6,
            REMOVE_IO = 7,
            REMOVE_ONE_IO = 8;
    static final int TAKE = 10, TAKE_ONE = TAKE + GRID;
    // All actions fit the signed-byte menu protocol of the oldest supported client.
    static final int PORTS = TAKE_ONE + GRID,
            BACK = PORTS + 1,
            SELECT = BACK + 1,
            SET_MODE = SELECT + ItemPortSettings.COUNT,
            SET_FILTER = SET_MODE + 4,
            CLEAR_FILTER = SET_FILTER + ItemPortSettings.PER_PORT;
    private static final int TANK_MODE = 4, HUB_MODE = 8;
    static final int MODE = 0,
            PAGE = 1,
            PAGES = 2,
            USED = 3,
            LIMIT = 4,
            FE = 5,
            ACTIVE = 6,
            FLUID = 7,
            QUANTITY = 8,
            SELECTED = QUANTITY + GRID,
            PERMISSIONS = SELECTED + 1,
            HUB_FE = PERMISSIONS + 1,
            HUB_CAPACITY = HUB_FE + 2,
            HUB_RATE = HUB_CAPACITY + 2;
    private final SimpleContainerData data = new SimpleContainerData(2 * (HUB_RATE + 1));
    private final SimpleContainer io = new SimpleContainer(1);
    private final SimpleContainer examples = new SimpleContainer(ItemPortSettings.PER_PORT);
    private GiantCornerPort preferred = GiantCornerPort.FRONT_RIGHT; // Northwest, north face.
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
            addExample(samples, i, x, y, () -> !tank() && !editing() && gridSlot == grid());
        }
        for (int i = 0; i < 27; i++)
            addSlot(new Slot(inventory, i + 9, 45 + 18 * (i % 9), 148 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 45 + 18 * i, 206));
        for (int cell = 0; cell < ItemPortSettings.PER_PORT; cell++) {
            addExample(examples, cell, filterX(cell), filterY(cell), () -> editing() && !hub());
        }
        addExample(io, 0, 219, 174, () -> hub() && !editing());
        addDataSlots(data);
        if (core != null && core.kind == StorageKind.HUB) put(MODE, HUB_MODE | 2);
        if (core != null && core.kind.tank()) put(MODE, TANK_MODE);
        refresh();
    }

    private void addExample(
            SimpleContainer container, int cell, int x, int y, BooleanSupplier visible) {
        addSlot(
                new Slot(container, cell, x, y) {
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
                        return visible.getAsBoolean();
                    }
                });
    }

    // Vanilla menu fields are signed shorts on older protocols.
    private void put(int field, int value) {
        data.set(2 * field, value & 65535);
        data.set(2 * field + 1, value >>> 16);
    }

    int get(int field) {
        return (data.get(2 * field) & 65535) | (data.get(2 * field + 1) << 16);
    }

    // Split each 64-bit value across four vanilla short fields.
    private void putLong(int field, long value) {
        put(field, (int) value);
        put(field + 1, (int) (value >>> 32));
    }

    long getLong(int field) {
        return Integer.toUnsignedLong(get(field)) | ((long) get(field + 1) << 32);
    }

    boolean hub() {
        return (get(MODE) & HUB_MODE) != 0;
    }

    static int filterX(int cell) {
        return 154 + 21 * (cell % ItemPortSettings.PER_DIRECTION);
    }

    static int filterY(int cell) {
        return 71 + 28 * (cell / ItemPortSettings.PER_DIRECTION);
    }

    boolean editing() {
        return get(SELECTED) != 0;
    }

    GiantCornerPort selected() {
        return ItemPortSettings.port(get(SELECTED) - 1);
    }

    void prefer(GiantCornerPort port, boolean open) {
        if (port == null || core == null || core.kind.tank()) return;
        preferred = port;
        if (open) {
            put(SELECTED, port.ordinal() + 1);
            broadcastChanges();
        }
    }

    boolean tank() {
        return get(MODE) == TANK_MODE;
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
        if (hub()) {
            var cells = core.hub.bank;
            putLong(HUB_FE, cells.stored());
            putLong(HUB_CAPACITY, cells.capacity());
            put(HUB_RATE, (int) core.hub.rate());
            put(USED, cells.count());
            put(LIMIT, BatteryBank.MAX_CELLS);
            put(PERMISSIONS, core.modes().packed());
            ItemStack upgrades = core.hub.upgrades();
            ItemStack old = io.getItem(0);
            if (old.getCount() != upgrades.getCount() || !StorageAdapter.same(old, upgrades))
                io.setItem(0, upgrades.copy());
            if (!editing()) refreshRows(cells.size(), cells.revision(), cells::row);
            return;
        }
        put(FE, core.fe);
        put(ACTIVE, core.powered ? 1 : 0);
        if (editing()) {
            var rules = core.ledger.ports;
            put(PERMISSIONS, rules.modes().packed());
            for (int i = 0; i < examples.getContainerSize(); i++) {
                var example = rules.filter(selected(), i);
                ItemStack old = examples.getItem(i);
                if (example == null) {
                    if (!old.isEmpty()) examples.setItem(i, ItemStack.EMPTY);
                } else if (old.isEmpty() || !StorageAdapter.same(old, example.sample())) {
                    examples.setItem(i, example.copy(1));
                }
            }
            return;
        }
        var entries = core.ledger.entries;
        put(LIMIT, entries.capacity());
        put(USED, entries.used());
        refreshRows(
                entries.size(boxes()), entries.revision(), index -> entries.row(boxes(), index));
    }

    private void refreshRows(
            int size,
            long revision,
            java.util.function.IntFunction<CountedInventory.Row<ItemLedger.Key>> rows) {
        if (shown == revision) return;
        shown = revision;
        int pages = Math.max(1, (size + pageSize() - 1) / pageSize());
        put(PAGES, pages);
        put(PAGE, Math.min(get(PAGE), pages - 1));
        for (int i = 0; i < SAMPLES; i++) {
            int cell = grid() ? i - LIST : i;
            boolean visible = cell >= 0 && cell < pageSize();
            var entry = visible ? rows.apply(get(PAGE) * pageSize() + cell) : null;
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
        if (core == null || !stillValid(player) || (hub() && player.isSpectator())) return false;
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
        } else if (editing()) {
            if (!editPort(player, action)) return false;
        } else if (action == PORTS) {
            put(SELECTED, preferred.ordinal() + 1);
        } else if (hub() && (action == REMOVE_IO || action == REMOVE_ONE_IO)) {
            if (!getCarried().isEmpty() || core.hub.upgrades().isEmpty()) return false;
            setCarried(core.hub.takeUpgrade(action == REMOVE_ONE_IO));
            core.setChanged();
            if (!core.occupied()) core.syncVisual();
        } else if (action >= ITEMS && action <= NEXT) {
            if (hub() && action < TOGGLE) return false;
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
            var entry = hub() ? core.hub.bank.row(index) : core.ledger.entries.row(boxes(), index);
            if (entry == null
                    || sample(cell).isEmpty()
                    || !StorageAdapter.same(sample(cell), entry.key().sample())) return false;
            if (hub()) {
                setCarried(core.hub.take(index, action >= TAKE_ONE));
            } else {
                int requested = action >= TAKE_ONE ? 1 : entry.key().sample().getMaxStackSize();
                int moved = core.ledger.entries.take(boxes(), index, requested);
                if (moved == 0) {
                    StorageAdapter.message(player, StorageScreenText.key("in_use"));
                    return false;
                }
                setCarried(entry.key().copy(moved));
            }
            core.setChanged();
            if ((hub() || boxes()) && !core.occupied()) core.syncVisual();
        } else return false;
        broadcastChanges();
        return true;
    }

    private boolean editPort(Player player, int action) {
        if (action == BACK) {
            put(SELECTED, 0);
            examples.clearContent();
            return true;
        }
        if (action >= SELECT && action < SET_MODE) {
            preferred = ItemPortSettings.port(action - SELECT);
            put(SELECTED, preferred.ordinal() + 1);
            return true;
        }
        if (player.isSpectator()
                || !player.mayBuild()
                || !(core.getLevel() instanceof ServerLevel world)
                || !world.mayInteract(player, core.getBlockPos())
                || !StorageStructure.intact(world, core)) return false;
        var port = selected();
        if (action >= SET_MODE && action < SET_FILTER) {
            var mode = PortAccessMode.byCode(action - SET_MODE);
            if (core.modes().get(port) == mode) return true;
            core.modes().set(port, mode);
        } else if (!hub()
                && action >= SET_FILTER
                && action < CLEAR_FILTER + ItemPortSettings.PER_PORT) {
            var rules = core.ledger.ports;
            boolean clear = action >= CLEAR_FILTER;
            int cell = action - (clear ? CLEAR_FILTER : SET_FILTER);
            ItemLedger.Key key = null;
            if (!clear) {
                if (getCarried().isEmpty()) return false;
                var sample = new ItemLedger.Key(getCarried()).copy(1);
                int bytes = StorageAdapter.sampleBytes(world, sample);
                if (bytes <= 0 || bytes > CountedInventory.MAX_KEY_BYTES) {
                    StorageAdapter.message(player, StorageScreenText.key("too_large"));
                    return false;
                }
                key = new ItemLedger.Key(sample);
            }
            if (java.util.Objects.equals(key, rules.filter(port, cell))) return true;
            if (!rules.setFilter(port, cell, key)) {
                StorageAdapter.message(player, StorageScreenText.key("ports.duplicate"));
                return false;
            }
        } else return false;
        core.setChanged();
        StorageStructure.refreshCorner(world, core, port);
        return true;
    }

    private boolean deposit(Player player, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!hub() && !boxes() && !core.powered) {
            StorageAdapter.message(player, StorageScreenText.key("offline"));
            return false;
        }
        boolean empty = !core.occupied();
        int count =
                hub()
                        ? core.hub.insert(core, stack)
                        : core.ledger.add(core, boxes(), stack, stack.getCount());
        if (count == 0 && hub()) {
            StorageAdapter.message(player, StorageScreenText.key("hub.invalid"));
            return false;
        }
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
                || (hub() && player.isSpectator())
                || editing()
                || !stillValid(player)
                || index < SAMPLES
                || index >= SAMPLES + 36) return ItemStack.EMPTY;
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
