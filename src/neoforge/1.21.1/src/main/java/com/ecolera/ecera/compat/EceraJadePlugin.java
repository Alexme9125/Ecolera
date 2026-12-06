package com.ecolera.ecera.compat;

import com.ecolera.ecera.Ecolera;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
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
 * NeoForge 1.21.1 Jade ({@code @WailaPlugin}) integration for all Ecolera and addon {@link
 * com.ecolera.ecera.api.EceraTelemetryProvider} machines.
 */
@WailaPlugin
public final class EceraJadePlugin implements IWailaPlugin {

    /** Canonical Jade provider UID matching {@code config.jade.plugin_ecera.machine_info}. */
    public static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(Ecolera.MOD_ID, "machine_info");

    @Override
    public void register(IWailaCommonRegistration registration) {
        JadeCompatBase.registerServerProviders(registration, ServerProvider.INSTANCE);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        JadeCompatBase.registerClientComponents(registration, ClientProvider.INSTANCE);
    }

    private enum ServerProvider implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            JadeCompatBase.writeBlockServerData(tag, accessor);
        }
    }

    private enum ClientProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data == null || data.isEmpty()) {
                return;
            }
            CompatTelemetry.appendClientLines(
                    accessor.getBlockEntity(),
                    accessor.getSide(),
                    CompatTagView.of(data),
                    tooltip::add);
        }
    }
}
