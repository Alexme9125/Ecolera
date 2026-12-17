package com.ecolera.ecera.network;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.solar.QuantumGeneratorEngine;
import com.ecolera.ecera.giant.GiantMachineBlockEntity;
import com.ecolera.ecera.giant.GiantMachineMenu;
import com.ecolera.ecera.rules.WorldRules;
import com.ecolera.ecera.solar.QuantumGeneratorBlockEntity;
import com.ecolera.ecera.solar.QuantumGeneratorMenu;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Forge 1.19.2 {@link SimpleChannel} networking for Ecolera interactive machine GUIs. */
public final class EceraNetwork {

    private static final String PROTOCOL = "5";

    public static final SimpleChannel CHANNEL =
            NetworkRegistry.newSimpleChannel(
                    EceraBridgePlatform.rl("main"),
                    () -> PROTOCOL,
                    PROTOCOL::equals,
                    PROTOCOL::equals);

    private static int nextId = 0;

    private EceraNetwork() {}

    /** Registers all Ecolera C2S/S2C network packets. */
    public static void register() {
        CHANNEL.messageBuilder(
                        QuantumGeneratorButtonPacket.class,
                        nextId++,
                        NetworkDirection.PLAY_TO_SERVER)
                .encoder(QuantumGeneratorButtonPacket::encode)
                .decoder(QuantumGeneratorButtonPacket::decode)
                .consumerMainThread(QuantumGeneratorButtonPacket::handle)
                .add();

        CHANNEL.messageBuilder(
                        GiantPortTogglePacket.class, nextId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GiantPortTogglePacket::encode)
                .decoder(GiantPortTogglePacket::decode)
                .consumerMainThread(GiantPortTogglePacket::handle)
                .add();

        CHANNEL.messageBuilder(
                        GiantAutoSpreadTogglePacket.class,
                        nextId++,
                        NetworkDirection.PLAY_TO_SERVER)
                .encoder(GiantAutoSpreadTogglePacket::encode)
                .decoder(GiantAutoSpreadTogglePacket::decode)
                .consumerMainThread(GiantAutoSpreadTogglePacket::handle)
                .add();
        CHANNEL.messageBuilder(RulePacket.class, nextId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((packet, buf) -> buf.writeBoolean(packet.disabled()))
                .decoder(buf -> new RulePacket(buf.readBoolean()))
                .consumerMainThread((packet, context) -> {
                    WorldRules.syncClient(packet.disabled());
                    context.get().setPacketHandled(true);
                }).add();
    }

    private record RulePacket(boolean disabled) {}

    /** Sends the startup choice before the client's ingredient indexes are populated. */
    public static void syncRule(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RulePacket(WorldRules.disabled()));
    }

    /** Sends a validated Quantum Generator GUI button click to the server. */
    public static void sendQuantumButton(BlockPos pos, int buttonId) {
        CHANNEL.sendToServer(new QuantumGeneratorButtonPacket(pos, buttonId));
    }

    /** Sends a Giant Machine lower-corner port mode cycle request to the server. */
    public static void sendGiantPortToggle(BlockPos pos, GiantCornerPort port) {
        CHANNEL.sendToServer(new GiantPortTogglePacket(pos, port.ordinal()));
    }

    /** Sends a Giant Machine 9-slot input auto-spread toggle request to the server. */
    public static void sendGiantAutoSpreadToggle(BlockPos pos) {
        CHANNEL.sendToServer(new GiantAutoSpreadTogglePacket(pos));
    }

    /** C2S packet for Quantum Generator production/tier buttons (validated by common engine). */
    public record QuantumGeneratorButtonPacket(BlockPos pos, int buttonId) {

        public static void encode(QuantumGeneratorButtonPacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeVarInt(msg.buttonId);
        }

        public static QuantumGeneratorButtonPacket decode(FriendlyByteBuf buf) {
            return new QuantumGeneratorButtonPacket(buf.readBlockPos(), buf.readVarInt());
        }

