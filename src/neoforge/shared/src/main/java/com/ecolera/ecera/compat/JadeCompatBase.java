package com.ecolera.ecera.compat;

import com.ecolera.ecera.gas.CultureIncubatorBlockEntity;
import com.ecolera.ecera.gas.GasFurnaceBlockEntity;
import com.ecolera.ecera.gas.GasGeneratorBlockEntity;
import com.ecolera.ecera.gas.GasMachineBlock;
import com.ecolera.ecera.gas.OrganicFermenterBlockEntity;
import com.ecolera.ecera.gas.WaterGasMachineBlockEntity;
import com.ecolera.ecera.giant.GiantUnitBlock;
import com.ecolera.ecera.giant.GiantUnitBlockEntity;
import com.ecolera.ecera.kinetic.AdvancedKineticBlock;
import com.ecolera.ecera.kinetic.AdvancedKineticBlockEntity;
import com.ecolera.ecera.solar.MolecularTransformerBlock;
import com.ecolera.ecera.solar.MolecularTransformerBlockEntity;
import com.ecolera.ecera.solar.QuantumGeneratorBlock;
import com.ecolera.ecera.solar.QuantumGeneratorBlockEntity;
import com.ecolera.ecera.solar.SolarPanelBlock;
import com.ecolera.ecera.solar.SolarPanelBlockEntity;
import net.minecraft.nbt.CompoundTag;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;

/**
 * Shared Jade registration helper used by the versioned {@code @WailaPlugin} classes in {@code
 * 1.21.1/} and {@code 26.x/}.
 */
final class JadeCompatBase {

    private JadeCompatBase() {}

    static void registerServerProviders(
            IWailaCommonRegistration registration, IServerDataProvider<BlockAccessor> provider) {
        registration.registerBlockDataProvider(provider, SolarPanelBlockEntity.class);
        registration.registerBlockDataProvider(provider, QuantumGeneratorBlockEntity.class);
        registration.registerBlockDataProvider(provider, MolecularTransformerBlockEntity.class);
        registration.registerBlockDataProvider(provider, AdvancedKineticBlockEntity.class);
        registration.registerBlockDataProvider(provider, GiantUnitBlockEntity.class);
        registration.registerBlockDataProvider(provider, WaterGasMachineBlockEntity.class);
        registration.registerBlockDataProvider(provider, GasFurnaceBlockEntity.class);
        registration.registerBlockDataProvider(provider, GasGeneratorBlockEntity.class);
        registration.registerBlockDataProvider(provider, CultureIncubatorBlockEntity.class);
        registration.registerBlockDataProvider(provider, OrganicFermenterBlockEntity.class);
    }

    static void registerClientComponents(
            IWailaClientRegistration registration, IBlockComponentProvider provider) {
        registration.registerBlockComponent(provider, SolarPanelBlock.class);
        registration.registerBlockComponent(provider, QuantumGeneratorBlock.class);
        registration.registerBlockComponent(provider, MolecularTransformerBlock.class);
        registration.registerBlockComponent(provider, AdvancedKineticBlock.class);
        registration.registerBlockComponent(provider, GiantUnitBlock.class);
        registration.registerBlockComponent(provider, GasMachineBlock.class);
    }

    static void writeBlockServerData(CompoundTag tag, BlockAccessor accessor) {
        var be = accessor.getBlockEntity();
        if (be != null) {
            CompatTelemetry.writeServerData(tag, be, accessor.getSide());
        }
    }
}
