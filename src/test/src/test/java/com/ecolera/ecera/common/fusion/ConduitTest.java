package com.ecolera.ecera.common.fusion;

import static com.ecolera.ecera.common.fusion.FusionKind.*;
import static com.ecolera.ecera.common.fusion.FusionPlant.*;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ConduitTest {
    @Test
    void maximumBoilerLoadIncludingFractionalSteamBatches() {
        assertEquals(8 * PORT_FE, Conduit.EXTREME.rate);
        for (boolean high : new boolean[] {false, true}) {
            var core = new FusionPlant(CORE);
            if (!high) assertTrue(core.toggleMode());
            core.transfer(START, false, false);
            core.fill(0, FUEL, 100, false);
            core.fill(1, DISTILLED, 8_000_000, false);
            assertTrue(core.ignite());
            for (int t = 0; t < IGNITION; t++) core.tick();
            int peak = 0;
            for (int t = 0; t < 200; t++) {
                core.tick();
                peak = Math.max(peak, core.rate());
                assertEquals(core.rate(), core.drain(2, Integer.MAX_VALUE, false));
            }
            assertEquals(high ? 1_152_000 : 3_141_900, peak);
            assertTrue(Conduit.IRIDIUM.rate >= peak / 100);
            assertTrue(6 * Conduit.IRIDIUM.rate >= peak);
            assertTrue(Conduit.REINFORCED.rate >= peak);
            assertTrue(Conduit.SUPERCONDUCTING.rate >= peak / 100 * (high ? 580 : 200));
        }
    }
}
