package com.ecolera.ecera.rules;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Suppress the machine drop without affecting player inventories or container contents. */
final class RuleLoot implements LootItemCondition {
    private static final DeferredRegister<LootItemConditionType> TYPES =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, "ecera");
    private static final Supplier<LootItemConditionType> TYPE =
            TYPES.register(
                    "imaginary_gameplay",
                    () -> new LootItemConditionType(MapCodec.unit(new RuleLoot())));

    static void install(IEventBus bus) {
        TYPES.register(bus);
    }

    @Override
    public LootItemConditionType getType() {
        return TYPE.get();
    }

    @Override
    public boolean test(LootContext context) {
        return !WorldRules.disabled();
    }
}
