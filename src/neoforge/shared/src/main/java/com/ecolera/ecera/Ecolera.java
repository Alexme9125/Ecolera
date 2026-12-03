package com.ecolera.ecera;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.EceraExternalRecipes;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.EceraChemicalRecipes;
import com.ecolera.ecera.config.EceraConfig;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import java.util.List;
import java.util.ServiceLoader;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NeoForge entry point for Ecolera ({@code ecera}).
 *
 * <p>Bootstraps configuration, Machinera bridge registrations (named cells, compressor/extruder/
 * canner recipes), the shared {@code ecera} Creative Mode Tab, and delegates gameplay/compat
 * registration to modular installers so parallel feature modules never conflict on this class.
 */
@Mod(Ecolera.MOD_ID)
public final class Ecolera {

    /** Canonical Ecolera mod identifier and resource namespace. */
    public static final String MOD_ID = "ecera";

    private static final Logger LOG = LoggerFactory.getLogger(Ecolera.class);

    /**
     * Well-known module bootstrapper classes automatically invoked when present on the classpath.
     * Each class must expose {@code public static void install(IEventBus modBus, IEventBus gameBus,
     * ModContainer container, Dist dist)}.
     */
    private static final List<String> KNOWN_MODULES =
            List.of(
                    "com.ecolera.ecera.solar.SolarKineticModule",
                    "com.ecolera.ecera.giant.GiantGasModule",
                    "com.ecolera.ecera.compat.CompatModule");

    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    private static final CopyOnWriteArrayList<Consumer<CreativeModeTab.Output>> TAB_CONTRIBUTORS =
            new CopyOnWriteArrayList<>();

    /** Shared Ecolera creative mode tab populated by feature modules via {@link #addCreativeTabItems}. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB =
            CREATIVE_TABS.register(
                    "main",
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("itemGroup.ecera"))
                                    .icon(Ecolera::creativeTabIcon)
                                    .displayItems(
                                            (parameters, output) -> {
                                                for (var contributor : TAB_CONTRIBUTORS) {
                                                    contributor.accept(output);
                                                }
                                            })
                                    .build());

    /** Extension interface for feature or addon modules loaded via {@link ServiceLoader}. */
    public interface EceraModule {
        void install(IEventBus modBus, IEventBus gameBus, ModContainer container, Dist dist);
    }

    /** Called by NeoForge during mod construction. */
    public Ecolera(IEventBus modBus, ModContainer container, Dist dist) {
        EceraConfig.register(container);
        registerDefaultIc2Bridges();

        var gameBus = NeoForge.EVENT_BUS;
        EceraBridgePlatform.registerWrenchListener(gameBus);

        CREATIVE_TABS.register(modBus);
        installKnownModules(modBus, gameBus, container, dist);
        installServiceModules(modBus, gameBus, container, dist);

        var metadata = container.getModInfo();
        LOG.info("Initialized {} {}", metadata.getDisplayName(), metadata.getVersion());
    }

    /**
     * Registers a contributor callback invoked when populating the shared {@code ecera} Creative
     * Mode Tab.
     */
    public static void addCreativeTabItems(Consumer<CreativeModeTab.Output> contributor) {
        if (contributor != null) {
            TAB_CONTRIBUTORS.add(contributor);
        }
    }

