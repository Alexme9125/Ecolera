package com.ecolera.ecera.common.kinetic;

import static org.junit.jupiter.api.Assertions.*;

import com.ecolera.ecera.common.config.EceraIds;

import org.junit.jupiter.api.Test;

import java.util.Random;

class ShaftBankTest {
    @Test
    void fullRateAllFacesShareOneAllowanceIncludingEarlyExtraction() {
        int rate = 2048;
        for (var tier : DynamoTier.values()) {
            rate *= 4;
            assertEquals(rate, tier.rate);
            assertTrue(EceraIds.PLACEABLE_BLOCKS.contains(tier.path));
            var dynamo = new KineticDynamo(tier);
            var bank = new ShaftBank();
            for (int tick = 0; tick < 100; tick++) {
                assertEquals(rate, bank.sample(dynamo, tick, 63, (face, amount) -> amount));
                assertEquals(
                        0, bank.sample(dynamo, tick, 63, (face, amount) -> fail("sampled twice")));
            }
            assertEquals(rate * 100, dynamo.stored());
            assertEquals(0, bank.sample(dynamo, 100, 63, (face, amount) -> fail("full")));
            assertEquals(0, bank.total());
            for (int tick = 101; tick < 301; tick++) {
                assertEquals(1, dynamo.draw(tick, 1));
                assertEquals(tick == 101 ? 0 : rate, dynamo.lastOutput(tick));
                assertEquals(
                        tick == 101 ? 1 : rate,
                        bank.sample(dynamo, tick, 63, (face, amount) -> amount));
                assertEquals(rate - 1, dynamo.draw(tick, Double.MAX_VALUE));
                assertEquals(0, dynamo.draw(tick, 1000));
            }
            assertEquals(rate * 99 + 1, dynamo.stored());
            assertEquals(rate, dynamo.lastOutput(301));
            assertEquals(0, dynamo.lastOutput(302));
        }
    }

    @Test
    void shaftsRotatePriorityUnderSaturationAndNeverSampleDisabledPorts() {
        var dynamo = new KineticDynamo(DynamoTier.DUAL);
        var bank = new ShaftBank();
        int[] calls = new int[6];
        for (int tick = 0; tick < 14; tick++) {
            bank.sample(
                    dynamo,
                    tick,
                    0b100100,
                    (face, amount) -> {
                        calls[face]++;
                        return Integer.MAX_VALUE;
                    });
        }
        assertArrayEquals(new int[] {0, 0, 7, 0, 0, 7}, calls);
        dynamo.restore(DynamoTier.DUAL.capacity - 25);
        assertEquals(
                25,
                bank.sample(
                        dynamo,
                        15,
                        63,
                        (face, amount) -> face % 2 == 0 ? -100 : Math.min(18, amount)));
        assertEquals(25, bank.total());
    }

    @Test
    void variableLoadAndReloadConserveEveryKuAndFe() {
        var rng = new Random(81247L);
        for (var tier : DynamoTier.values()) {
            var bank = new ShaftBank();
            var dynamo = new KineticDynamo(tier);
            long taken = 0, delivered = 0;
            for (int t = 0; t < 12000; t++) {
                int early = dynamo.draw(t, rng.nextInt(tier.rate));
                int in =
                        bank.sample(
                                dynamo,
                                t,
                                rng.nextInt(64),
                                (side, demand) -> Math.min(demand, rng.nextInt(tier.rate)));
                int late = dynamo.draw(t, rng.nextInt(tier.rate));
                assertTrue(early + late <= tier.rate);
                assertTrue(in <= tier.rate);
                int sum = 0;
                for (int i = 0; i < 6; i++) sum += bank.input(i);
                assertEquals(sum, in);
                taken += in;
                delivered += early + late;
                if (t % 99 == 0) {
                    long saved = dynamo.stored();
                    dynamo = new KineticDynamo(tier);
                    dynamo.restore(saved);
                }
                assertTrue(dynamo.stored() <= tier.capacity);
                assertEquals(taken, delivered + dynamo.stored());
            }
        }
    }
}
