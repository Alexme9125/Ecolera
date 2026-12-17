package com.ecolera.ecera.dynamo;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.kinetic.DynamoTier;
import com.ecolera.ecera.solar.SolarPlatform;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Standalone kinetic generator, block entity and menu registrations. */
public final class DynamoRegistry {
    private static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(Ecolera.MOD_ID);
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(Ecolera.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Ecolera.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Ecolera.MOD_ID);
    private static final List<Supplier<Block>> GENERATORS = new ArrayList<>();

    /** Shared block entity type for all standalone converters. */
    public static final Supplier<BlockEntityType<DynamoUnit>> TYPE =
            TYPES.register(
                    "shaft_dynamo",
                    () ->
                            SolarPlatform.createBlockEntityType(
                                    DynamoUnit::new,
                                    GENERATORS.stream().map(Supplier::get).toArray(Block[]::new)));

    /** Read-only shaft and electrical telemetry menu. */
    public static final Supplier<MenuType<DynamoMenu>> MENU =
            MENUS.register(
                    "shaft_dynamo",
                    () ->
                            new MenuType<>(
                                    (id, inv) -> new DynamoMenu(id, inv, null),
                                    FeatureFlags.DEFAULT_FLAGS));

    /** Register the three converters and their shared block entity and menu. */
    public static void install(IEventBus bus) {
        for (var kind : DynamoTier.values()) {
            var block =
                    SolarPlatform.registerBlock(
                            BLOCKS,
                            kind.path,
                            props -> DynamoBlock.create(props, kind),
                            () -> {
                                var props =
                                        BlockBehaviour.Properties.of()
                                                .strength(4.0F, 12.0F)
                                                .sound(SoundType.METAL)
                                                .requiresCorrectToolForDrops();
                                return props;
                            });
            GENERATORS.add(block::get);
            var item = SolarPlatform.registerWorldBlockItem(ITEMS, kind.path, block);
            Ecolera.addCreativeTabItems(output -> output.accept(item.get()));
        }
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        MENUS.register(bus);
    }

    private DynamoRegistry() {}
}
