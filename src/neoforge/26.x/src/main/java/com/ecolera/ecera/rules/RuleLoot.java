package com.ecolera.ecera.rules;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Supplied directly as a map codec on 26.x. */
final class RuleLoot implements LootItemCondition {
    private static final MapCodec<RuleLoot> CODEC = MapCodec.unit(new RuleLoot());

    static void install(IEventBus bus) {
        var types = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, "ecera");
        types.register("imaginary_gameplay", () -> CODEC);
        types.register(bus);
    }

    @Override
    public MapCodec<? extends LootItemCondition> codec() {
        return CODEC;
    }

    @Override
    public boolean test(LootContext context) {
        return !WorldRules.disabled();
    }
}
