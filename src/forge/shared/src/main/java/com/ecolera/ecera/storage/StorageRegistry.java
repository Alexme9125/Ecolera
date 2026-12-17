package com.ecolera.ecera.storage;

import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.common.storage.StorageKind;
import com.ecolera.ecera.registry.EceraRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;

/** Storage frame, block entity and menu registrations. */
public final class StorageRegistry {
    private static final List<Supplier<Block>> BLOCKS = new ArrayList<>();

    static {
        for (var kind : StorageKind.values()) {
            var block =
                    EceraRegistries.BLOCKS.register(
                            kind.path,
                            () -> {
                                var props =
                                        ForgeCompat.metalBlockProperties()
                                                .strength(4.5F, 1200F)
                                                .sound(SoundType.METAL)
                                                .requiresCorrectToolForDrops();
                                return StorageBlock.create(
                                        kind.tank() ? props.noOcclusion() : props, kind);
                            });
            BLOCKS.add(block::get);
            EceraRegistries.ITEMS.register(
                    kind.path,
                    () -> new BlockItem(block.get(), EceraRegistries.tabItemProperties()));
        }
    }

    public static final Supplier<BlockEntityType<StorageUnit>> TYPE =
            EceraRegistries.BLOCK_ENTITIES.register(
                    "storage_unit",
                    () ->
                            BlockEntityType.Builder.of(
                                            StorageUnit::create,
                                            BLOCKS.stream()
                                                    .map(Supplier::get)
                                                    .toArray(Block[]::new))
                                    .build(null));
    public static final Supplier<MenuType<StorageMenu>> MENU =
            EceraRegistries.MENUS.register(
                    "storage",
                    () -> IForgeMenuType.create((id, inv, buf) -> new StorageMenu(id, inv, null)));

    /** Initialise the deferred registers before connecting the Forge mod bus. */
    public static void bootstrap() {}

    private StorageRegistry() {}
}
