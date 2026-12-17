package com.ecolera.ecera.common.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One immutable key per distinct stack identity. Pages are indexed directly, even near the end of a
 * large inventory. Neither the item stack limit nor the number of physical slots affects how much
 * room a stored piece occupies.
 */
public final class CountedInventory<K> {
    public static final int PIECES_PER_SLOT = 64;
    public static final int MAX_KEY_BYTES = 8192;
    public static final int MAX_BYTES = 1024 * 1024;
    public static final int MAX_TYPES = 16384;

    /** A capacity module credits capacityPerUnit pieces. An ordinary item credits zero. */
    public record Row<K>(K key, int count, int capacityPerUnit, int bytes) {}

    private static final class Table<K> {
        final Map<K, Integer> index = new HashMap<>();
        final ArrayList<Row<K>> rows = new ArrayList<>();

        Row<K> find(K key) {
            Integer i = index.get(key);
            return i == null ? null : rows.get(i);
        }

        void put(Row<K> row) {
            Integer i = index.putIfAbsent(row.key(), rows.size());
            if (i == null) rows.add(row);
            else rows.set(i, row);
        }

        void remove(K key) {
            int i = index.remove(key);
            Row<K> last = rows.remove(rows.size() - 1);
            if (i < rows.size()) {
                rows.set(i, last);
                index.put(last.key(), i);
            }
        }
    }

    private final Table<K> items = new Table<>();
    private final Table<K> boxes = new Table<>();
    private int used, capacity, bytes;
    private long revision;

    /** Converts inventory slots to a piece allowance, rejecting impossible sizes. */
    public static int capacityForSlots(int slots) {
        return slots <= 0 || slots > Integer.MAX_VALUE / PIECES_PER_SLOT
                ? 0
                : slots * PIECES_PER_SLOT;
    }

    public int used() {
        return used;
    }

    public int capacity() {
        return capacity;
    }

    public long revision() {
        return revision;
    }

    public int size(boolean modules) {
        return table(modules).rows.size();
    }

    private Table<K> table(boolean modules) {
        return modules ? boxes : items;
    }

    /** Constant-time read of one row for a menu or persistence. */
    public Row<K> row(boolean modules, int index) {
        List<Row<K>> rows = table(modules).rows;
        return index < 0 || index >= rows.size() ? null : rows.get(index);
    }

    /** Allows callers to skip serialization and inventory probing for known keys. */
    public Row<K> find(boolean modules, K key) {
        return table(modules).find(key);
    }

    /** Index of an ordinary item, excluding all expansion containers. */
    public int itemIndex(K key) {
        return items.index.getOrDefault(key, -1);
    }

    /**
     * Record one pending goods transfer for a transactional handler. Run in reverse edit order.
     * Restoring a removed row must undo the tail swap too, so simulated reads never reorder pages.
     * The key is immutable and the transaction cannot modify expansion containers.
     */
    public Runnable itemUndo(K key) {
        int index = itemIndex(key);
        Row<K> before = row(false, index);
        int oldUsed = used, oldBytes = bytes;
        long oldRevision = revision;
        return () -> {
            if (before == null) {
                if (itemIndex(key) >= 0) items.remove(key);
            } else {
                if (itemIndex(key) < 0 && index < items.rows.size()) {
                    Row<K> displaced = items.rows.get(index);
                    items.index.put(displaced.key(), items.rows.size());
                    items.rows.add(displaced);
                    items.index.put(before.key(), index);
                }
                items.put(before);
            }
            used = oldUsed;
            bytes = oldBytes;
            revision = oldRevision;
        };
    }

    /** Adds as many units as fit. A zero allowance denotes an ordinary stored item. */
    public int insert(K key, int requested, int allowance, int keyBytes) {
        return insert(key, requested, allowance, keyBytes, false);
    }

    /** Simulation checks the same byte, type and capacity bounds without mutating the table. */
    public int insert(K key, int requested, int allowance, int keyBytes, boolean simulate) {
        if (key == null || requested <= 0 || allowance < 0) return 0;
        boolean modules = allowance > 0;
        Table<K> table = table(modules);
        Row<K> old = table.find(key);
        if (old == null) {
            if (keyBytes <= 0
                    || keyBytes > MAX_KEY_BYTES
                    || bytes > MAX_BYTES - keyBytes
                    || size(true) + size(false) >= MAX_TYPES) return 0;
        } else if (old.capacityPerUnit() != allowance) return 0;
        int room = modules ? (Integer.MAX_VALUE - capacity) / allowance : capacity - used;
        int moved = Math.min(room, requested);
        if (moved <= 0) return 0;
        if (simulate) return moved;
        if (old == null) {
            bytes += keyBytes;
            table.put(new Row<>(key, moved, allowance, keyBytes));
        } else {
            table.put(new Row<>(old.key(), old.count() + moved, allowance, old.bytes()));
        }
        if (modules) capacity += moved * allowance;
        else used += moved;
        revision++;
        return moved;
    }

    /** Removes only unused capacity. The caller receives the actual number debited. */
    public int take(boolean modules, int index, int requested) {
        Row<K> old = row(modules, index);
        if (old == null || requested <= 0) return 0;
        int moved = Math.min(requested, old.count());
        if (modules) moved = Math.min(moved, (capacity - used) / old.capacityPerUnit());
        if (moved <= 0) return 0;
        Table<K> table = table(modules);
        if (moved == old.count()) {
            bytes -= old.bytes();
            table.remove(old.key());
        } else {
            table.put(
                    new Row<>(old.key(), old.count() - moved, old.capacityPerUnit(), old.bytes()));
        }
        if (modules) capacity -= moved * old.capacityPerUnit();
        else used -= moved;
        revision++;
        return moved;
    }
}
