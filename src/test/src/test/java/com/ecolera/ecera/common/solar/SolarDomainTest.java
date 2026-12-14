package com.ecolera.ecera.common.solar;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SolarDomainTest {

    // --- SolarTier & SkyCondition ---

    @Test
    void solarTierValuesAndPacketSizes() {
        assertEquals(32, SolarTier.ADVANCED.defaultDayPower());
        assertEquals(4, SolarTier.ADVANCED.defaultNightPower());
        assertEquals(128_000, SolarTier.ADVANCED.defaultMaxStorage());
        assertEquals(1, SolarTier.ADVANCED.defaultTier());
        assertEquals(128.0, SolarTier.ADVANCED.defaultOutputLimit());

        assertEquals(256, SolarTier.HYBRID.defaultDayPower());
        assertEquals(32, SolarTier.HYBRID.defaultNightPower());
        assertEquals(400_000, SolarTier.HYBRID.defaultMaxStorage());
        assertEquals(2, SolarTier.HYBRID.defaultTier());
        assertEquals(512.0, SolarTier.HYBRID.defaultOutputLimit());

        assertEquals(2_048, SolarTier.ULTIMATE_HYBRID.defaultDayPower());
        assertEquals(256, SolarTier.ULTIMATE_HYBRID.defaultNightPower());
        assertEquals(4_000_000, SolarTier.ULTIMATE_HYBRID.defaultMaxStorage());
        assertEquals(3, SolarTier.ULTIMATE_HYBRID.defaultTier());
        assertEquals(2_048.0, SolarTier.ULTIMATE_HYBRID.defaultOutputLimit());

        assertEquals(16_384, SolarTier.QUANTUM.defaultDayPower());
        assertEquals(8_192, SolarTier.QUANTUM.defaultNightPower());
        assertEquals(40_000_000, SolarTier.QUANTUM.defaultMaxStorage());
        assertEquals(5, SolarTier.QUANTUM.defaultTier());
        assertEquals(32_768.0, SolarTier.QUANTUM.defaultOutputLimit());

        assertEquals(0.0, SolarTier.outputLimit(-1));
        assertEquals(32.0, SolarTier.outputLimit(0));
        assertEquals(8_192.0, SolarTier.outputLimit(4));
        assertEquals(131_072.0, SolarTier.outputLimit(6));
        assertEquals(Math.scalb(32.0, 60), SolarTier.outputLimit(30));
        assertEquals(Math.scalb(32.0, 60), SolarTier.outputLimit(99));
    }

    @Test
    void skyConditionDistinguishesRainWhileGeneratingNightPower() {
        assertEquals(SkyCondition.NONE, SkyCondition.evaluate(false, true, true, false, true));
        assertEquals(SkyCondition.NONE, SkyCondition.evaluate(true, false, true, false, true));
        assertEquals(SkyCondition.NIGHT, SkyCondition.evaluate(true, true, false, false, true));
        assertEquals(SkyCondition.NIGHT, SkyCondition.evaluate(true, true, false, true, true));
        assertEquals(SkyCondition.RAIN, SkyCondition.evaluate(true, true, true, true, true));
        assertEquals(SkyCondition.DAY, SkyCondition.evaluate(true, true, true, true, false));
        assertEquals(SkyCondition.DAY, SkyCondition.evaluate(true, true, true, false, true));

        assertEquals(0, SkyCondition.NONE.generationFor(512, 64));
        assertEquals(64, SkyCondition.NIGHT.generationFor(512, 64));
        assertEquals(64, SkyCondition.RAIN.generationFor(512, 64));
        assertEquals(512, SkyCondition.DAY.generationFor(512, 64));
    }

    // --- SolarPanelEngine ---

    @Test
    void solarPanelRefreshesSkyOnTickZeroAndEvery128Ticks() {
        SolarPanelEngine panel = new SolarPanelEngine(SolarTier.ADVANCED);

        // Tick 0: checks sky immediately -> DAY (32 FE/t)
        panel.tick(true, true, true, false, true);
        assertEquals(SkyCondition.DAY, panel.skyCondition());
        assertEquals(32, panel.currentGenerating());
        assertEquals(32.0, panel.storage());

        // Ticks 1..127: even if sky switches to rain, stays cached until tick 128
        for (int i = 1; i < 128; i++) {
            panel.tick(true, true, true, true, true);
        }
        assertEquals(SkyCondition.DAY, panel.skyCondition());
        assertEquals(128 * 32.0, panel.storage());

        // Tick 128: refreshes sky -> RAIN (4 FE/t)
        panel.tick(true, true, true, true, true);
        assertEquals(SkyCondition.RAIN, panel.skyCondition());
        assertEquals(4, panel.currentGenerating());
        assertEquals(128 * 32.0 + 4.0, panel.storage());
    }

    @Test
    void solarPanelChargingSlotsHavePriorityBeforeGridAndClampsNonNegative() {
        SolarPanelEngine panel = new SolarPanelEngine(SolarTier.HYBRID); // 64/8, tier 2 -> 512 FE/t packet

        double[] slotReceived = new double[2];
        List<ChargeSink> sinks = List.of(
                (offer, tier) -> {
                    assertEquals(2, tier);
                    double take = Math.min(offer, 40.0);
                    slotReceived[0] += take;
                    return take;
                },
                (offer, tier) -> {
                    double take = Math.min(offer, 20.0);
                    slotReceived[1] += take;
                    return take;
                }
        );

        double charged = panel.tick(true, true, true, false, true, sinks);
        assertEquals(60.0, charged);
        assertEquals(40.0, slotReceived[0]);
        assertEquals(20.0, slotReceived[1]);
        // 196 FE remain for the power grid after charging slots
        assertEquals(196.0, panel.storage());
        assertEquals(196.0, panel.offeredEnergy());

        // Drawing more than storage never produces negative storage
        assertEquals(196.0, panel.drawEnergy(500.0));
        assertEquals(0.0, panel.storage());
        panel.setStorage(-999.0);
        assertEquals(0.0, panel.storage());
        panel.setStorage(Double.NaN);
        assertEquals(0.0, panel.storage());

        // Malicious sink returning > offered still cannot drive storage negative
        panel.setStorage(50.0);
        double accepted = panel.chargeSlot((offer, tier) -> 9999.0);
        assertEquals(50.0, accepted);
        assertEquals(0.0, panel.storage());

        // Offered energy capped by tier packet size
        panel.setStorage(50_000.0);
        assertEquals(512.0, panel.offeredEnergy());
    }

    // --- QuantumGeneratorEngine ---

    @Test
    void quantumGeneratorDefaultsActiveAndSupportsRedstoneInversion() {
        QuantumGeneratorEngine gen = new QuantumGeneratorEngine();
        assertTrue(gen.isActive(), "Must default active for non-player placement");
        assertEquals(2048, gen.production());
        assertEquals(2048, gen.totalOfferedEnergy());
        gen.updateRedstone(true);
        assertEquals(0, gen.totalOfferedEnergy());
        gen.updateRedstoneSignal(0);
        assertEquals(2048, gen.totalOfferedEnergy());
        gen.updateRedstoneSignal(15);
        assertFalse(gen.isActive());
    }

    @Test
    void quantumGeneratorOffersOneExactTotalRegardlessOfFormerPacketBoundaries() {
        QuantumGeneratorEngine gen = new QuantumGeneratorEngine(1000);
        for (int rate : new int[]{1000,1024,1025,100_000,8_388_608}) {
            gen.setProduction(rate);
            assertEquals(rate, gen.totalOfferedEnergy());
        }
        gen.setProduction(-50);
        assertEquals(0,gen.totalOfferedEnergy());
        gen.adjustProduction(Integer.MAX_VALUE);
        assertEquals(8_388_608,gen.totalOfferedEnergy());
    }

    @Test
    void quantumGeneratorStrictButtonEventValidation() {
        QuantumGeneratorEngine gen = new QuantumGeneratorEngine(100);

        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_ADD_100));
        assertEquals(200, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_ADD_10));
        assertEquals(210, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_ADD_1));
        assertEquals(211, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_SUB_1));
        assertEquals(210, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_SUB_10));
        assertEquals(200, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_SUB_100));
        assertEquals(100, gen.production());

        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_ADD_500));
        assertEquals(600, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_ADD_50));
        assertEquals(650, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_ADD_5));
        assertEquals(655, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_SUB_5));
        assertEquals(650, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_SUB_50));
        assertEquals(600, gen.production());
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_SUB_500));
        assertEquals(100, gen.production());

        // Floor at 0
        assertTrue(gen.handleButtonEvent(QuantumGeneratorEngine.EVENT_SUB_500));
        assertEquals(0, gen.production());

        // Tier buttons 20..25 -> tiers 1..6
        for (int t = 1; t <= 6; t++) {
            assertTrue(gen.handleButtonEvent(19 + t));
            assertEquals(QuantumGeneratorEngine.preset(t-1), gen.production());
        }

        // Invalid events rejected with zero state mutation
        int savedProd = gen.production();
        int[] invalidEvents = {-100, -1, 6, 7, 8, 9, 16, 17, 18, 19, 26, 27, 999, Integer.MIN_VALUE, Integer.MAX_VALUE};
        for (int bad : invalidEvents) {
            assertFalse(QuantumGeneratorEngine.isValidButtonEvent(bad));
            assertFalse(gen.handleButtonEvent(bad));
            assertEquals(savedProd, gen.production());
        }
    }

    // --- MolecularTransformerEngine (ALL ASP Bug Regressions) ---

    @Test
    void molecularTransformerExactInjectRemainderAndClearOnCompletion() {
        MolecularTransformerEngine mt = new MolecularTransformerEngine();

        // An idle transformer cannot accept energy.
        assertEquals(0.0, mt.demanded());
        assertEquals(0L, mt.inject(500L));

        // Start 1,000 FE recipe
        assertEquals(MolecularTransformerEngine.TickResult.WORKING, mt.tick("iron_to_iridium", 1_000L, true));
        assertEquals(1_000.0, mt.demanded());

        // Inject 600 FE
        assertEquals(600L, mt.inject(600L));
        assertEquals(400.0, mt.demanded());

        // The last transfer reports only the 400 FE that still fit.
        assertEquals(400L, mt.inject(1_000L));
        assertEquals(0.0, mt.demanded());

        // Complete recipe -> clears energyIn so zero surplus bleeds into the next craft
        assertEquals(MolecularTransformerEngine.TickResult.COMPLETED, mt.tick("iron_to_iridium", 1_000L, true));
        assertEquals(0.0, mt.energyIn());
        assertEquals(0.0, mt.energyUsed());
        assertFalse(mt.isWorking());
        assertTrue(mt.isActive());

        // Next craft starts cleanly at 0%
        assertEquals(MolecularTransformerEngine.TickResult.WORKING, mt.tick("iron_to_iridium", 1_000L, true));
        assertEquals(0.0, mt.energyUsed());
        assertEquals(1_000.0, mt.demanded());
    }

    @Test
    void molecularTransformerPausesWhenOutputFullWithZeroItemLoss() {
        MolecularTransformerEngine mt = new MolecularTransformerEngine();

        // Start recipe when output slot initially has space
        assertEquals(MolecularTransformerEngine.TickResult.WORKING, mt.tick("sand_to_gravel", 50_000L, true));
        assertEquals(50000L, mt.inject(50_000L));

        // Output fills up right before completion -> pauses, holds progress, demands 0, loses nothing!
        assertEquals(MolecularTransformerEngine.TickResult.OUTPUT_BLOCKED, mt.tick("sand_to_gravel", 50_000L, false));
        assertTrue(mt.isWorking());
        assertTrue(mt.isOutputBlocked());
        assertEquals(50_000.0, mt.energyUsed());
        assertEquals(0.0, mt.demanded());
        assertEquals(0L, mt.inject(100L)); // refuses extra FE while paused

        // Still paused on subsequent ticks
        assertEquals(MolecularTransformerEngine.TickResult.OUTPUT_BLOCKED, mt.tick("sand_to_gravel", 50_000L, false));

        // Output clears -> completes immediately with 0 extra FE needed!
        assertEquals(MolecularTransformerEngine.TickResult.COMPLETED, mt.tick("sand_to_gravel", 50_000L, true));
        assertFalse(mt.isWorking());
        assertFalse(mt.isOutputBlocked());
    }

    @Test
    void molecularTransformerIdleTicksCappedAt40NeverOverflowsAndRejectsNonPositiveTotalEu() {
        MolecularTransformerEngine mt = new MolecularTransformerEngine();

        // Rejects <= 0 or non-finite totalFe
        assertThrows(IllegalArgumentException.class, () -> mt.beginRecipe("bad", 0L));
        assertThrows(IllegalArgumentException.class, () -> mt.beginRecipe("bad", -100L));
        assertThrows(IllegalArgumentException.class, () -> mt.beginRecipe("bad", Long.MIN_VALUE));
        assertEquals(MolecularTransformerEngine.TickResult.IDLE, mt.tick("bad", 0L, true));
        assertEquals(MolecularTransformerEngine.TickResult.IDLE, mt.tick("bad", -500L, true));
        assertFalse(mt.isWorking());
        assertEquals(0.0, mt.demanded());

        // Trigger active state, then idle for 10,000 ticks (would overflow signed byte 39+ times!)
        mt.tick("coal_to_diamond", 100L, true);
        mt.inject(100L);
        assertEquals(MolecularTransformerEngine.TickResult.COMPLETED, mt.tick("coal_to_diamond", 100L, true));
        assertTrue(mt.isActive());
        assertEquals(0, mt.idleTicks());

        for (int t = 1; t < MolecularTransformerEngine.MAX_IDLE_TICKS; t++) {
            mt.tick(false, 0L, true);
            assertEquals(t, mt.idleTicks());
            assertTrue(mt.isActive());
        }

        // At tick 40 and all subsequent ticks up to 10,000, stays capped at 40 and inactive
        for (int t = 0; t < 10_000; t++) {
            mt.tick(false, 0L, true);
            assertEquals(40, mt.idleTicks());
            assertFalse(mt.isActive());
        }
    }

    // --- SolarHelmetSpec & SolarHelmetEngine ---

    @Test
    void solarHelmetSpecsAndPerInstanceSkyIsolation() {
        assertEquals(3, SolarHelmetSpec.ADVANCED.tier());
        assertEquals(4_000_000, SolarHelmetSpec.ADVANCED.capacity());
        assertEquals(12_000, SolarHelmetSpec.ADVANCED.transferLimit());
        assertEquals(3_200, SolarHelmetSpec.ADVANCED.fePerDamage());
        assertEquals(0.9, SolarHelmetSpec.ADVANCED.damageAbsorptionRatio());
        assertFalse(SolarHelmetSpec.ADVANCED.hasQuantumAbilities());
        assertFalse(SolarHelmetSpec.ADVANCED.isDyeable());

        assertEquals(4, SolarHelmetSpec.HYBRID.tier());
        assertEquals(40_000_000, SolarHelmetSpec.HYBRID.capacity());
        assertEquals(40_000, SolarHelmetSpec.HYBRID.transferLimit());
        assertEquals(8_000, SolarHelmetSpec.HYBRID.fePerDamage());
        assertEquals(1.0, SolarHelmetSpec.HYBRID.damageAbsorptionRatio());
        assertTrue(SolarHelmetSpec.HYBRID.hasQuantumAbilities());
        assertTrue(SolarHelmetSpec.HYBRID.isDyeable());

        assertEquals(4, SolarHelmetSpec.ULTIMATE_HYBRID.tier());
        assertEquals(40_000_000, SolarHelmetSpec.ULTIMATE_HYBRID.capacity());
        assertEquals(40_000, SolarHelmetSpec.ULTIMATE_HYBRID.transferLimit());
        assertEquals(8_000, SolarHelmetSpec.ULTIMATE_HYBRID.fePerDamage());
        assertEquals(1.0, SolarHelmetSpec.ULTIMATE_HYBRID.damageAbsorptionRatio());
        assertTrue(SolarHelmetSpec.ULTIMATE_HYBRID.hasQuantumAbilities());
        assertTrue(SolarHelmetSpec.ULTIMATE_HYBRID.isDyeable());

        // Two independent helmet instances maintain isolated sky conditions (fixes static shared-state bug)
        SolarHelmetEngine playerA = new SolarHelmetEngine(SolarHelmetSpec.HYBRID);
        SolarHelmetEngine playerB = new SolarHelmetEngine(SolarHelmetSpec.HYBRID);

        var resA = playerA.tickGeneration(true, true, true, false, true, false, (slot, offer, tier) -> offer);
        var resB = playerB.tickGeneration(true, false, true, false, true, false, (slot, offer, tier) -> offer);

        assertEquals(SkyCondition.DAY, resA.skyCondition());
        assertEquals(256.0, resA.generatedFe());
        assertEquals(SkyCondition.NONE, resB.skyCondition());
        assertEquals(0.0, resB.generatedFe());
    }

    @Test
    void solarHelmetStrictChargingPriorityOrderAndArmorOnlyMode() {
        SolarHelmetEngine helmet = new SolarHelmetEngine(SolarHelmetSpec.HYBRID); // 256 FE/t day

        List<SolarHelmetEngine.ChargeTargetSlot> visited = new ArrayList<>();
        var result = helmet.tickGeneration(true, true, true, false, true, false, (slot, offer, tier) -> {
            assertEquals(4, tier);
            visited.add(slot);
            return Math.min(offer, 10.0); // each of 6 slots takes 40 FE -> 50 distributed + 10 self + 4 unconsumed
        });

        assertEquals(
                List.of(
                        SolarHelmetEngine.ChargeTargetSlot.FEET,
                        SolarHelmetEngine.ChargeTargetSlot.LEGS,
                        SolarHelmetEngine.ChargeTargetSlot.CHEST,
                        SolarHelmetEngine.ChargeTargetSlot.OFFHAND,
                        SolarHelmetEngine.ChargeTargetSlot.MAIN,
                        SolarHelmetEngine.ChargeTargetSlot.SELF
                ),
                visited
        );
        assertEquals(256.0, result.generatedFe());
        assertEquals(50.0, result.distributedFe());
        assertEquals(10.0, result.selfChargedFe());
        assertEquals(196.0, result.unconsumedFe());

        // Armor-only mode skips OFFHAND and MAIN
        visited.clear();
        var armorOnly = helmet.tickGeneration(true, true, true, false, true, true, (slot, offer, tier) -> {
            visited.add(slot);
            return Math.min(offer, 10.0);
        });
        assertEquals(
                List.of(
                        SolarHelmetEngine.ChargeTargetSlot.FEET,
                        SolarHelmetEngine.ChargeTargetSlot.LEGS,
                        SolarHelmetEngine.ChargeTargetSlot.CHEST,
                        SolarHelmetEngine.ChargeTargetSlot.SELF
                ),
                visited
        );
        assertEquals(30.0, armorOnly.distributedFe());
        assertEquals(10.0, armorOnly.selfChargedFe());
        assertEquals(216.0, armorOnly.unconsumedFe());
    }

    @Test
    void solarHelmetQuantumAbilitiesThresholdsAndBudgeting() {
        SolarHelmetEngine adv = new SolarHelmetEngine(SolarHelmetSpec.ADVANCED);
        assertFalse(adv.evaluateQuantumAbilities(1_000_000, 50, true, true, true, 5, true).hasAnyAction());

        SolarHelmetEngine hybrid = new SolarHelmetEngine(SolarHelmetSpec.HYBRID);
        // Full budget triggers all applicable abilities
        var full = hybrid.evaluateQuantumAbilities(400_000, 100, true, true, true, 18, true);
        assertTrue(full.refillOxygen());
        assertTrue(full.cureWither());
        assertTrue(full.curePoison());
        assertTrue(full.cureRadiation());
        assertTrue(full.autoFeed());
        assertEquals(188_000.0, full.totalFeCost());

        // Above thresholds triggers nothing
        var none = hybrid.evaluateQuantumAbilities(400_000, 101, false, false, false, 19, true);
        assertFalse(none.hasAnyAction());

        // Tight budget (104,000 FE): oxygen (1,000) + wither (25,000) = 26,000; skips poison/radiation/feed
        var budgeted = hybrid.evaluateQuantumAbilities(104_000, 50, true, true, true, 10, true);
        assertTrue(budgeted.refillOxygen());
        assertTrue(budgeted.cureWither());
        assertFalse(budgeted.curePoison());
        assertFalse(budgeted.cureRadiation());
        assertFalse(budgeted.autoFeed());
        assertEquals(104_000.0, budgeted.totalFeCost());
    }

    @Test
    void solarHelmetDamageAbsorptionExactFormula() {
        SolarHelmetEngine adv = new SolarHelmetEngine(SolarHelmetSpec.ADVANCED);
        SolarHelmetEngine ult = new SolarHelmetEngine(SolarHelmetSpec.ULTIMATE_HYBRID);

        // ceil(10 * 0.9) * 800 = 9 * 800 = 28,800 FE
        assertEquals(28_800.0, adv.calculateDamageAbsorptionFe(10.0, 200_000.0));
        // Insufficient FE returns 0
        assertEquals(0.0, adv.calculateDamageAbsorptionFe(10.0, 28_799.0));
        // Quantum helmet: ceil(10 * 1.0) * 2000 = 80,000 FE
        assertEquals(80_000.0, ult.calculateDamageAbsorptionFe(10.0, 200_000.0));
    }

    @Test
    void molecularTransferIsExactThroughSaveAndSignedMenuWords() {
        for (long total : new long[]{2_147_483_647L, 2_147_483_648L, 4_000_000_000L, Long.MAX_VALUE}) {
            var engine = new MolecularTransformerEngine();
            engine.beginRecipe("locked", total);
            assertEquals(total, engine.receive(Long.MAX_VALUE, true));
            assertEquals(0, engine.energyIn());
            assertEquals(total - 1100, engine.inject(total - 1100));
            assertEquals(MolecularTransformerEngine.TickResult.WORKING, engine.tick("locked", total, true));
            assertEquals(100, engine.inject(100));
            long[] values = {total, total - 1100, total - 1100, 100};
            for (int i = 0; i < values.length; i++) {
                assertEquals(values[i], MolecularTransformerEngine.readEnergy(
                        index -> (short) engine.energyWord(index), i * 4));
            }
            var reloaded = new MolecularTransformerEngine();
            reloaded.restoreState(true, "locked", total, engine.energyUsed(), engine.energyIn(), 0, true);
            assertEquals(0, reloaded.inject(1100));
            assertEquals(MolecularTransformerEngine.TickResult.WORKING, reloaded.tick("locked", total, true));
            assertEquals(1000, reloaded.receive(1100, true));
            assertEquals(1000, reloaded.inject(1100));
            assertEquals(0, reloaded.inject(1100));
            assertEquals(MolecularTransformerEngine.TickResult.COMPLETED, reloaded.tick("locked", total, true));
            assertEquals(1000, reloaded.lastTickPower());
            assertEquals(0, reloaded.energyIn());
        }
    }

    @Test
    void molecularRecipeReplacementAndCancellationDoNotCarryOldIntake() {
        var engine = new MolecularTransformerEngine();
        engine.beginRecipe("one", 1000);
        engine.inject(200);
        engine.tick("two", 1000, true);
        assertEquals(1000, engine.demanded());
        engine.inject(400);
        engine.tick("two", 1100, true);
        assertEquals(1100, engine.demanded());
        assertEquals(MolecularTransformerEngine.TickResult.CANCELLED, engine.tick(false, 0, true));
        assertEquals(0, engine.inject(100));
    }

    @Test
    void generatorIoUpgradesMultiplyOnlyTransferBudget() {
        var solar = new SolarPanelEngine(SolarTier.ADVANCED);
        var gas = new com.ecolera.ecera.common.gas.GasGeneratorEngine();
        for (int count = 0; count <= 5; count++) {
            int multiplier = 1 << (2 * Math.min(count, 4));
            solar.setIoUpgrades(count);
            gas.setIoUpgrades(count);
            solar.tick(true, true, true, false, true);
            assertEquals(32, solar.currentGenerating());
            assertEquals(128L * multiplier, solar.outputLimit());
            assertEquals(512L * multiplier, gas.outputLimit());
            solar.setStorage(128_000);
            assertEquals(128L * multiplier, solar.drawEnergy(200_000));
            assertEquals(0, solar.drawEnergy(1));
        }
    }
}
