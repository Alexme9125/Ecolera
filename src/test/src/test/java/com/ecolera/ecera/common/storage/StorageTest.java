package com.ecolera.ecera.common.storage;

import static org.junit.jupiter.api.Assertions.*;

import com.machinera.mhera.content.TransportSpec;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Random;

class StorageTest {
    @Test
    void countsPiecesAcrossModulesAndProtectsTheLastRequiredSlot() {
        var store = new CountedInventory<String>();
        int chest = CountedInventory.capacityForSlots(27);
        assertEquals(1728, chest);
        assertEquals(0, store.insert("pickaxe", 1, 0, 60));
        assertEquals(2, store.insert("chest", 2, chest, 40));
        assertEquals(1, store.insert("hopper", 1, CountedInventory.capacityForSlots(5), 50));
        assertEquals(3776, store.capacity());
        assertEquals(1728, store.insert("pickaxe", 1728, 0, 60));
        assertEquals(2, store.insert("damaged_pickaxe", 2, 0, 90));
        assertEquals(2046, store.insert("pearl", Integer.MAX_VALUE, 0, 30));
        assertEquals(3776, store.used());
        assertEquals(0, store.take(true, 0, 2));
        assertEquals(2046, store.take(false, 2, Integer.MAX_VALUE));
        assertEquals(1, store.take(true, 0, 2));
        assertEquals(2048, store.capacity());
        assertEquals(0, store.take(true, 1, 1));
        assertEquals(2, store.take(false, 1, 2));
        assertEquals(1, store.take(true, 1, 1));
        assertEquals(0, store.insert("pearl", 1, 0, 30));
        assertEquals(1728, store.take(false, 0, 2000));
        assertEquals(1, store.take(true, 0, 1));
        assertEquals(0, store.capacity());
    }

    @Test
    void limitsNewIdentitiesWithoutChargingAgainForDuplicates() {
        var store = new CountedInventory<Integer>();
        assertEquals(1, store.insert(-1, 1, 10_000_000, 8192));
        for (int i = 0; i < 127; i++) assertEquals(1, store.insert(i, 1, 0, 8192));
        assertEquals(0, store.insert(129, 1, 0, 1));
        assertEquals(100_000, store.insert(0, 100_000, 0, 8192));
        assertEquals(1, store.take(false, 1, 1));
        assertEquals(1, store.insert(129, 1, 0, 8192));
        assertEquals(0, store.insert(130, 1, 0, 8193));
        assertEquals(0, store.insert(-2, 1, -1, 20));
        assertEquals(0, CountedInventory.capacityForSlots(Integer.MAX_VALUE));
        assertEquals(0, store.take(true, -1, 1));
        assertEquals(127, store.size(false));
        assertEquals(100001, store.find(false, 0).count());
    }

    @Test
    void highVolumeMixedTransfersRetainEveryPieceAndIndex() {
        var store = new CountedInventory<Integer>();
        store.insert(-1, Integer.MAX_VALUE, 1728, 60);
        assertTrue(store.capacity() > Integer.MAX_VALUE - 1728);
        int[] counts = new int[4096];
        Random random = new Random(527);
        int total = 0;
        for (int i = 0; i < 100_000; i++) {
            int key = random.nextInt(counts.length);
            int n = random.nextInt(64) + 1;
            if (i % 3 == 0 && store.size(false) > 0) {
                int index = random.nextInt(store.size(false));
                var row = store.row(false, index);
                int expected = Math.min(counts[row.key()], n);
                assertEquals(expected, store.take(false, index, n));
                counts[row.key()] -= expected;
                total -= expected;
            } else {
                assertEquals(n, store.insert(key, n, 0, 64));
                counts[key] += n;
                total += n;
            }
            assertEquals(total, store.used());
        }
        var keys = new HashSet<Integer>();
        for (int i = 0; i < store.size(false); i++) {
            var row = store.row(false, i);
            assertTrue(keys.add(row.key()));
            assertSame(row, store.find(false, row.key()));
            assertEquals(counts[row.key()], row.count());
        }
    }

    @Test
    void allInstalledTankTiersAreThirtyTimesTheirMachineraSource() {
        var expected =
                Map.of(
                        "tank",
                        720000,
                        "bronze_tank",
                        960000,
                        "iron_tank",
                        960000,
                        "steel_tank",
                        3840000,
                        "iridium_tank",
                        30720000);
        var sources = new HashSet<String>();
        for (var kind : StorageKind.values()) {
            if (!kind.tank()) continue;
            var spec = TransportSpec.DEVICES.get(kind.source);
            assertEquals(TransportSpec.Kind.TANK, spec.kind());
            int capacity = Math.multiplyExact(spec.capacity(), StorageKind.TANK_MULTIPLIER);
            assertEquals(expected.get(kind.source), capacity);
            sources.add(spec.path());
            var tank = new SingleFluidStore<String>(capacity);
            assertEquals(capacity, tank.fill("water", Integer.MAX_VALUE, true));
            assertNull(tank.key());
            assertEquals(capacity, tank.fill("water", Integer.MAX_VALUE, false));
            assertEquals(0, tank.fill("lava", 1, false));
            assertEquals(0, tank.drain("lava", 200, false));
            assertEquals(capacity, tank.drain("water", Integer.MAX_VALUE, true));
            assertEquals(capacity, tank.amount());
            assertEquals(capacity, tank.drain("water", Integer.MAX_VALUE, false));
            assertNull(tank.key());
            tank.restore("coolant:a", 1000);
            assertEquals(0, tank.fill("coolant:b", 20, false));
            tank.restore(null, 0);
            assertEquals(1000, tank.fill("coolant:b", 1000, false));
        }
        assertEquals(expected.keySet(), sources);
    }
}
