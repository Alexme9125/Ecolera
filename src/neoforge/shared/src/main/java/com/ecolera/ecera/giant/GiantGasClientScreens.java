package com.ecolera.ecera.giant;

import com.ecolera.ecera.gas.CultureIncubatorScreen;
import com.ecolera.ecera.gas.GasFurnaceScreen;
import com.ecolera.ecera.gas.GasGeneratorScreen;
import com.ecolera.ecera.gas.OrganicFermenterScreen;
import com.ecolera.ecera.gas.WaterGasMachineScreen;
import com.ecolera.ecera.fusion.FusionRegistry;
import com.ecolera.ecera.fusion.FusionRenderer;
import com.ecolera.ecera.fusion.FusionScreen;
import com.ecolera.ecera.dynamo.DynamoRegistry;
import com.ecolera.ecera.dynamo.DynamoScreen;
import com.ecolera.ecera.storage.StorageRegistry;
import com.ecolera.ecera.storage.StorageRenderer;
import com.ecolera.ecera.storage.StorageScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * Isolated client-only screen registration so dedicated servers never touch client Screen classes.
 */
final class GiantGasClientScreens {

    private GiantGasClientScreens() {}

    static void install(IEventBus modBus) {
        modBus.addListener(
                EntityRenderersEvent.RegisterRenderers.class,
                event -> {
                    event.registerBlockEntityRenderer(StorageRegistry.TYPE.get(), context -> new StorageRenderer());
                    event.registerBlockEntityRenderer(FusionRegistry.TYPE.get(), context -> new FusionRenderer());
                });
        modBus.addListener(
                RegisterMenuScreensEvent.class,
                event -> {
                    event.register(FusionRegistry.MENU.get(), FusionScreen::new);
                    event.register(DynamoRegistry.MENU.get(), DynamoScreen::new);
                    event.register(StorageRegistry.MENU.get(), StorageScreen::new);
                    event.register(GiantGasModule.GIANT_MACHINE_MENU.get(), GiantMachineScreen::new);
                    event.register(
                            GiantGasModule.WATER_GAS_MACHINE_MENU.get(),
                            WaterGasMachineScreen::new);
                    event.register(GiantGasModule.GAS_FURNACE_MENU.get(), GasFurnaceScreen::new);
                    event.register(
                            GiantGasModule.GAS_GENERATOR_MENU.get(), GasGeneratorScreen::new);
                    event.register(
                            GiantGasModule.CULTURE_INCUBATOR_MENU.get(),
                            CultureIncubatorScreen::new);
                    event.register(
                            GiantGasModule.ORGANIC_FERMENTER_MENU.get(),
                            OrganicFermenterScreen::new);
                });
    }
}
