package com.ecolera.ecera.compat;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import com.ecolera.ecera.bridge.EceraBridgePlatform;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Optional Jade WAILA plugin for Ecolera on Forge 1.19.2 (discovered automatically by Jade when
 * present). Delegates polymorphically to {@link EceraTelemetryProvider}.
 */
@WailaPlugin
public final class EceraJadePlugin implements IWailaPlugin {

    public static final ResourceLocation UID = EceraBridgePlatform.rl("machine_info");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new ServerProvider(), BlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new ClientProvider(), Block.class);
    }

    private static final class ServerProvider implements IServerDataProvider<BlockEntity> {
        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(
                CompoundTag tag,
                ServerPlayer player,
                Level level,
                BlockEntity be,
                boolean showDetails) {
            if (be instanceof EceraTelemetryProvider provider) {
                tag.putBoolean(EceraTelemetryProvider.MARKER_KEY, true);
                provider.writeEceraTelemetry(tag, null);
            }
        }
    }

    private static final class ClientProvider implements IBlockComponentProvider {
        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag tag = accessor.getServerData();
            if (tag == null || !tag.getBoolean(EceraTelemetryProvider.MARKER_KEY)) {
                return;
            }
            if (accessor.getBlockEntity() instanceof EceraTelemetryProvider provider) {
                provider.appendEceraClientTelemetry(tag, accessor.getSide(), tooltip::add);
            }
        }
    }
}
