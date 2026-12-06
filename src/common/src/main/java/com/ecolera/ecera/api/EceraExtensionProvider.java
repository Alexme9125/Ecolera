package com.ecolera.ecera.api;

import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.giant.GiantMachineRegistry;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.common.kinetic.KineticTierRegistry;
import com.ecolera.ecera.common.solar.MolecularTransformerRegistry;
import com.ecolera.ecera.common.solar.SolarHelmetRegistry;
import com.ecolera.ecera.common.solar.SolarTierRegistry;

/**
 * Pure-Java Service Provider Interface (SPI) automatically discovered via
 * {@link java.util.ServiceLoader} ({@code META-INF/services/com.ecolera.ecera.api.EceraExtensionProvider})
 * across all four Ecolera targets (Forge 1.19.2, NeoForge 1.21.1, 26.1.2, 26.2).
 *
 * <p>Addon mods implement any subset of registration callbacks to contribute custom gas fuels,
 * gas synthesis/fermentation recipes, 3x3x3 giant machine specs, rotors, kinetic tiers, solar
 * panel tiers, solar helmets, or Molecular Transformer recipes without depending on Minecraft or
 * loader internals inside shared code.
 */
public interface EceraExtensionProvider {

    /** Unique human-readable provider identifier (defaults to the implementation class name). */
    default String id() {
        return getClass().getName();
    }

    /** Registers custom combustible gas fuels into {@link GasFuelRegistry}. */
    default void registerGasFuels(GasFuelRegistry registry) {}

    /** Registers custom Water Gas / Culture Incubator / Organic Fermenter recipes. */
    default void registerGasProcesses(GasProcessRegistry registry) {}

    /** Registers custom 3x3x3 Giant Machine specifications and optional structure validators. */
    default void registerGiantMachines(GiantMachineRegistry registry) {}

    /** Registers custom kinetic rotor definitions (with arbitrary texture namespaces). */
    default void registerRotors(EceraRotorRegistry registry) {}

    /** Registers custom kinetic generator tiers. */
    default void registerKineticTiers(KineticTierRegistry registry) {}

    /** Registers custom high-tier solar panel specifications. */
    default void registerSolarTiers(SolarTierRegistry registry) {}

    /** Registers custom solar helmet definitions. */
    default void registerSolarHelmets(SolarHelmetRegistry registry) {}

    /** Registers programmatic Molecular Transformer recipes persisted across datapack reloads. */
    default void registerMolecularTransformerRecipes(MolecularTransformerRegistry registry) {}
}
