package com.ecolera.ecera.rules;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.GameRuleChangedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Modern game rules are registered alongside the other built-in registry entries. */
final class RulePlatform {
    static final String NAME = "ecera:disable_imaginary_gameplay";
    private static final DeferredRegister<GameRule<?>> RULES =
            DeferredRegister.create(Registries.GAME_RULE, "ecera");
    static volatile Thread editorThread;
    private static final Supplier<GameRule<Boolean>> RULE =
            RULES.register(
                    "disable_imaginary_gameplay",
                    () ->
                            new GameRule<>(
                                    GameRuleCategory.MISC,
                                    GameRuleType.BOOL,
                                    BoolArgumentType.bool(),
                                    (visitor, rule) -> {
                                        if (Thread.currentThread() != editorThread)
                                            visitor.visitBoolean(rule);
                                    },
                                    Codec.BOOL,
                                    value -> value ? 1 : 0,
                                    false,
                                    FeatureFlagSet.of()));

    static void install(IEventBus modBus, IEventBus gameBus) {
        RULES.register(modBus);
        gameBus.addListener(
                GameRuleChangedEvent.class,
                event ->
                        event.runIfMatching(
                                RULE.get(),
                                value -> {
                                    if (WorldRules.owns(event.getServer())
                                            && value != WorldRules.disabled()) {
                                        event.getGameRules()
                                                .set(RULE.get(), WorldRules.disabled(), null);
                                    }
                                }));
    }

    static boolean read(MinecraftServer server) {
        return server.getGlobalGameRules().get(RULE.get());
    }

    static void set(MinecraftServer server, boolean disabled) {
        server.getGlobalGameRules().set(RULE.get(), disabled, null);
    }

    private RulePlatform() {}
}
