package com.ecolera.ecera.common.storage;

import com.ecolera.ecera.common.storage.CountedInventory.Row;

import java.util.ArrayList;
import java.util.List;

/** Counted, uncharged cell identities backed by a single whole-FE balance. */
public final class BatteryBank<K> {
    public static final int MAX_CELLS = 1728;

    /** Seven quadruplings take the hub from 512 FE/t to one superconducting cable per port. */
    public static final int MAX_UPGRADES = 7;

    /** A legal stack of empty cells or a single cell carrying its share of the balance. */
    public record Removal<K>(K key, int count, long charge) {}

    private final List<Row<K>> rows = new ArrayList<>();
    private int count, bytes;
    private long capacity, stored, revision;

    public int count() {
        return count;
    }

    public int size() {
        return rows.size();
    }

    public long capacity() {
        return capacity;
    }

    public long stored() {
        return stored;
    }

    public long revision() {
        return revision;
    }

    /** Returns null for stale or out-of-range page indices. */
    public Row<K> row(int index) {
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    /** Adds cells with their actual charge. Charged cells can never arrive as a stack. */
    public int add(K key, int requested, int perCell, long charge, int keyBytes) {
        if (key == null
                || requested <= 0
                || perCell <= 0
                || charge < 0
                || charge > perCell
                || (charge > 0 && requested != 1)
                || count == MAX_CELLS
                || keyBytes <= 0
                || keyBytes > CountedInventory.MAX_KEY_BYTES) return 0;
        int moved = Math.min(requested, MAX_CELLS - count);
        int index = 0;
        while (index < rows.size() && !rows.get(index).key().equals(key)) index++;
        if (index == rows.size()) {
            if (bytes > CountedInventory.MAX_BYTES - keyBytes) return 0;
            rows.add(new Row<>(key, moved, perCell, keyBytes));
            bytes += keyBytes;
        } else {
            var old = rows.get(index);
            if (old.capacityPerUnit() != perCell) return 0;
            rows.set(index, new Row<>(old.key(), old.count() + moved, perCell, old.bytes()));
        }
        capacity += (long) moved * perCell;
        stored += charge;
        count += moved;
        revision++;
        return moved;
    }

    /**
     * A stack request removes unused capacity first. A single request draws as much as fits in one
     * cell. Even the last cell can be removed without losing the final FE.
     */
    public Removal<K> take(int index, int stackLimit, boolean single) {
        var old = row(index);
        if (old == null || stackLimit <= 0) return null;
        int empty = (int) Math.min(old.count(), (capacity - stored) / old.capacityPerUnit());
        int moved = single || empty == 0 ? 1 : Math.min(stackLimit, empty);
        long charge = single || empty == 0 ? Math.min(stored, old.capacityPerUnit()) : 0;
        if (moved == old.count()) {
            rows.remove(index);
            bytes -= old.bytes();
        } else {
            rows.set(
                    index,
                    new Row<>(old.key(), old.count() - moved, old.capacityPerUnit(), old.bytes()));
        }
        count -= moved;
        capacity -= (long) moved * old.capacityPerUnit();
        stored -= charge;
        revision++;
        return new Removal<>(old.key(), moved, charge);
    }

    /** Accepts whole FE within actual free space, including when restoring a saved balance. */
    public long receive(long amount, boolean simulate) {
        long moved = Math.max(0, Math.min(amount, capacity - stored));
        if (!simulate) stored += moved;
        return moved;
    }

    /** Extracts whole FE without allowing a negative balance. */
    public long extract(long amount, boolean simulate) {
        long moved = Math.max(0, Math.min(amount, stored));
        if (!simulate) stored -= moved;
        return moved;
    }

    /** Each I/O upgrade quadruples both directions on every port up to the conductor limit. */
    public static long portRate(int upgrades, long cableLimit) {
        return Math.min(cableLimit, 512L << (2 * Math.max(0, Math.min(MAX_UPGRADES, upgrades))));
    }
}
