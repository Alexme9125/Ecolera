package com.ecolera.ecera.common.config;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/** World creation choice, offline override and exact IDs shared with the data generator. */
public final class ImaginaryGameplay {
    public static final String KEY = "disableImaginaryGameplay";
    public static final String FILE = "serverconfig/ecera-world.properties";
    public static final Set<String> IDS = loadIds();

    private ImaginaryGameplay() {}

    private static Set<String> loadIds() {
        try (var stream =
                        Objects.requireNonNull(
                                ImaginaryGameplay.class.getResourceAsStream(
                                        "/ecera/imaginary_gameplay.txt"));
                var lines =
                        new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return lines.lines()
                    .map(String::strip)
                    .filter(s -> !s.isEmpty())
                    .map(EceraIds::ecera)
                    .collect(Collectors.toUnmodifiableSet());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    /**
     * Called once during server startup. The creation value seeds a missing file. An existing file
     * is never rewritten, including when edited while the server is running.
     */
    public static boolean load(Path world, boolean creationValue) throws IOException {
        Path file = world.resolve(FILE);
        if (Files.notExists(file)) {
            Files.createDirectories(file.getParent());
            Files.writeString(
                    file,
                    "# Ecolera | 禁用假想玩法\n"
                            + "# Edit while this world is closed. Changes apply on next startup.\n"
                            + "# 请关闭世界或停服后修改。true 禁用，false 开启。\n"
                            + KEY
                            + "="
                            + creationValue
                            + "\n",
                    StandardOpenOption.CREATE_NEW);
            return creationValue;
        }
        var settings = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            settings.load(reader);
        } catch (IllegalArgumentException malformed) {
            throw new IOException("Invalid properties file " + file, malformed);
        }
        String value = settings.getProperty(KEY, "").strip();
        if (value.equalsIgnoreCase("true")) return true;
        if (value.equalsIgnoreCase("false")) return false;
        throw new IOException("Expected " + KEY + "=true or false in " + file);
    }
}
