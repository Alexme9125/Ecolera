package com.ecolera.ecera.common.storage;

import static org.junit.jupiter.api.Assertions.*;

import com.ecolera.ecera.common.fusion.Conduit;
import com.machinera.mhera.content.PortableEquipment;
import com.machinera.mhera.content.PowerGrid;

import org.junit.jupiter.api.Test;

import java.util.Random;

class BatteryBankTest {
    @Test
    void fullBankExceeds32BitsAndRejectsTheNextCell() {
        var cells = new BatteryBank<String>();
        assertEquals(0, cells.receive(Long.MAX_VALUE, false));
        assertEquals(0, cells.extract(Long.MAX_VALUE, false));
        int capacity = PortableEquipment.TERNARY_LITHIUM_BATTERY.capacity;
        assertEquals(1727, cells.add("ternary", 1727, capacity, 0, 50));
        assertEquals(1, cells.add("ternary", 16, capacity, 0, 50));
        assertEquals(0, cells.add("lead", 1, 8_000_000, 777, 50));
        assertEquals(1728, cells.count());
        assertEquals(276_480_000_000L, cells.capacity());
        assertEquals(cells.capacity(), cells.receive(Long.MAX_VALUE, true));
        assertEquals(0, cells.stored());
        assertEquals(cells.capacity(), cells.receive(Long.MAX_VALUE, false));
        assertEquals(0, cells.receive(1, false));
        assertEquals(cells.capacity(), cells.extract(Long.MAX_VALUE, true));
        var cell = cells.take(0, 16, false);
        assertEquals(1, cell.count());
        assertEquals(capacity, cell.charge());
        assertEquals(cells.capacity(), cells.stored());
        assertEquals(276_320_000_000L, cells.extract(Long.MAX_VALUE, false));
    }

    @Test
    void mixedChargedCellsAndRemovalConserveEveryFe() {
        var bank = new BatteryBank<String>();
        assertEquals(0, bank.add("cell", 2, 100, 13, 8));
        assertEquals(0, bank.add("cell", 1, 100, 101, 8));
        assertEquals(0, bank.add("cell", 1, 100, -1, 8));
        assertEquals(0, bank.add("cell", 1, 0, 0, 8));
        assertEquals(0, bank.add("cell", 1, 100, 0, CountedInventory.MAX_KEY_BYTES + 1));
        assertEquals(1, bank.add("cell", 1, 100, 99, 8));
        assertEquals(0, bank.add("cell", 1, 200, 0, 8));
        assertEquals(3, bank.add("mini", 3, 25, 0, 8));
        assertEquals(175, bank.capacity());
        assertEquals(99, bank.stored());
        assertEquals(new BatteryBank.Removal<>("mini", 3, 0), bank.take(1, 16, false));
        assertEquals(new BatteryBank.Removal<>("cell", 1, 99), bank.take(0, 16, true));
        assertEquals(0, bank.capacity());
        assertEquals(0, bank.stored());
        assertNull(bank.take(0, 16, true));
    }

    @Test
    void randomDepositsTransfersAndWithdrawalsRetainTheBalance() {
        var bank = new BatteryBank<Integer>();
        var random = new Random(1728);
        long expected = 0;
        for (int i = 0; i < 25000; i++) {
            int capacity = 4_000_000 << random.nextInt(6);
            switch (random.nextInt(5)) {
                case 0 -> {
                    var amount = random.nextInt(capacity);
                    expected += (long) amount * bank.add(capacity, 1, capacity, amount, 32);
                }
                case 1 -> bank.add(capacity, random.nextInt(16) + 1, capacity, 0, 32);
                case 2 -> expected += bank.receive(random.nextInt(500_000_000), false);
                case 3 -> expected -= bank.extract(random.nextInt(500_000_000), false);
                case 4 -> {
                    if (bank.size() != 0) {
                        var part = bank.take(random.nextInt(bank.size()), 16, random.nextBoolean());
                        assertTrue(part.count() <= 16);
                        assertTrue(part.charge() == 0 || part.count() == 1);
                        assertTrue(part.charge() <= part.key());
                        expected -= part.charge();
                    }
                }
            }
            long capacitySum = 0;
            for (int row = 0; row < bank.size(); row++)
                capacitySum += (long) bank.row(row).key() * bank.row(row).count();
            assertEquals(capacitySum, bank.capacity());
            assertEquals(expected, bank.stored());
            assertTrue(bank.count() <= 1728 && expected >= 0 && expected <= bank.capacity());
        }
    }

    @Test
    void ioOnlyRaisesThePerPortLimit() {
        long ceiling = Conduit.SUPERCONDUCTING.rate;
        long[] rates = {512, 2048, 8192, 32768, 131072, 524288, 2097152, 8388608};
        assertEquals(rates.length - 1, BatteryBank.MAX_UPGRADES);
        for (int i = 0; i < rates.length; i++)
            assertEquals(rates[i], BatteryBank.portRate(i, ceiling));
        assertEquals(PowerGrid.cableRating("uhv_cable"), BatteryBank.portRate(4, ceiling));
        assertEquals(ceiling, BatteryBank.portRate(BatteryBank.MAX_UPGRADES, ceiling));
        assertEquals(67_108_864L, ItemPortSettings.COUNT * BatteryBank.portRate(7, ceiling));
        assertEquals(512, BatteryBank.portRate(-1, ceiling));
        assertEquals(ceiling, BatteryBank.portRate(Integer.MAX_VALUE, Long.MAX_VALUE));
        assertEquals(8192, BatteryBank.portRate(7, 8192));
    }
}
