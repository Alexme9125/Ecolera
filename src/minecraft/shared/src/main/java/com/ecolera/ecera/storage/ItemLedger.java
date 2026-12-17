package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.PortAccessMode;
import com.ecolera.ecera.common.storage.CountedInventory;
import com.ecolera.ecera.common.storage.ItemPortSettings;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

/**
 * Stores a single count-one sample for each identity. Samples never leave the ledger by reference.
 */
final class ItemLedger {
    record Key(ItemStack sample) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && StorageAdapter.same(sample, key.sample);
        }

        @Override
        public int hashCode() {
            return StorageAdapter.identityHash(sample);
        }

        ItemStack copy(int count) {
            ItemStack result = sample.copy();
            result.setCount(count);
            return result;
        }
    }

    // ContainerHelper encodes Slot as a byte on older versions. Keep each segment independent.
    private static final int SEGMENT = 128;
    final CountedInventory<Key> entries = new CountedInventory<>();
    final ItemPortSettings<Key> ports = new ItemPortSettings<>();

    int add(StorageUnit core, boolean modules, ItemStack stack, int requested) {
        return add(core, modules, stack, requested, false);
    }

    int add(StorageUnit core, boolean modules, ItemStack stack, int requested, boolean simulate) {
        if (stack.isEmpty() || requested <= 0) return 0;
        Key key = new Key(stack);
        var old = entries.find(modules, key);
        if (old != null)
            return entries.insert(
                    old.key(), requested, old.capacityPerUnit(), old.bytes(), simulate);
        ItemStack sample = key.copy(1);
        int bytes = StorageAdapter.sampleBytes(core.getLevel(), sample);
        if (bytes <= 0 || bytes > CountedInventory.MAX_KEY_BYTES) return 0;
        int allowance =
                modules
                        ? ContainerCapacity.allowance(core.getLevel(), core.getBlockPos(), sample)
                        : 0;
        if (modules && allowance == 0) return 0;
        return entries.insert(new Key(sample), requested, allowance, bytes, simulate);
    }

    void save(
            BiConsumer<String, Integer> number,
            BiConsumer<String, int[]> ints,
            BiConsumer<String, NonNullList<ItemStack>> stacks) {
        if (ports.configured()) {
            number.accept("PortModes", ports.modes().packed());
            int cells = ItemPortSettings.PER_PORT;
            var examples = NonNullList.withSize(ItemPortSettings.COUNT * cells, ItemStack.EMPTY);
            int[] masks = new int[ItemPortSettings.COUNT];
            for (var port : GiantCornerPort.values()) {
                for (int cell = 0; cell < cells; cell++) {
                    var example = ports.filter(port, cell);
                    if (example == null) continue;
                    examples.set(port.ordinal() * cells + cell, example.sample());
                    masks[port.ordinal()] |= 1 << cell;
                }
            }
            stacks.accept("PortFilters", examples);
            ints.accept("PortMasks", masks);
        }
        for (int table = 0; table < 2; table++) {
            boolean modules = table == 0;
            String prefix = modules ? "Modules" : "Goods";
            int n = entries.size(modules);
            if (n == 0) continue;
            number.accept(prefix, n);
            for (int start = 0; start < n; start += SEGMENT) {
                int len = Math.min(SEGMENT, n - start);
                var samples = NonNullList.withSize(len, ItemStack.EMPTY);
                int[] values = new int[len * (modules ? 3 : 2)];
                int offset = 0;
                for (int i = 0; i < len; i++) {
                    var row = entries.row(modules, start + i);
                    samples.set(i, row.key().sample);
                    values[offset++] = row.count();
                    values[offset++] = row.bytes();
                    if (modules) values[offset++] = row.capacityPerUnit();
                }
                stacks.accept(prefix + start, samples);
                ints.accept(prefix + "Counts" + start, values);
            }
        }
    }

    static ItemLedger load(
            BiFunction<String, Integer, Integer> number,
            BiFunction<String, Integer, int[]> ints,
            BiConsumer<String, NonNullList<ItemStack>> stacks) {
        var ledger = new ItemLedger();
        ledger.ports.modes().setPacked(number.apply("PortModes", 0));
        int[] masks = ints.apply("PortMasks", ItemPortSettings.COUNT);
        int cells = ItemPortSettings.PER_PORT;
        var examples = NonNullList.withSize(ItemPortSettings.COUNT * cells, ItemStack.EMPTY);
        stacks.accept("PortFilters", examples);
        for (var port : GiantCornerPort.values()) {
            for (int cell = 0; cell < cells; cell++) {
                if ((masks[port.ordinal()] & (1 << cell)) == 0) continue;
                var sample = examples.get(port.ordinal() * cells + cell);
                // An unavailable mod item must never turn a restricted face into an open one.
                if (sample.isEmpty()) ledger.ports.modes().set(port, PortAccessMode.BLOCKED);
                else ledger.ports.setFilter(port, cell, new Key(sample));
            }
        }
        for (int table = 0; table < 2; table++) {
            boolean modules = table == 0;
            String prefix = modules ? "Modules" : "Goods";
            int n = Math.min(CountedInventory.MAX_TYPES, number.apply(prefix, 0));
            for (int start = 0; start < n; start += SEGMENT) {
                int len = Math.min(SEGMENT, n - start);
                var samples = NonNullList.withSize(len, ItemStack.EMPTY);
                stacks.accept(prefix + start, samples);
                int[] values = ints.apply(prefix + "Counts" + start, len * (modules ? 3 : 2));
                int offset = 0;
                for (ItemStack sample : samples) {
                    int count = values[offset++];
                    int bytes = values[offset++];
                    int allowance = modules ? values[offset++] : 0;
                    if (sample.isEmpty() || (modules && allowance <= 0)) continue;
                    sample.setCount(1);
                    ledger.entries.insert(new Key(sample), count, allowance, bytes);
                }
            }
        }
        return ledger;
    }
}
