package com.ecolera.ecera.api;

import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasProcessRecipe;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.giant.GiantMachineRegistry;
import com.ecolera.ecera.common.giant.GiantMachineSpec;
import com.ecolera.ecera.common.giant.GiantStructureValidator;
import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.common.kinetic.KineticTierRegistry;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import com.ecolera.ecera.common.solar.MolecularTransformerRecipeDefinition;
import com.ecolera.ecera.common.solar.MolecularTransformerRegistry;
import com.ecolera.ecera.common.solar.SolarHelmetDefinition;
import com.ecolera.ecera.common.solar.SolarHelmetRegistry;
import com.ecolera.ecera.common.solar.SolarTierRegistry;
import com.ecolera.ecera.common.solar.SolarTierSpec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.Set;

/**
 * Public entry-point facade for extending Ecolera ({@code ecera}) programmatically across all
 * five supported platforms (Forge 1.19.2 and 1.20.1, NeoForge 1.21.1, 26.1.2, and 26.2).
 *
 * <p>Provides direct access to every open Ecolera registry as well as idempotent
 * {@link ServiceLoader} discovery for {@link EceraExtensionProvider} implementations.
 */
public final class EceraApi {

    /** Semantic version of the Ecolera extensibility API. */
    public static final String API_VERSION = "4.0.0";

    /** Canonical Ecolera mod ID ({@code "ecera"}). */
    public static final String MOD_ID = EceraIds.MOD_ID;

    private static final Set<String> APPLIED_PROVIDERS = new LinkedHashSet<>();

    private EceraApi() {}

    // ---- Registry Accessors ----

    public static GasFuelRegistry gasFuels() {
        return GasFuelRegistry.DEFAULT;
    }

    public static GasProcessRegistry gasProcesses() {
        return GasProcessRegistry.DEFAULT;
    }

    public static GiantMachineRegistry giantMachines() {
        return GiantMachineRegistry.DEFAULT;
    }

    public static EceraRotorRegistry rotors() {
        return EceraRotorRegistry.DEFAULT;
    }

    public static KineticTierRegistry kineticTiers() {
        return KineticTierRegistry.DEFAULT;
    }

    public static SolarTierRegistry solarTiers() {
        return SolarTierRegistry.DEFAULT;
    }

    public static SolarHelmetRegistry solarHelmets() {
        return SolarHelmetRegistry.DEFAULT;
    }

    public static MolecularTransformerRegistry molecularTransformerRecipes() {
        return MolecularTransformerRegistry.DEFAULT;
    }

    // ---- Convenience Registration Facades ----

    public static GasFuelDefinition registerGasFuel(GasFuelDefinition definition) {
        return gasFuels().registerAddon(definition);
    }

    public static GasProcessRecipe registerGasProcess(GasProcessRecipe recipe) {
        return gasProcesses().registerAddon(recipe);
    }

    public static GiantMachineSpec registerGiantMachine(GiantMachineSpec spec) {
        return giantMachines().register(spec);
    }

    public static GiantMachineSpec registerGiantMachine(
            GiantMachineSpec spec, GiantStructureValidator validator) {
        return giantMachines().register(spec, validator);
    }

    public static EceraRotorDefinition registerRotor(EceraRotorDefinition rotor) {
        return rotors().register(rotor);
    }

    public static KineticTierSpec registerKineticTier(KineticTierSpec tier) {
        return kineticTiers().register(tier);
    }

    public static SolarTierSpec registerSolarTier(SolarTierSpec tier) {
        return solarTiers().register(tier);
    }

    public static SolarHelmetDefinition registerSolarHelmet(SolarHelmetDefinition helmet) {
        return solarHelmets().register(helmet);
    }

    public static MolecularTransformerRecipeDefinition registerMolecularTransformerRecipe(
            MolecularTransformerRecipeDefinition recipe) {
        return molecularTransformerRecipes().registerAddon(recipe);
    }

    // ---- SPI Discovery ----

    /**
     * Discovers and applies all {@link EceraExtensionProvider} implementations visible to
     * {@code EceraApi}'s class loader into the default Ecolera registries. Idempotent per provider
     * implementation class.
     *
     * @return list of newly applied providers in this invocation
     */
    public static List<EceraExtensionProvider> discoverExtensions() {
        return discoverExtensions(EceraApi.class.getClassLoader());
    }

