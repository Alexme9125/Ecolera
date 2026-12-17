package com.ecolera.ecera.common.config;

import static org.junit.jupiter.api.Assertions.*;

import com.ecolera.ecera.common.fusion.Conduit;
import com.ecolera.ecera.common.fusion.FusionKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImaginaryGameplayTest {
    @Test
    void exactScopeIncludesBothMaglevModelsAndExemptsCreativeAndStorage() {
        var expected =
                new HashSet<>(
                        Set.of(
                                "quantum_core",
                                "quantum_solar_panel",
                                "quantum_kinetic_generator",
                                "maglev_water_kinetic_generator",
                                "maglev_wind_kinetic_generator",
                                "quantum_water_kinetic_generator",
                                "quantum_wind_kinetic_generator"));
        for (var part : FusionKind.values()) expected.add(part.path);
        for (var line : Conduit.values()) expected.add(line.path);
        assertEquals(17, ImaginaryGameplay.IDS.size());
        for (var path : expected) assertTrue(ImaginaryGameplay.IDS.contains("ecera:" + path), path);
        for (var id :
                Set.of(
                        "ecera:quantum_generator",
                        "ecera:energy_hub_component",
                        "ecera:quad_kinetic_generator",
                        "ecera:precision_wind_kinetic_generator",
                        "ecera:ultimate_hybrid_solar_panel",
                        "mhera:quantum_core")) {
            assertFalse(ImaginaryGameplay.IDS.contains(id), id);
        }
    }

    @Test
    void firstStartSeedsOnlyThisSaveAndSubsequentOfflineChangesWin(@TempDir Path root)
            throws IOException {
        Path a = root.resolve("a"), b = root.resolve("b");
        assertTrue(ImaginaryGameplay.load(a, true));
        assertFalse(ImaginaryGameplay.load(b, false));
        assertTrue(ImaginaryGameplay.load(a, false));
        assertFalse(ImaginaryGameplay.load(b, true));
        String edited = "# keep this\ndisableImaginaryGameplay = false\n";
        Files.writeString(a.resolve(ImaginaryGameplay.FILE), edited);
        assertFalse(ImaginaryGameplay.load(a, true));
        assertEquals(edited, Files.readString(a.resolve(ImaginaryGameplay.FILE)));
        Files.writeString(b.resolve(ImaginaryGameplay.FILE), "disableImaginaryGameplay=true\n");
        assertTrue(ImaginaryGameplay.load(b, false));
    }

    @Test
    void invalidValueDoesNotSilentlyEnableContent(@TempDir Path world) throws IOException {
        ImaginaryGameplay.load(world, true);
        Path file = world.resolve(ImaginaryGameplay.FILE);
        Files.writeString(file, "disableImaginaryGameplay=tru\n");
        assertThrows(IOException.class, () -> ImaginaryGameplay.load(world, true));
        assertEquals("disableImaginaryGameplay=tru\n", Files.readString(file));
    }
}
