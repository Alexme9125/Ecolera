package com.ecolera.ecera.common.kinetic;

import static org.junit.jupiter.api.Assertions.*;

import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;

import org.junit.jupiter.api.Test;

class KineticDynamoTest {
    @Test
    void instrumentsSeparateRotorPotentialFromGenerationAndGridDelivery() {
        for (var model :
                new KineticMachineTier[] {KineticMachineTier.MAGLEV, KineticMachineTier.QUANTUM}) {
            var dynamo = new KineticDynamo(model);
            dynamo.restore(model.capacityFe() - 37);
            assertEquals(37, dynamo.generate(10, model.ratedFe()));
            assertEquals(0, dynamo.generate(10, 100));
            assertEquals(37, dynamo.generation(10));
            assertEquals(0, dynamo.lastOutput(10));
            assertEquals(0, dynamo.generate(11, model.ratedFe()));
            assertEquals(0, dynamo.generation(11));
            assertEquals(240, dynamo.draw(11, 240));
            assertEquals(240, dynamo.lastOutput(12));
            assertEquals(120, dynamo.generate(12, 120));
            assertEquals(120, dynamo.generation(13));
            assertEquals(0, dynamo.generation(14));
        }
    }

    @Test
    void modelsRetainExistingIdsAndBothIntegratedBranchesHaveTheSameRatings() {
        var registry = new KineticTierRegistry();
        assertSame(KineticMachineTier.PRECISION, registry.byIndex(3));
        assertFalse(KineticMachineTier.PRECISION.integrated());
        assertThrows(
                IllegalArgumentException.class,
                () -> new KineticDynamo(KineticMachineTier.PRECISION));
        for (var model :
                new KineticMachineTier[] {KineticMachineTier.MAGLEV, KineticMachineTier.QUANTUM}) {
            assertSame(model, registry.byId(model.id()).orElseThrow());
            assertSame(model, registry.byIndex(registry.indexOf(model)));
            assertTrue(EceraIds.PLACEABLE_BLOCKS.contains(model.id() + "_wind_kinetic_generator"));
            assertTrue(EceraIds.PLACEABLE_BLOCKS.contains(model.id() + "_water_kinetic_generator"));
        }
        assertEquals(
                EceraConfigDefaults.ULTIMATE_SOLAR_GEN_DAY, KineticMachineTier.MAGLEV.ratedFe());
        assertEquals(
                EceraConfigDefaults.QUANTUM_SOLAR_GEN_DAY, KineticMachineTier.QUANTUM.ratedFe());
        assertEquals(4_000_000, KineticMachineTier.MAGLEV.capacityFe());
        assertEquals(40_000_000, KineticMachineTier.QUANTUM.capacityFe());
    }

    @Test
    void rotorAndSiteMatterUntilTheDynamoReachesItsRating() {
        var maglev = KineticMachineTier.MAGLEV;
        var quantum = KineticMachineTier.QUANTUM;
        assertEquals(1500, KineticCalculation.scaleOutput(RotorSpec.CARBON.rating(), maglev));
        assertEquals(12000, KineticCalculation.scaleOutput(RotorSpec.CARBON.rating(), quantum));
        assertEquals(
                15840,
                KineticCalculation.scaleOutput(
                        110 * EceraRotorRegistry.IRIDIUM.rating() / 100.0, quantum));
        assertEquals(2048, KineticCalculation.scaleOutput(216, maglev));
        assertEquals(16384, KineticCalculation.scaleOutput(216, quantum));
        assertEquals(16384, KineticCalculation.scaleOutputExact(594, quantum));
        assertEquals(0, KineticCalculation.scaleOutput(0, quantum));
        assertEquals(0, KineticCalculation.scaleOutput(0.1, KineticMachineTier.DURABLE));
        assertEquals(1, KineticCalculation.runningOutput(0.1, KineticMachineTier.DURABLE, 0.8));
        assertEquals(0, KineticCalculation.scaleOutput(Double.NaN, maglev));
        assertEquals(800, KineticCalculation.runningOutput(100, maglev, 8.0));
        assertEquals(16384, KineticCalculation.runningOutput(594, quantum, 100.0));
        for (int reading = 0; reading <= 330; reading++) {
            int base = reading * RotorSpec.IRON.rating() / 100;
            assertEquals(
                    8 * KineticCalculation.scaleOutput(base, maglev),
                    KineticCalculation.scaleOutput(base, quantum));
        }
    }

    @Test
    void fractionalWearSurvivesReloadAndOverwindStillQuadruplesIt() {
        for (var model :
                new KineticMachineTier[] {KineticMachineTier.MAGLEV, KineticMachineTier.QUANTUM}) {
            int seconds = model == KineticMachineTier.MAGLEV ? 4 : 8;
            var wear = new RotorWearAccumulator();
            for (int i = 0; i < seconds * 20 - 1; i++)
                assertEquals(0, wear.recordTick(true, false, model));
            var restored = new RotorWearAccumulator();
            restored.restore(wear.activeTickCounter(), wear.fractionalWear());
            assertEquals(0, restored.recordTick(false, true, model));
            assertEquals(1, restored.recordTick(true, false, model));
            int damage = 0;
            for (int i = 0; i < seconds * 20; i++) damage += restored.recordTick(true, true, model);
            assertEquals(4, damage);
        }
    }

    @Test
    void generationAndAllOutputsShareOneBalanceAcrossTickOrderingAndReload() {
        for (var model :
                new KineticMachineTier[] {KineticMachineTier.MAGLEV, KineticMachineTier.QUANTUM}) {
            var engine = new KineticDynamo(model);
            int rated = model.ratedFe();
            assertEquals(0, engine.generate(0, -1));
            assertEquals(rated, engine.generate(1, 47520));
            assertEquals(0, engine.generate(1, rated));
            assertEquals(0, engine.draw(1, Double.NaN));
            assertEquals(300, engine.draw(2, 300.99));
            assertEquals(rated, engine.generate(2, rated));
            assertEquals(rated - 300, engine.draw(2, Integer.MAX_VALUE));
            assertEquals(0, engine.offer(2));
            assertEquals(rated, engine.stored());
            var loaded = new KineticDynamo(model);
            loaded.restore(engine.stored());
            assertEquals(0, loaded.generate(3, 0));
            assertEquals(rated, loaded.draw(3, Integer.MAX_VALUE));
            assertEquals(0, loaded.stored());
            loaded.restore(model.capacityFe() - 7);
            assertEquals(7, loaded.generate(4, rated));
            loaded.restore(Long.MAX_VALUE);
            assertEquals(model.capacityFe(), loaded.stored());
            loaded.restore(-1);
            assertEquals(0, loaded.stored());
        }
    }
}
