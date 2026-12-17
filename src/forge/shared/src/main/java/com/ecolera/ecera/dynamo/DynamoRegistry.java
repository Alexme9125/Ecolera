package com.ecolera.ecera.dynamo;

import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.common.kinetic.DynamoTier;
import com.ecolera.ecera.registry.EceraRegistries;

import com.ecolera.ecera.rules.RuleItems;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Standalone kinetic generator, block entity and menu registrations. */
public final class DynamoRegistry {
    private static final List<Supplier<Block>> BLOCKS = new ArrayList<>();

    static {
        for (var kind : DynamoTier.values()) {
            var block =
                    EceraRegistries.BLOCKS.register(
                            kind.path,
                            () -> {
                                var props =
                                        ForgeCompat.metalBlockProperties()
                                                .strength(4.0F, 12.0F)
                                                .sound(SoundType.METAL)
                                                .requiresCorrectToolForDrops();
                                return DynamoBlock.create(props, kind);
                            });
            BLOCKS.add(block::get);
            EceraRegistries.ITEMS.register(
                    kind.path,
                    () -> RuleItems.block(kind.path, block.get(), EceraRegistries.tabItemProperties()));
        }
    }

    /** Shared block entity type for all standalone converters. */
    public static final Supplier<BlockEntityType<DynamoUnit>> TYPE =
            EceraRegistries.BLOCK_ENTITIES.register(
                    "shaft_dynamo",
                    () ->
                            BlockEntityType.Builder.of(
                                            DynamoUnit::new,
                                            BLOCKS.stream()
                                                    .map(Supplier::get)
                                                    .toArray(Block[]::new))
                                    .build(null));

    /** Read-only shaft and electrical telemetry menu. */
    public static final Supplier<MenuType<DynamoMenu>> MENU =
            EceraRegistries.MENUS.register(
                    "shaft_dynamo",
                    () -> IForgeMenuType.create((id, inv, buf) -> new DynamoMenu(id, inv, null)));

    /** Initialise the deferred registers before connecting the Forge mod bus. */
    public static void bootstrap() {}

    private DynamoRegistry() {}
}
