package com.ecolera.ecera.common.storage;

import java.util.Objects;

/** Fixed-capacity tank retaining full fluid identity, including loader-specific components. */
public final class SingleFluidStore<K> {
    private final int capacity;
    private K key;
    private int amount;

    public SingleFluidStore(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("Invalid tank volume");
        this.capacity = capacity;
    }

    public int capacity() {
        return capacity;
    }

    public int amount() {
        return amount;
    }

    public K key() {
        return key;
    }

    /** Checks identity independently of remaining space. */
    public boolean accepts(K incoming) {
        return incoming != null && (key == null || key.equals(incoming));
    }

    /** Accepts at most the remaining volume. */
    public int fill(K incoming, int mb, boolean simulate) {
        if (mb <= 0 || !accepts(incoming)) return 0;
        int n = Math.min(capacity - amount, mb);
        if (!simulate && n > 0) {
            if (amount == 0) key = incoming;
            amount += n;
        }
        return n;
    }

    /** Drains a matching fluid and releases its identity at zero. */
    public int drain(K expected, int mb, boolean simulate) {
        if (mb <= 0 || key == null || !Objects.equals(expected, key)) return 0;
        int n = Math.min(amount, mb);
        if (!simulate && (amount -= n) == 0) key = null;
        return n;
    }

    /** Restores one validated save or transaction snapshot. */
    public void restore(K saved, int mb) {
        amount = saved == null ? 0 : Math.max(0, Math.min(capacity, mb));
        key = amount == 0 ? null : saved;
    }
}
