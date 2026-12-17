package com.ecolera.ecera.fusion;

import com.ecolera.ecera.common.fusion.Conduit;
import com.ecolera.ecera.rules.WorldRules;
import com.machinera.mhera.content.TransportSpec;
import com.machinera.mhera.logistics.TransportBlock;
import com.machinera.mhera.power.ConduitAccess;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Shares native Machinera cable and pipe implementations, including caps, tools and nozzles. */
public final class Conduits {
    @FunctionalInterface
    interface CableFactory {
        Block create(BlockBehaviour.Properties props, String path, int rating, int diameter);
    }

    static Block create(BlockBehaviour.Properties props, Conduit kind, CableFactory cable) {
        props.noOcclusion();
        Block line =
                !kind.fluid
                        ? cable.create(props, kind.id, kind.rate, kind.diameter)
                        : TransportBlock.fluidPipe(
                                props,
                                new TransportSpec(
                                        kind.path,
                                        TransportSpec.Kind.FLUID_PIPE,
                                        kind.capacity(),
                                        kind.rate,
                                        (kind.diameter - 4) / 2));
        ConduitAccess.register(line, () -> !WorldRules.disabled());
        return line;
    }

    /** Adds a short specification and the dedication on the superconducting cable. */
    public static void tooltip(String blockId, List<Component> lines) {
        if (!blockId.startsWith("ecera:")) return;
        for (var kind : Conduit.values()) {
            if (!kind.id.equals(blockId)) continue;
            if (kind == Conduit.SUPERCONDUCTING)
                lines.add(
                        Component.translatable("tooltip.ecera.superconducting_cable")
                                .withStyle(ChatFormatting.AQUA));
            lines.add(
                    Component.literal(
                                    String.format(Locale.ROOT, "%,d", kind.rate)
                                            + (kind.fluid ? " mB/t" : " FE/t"))
                            .withStyle(ChatFormatting.GRAY));
            return;
        }
    }

    private Conduits() {}
}
