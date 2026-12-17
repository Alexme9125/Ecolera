package com.ecolera.ecera.storage;

import com.ecolera.ecera.common.fusion.Conduit;
import com.ecolera.ecera.common.giant.GiantPortPermissions;
import com.ecolera.ecera.common.storage.BatteryBank;
import com.ecolera.ecera.common.storage.CountedInventory;
import com.machinera.mhera.content.PortableEquipment;
import com.machinera.mhera.power.EuItems;
import com.machinera.mhera.world.MachineAutomation;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/**
 * The core owns one normalized sample per battery identity and a separate stack of I/O upgrades.
 */
final class HubInventory {
    private static final int SEGMENT = 128;
    private static final String UPGRADE = "mhera:transformer_upgrade";
    private static final Map<String, Integer> CELLS = new HashMap<>();

    static {
        for (var cell : PortableEquipment.CATALOG) {
            if (cell.kind == PortableEquipment.Kind.BATTERY
                    || cell.kind == PortableEquipment.Kind.CHARGER)
                CELLS.put("mhera:" + cell.path, cell.capacity);
        }
    }

    final BatteryBank<ItemLedger.Key> bank = new BatteryBank<>();
    final GiantPortPermissions modes = new GiantPortPermissions();
    private ItemStack upgrades = ItemStack.EMPTY;

    ItemStack upgrades() {
        return upgrades;
    }

    long rate() {
        return BatteryBank.portRate(upgrades.getCount(), Conduit.SUPERCONDUCTING.rate);
    }

    boolean occupied() {
        return bank.count() != 0 || !upgrades.isEmpty();
    }

    int insert(StorageUnit core, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String id = MachineAutomation.id(stack);
        ItemStack sample = new ItemLedger.Key(stack).copy(1);
        if (UPGRADE.equals(id)) {
            int bytes = StorageAdapter.sampleBytes(core.getLevel(), sample);
            if (bytes <= 0 || bytes > CountedInventory.MAX_KEY_BYTES) return 0;
            if (!upgrades.isEmpty() && !StorageAdapter.same(upgrades, sample)) return 0;
            int moved = Math.min(BatteryBank.MAX_UPGRADES - upgrades.getCount(), stack.getCount());
            if (moved <= 0) return 0;
            sample.setCount(upgrades.getCount() + moved);
            upgrades = sample;
            return moved;
        }
        Integer capacity = CELLS.get(id);
        if (capacity == null) return 0;
        long charge = (long) EuItems.stored(sample);
        EuItems.restoreEnergy(sample, 0);
        return bank.add(
                new ItemLedger.Key(sample),
                stack.getCount(),
                capacity,
                charge,
                StorageAdapter.sampleBytes(core.getLevel(), sample));
    }

    ItemStack take(int index, boolean single) {
        var row = bank.row(index);
        if (row == null) return ItemStack.EMPTY;
        var part = bank.take(index, row.key().sample().getMaxStackSize(), single);
        var result = part.key().copy(part.count());
        if (part.charge() > 0) EuItems.restoreEnergy(result, part.charge());
        return result;
    }

    ItemStack takeUpgrade(boolean single) {
        if (upgrades.isEmpty()) return ItemStack.EMPTY;
        return upgrades.split(single ? 1 : upgrades.getCount());
    }

    // Keep all slot indices below 128 on loaders which encode them in a byte.
    void save(
            BiConsumer<String, Integer> number,
            BiConsumer<String, Long> energy,
            BiConsumer<String, int[]> ints,
            BiConsumer<String, NonNullList<ItemStack>> stacks) {
        number.accept("HubRows", bank.size());
        number.accept("HubPorts", modes.packed());
        energy.accept("HubFe", bank.stored());
        if (!upgrades.isEmpty()) stacks.accept("HubIO", NonNullList.of(ItemStack.EMPTY, upgrades));
        for (int start = 0; start < bank.size(); start += SEGMENT) {
            int len = Math.min(SEGMENT, bank.size() - start);
            var samples = NonNullList.withSize(len, ItemStack.EMPTY);
            int[] counts = new int[2 * len];
            for (int i = 0; i < len; i++) {
                var row = bank.row(start + i);
                samples.set(i, row.key().sample());
                counts[2 * i] = row.count();
                counts[2 * i + 1] = row.bytes();
            }
            stacks.accept("HubCells" + start, samples);
            ints.accept("HubCounts" + start, counts);
        }
    }

    static HubInventory load(
            int size,
            int ports,
            long fe,
            BiFunction<String, Integer, int[]> ints,
            BiConsumer<String, NonNullList<ItemStack>> stacks) {
        var hub = new HubInventory();
        hub.modes.setPacked(ports);
        var upgrade = NonNullList.withSize(1, ItemStack.EMPTY);
        stacks.accept("HubIO", upgrade);
        var io = upgrade.get(0);
        if (!io.isEmpty() && UPGRADE.equals(MachineAutomation.id(io))) {
            io.setCount(Math.min(BatteryBank.MAX_UPGRADES, io.getCount()));
            hub.upgrades = io;
        }
        size = Math.min(size, BatteryBank.MAX_CELLS);
        for (int start = 0; start < size; start += SEGMENT) {
            int len = Math.min(SEGMENT, size - start);
            var samples = NonNullList.withSize(len, ItemStack.EMPTY);
            stacks.accept("HubCells" + start, samples);
            int[] counts = ints.apply("HubCounts" + start, 2 * len);
            for (int i = 0; i < len; i++) {
                ItemStack sample = samples.get(i);
                if (sample.isEmpty()) continue;
                Integer capacity = CELLS.get(MachineAutomation.id(sample));
                if (capacity == null) continue;
                sample.setCount(1);
                EuItems.restoreEnergy(sample, 0);
                hub.bank.add(
                        new ItemLedger.Key(sample), counts[2 * i], capacity, 0, counts[2 * i + 1]);
            }
        }
        hub.bank.receive(fe, false);
        return hub;
    }
}
