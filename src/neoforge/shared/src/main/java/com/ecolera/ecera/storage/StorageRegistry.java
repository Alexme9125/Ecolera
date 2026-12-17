package com.ecolera.ecera.storage;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.storage.StorageKind;
import com.ecolera.ecera.giant.GiantGasModule;
import com.ecolera.ecera.giant.GiantGasPlatform;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Storage frame, block entity and menu registrations. */
public final class StorageRegistry {
    private static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(Ecolera.MOD_ID);
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(Ecolera.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Ecolera.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Ecolera.MOD_ID);
    private static final List<Supplier<Block>> FRAMES = new ArrayList<>();

    public static final Supplier<BlockEntityType<StorageUnit>> TYPE =
            TYPES.register(
                    "storage_unit",
                    () ->
                            GiantGasPlatform.blockEntityType(
                                    StorageUnit::create,
                                    FRAMES.stream().map(Supplier::get).toArray(Block[]::new)));
    public static final Supplier<MenuType<StorageMenu>> MENU =
            MENUS.register(
                    "storage",
                    () ->
                            new MenuType<>(
                                    (id, inv) -> new StorageMenu(id, inv, null),
                                    FeatureFlags.DEFAULT_FLAGS));

    /** Install before the giant module registers capability providers. */
    public static void install(IEventBus bus) {
        for (var kind : StorageKind.values()) {
            var block =
                    GiantGasPlatform.registerBlock(
                            BLOCKS,
                            kind.path,
                            props -> StorageBlock.create(props, kind),
                            () -> {
                                var props =
                                        BlockBehaviour.Properties.of()
                                                .strength(4.5F, 1200F)
                                                .sound(SoundType.METAL)
                                                .requiresCorrectToolForDrops();
                                return kind.tank() ? props.noOcclusion() : props;
                            });
            FRAMES.add(block::get);
            var item = ITEMS.registerSimpleBlockItem(block);
            Ecolera.addCreativeTabItems(output -> output.accept(item.get()));
        }
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        MENUS.register(bus);
        bus.addListener(
                net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent.class,
                GoodsHandler::register);
        GiantGasModule.registerCapabilityBlockEntityType(TYPE);
    }

    private StorageRegistry() {}
}
