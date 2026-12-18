package com.ecolera.ecera.common.fusion;

import static com.ecolera.ecera.common.fusion.FusionKind.*;
import static com.ecolera.ecera.common.fusion.FusionPlant.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.HashMap;

class FusionTest {
    @Test
    void cube() {
        int[] n = new int[6];
        int air = 0;
        for (int x = -2; x <= 2; x++)
            for (int y = -2; y <= 2; y++)
                for (int z = -2; z <= 2; z++) {
                    FusionKind part = FusionKind.at(x, y, z);
                    boolean inner =
                            Math.abs(x) <= 1
                                    && Math.abs(y) <= 1
                                    && Math.abs(z) <= 1
                                    && (x != 0 || y != 0 || z != 0);
                    if (inner) {
                        assertNull(part);
                        air++;
                    } else {
                        assertNotNull(part);
                        n[part.ordinal()]++;
                    }
                }
        assertEquals(26, air);
        assertArrayEquals(new int[] {1, 36, 54, 8, 0, 0}, n);
    }

    private FusionPlant start(boolean high) {
        var p = new FusionPlant(CORE);
        assertFalse(p.ignite());
        assertEquals(START, p.transfer(START, false, false));
        assertFalse(p.ignite());
        assertEquals(100, p.fill(-1, FUEL, 100, false));
        assertFalse(p.ignite());
        p.fill(-1, WATER, 8000000, false);
        assertEquals(0, p.fill(-1, DISTILLED, 1, false));
        if (!high) assertTrue(p.toggleMode());
        assertTrue(p.ignite());
        assertFalse(p.ignite());
        assertFalse(p.toggleMode());
        assertFalse(p.toggleExport());
        assertEquals(0, p.energy());
        for (int i = 0; i < IGNITION; i++) {
            p.tick();
            assertEquals(0, p.amount(2));
        }
        return p;
    }

    @Test
    void volumeEnergyAndReload() {
        for (boolean high : new boolean[] {true, false}) {
            var p = start(high);
            long total = 0;
            for (int i = 0; i < 220; i++) {
                p.tick();
                if (high) assertEquals(1152000, p.rate());
                assertEquals(high ? SUPER : STEAM, p.grade(2));
                total += p.drain(2, Integer.MAX_VALUE, false);
                if (i == 46) {
                    var memory = new HashMap<String, Integer>();
                    p.save(memory::put);
                    p = new FusionPlant(CORE);
                    p.load(memory::get);
                }
            }
            assertEquals(220L * HEAT / (high ? 300 : 110) * 100, total);
            assertEquals(total / 100, 8000000 - p.amount(1));
            assertEquals(89, p.amount(0));
        }
    }

    @Test
    void liveThrottleConservesWaterHeatAndPaidFuel() {
        for (boolean high : new boolean[] {false, true}) {
            var p = start(high);
            assertEquals(100, p.burnPercent());
            for (int invalid : new int[] {0, 15, 50, 120, -20})
                assertFalse(p.setBurnPercent(invalid));
            long heat = 0, steam = 0, water = 0;
            for (int percent : new int[] {100, 80, 60, 40, 20, 100}) {
                assertTrue(p.setBurnPercent(percent));
                for (int t = 0; t < 100; t++) {
                    p.tick();
                    heat += (long) HEAT * percent / 100;
                    steam += p.drain(2, Integer.MAX_VALUE, false);
                    assertEquals(heat / (high ? 300 : 110) * 100, steam);
                    water += p.fill(1, WATER, 8000000, false);
                    assertEquals(steam / 100, water);
                    assertEquals(
                            (steam / 100 * (high ? 300 : 110) + PULSE - 1) / PULSE,
                            100 - p.amount(0));
                    if (t == 33) {
                        var data = new HashMap<String, Integer>();
                        p.save(data::put);
                        p = new FusionPlant(CORE);
                        p.load(data::get);
                        assertEquals(percent, p.burnPercent());
                    }
                }
            }
            p.load(k -> 0);
            assertEquals(100, p.burnPercent());
        }
        assertFalse(new FusionPlant(TURBINE).setBurnPercent(80));
    }

    @Test
    void noConsumptionWhenBlockedOrDry() {
        var p = start(true);
        p.restoreTank(2, SUPER, p.capacity(2));
        for (int i = 0; i < 200; i++) p.tick();
        assertEquals(OFF, p.phase());
        assertEquals(100, p.amount(0));
        assertFalse(p.toggleMode());
        p = start(false);
        p.drain(1, Integer.MAX_VALUE, false);
        p.tick();
        assertEquals(WAITING, p.phase());
        p.fill(1, WATER, 11, false);
        p.tick();
        assertEquals(1100, p.rate());
        p.stop();
        assertEquals(OFF, p.phase());
        assertEquals(99, p.amount(0));
    }

    @Test
    void allTwentyFourExitsShareOneSteamBatchAndRedistributeBlockedShares() {
        var p = start(true);
        p.tick();
        int[] ports = new int[24];
        int cursor =
                p.distribute(
                        0,
                        (port, offer) -> {
                            ports[port] += offer;
                            return offer;
                        });
        for (int n : ports) assertEquals(48000, n);
        assertEquals(0, p.amount(2));
        p.tick();
        int[] limited = new int[24];
        p.distribute(
                cursor,
                (port, offer) -> {
                    int limit = port == 0 ? 10000 : port == 1 || port == 9 ? 1000000 : 0;
                    int moved = Math.min(limit - limited[port], offer);
                    limited[port] += moved;
                    return moved;
                });
        assertEquals(10000, limited[0]);
        assertEquals(571000, limited[1]);
        assertEquals(571000, limited[9]);
        assertEquals(0, p.amount(2));
        p.tick();
        p.distribute(7, (port, offer) -> 0);
        assertEquals(1152000, p.amount(2));
        p.distribute(11, (port, offer) -> port == 3 ? offer : 0);
        assertEquals(0, p.amount(2));
    }

    @Test
    void downstreamDemandAndCredit() {
        var g = new FusionPlant(TURBINE);
        assertEquals(0, g.fill(0, HOT, 10, false));
        assertEquals(1000000, g.fill(0, SUPER, 1000000, false));
        assertEquals(1, g.pull(1, 1));
        assertEquals(579, g.pull(1, 579));
        assertEquals(999900, g.amount(0));
        assertEquals(1, g.amount(2));
        assertEquals(1048576 - 580, g.pull(1, Integer.MAX_VALUE));
        assertEquals(0, g.pull(1, 1));
        var hx = new FusionPlant(EXCHANGER);
        hx.fill(0, HOT, 10000, false);
        assertEquals(65536, hx.pull(1, Integer.MAX_VALUE));
        assertEquals(6554, hx.amount(2));
        assertEquals(3446, hx.amount(0));
        assertEquals(34464, hx.pull(2, Integer.MAX_VALUE));
        for (int id : new int[] {STEAM, SUPER}) {
            hx = new FusionPlant(EXCHANGER);
            hx.fill(0, id, 100, false);
            assertTrue(hx.pull(1, 1000) < (id == STEAM ? 110 : 300));
        }
    }
}
