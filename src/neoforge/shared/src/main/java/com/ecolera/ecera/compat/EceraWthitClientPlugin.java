package com.ecolera.ecera.compat;

import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;

/**
 * Shared NeoForge WTHIT client plugin rendering telemetry for all Ecolera and addon {@link
 * com.ecolera.ecera.api.EceraTelemetryProvider} block entities across 1.21.1, 26.1.2, and 26.2.
 */
public final class EceraWthitClientPlugin implements IWailaClientPlugin {

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(BlockProvider.INSTANCE, Block.class);
    }

    private enum BlockProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getData().raw();
            if (data == null || data.isEmpty()) {
                return;
            }
            CompatTelemetry.appendClientLines(
                    accessor.getBlockEntity(),
                    accessor.getSide(),
                    CompatTagView.of(data),
                    tooltip::addLine);
        }
    }
}
