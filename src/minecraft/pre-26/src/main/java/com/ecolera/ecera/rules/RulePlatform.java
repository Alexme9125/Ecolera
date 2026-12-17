package com.ecolera.ecera.rules;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;

/** The pre-registry game rule API. Registration runs on the common setup work queue. */
final class RulePlatform {
    static final String NAME = "eceraDisableImaginaryGameplay";
    private static GameRules.Key<GameRules.BooleanValue> rule;

    static void register() {
        rule =
                GameRules.register(
                        NAME,
                        GameRules.Category.MISC,
                        GameRules.BooleanValue.create(
                                false,
                                (server, value) -> {
                                    if (WorldRules.owns(server)
                                            && value.get() != WorldRules.disabled()) {
                                        value.set(WorldRules.disabled(), null);
                                    }
                                }));
    }

    static boolean read(MinecraftServer server) {
        return server.getWorldData().getGameRules().getBoolean(rule);
    }

    static void set(MinecraftServer server, boolean disabled) {
        server.getWorldData().getGameRules().getRule(rule).set(disabled, null);
    }

    private RulePlatform() {}
}
