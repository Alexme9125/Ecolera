package com.ecolera.ecera.rules;

import net.neoforged.bus.api.IEventBus;

final class RuleRegistration {
    static void install(IEventBus modBus, IEventBus gameBus) {
        RulePlatform.install(modBus, gameBus);
    }

    private RuleRegistration() {}
}
