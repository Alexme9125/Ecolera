package com.ecolera.ecera.rules;

import com.ecolera.ecera.solar.SolarPlatform;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A single server-to-client bit sent before the client's recipe and ingredient indexes load. */
record RulePayload(boolean disabled) implements CustomPacketPayload {
    static final Type<RulePayload> TYPE = SolarPlatform.payloadType("world_rule");
    private static final StreamCodec<RegistryFriendlyByteBuf, RulePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, RulePayload::disabled, RulePayload::new);

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("4")
                .playToClient(
                        TYPE, CODEC, (packet, context) -> WorldRules.syncClient(packet.disabled()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
