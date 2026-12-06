package com.ecolera.ecera.compat;

import com.ecolera.ecera.api.EceraTelemetryFormat;
import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.api.EceraTelemetryReader;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.PortAccessMode;
import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.solar.SkyCondition;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Shared polymorphic telemetry dispatcher for Jade, WTHIT, and The One Probe.
 *
 * <p>Delegates directly to {@link EceraTelemetryProvider} so every built-in and addon machine block
 * entity automatically exposes HUD telemetry without centralized {@code KIND_*} switches.
 */
public final class CompatTelemetry {

    private CompatTelemetry() {}

    /** Version-neutral read-only view over a Minecraft {@link CompoundTag}. */
    public interface TagView extends EceraTelemetryReader {}

    /**
     * Serializes authoritative server-side telemetry for any {@link EceraTelemetryProvider} block
     * entity into a Jade/WTHIT sync {@link CompoundTag}.
     */
    public static void writeServerData(
            CompoundTag tag, @Nullable BlockEntity be, @Nullable Direction hitSide) {
        if (be instanceof EceraTelemetryProvider provider) {
            tag.putBoolean(EceraTelemetryProvider.MARKER_KEY, true);
            provider.writeEceraTelemetry(tag, hitSide);
        }
    }

    /**
     * Formats client-side Jade/WTHIT tooltip lines by delegating to the target {@link
     * EceraTelemetryProvider} block entity.
     */
    public static void appendClientLines(
            @Nullable BlockEntity be,
            @Nullable Direction hitSide,
            EceraTelemetryReader tag,
            Consumer<Component> out) {
        if (!(be instanceof EceraTelemetryProvider provider)) {
            return;
        }
        if (!tag.getBoolean(EceraTelemetryProvider.MARKER_KEY, false)) {
            return;
        }
        provider.appendEceraClientTelemetry(tag, hitSide, out);
    }

    /**
     * Emits authoritative server-side telemetry lines directly from any {@link
     * EceraTelemetryProvider} block entity for The One Probe.
     */
    public static void appendServerLines(
            @Nullable BlockEntity be, @Nullable Direction hitSide, Consumer<Component> out) {
        if (!(be instanceof EceraTelemetryProvider provider)) {
            return;
        }
        if (provider.hasDirectServerTelemetry()) {
            provider.appendEceraServerTelemetry(hitSide, out);
            return;
        }
        CompoundTag tmp = new CompoundTag();
        provider.writeEceraTelemetry(tmp, hitSide);
        provider.appendEceraClientTelemetry(CompatTagView.of(tmp), hitSide, out);
    }

    // ---- Legacy Label Helper Bridges ----

    public static Component skyComponent(SkyCondition sky) {
        return EceraTelemetryFormat.skyComponent(sky);
    }

    public static MutableComponent kineticTierComponent(KineticMachineTier tier) {
        return EceraTelemetryFormat.kineticTierComponent(tier);
    }

    public static Component portName(GiantCornerPort port) {
        return EceraTelemetryFormat.portName(port);
    }

    public static Component portModeName(PortAccessMode mode) {
        return EceraTelemetryFormat.portModeName(mode);
    }

    public static String fuelLangKey(GasFuelSpec fuel) {
        return EceraTelemetryFormat.legacyFuelKey(fuel);
    }
}
