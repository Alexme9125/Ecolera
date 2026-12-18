package com.ecolera.ecera.common.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EceraConfigAndIdsTest {

    private static final Pattern LOWERCASE_PATH = Pattern.compile("^[a-z0-9/._-]+$");

    @Test
    void canonicalRegistryCountsAndUniqueness() {
        assertEquals("ecera", EceraIds.MOD_ID);
        assertEquals(41, EceraIds.PLACEABLE_BLOCKS.size());
        assertEquals(3, EceraIds.FLUID_BLOCKS.size());
        assertEquals(27, EceraIds.STANDALONE_ITEMS.size());
        assertTrue(EceraIds.PLACEABLE_BLOCKS.contains(EceraIds.GIANT_FLUID_RECYCLER_UNIT));

        Set<String> allBlockPaths = new HashSet<>();
        for (String path : EceraIds.PLACEABLE_BLOCKS) {
            assertTrue(LOWERCASE_PATH.matcher(path).matches(), "Invalid block path: " + path);
            assertTrue(allBlockPaths.add(path), "Duplicate block path: " + path);
        }
        for (String path : EceraIds.FLUID_BLOCKS) {
            assertTrue(LOWERCASE_PATH.matcher(path).matches(), "Invalid fluid block path: " + path);
            assertTrue(allBlockPaths.add(path), "Duplicate fluid block path: " + path);
        }

        Set<String> allItemPaths = new HashSet<>();
        for (String path : EceraIds.STANDALONE_ITEMS) {
            assertTrue(LOWERCASE_PATH.matcher(path).matches(), "Invalid item path: " + path);
            assertTrue(allItemPaths.add(path), "Duplicate item path: " + path);
        }

        // Duplicate items removed in favor of Machinera native items; ecera:iridium_ingot preserved.
        assertFalse(allItemPaths.contains("biogas_cell"), "ecera:biogas_cell must be removed");
        assertFalse(allItemPaths.contains("uranium_ingot"), "ecera:uranium_ingot must be removed");
        assertTrue(allItemPaths.contains(EceraIds.IRIDIUM_INGOT), "ecera:iridium_ingot must be preserved");
        assertTrue(allItemPaths.contains(EceraIds.PV_POWER_UPGRADE_PATH), "ecera:pv_power_upgrade must be registered");
        assertTrue(allItemPaths.contains(EceraIds.IRIDIUM_ROTOR), "ecera:iridium_rotor must be registered");
        assertTrue(allItemPaths.contains(EceraIds.IRRADIANT_URANIUM_ROD), "ecera:irradiant_uranium_rod must be registered");
    }

    @Test
    void namespaceHelpersAndKeyFluidIds() {
        assertEquals("ecera:water_gas", EceraIds.WATER_GAS_ID);
        assertEquals("ecera:natural_gas", EceraIds.NATURAL_GAS_ID);
        assertEquals("ecera:culture_medium", EceraIds.CULTURE_MEDIUM_ID);
        assertEquals("mhera:biogas", EceraIds.MHERA_BIOGAS_ID);
        assertEquals("mhera:hydrogen", EceraIds.MHERA_HYDROGEN_ID);
        assertEquals("mhera:biogas_cell", EceraIds.MHERA_BIOGAS_CELL);
        assertEquals("ecera:iridium_rotor", EceraIds.IRIDIUM_ROTOR_ID);
        assertEquals("ecera:irradiant_uranium_rod", EceraIds.IRRADIANT_URANIUM_ROD_ID);
        assertEquals("mhera:uranium_ingot", EceraIds.MHERA_URANIUM_INGOT);
        assertEquals("ecera:iridium_ingot", EceraIds.ecera(EceraIds.IRIDIUM_INGOT));
        assertEquals("ecera:methane_ice_cluster", EceraIds.ecera(EceraIds.METHANE_ICE_CLUSTER));
        assertEquals("pv_power_upgrade", EceraIds.PV_POWER_UPGRADE_PATH);
        assertEquals("ecera:pv_power_upgrade", EceraIds.PV_POWER_UPGRADE_ID);
        assertEquals("mhera:carbon_rotor", EceraIds.MHERA_CARBON_ROTOR);
        assertEquals("mhera:fluid_recycler", EceraIds.MHERA_FLUID_RECYCLER);
        assertEquals("mhera:scrap", EceraIds.MHERA_SCRAP);
        assertEquals("giant_fluid_recycler_unit", EceraIds.GIANT_FLUID_RECYCLER_UNIT);
        assertEquals("ecera:gas_fuel", EceraIds.TAG_GAS_FUEL);
        assertEquals("ecera:culture_nutrients", EceraIds.TAG_CULTURE_NUTRIENTS);
        assertEquals("c:water_gas", EceraIds.commonTag("c", EceraIds.COMMON_TAG_WATER_GAS));
        assertEquals("forge:water_gas", EceraIds.commonTag("forge", EceraIds.COMMON_TAG_WATER_GAS));
        assertEquals("c:tools/wrench", EceraIds.commonTag("c", EceraIds.COMMON_TAG_TOOLS_WRENCH));
        assertEquals("forge:tools/wrench", EceraIds.commonTag("forge", EceraIds.COMMON_TAG_TOOLS_WRENCH));
    }

    @Test
    void zeroMixinsAndPublicMachinera230BridgeContracts() throws IOException {
        Path repoRoot = findRepoRoot();
        List<Path> removedMixinConfigs = List.of(
                repoRoot.resolve("src/neoforge/1.21.1/src/main/resources/ecera.mixins.json"),
                repoRoot.resolve("src/neoforge/26.1.2/src/main/resources/ecera.mixins.json"),
                repoRoot.resolve("src/neoforge/26.2/src/main/resources/ecera.mixins.json"),
                repoRoot.resolve("src/forge/1.19.2/src/main/resources/ecera.mixins.json"),
                repoRoot.resolve("src/forge/1.20.1/src/main/resources/ecera.mixins.json")
        );
        for (Path cfg : removedMixinConfigs) {
            assertFalse(Files.exists(cfg), "Mixin config must be deleted in zero-Mixin 3.0.0: " + cfg);
        }

        assertFalse(Files.exists(repoRoot.resolve(
                "src/neoforge/shared/src/main/java/com/ecolera/ecera/mixin")),
                "NeoForge mixin package must be deleted");
        assertFalse(Files.exists(repoRoot.resolve(
                "src/forge/shared/src/main/java/com/ecolera/ecera/mixin")),
                "Forge shared mixin package must be deleted");
        assertFalse(Files.exists(repoRoot.resolve(
                "src/forge/1.19.2/src/main/java/com/ecolera/ecera/mixin")),
                "Forge 1.19.2 mixin package must be deleted");
        assertFalse(Files.exists(repoRoot.resolve(
                "src/forge/1.20.1/src/main/java/com/ecolera/ecera/mixin")),
                "Forge 1.20.1 mixin package must be deleted");
        assertFalse(Files.exists(repoRoot.resolve(
                "src/forge/shared/src/main/java/com/ecolera/ecera/bridge/EceraCellHelper.java")),
                "Private reflection EceraCellHelper must be deleted");

        // Verify MachineraExtensionProvider SPI service files on both loaders
        for (Path spi : List.of(
                repoRoot.resolve("src/neoforge/metadata/META-INF/services/com.machinera.mhera.api.MachineraExtensionProvider"),
                repoRoot.resolve("src/forge/metadata/META-INF/services/com.machinera.mhera.api.MachineraExtensionProvider")
        )) {
            assertTrue(Files.isRegularFile(spi), "Missing MachineraExtensionProvider SPI file: " + spi);
            assertTrue(
                    Files.readString(spi).contains("com.ecolera.ecera.bridge.EceraMachineraExtension"),
                    "SPI file must register EceraMachineraExtension: " + spi);
        }

        // Verify Wikiera EraRecipeProvider SPI service files on both loaders
        for (Path spi : List.of(
                repoRoot.resolve("src/neoforge/metadata/META-INF/services/com.wikiera.core.api.EraRecipeProvider"),
                repoRoot.resolve("src/forge/metadata/META-INF/services/com.wikiera.core.api.EraRecipeProvider")
        )) {
            assertTrue(Files.isRegularFile(spi), "Missing EraRecipeProvider SPI file: " + spi);
            assertTrue(
                    Files.readString(spi).contains("com.ecolera.ecera.compat.wikiera.EceraRecipeProvider"),
                    "SPI file must register EceraRecipeProvider: " + spi);
        }

        // Verify both MachineraExtensionProvider implementations use platform-appropriate common tags
        Path neoExt = repoRoot.resolve(
                "src/neoforge/shared/src/main/java/com/ecolera/ecera/bridge/EceraMachineraExtension.java");
        Path forgeExt = repoRoot.resolve(
                "src/forge/shared/src/main/java/com/ecolera/ecera/bridge/EceraMachineraExtension.java");
        for (Path ext : List.of(neoExt, forgeExt)) {
            String src = Files.readString(ext);
            assertFalse(src.contains("ecera:biogas_cell"), "Must not register ecera:biogas_cell in " + ext);
            assertFalse(src.contains("ecera:uranium_ingot"), "Must not register ecera:uranium_ingot in " + ext);
            assertTrue(src.contains("EceraIds.MHERA_URANIUM_INGOT"), "Must target mhera:uranium_ingot in " + ext);
            assertTrue(src.contains("ecera:iridium_ingot"), "Must preserve ecera:iridium_ingot in " + ext);
            assertTrue(src.contains("FluidFuelRegistry"), "Must bridge clean gas fuels to FluidFuelRegistry in " + ext);
            assertTrue(src.contains("MheraRecipeViewerApi"), "Must register Giant Machine catalysts in " + ext);
            assertTrue(src.contains("RotorRegistry"), "Must bridge shared RotorRegistry in " + ext);
            assertTrue(src.contains("ReactorComponentRegistry"), "Must register Irradiant Uranium Rod in " + ext);
        }
        String neoSrc = Files.readString(neoExt);
        assertTrue(neoSrc.contains("#c:ores/iridium"), "NeoForge compressor bridge must use #c:ores/iridium");
        assertTrue(neoSrc.contains("#c:ores/uranium"), "NeoForge compressor bridge must use #c:ores/uranium");
        assertFalse(neoSrc.contains("#forge:"), "NeoForge extension must not leak #forge: tags");

        String forgeSrc = Files.readString(forgeExt);
        assertTrue(forgeSrc.contains("#forge:ores/iridium"), "Forge compressor bridge must use #forge:ores/iridium");
        assertTrue(forgeSrc.contains("#forge:ores/uranium"), "Forge compressor bridge must use #forge:ores/uranium");
        assertFalse(forgeSrc.contains("#c:"), "Forge extension must not leak #c: tags");

        // Verify GiantRecipeAdapter uses public WorkshopRecipeRegistry with zero reflection / TSV fallback
        for (Path adapter : List.of(
                repoRoot.resolve("src/neoforge/shared/src/main/java/com/ecolera/ecera/giant/GiantRecipeAdapter.java"),
                repoRoot.resolve("src/forge/shared/src/main/java/com/ecolera/ecera/giant/GiantRecipeAdapter.java")
        )) {
            String src = Files.readString(adapter);
            assertTrue(src.contains("WorkshopRecipeRegistry"), "Must query public WorkshopRecipeRegistry in " + adapter);
            assertFalse(src.contains("privateLookupIn"), "Must not use privateLookupIn in " + adapter);
            assertFalse(src.contains("setAccessible"), "Must not use setAccessible in " + adapter);
            assertFalse(src.contains("workshop-recipes.tsv"), "Must not read internal workshop-recipes.tsv in " + adapter);
        }

        // Common EceraIds must remain platform-neutral without hardcoded "c:" tag literals
        String idsSrc = Files.readString(
                repoRoot.resolve("src/common/src/main/java/com/ecolera/ecera/common/config/EceraIds.java"));
        assertFalse(idsSrc.contains("\"c:"), "Common EceraIds must not hardcode c: namespace");

        // Verify WTHIT metadata and 26.x EMI plugin exist
        assertTrue(Files.isRegularFile(repoRoot.resolve("src/neoforge/metadata/wthit_plugins.json")));
        assertTrue(Files.isRegularFile(repoRoot.resolve("src/forge/metadata/wthit_plugins.json")));
        assertTrue(Files.isRegularFile(repoRoot.resolve(
                "src/neoforge/26.x/src/main/java/com/ecolera/ecera/compat/EceraEmiPlugin.java")));
    }

    private static Path findRepoRoot() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null) {
            if (Files.isRegularFile(dir.resolve("settings.gradle"))
                    && Files.isDirectory(dir.resolve("src/forge"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("Could not locate Ecolera repository root");
    }

    @Test
    void aspAndEcoCraftConfigDefaultsMatchSpec() {
        // ASP Solar tiers
        assertEquals(32, EceraConfigDefaults.ADV_SOLAR_GEN_DAY);
        assertEquals(4, EceraConfigDefaults.ADV_SOLAR_GEN_NIGHT);
        assertEquals(128_000, EceraConfigDefaults.ADV_SOLAR_STORAGE);
        assertEquals(1, EceraConfigDefaults.ADV_SOLAR_TIER);

        assertEquals(256, EceraConfigDefaults.HYBRID_SOLAR_GEN_DAY);
        assertEquals(32, EceraConfigDefaults.HYBRID_SOLAR_GEN_NIGHT);
        assertEquals(400_000, EceraConfigDefaults.HYBRID_SOLAR_STORAGE);
        assertEquals(2, EceraConfigDefaults.HYBRID_SOLAR_TIER);

        assertEquals(2_048, EceraConfigDefaults.ULTIMATE_SOLAR_GEN_DAY);
        assertEquals(256, EceraConfigDefaults.ULTIMATE_SOLAR_GEN_NIGHT);
        assertEquals(4_000_000, EceraConfigDefaults.ULTIMATE_SOLAR_STORAGE);
        assertEquals(3, EceraConfigDefaults.ULTIMATE_SOLAR_TIER);

        assertEquals(16_384, EceraConfigDefaults.QUANTUM_SOLAR_GEN_DAY);
        assertEquals(8_192, EceraConfigDefaults.QUANTUM_SOLAR_GEN_NIGHT);
        assertEquals(40_000_000, EceraConfigDefaults.QUANTUM_SOLAR_STORAGE);
        assertEquals(5, EceraConfigDefaults.QUANTUM_SOLAR_TIER);

        // ASP recipe & behavior fixes
        assertFalse(EceraConfigDefaults.SOLAR_HELMET_CHARGE_ARMOR_ONLY);
        assertTrue(EceraConfigDefaults.HARD_RECIPES);
        assertFalse(EceraConfigDefaults.EASY_SOLAR_RECIPE);
        assertTrue(EceraConfigDefaults.DISABLE_DOUBLE_SLAB_RECIPE);
        assertTrue(EceraConfigDefaults.DRAW_MOLECULAR_TRANSFORMER_CORE);

        // Kinetic, giant, gas defaults
        assertEquals(20, EceraConfigDefaults.ROTOR_WEAR_INTERVAL_TICKS);
        assertEquals(4.0, EceraConfigDefaults.ROTOR_OVERWIND_WEAR_MULTIPLIER);
        assertEquals(9, EceraConfigDefaults.GIANT_LANE_COUNT);
        assertEquals(3, EceraConfigDefaults.GIANT_MAX_BATCH_PER_LANE);
        assertEquals(3, EceraConfigDefaults.GIANT_BASE_TIER);
        assertEquals(64_000, EceraConfigDefaults.GIANT_ORE_WASHER_TANK_CAPACITY_MB);
        assertEquals(4, EceraConfigDefaults.GIANT_FLUID_RECYCLER_FE_PER_UNIT);
        assertEquals(1_000, EceraConfigDefaults.GIANT_FLUID_RECYCLER_MB_PER_UNIT_PER_TICK);
        assertEquals(1_080_000, EceraConfigDefaults.GIANT_FLUID_RECYCLER_TANK_CAPACITY_MB);
        assertEquals(100_000, EceraConfigDefaults.GIANT_FLUID_RECYCLER_SCRAP_MB);
        assertEquals(8, EceraConfigDefaults.WATER_GAS_SOLAR_FE_PER_TICK);
        assertEquals(6.0, EceraConfigDefaults.WATER_GAS_SOLAR_UPGRADE_BONUS_FE_PER_TICK, 1e-12);
        assertEquals(2, EceraConfigDefaults.WATER_GAS_SOLAR_UPGRADE_MAX_EFFECTIVE);
        assertEquals(50, EceraConfigDefaults.GAS_FURNACE_MB_PER_ITEM);
        assertEquals(64_000, EceraConfigDefaults.GAS_GENERATOR_FE_CAPACITY);
        assertEquals(30, EceraConfigDefaults.ORGANIC_FERMENTER_BIOGAS_PER_NUTRITION_MB);
    }
}
