package com.ecolera.ecera.api;

import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.PortAccessMode;
import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.kinetic.KineticTierSpec;
import com.ecolera.ecera.common.solar.SkyCondition;
import com.ecolera.ecera.giant.GiantGasPlatform;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Shared zero-compat HUD telemetry formatting helpers for Ecolera and addon block entities. */
public final class EceraTelemetryFormat {

    private EceraTelemetryFormat() {}

    public static Component skyComponent(SkyCondition sky) {
        return switch (sky) {
            case DAY -> Component.translatable("gui.ecera.solar.day").withStyle(ChatFormatting.YELLOW);
            case NIGHT ->
                    Component.translatable("gui.ecera.solar.night").withStyle(ChatFormatting.BLUE);
            case RAIN ->
                    Component.translatable("gui.ecera.solar.rain").withStyle(ChatFormatting.AQUA);
            case NONE ->
                    Component.translatable("gui.ecera.solar.blocked").withStyle(ChatFormatting.RED);
        };
    }

    public static SkyCondition skyByOrdinal(int ordinal) {
        var values = SkyCondition.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : SkyCondition.NONE;
    }

    public static MutableComponent kineticTierComponent(KineticTierSpec tier) {
        if (tier == null) {
            return Component.translatable("gui.ecera.kinetic.tier.durable");
        }
        KineticMachineTier legacy = tier.legacyTier();
        if (legacy == KineticMachineTier.STANDARD) {
            return Component.literal("STANDARD");
        }
        String key = tier.tooltipKey();
        if (key != null && !key.isEmpty()) {
            return Component.translatable(key);
        }
        return Component.literal(tier.id());
    }

    public static MutableComponent kineticTierComponentByKey(String key) {
        if (key == null || key.isEmpty()) {
            return Component.translatable("gui.ecera.kinetic.tier.durable");
        }
        if ("STANDARD".equals(key) || "standard".equals(key)) {
            return Component.literal("STANDARD");
        }
        return Component.translatable(key);
    }

    public static Component portName(GiantCornerPort port) {
        return Component.translatable("gui.ecera.port." + port.name().toLowerCase(Locale.ROOT));
    }

    public static Component portModeName(PortAccessMode mode) {
        return Component.translatable("gui.ecera.port.mode." + mode.name().toLowerCase(Locale.ROOT));
    }

    public static ChatFormatting portModeColor(PortAccessMode mode) {
        return switch (mode) {
            case FULL -> ChatFormatting.GREEN;
            case INPUT -> ChatFormatting.AQUA;
            case OUTPUT -> ChatFormatting.GOLD;
            case BLOCKED -> ChatFormatting.RED;
        };
    }

    public static GiantCornerPort cornerPortByOrdinal(int ordinal) {
        var values = GiantCornerPort.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
    }

    public static int progressPercent(int progress, int opTicks) {
        if (progress <= 0 || opTicks <= 0) {
            return 0;
        }
        return Math.min(100, (progress * 100) / opTicks);
    }

    public static Component fluidLabel(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return Component.translatable("gui.ecera.gas.empty");
        }
        if (EceraIds.MINECRAFT_WATER_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.water");
        }
        if (EceraIds.WATER_GAS_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.water_gas");
        }
        if (EceraIds.NATURAL_GAS_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.natural_gas");
        }
        if (EceraIds.CULTURE_MEDIUM_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.culture_medium");
        }
        if (EceraIds.MHERA_BIOGAS_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.biogas");
        }
        if (EceraIds.MHERA_HYDROGEN_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.hydrogen");
        }
        return GiantGasPlatform.fluidDisplayName(fluidId);
    }

    public static Component gasFuelLabel(
            String fuelKey, String fluidId, String fuelDefId) {
        if (fluidId != null && !fluidId.isEmpty()) {
            GasFuelDefinition def =
                    fuelDefId != null && !fuelDefId.isEmpty()
                            ? GasFuelRegistry.DEFAULT.byId(fuelDefId).orElse(null)
                            : null;
            return GiantGasPlatform.fuelDisplayName(def, fluidId);
        }
        if (fuelKey != null && !fuelKey.isEmpty()) {
            return Component.translatable(fuelKey);
        }
        return Component.translatable("gui.ecera.gas.empty");
    }

    public static String legacyFuelKey(GasFuelSpec fuel) {
        if (fuel == null) {
            return "gui.ecera.gas.empty";
        }
        return switch (fuel) {
            case WATER_GAS -> "gui.ecera.gas.water_gas";
            case NATURAL_GAS -> "gui.ecera.gas.natural_gas";
            case BIOGAS -> "gui.ecera.gas.biogas";
            case HYDROGEN -> "gui.ecera.gas.hydrogen";
        };
    }
}
