package com.ecolera.ecera.compat;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.bridge.EceraBridgePlatform;
import java.util.function.Function;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.InterModComms;

/**
 * Optional The One Probe (TOP) integration for Ecolera on Forge 1.19.2. Delegates polymorphically
 * to {@link EceraTelemetryProvider}.
 */
public final class EceraTopCompat {

    private EceraTopCompat() {}

    /** Enqueues the TOP IMC registration callback. */
    public static void enqueueImc() {
        InterModComms.sendTo("theoneprobe", "getTheOneProbe", Registrar::new);
    }

    public static final class Registrar implements Function<ITheOneProbe, Void> {
        @Override
        public Void apply(ITheOneProbe probe) {
            probe.registerProvider(new Provider());
            return null;
        }
    }

    private static final class Provider implements IProbeInfoProvider {
        private static final ResourceLocation ID = EceraBridgePlatform.rl("top_machine_info");

        @Override
        public ResourceLocation getID() {
            return ID;
        }

        @Override
        public void addProbeInfo(
                ProbeMode mode,
                IProbeInfo info,
                Player player,
                Level level,
                BlockState state,
                IProbeHitData hitData) {
            BlockEntity be = level.getBlockEntity(hitData.getPos());
            if (be instanceof EceraTelemetryProvider provider) {
                provider.appendEceraServerTelemetry(hitData.getSideHit(), info::mcText);
            }
        }
    }
}
