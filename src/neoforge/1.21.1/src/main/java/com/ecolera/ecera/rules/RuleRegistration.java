package com.ecolera.ecera.rules;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

final class RuleRegistration {
    static void install(IEventBus modBus, IEventBus gameBus) {
        modBus.addListener(
                FMLCommonSetupEvent.class, event -> event.enqueueWork(RulePlatform::register));
    }

    private RuleRegistration() {}
}
