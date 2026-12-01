package com.ecolera.ecera.compat;

import com.ecolera.ecera.gas.GasMachineBlock;
import com.ecolera.ecera.giant.GiantUnitBlock;
import com.ecolera.ecera.kinetic.AdvancedKineticBlock;
import com.ecolera.ecera.solar.MolecularTransformerBlock;
import com.ecolera.ecera.solar.QuantumGeneratorBlock;
import com.ecolera.ecera.solar.SolarPanelBlock;
import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;
import net.minecraft.nbt.CompoundTag;

/**
 * Shared NeoForge WTHIT client plugin rendering Ecolera machine telemetry across 1.21.1, 26.1.2,
 * and 26.2.
 *
 * <p>Registered via {@code wthit_plugins.json} and loaded exclusively when WTHIT is installed.
 */
public final class EceraWthitClientPlugin implements IWailaClientPlugin {

    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(BlockProvider.INSTANCE, SolarPanelBlock.class);
        registrar.body(BlockProvider.INSTANCE, QuantumGeneratorBlock.class);
        registrar.body(BlockProvider.INSTANCE, MolecularTransformerBlock.class);
        registrar.body(BlockProvider.INSTANCE, AdvancedKineticBlock.class);
        registrar.body(BlockProvider.INSTANCE, GiantUnitBlock.class);
        registrar.body(BlockProvider.INSTANCE, GasMachineBlock.class);
    }

    private enum BlockProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getData().raw();
            if (data == null || data.isEmpty()) {
                return;
            }
            CompatTelemetry.appendClientLines(CompatTagView.of(data), tooltip::addLine);
        }
    }
}
