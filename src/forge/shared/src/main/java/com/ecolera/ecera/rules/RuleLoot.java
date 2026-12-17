package com.ecolera.ecera.rules;

import com.ecolera.ecera.bridge.ForgeCompat;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import java.util.function.Supplier;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.Serializer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

/** Check only the block's own loot. Never delete stacks dropped by players or containers. */
final class RuleLoot implements LootItemCondition {
    private static final DeferredRegister<LootItemConditionType> TYPES =
            DeferredRegister.create(ForgeCompat.LOOT_CONDITIONS, "ecera");
    private static final Supplier<LootItemConditionType> TYPE =
            TYPES.register(
                    "imaginary_gameplay",
                    () ->
                            new LootItemConditionType(
                                    new Serializer<RuleLoot>() {
                                        @Override
                                        public void serialize(
                                                JsonObject json,
                                                RuleLoot value,
                                                JsonSerializationContext context) {}

                                        @Override
                                        public RuleLoot deserialize(
                                                JsonObject json,
                                                JsonDeserializationContext context) {
                                            return new RuleLoot();
                                        }
                                    }));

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
