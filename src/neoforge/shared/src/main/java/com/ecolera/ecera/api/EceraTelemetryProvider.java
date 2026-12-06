package com.ecolera.ecera.api;

import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Public telemetry SPI implemented by Ecolera and addon {@link
 * net.minecraft.world.level.block.entity.BlockEntity} classes to expose machine HUD lines
 * automatically in Jade, WTHIT, and The One Probe with zero dependency on any HUD mod API.
 */
public interface EceraTelemetryProvider {

    /**
     * Marker tag key written by Ecolera's HUD bridges whenever a provider populates server data so
     * client tooltip handlers can skip unrelated blocks in O(1).
     */
    String MARKER_KEY = "EceraTelemetry";

    /**
     * Serializes authoritative server-side telemetry into {@code tag} for Jade/WTHIT sync.
     *
     * @param tag target sync tag (write only primitives, strings, or nested tags)
     * @param hitSide targeted world face if known, or {@code null}
     */
    void writeEceraTelemetry(CompoundTag tag, @Nullable Direction hitSide);

    /**
     * Formats client-side Jade/WTHIT tooltip lines decoded from the server-synced {@code tag}.
     *
     * @param tag version-neutral read-only view over the synced tag
     * @param hitSide targeted world face if known, or {@code null}
     * @param out sink receiving formatted tooltip lines
     */
    void appendEceraClientTelemetry(
            EceraTelemetryReader tag, @Nullable Direction hitSide, Consumer<Component> out);

    /**
     * Returns {@code true} when {@link #appendEceraServerTelemetry} supplies dedicated server-side
     * formatting (for example distinct {@code top.ecera.*} keys). When {@code false}, Ecolera's The
     * One Probe bridge automatically falls back to {@link #writeEceraTelemetry} + {@link
     * #appendEceraClientTelemetry}.
     */
    default boolean hasDirectServerTelemetry() {
        return false;
    }

    /**
     * Directly emits authoritative server-side tooltip lines for The One Probe.
     *
     * @param hitSide targeted world face if known, or {@code null}
     * @param out sink receiving formatted tooltip lines
     */
    default void appendEceraServerTelemetry(
            @Nullable Direction hitSide, Consumer<Component> out) {}
}