        public static void handle(
                QuantumGeneratorButtonPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ServerPlayer player = ctx.getSender();
            if (player == null
                    || player.isSpectator()
                    || !player.mayBuild()
                    || !QuantumGeneratorEngine.isValidButtonEvent(msg.buttonId)) {
                ctx.setPacketHandled(true);
                return;
            }
            if (player.containerMenu instanceof QuantumGeneratorMenu menu
                    && menu.pos().equals(msg.pos)
                    && player.distanceToSqr(
                                    msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5)
                            <= 64.0
                    && ForgeCompat.level(player).hasChunkAt(msg.pos)
                    && ForgeCompat.level(player).mayInteract(player, msg.pos)
                    && ForgeCompat.level(player).getBlockEntity(msg.pos)
                            instanceof QuantumGeneratorBlockEntity qg) {
                qg.handleButtonEvent(msg.buttonId);
            }
            ctx.setPacketHandled(true);
        }
    }

    /** C2S packet cycling one of the 8 lower-corner access ports on a formed Giant Machine. */
    public record GiantPortTogglePacket(BlockPos pos, int portOrdinal) {

        public static void encode(GiantPortTogglePacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
            buf.writeVarInt(msg.portOrdinal);
        }

        public static GiantPortTogglePacket decode(FriendlyByteBuf buf) {
            return new GiantPortTogglePacket(buf.readBlockPos(), buf.readVarInt());
        }

        public static void handle(
                GiantPortTogglePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ServerPlayer player = ctx.getSender();
            GiantCornerPort[] ports = GiantCornerPort.values();
            if (player == null
                    || player.isSpectator()
                    || !player.mayBuild()
                    || msg.portOrdinal < 0
                    || msg.portOrdinal >= ports.length) {
                ctx.setPacketHandled(true);
                return;
            }
            if (player.containerMenu instanceof GiantMachineMenu menu
                    && menu.pos().equals(msg.pos)
                    && player.distanceToSqr(
                                    msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5)
                            <= 144.0
                    && ForgeCompat.level(player).hasChunkAt(msg.pos)
                    && ForgeCompat.level(player).mayInteract(player, msg.pos)
                    && ForgeCompat.level(player).getBlockEntity(msg.pos)
                            instanceof GiantMachineBlockEntity unit) {
                GiantMachineBlockEntity core = unit.resolveCore();
                if (core != null) {
                    core.cycleCornerPort(ports[msg.portOrdinal]);
                }
            }
            ctx.setPacketHandled(true);
        }
    }

    /** C2S packet toggling automatic 9-slot input spreading on a formed Giant Machine. */
    public record GiantAutoSpreadTogglePacket(BlockPos pos) {

        public static void encode(GiantAutoSpreadTogglePacket msg, FriendlyByteBuf buf) {
            buf.writeBlockPos(msg.pos);
        }

        public static GiantAutoSpreadTogglePacket decode(FriendlyByteBuf buf) {
            return new GiantAutoSpreadTogglePacket(buf.readBlockPos());
        }

        public static void handle(
                GiantAutoSpreadTogglePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ServerPlayer player = ctx.getSender();
            if (player == null || player.isSpectator() || !player.mayBuild()) {
                ctx.setPacketHandled(true);
                return;
            }
            if (player.containerMenu instanceof GiantMachineMenu menu
                    && menu.pos().equals(msg.pos)
                    && player.distanceToSqr(
                                    msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5)
                            <= 144.0
                    && ForgeCompat.level(player).hasChunkAt(msg.pos)
                    && ForgeCompat.level(player).mayInteract(player, msg.pos)
                    && ForgeCompat.level(player).getBlockEntity(msg.pos)
                            instanceof GiantMachineBlockEntity unit) {
                GiantMachineBlockEntity core = unit.resolveCore();
                if (core != null) {
                    core.toggleAutoSpread();
                }
            }
            ctx.setPacketHandled(true);
        }
    }
}
