package com.ecolera.ecera.compat;

import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IServerAccessor;
import mcp.mobius.waila.api.IWailaCommonPlugin;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Shared NeoForge WTHIT common plugin syncing authoritative server-side telemetry for all Ecolera
 * and addon {@link com.ecolera.ecera.api.EceraTelemetryProvider} block entities across 1.21.1,
 * 26.1.2, and 26.2.
 */
public final class EceraWthitCommonPlugin implements IWailaCommonPlugin {

    @Override
    public void register(ICommonRegistrar registrar) {
        registrar.blockData(BlockData.INSTANCE, BlockEntity.class);
    }

    private enum BlockData implements IDataProvider<BlockEntity> {
        INSTANCE;

        @Override
        public void appendData(
                IDataWriter data, IServerAccessor<BlockEntity> accessor, IPluginConfig config) {
            BlockEntity be = accessor.getTarget();
            if (be == null) {
                return;
            }
            Direction hitSide =
                    accessor.getHitResult() instanceof BlockHitResult bhr
                            ? bhr.getDirection()
                            : null;
            CompatTelemetry.writeServerData(data.raw(), be, hitSide);
        }
    }
}
