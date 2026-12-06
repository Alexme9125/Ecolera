package com.ecolera.ecera.api;

/**
 * Version-neutral read-only view over a synced {@link net.minecraft.nbt.CompoundTag} used by
 * {@link EceraTelemetryProvider#appendEceraClientTelemetry}.
 *
 * <p>Hides Minecraft 1.21.1 vs 26.x {@code CompoundTag} getter return-type differences behind a
 * single stable API so Ecolera and addon block entities compile cleanly across versions.
 */
public interface EceraTelemetryReader {

    boolean contains(String key);

    int getInt(String key, int fallback);

    long getLong(String key, long fallback);

    double getDouble(String key, double fallback);

    boolean getBoolean(String key, boolean fallback);

    String getString(String key, String fallback);
}
