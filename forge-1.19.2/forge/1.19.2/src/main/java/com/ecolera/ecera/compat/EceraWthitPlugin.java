package com.ecolera.ecera.compat;

import com.ecolera.ecera.api.EceraTelemetryProvider;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IServerAccessor;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;
import mcp.mobius.waila.api.IWailaCommonPlugin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Optional WTHIT ({@code wthit}) integration for Ecolera on Forge 1.19.2. Delegates polymorphically
 * to {@link EceraTelemetryProvider}.
 */
public final class EceraWthitPlugin implements IWailaCommonPlugin, IWailaClientPlugin {

    @Override
    public void register(ICommonRegistrar registrar) {
        registrar.blockData(ServerDataProvider.INSTANCE, BlockEntity.class);
    }

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(ClientComponentProvider.INSTANCE, Block.class);
    }

    private enum ServerDataProvider implements IDataProvider<BlockEntity> {
        INSTANCE;

        @Override
        public void appendData(
                IDataWriter data, IServerAccessor<BlockEntity> accessor, IPluginConfig config) {
            if (accessor.getTarget() instanceof EceraTelemetryProvider provider) {
                CompoundTag tag = data.raw();
                tag.putBoolean(EceraTelemetryProvider.MARKER_KEY, true);
                provider.writeEceraTelemetry(tag, null);
            }
        }
    }

    private enum ClientComponentProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            CompoundTag tag = accessor.getData().raw();
            if (tag == null || !tag.getBoolean(EceraTelemetryProvider.MARKER_KEY)) {
                return;
            }
            if (accessor.getBlockEntity() instanceof EceraTelemetryProvider provider) {
                provider.appendEceraClientTelemetry(tag, accessor.getSide(), tooltip::addLine);
            }
        }
    }
}