    /**
     * Discovers and applies all {@link EceraExtensionProvider} implementations visible to
     * {@code classLoader} into the default Ecolera registries. Idempotent per provider
     * implementation class.
     */
    public static synchronized List<EceraExtensionProvider> discoverExtensions(ClassLoader classLoader) {
        ClassLoader loader = classLoader != null ? classLoader : EceraApi.class.getClassLoader();
        List<EceraExtensionProvider> applied = new ArrayList<>();
        for (EceraExtensionProvider provider : ServiceLoader.load(EceraExtensionProvider.class, loader)) {
            String key = provider.getClass().getName();
            if (APPLIED_PROVIDERS.add(key)) {
                applyProvider(provider);
                applied.add(provider);
            }
        }
        return Collections.unmodifiableList(applied);
    }

    /** Applies a single {@link EceraExtensionProvider} directly into the default registries. */
    public static void applyProvider(EceraExtensionProvider provider) {
        applyProviderInto(
                provider,
                gasFuels(),
                gasProcesses(),
                giantMachines(),
                rotors(),
                kineticTiers(),
                solarTiers(),
                solarHelmets(),
                molecularTransformerRecipes());
    }

    /**
     * Discovers all {@link EceraExtensionProvider} instances from {@code classLoader} and applies
     * them into the supplied isolated registry instances (ideal for unit testing without mutating
     * global singletons).
     */
    public static List<EceraExtensionProvider> discoverExtensionsInto(
            ClassLoader classLoader,
            GasFuelRegistry gasFuels,
            GasProcessRegistry gasProcesses,
            GiantMachineRegistry giantMachines,
            EceraRotorRegistry rotors,
            KineticTierRegistry kineticTiers,
            SolarTierRegistry solarTiers,
            SolarHelmetRegistry solarHelmets,
            MolecularTransformerRegistry mtRecipes) {
        ClassLoader loader = classLoader != null ? classLoader : EceraApi.class.getClassLoader();
        List<EceraExtensionProvider> applied = new ArrayList<>();
        for (EceraExtensionProvider provider : ServiceLoader.load(EceraExtensionProvider.class, loader)) {
            applyProviderInto(
                    provider,
                    gasFuels,
                    gasProcesses,
                    giantMachines,
                    rotors,
                    kineticTiers,
                    solarTiers,
                    solarHelmets,
                    mtRecipes);
            applied.add(provider);
        }
        return Collections.unmodifiableList(applied);
    }

    /** Applies a single {@link EceraExtensionProvider} into explicit registry instances. */
    public static void applyProviderInto(
            EceraExtensionProvider provider,
            GasFuelRegistry gasFuels,
            GasProcessRegistry gasProcesses,
            GiantMachineRegistry giantMachines,
            EceraRotorRegistry rotors,
            KineticTierRegistry kineticTiers,
            SolarTierRegistry solarTiers,
            SolarHelmetRegistry solarHelmets,
            MolecularTransformerRegistry mtRecipes) {
        Objects.requireNonNull(provider, "provider");
        if (gasFuels != null) {
            provider.registerGasFuels(gasFuels);
        }
        if (gasProcesses != null) {
            provider.registerGasProcesses(gasProcesses);
        }
        if (giantMachines != null) {
            provider.registerGiantMachines(giantMachines);
        }
        if (rotors != null) {
            provider.registerRotors(rotors);
        }
        if (kineticTiers != null) {
            provider.registerKineticTiers(kineticTiers);
        }
        if (solarTiers != null) {
            provider.registerSolarTiers(solarTiers);
        }
        if (solarHelmets != null) {
            provider.registerSolarHelmets(solarHelmets);
        }
        if (mtRecipes != null) {
            provider.registerMolecularTransformerRecipes(mtRecipes);
        }
    }

    /** Returns an unmodifiable view of provider class names already applied via {@link #discoverExtensions}. */
    public static synchronized Set<String> discoveredProviderClasses() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(APPLIED_PROVIDERS));
    }
}
