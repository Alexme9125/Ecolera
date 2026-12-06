package com.ecolera.ecera.api;

import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Public telemetry SPI implemented by Ecolera and addon {@link
 * net.minecraft.world.level.block.entity.BlockEntity} classes on Forge 1.19.2 to expose machine HUD
 * lines automatically in Jade, WTHIT, and The One Probe without depending on any HUD mod API.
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
     * @param tag target sync tag
     * @param hitSide targeted world face if known, or {@code null}
     */
    void writeEceraTelemetry(CompoundTag tag, @Nullable Direction hitSide);

    /**
     * Formats client-side Jade/WTHIT tooltip lines decoded from the server-synced {@code tag}.
     *
     * @param tag server-synced tag
     * @param hitSide targeted world face if known, or {@code null}
     * @param out sink receiving formatted tooltip lines
     */
    void appendEceraClientTelemetry(
            CompoundTag tag, @Nullable Direction hitSide, Consumer<Component> out);

    /**
     * Directly emits authoritative server-side tooltip lines for The One Probe.
     *
     * <p>The default implementation writes into a temporary tag and delegates to {@link
     * #appendEceraClientTelemetry}, allowing addon block entities to implement only two methods and
     * automatically work across Jade, WTHIT, and TOP.
     */
    default void appendEceraServerTelemetry(@Nullable Direction hitSide, Consumer<Component> out) {
        CompoundTag tmp = new CompoundTag();
        writeEceraTelemetry(tmp, hitSide);
        appendEceraClientTelemetry(tmp, hitSide, out);
    }
}
