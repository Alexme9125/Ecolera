package com.ecolera.ecera.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;

/**
 * Shared Jade registration helper used by the versioned {@code @WailaPlugin} classes in {@code
 * 1.21.1/} and {@code 26.x/}.
 *
 * <p>Registers polymorphically against {@link BlockEntity} and {@link Block}, dispatching exclusively
 * to block entities implementing {@link com.ecolera.ecera.api.EceraTelemetryProvider}.
 */
final class JadeCompatBase {

    private JadeCompatBase() {}

    static void registerServerProviders(
            IWailaCommonRegistration registration, IServerDataProvider<BlockAccessor> provider) {
        registration.registerBlockDataProvider(provider, BlockEntity.class);
    }

    static void registerClientComponents(
            IWailaClientRegistration registration, IBlockComponentProvider provider) {
        registration.registerBlockComponent(provider, Block.class);
    }

    static void writeBlockServerData(CompoundTag tag, BlockAccessor accessor) {
        var be = accessor.getBlockEntity();
        if (be != null) {
            CompatTelemetry.writeServerData(tag, be, accessor.getSide());
        }
    }
}