    private static void registerDefaultIc2Bridges() {
        // 1. Named 1000 mB fluid cells bridged into Machinera CellFamily & TransportPlatform.
        // Biogas cells reuse mhera:biogas_cell natively.
        EceraExternalRecipes.registerNamedCell(
                true, "ecera:basic_culture_medium_cell", "ecera:culture_medium");
        EceraExternalRecipes.registerNamedCell(false, "ecera:water_gas_cell", "ecera:water_gas");
        EceraExternalRecipes.registerNamedCell(false, "ecera:natural_gas_cell", "ecera:natural_gas");
        EceraExternalRecipes.registerNamedCell(
                false, "ecera:culture_medium_cell", "ecera:culture_medium");

        // 2. Methane ice canning bottle recipe (mhera:canner mode 0 / solid_canner / classic_canner).
        EceraExternalRecipes.registerCanningBottle(
                "mhera:fluid_cell", 1, "ecera:methane_ice_cluster", 3, "ecera:natural_gas_cell", 1);

        // 3. ASP 2 compressor recipes via #c: common tags (Iridium -> ecera:iridium_ingot; Uranium -> mhera:uranium_ingot).
        EceraExternalRecipes.registerCompressor("#c:ores/iridium", 1, "ecera:iridium_ingot", 1);
        EceraExternalRecipes.registerCompressor(
                "#c:raw_materials/iridium", 1, "ecera:iridium_ingot", 1);
        EceraExternalRecipes.registerCompressor("#c:ores/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#c:raw_materials/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#c:crushed_raw_materials/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor(
                "#c:purified_ores/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor("#c:dusts/uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);
        EceraExternalRecipes.registerCompressor("mhera:uranium", 1, EceraIds.MHERA_URANIUM_INGOT, 1);

        // 4. ASP 2 metal former extruding recipe (Reinforced Iridium Plate mhera:iridium -> ecera:iridium_ingot).
        EceraExternalRecipes.registerExtruder("mhera:iridium", 1, "ecera:iridium_ingot", 1);

        // 5. Chemical Reaction Pool addon recipes (client/JEI/EMI defaults; overridable by data/ecera/chemical_reaction/*.json).
        registerChemicalPoolRecipes(false);
    }

    private static void registerChemicalPoolRecipes(boolean forgeTags) {
        var recipes =
                EceraChemicalRecipes.all(forgeTags).stream()
                        .map(
                                spec ->
                                        new ChemicalReactionRecipe(
                                                spec.id(),
                                                spec.fluidInputs().stream()
                                                        .map(
                                                                f ->
                                                                        new ChemicalReactionRecipe
                                                                                .FluidAmount(
                                                                                f.fluidId(),
                                                                                f.amountMb()))
                                                        .toList(),
                                                spec.itemInputs().stream()
                                                        .map(
                                                                i ->
                                                                        new ChemicalReactionRecipe
                                                                                .ItemIngredient(
                                                                                i.idOrTag(),
                                                                                i.count()))
                                                        .toList(),
                                                spec.fluidOutputs().stream()
                                                        .map(
                                                                f ->
                                                                        new ChemicalReactionRecipe
                                                                                .FluidAmount(
                                                                                f.fluidId(),
                                                                                f.amountMb()))
                                                        .toList(),
                                                spec.itemOutputs().stream()
                                                        .map(
                                                                o ->
                                                                        new ChemicalReactionRecipe
                                                                                .ItemOutput(
                                                                                o.itemId(),
                                                                                o.count()))
                                                        .toList(),
                                                spec.duration(),
                                                spec.energyPerTick()))
                        .toList();
        ChemicalReactionRecipes.registerAddon(recipes);
    }

    private static void installKnownModules(
            IEventBus modBus, IEventBus gameBus, ModContainer container, Dist dist) {
        for (String className : KNOWN_MODULES) {
            try {
                var type = Class.forName(className, true, Ecolera.class.getClassLoader());
                var install =
                        type.getMethod(
                                "install",
                                IEventBus.class,
                                IEventBus.class,
                                ModContainer.class,
                                Dist.class);
                install.invoke(null, modBus, gameBus, container, dist);
                LOG.info("Installed Ecolera module {}", className);
            } catch (ClassNotFoundException absent) {
                LOG.debug("Ecolera module {} not present on classpath", className);
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException(
                        "Failed to install Ecolera module " + className, failure);
            }
        }
    }

    private static void installServiceModules(
            IEventBus modBus, IEventBus gameBus, ModContainer container, Dist dist) {
        for (var module : ServiceLoader.load(EceraModule.class, Ecolera.class.getClassLoader())) {
            module.install(modBus, gameBus, container, dist);
            LOG.info("Installed Ecolera service module {}", module.getClass().getName());
        }
    }

    private static ItemStack creativeTabIcon() {
        for (String candidate :
                List.of(
                        "ecera:ultimate_hybrid_solar_panel",
                        "ecera:advanced_solar_panel",
                        "ecera:water_gas_machine",
                        "mhera:machine")) {
            Item item = EceraBridgePlatform.findItem(candidate);
            if (item != null && item != Items.AIR) {
                return new ItemStack(item);
            }
        }
        return new ItemStack(Items.DAYLIGHT_DETECTOR);
    }
}
