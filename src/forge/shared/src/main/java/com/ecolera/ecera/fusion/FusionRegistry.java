package com.ecolera.ecera.fusion;

import com.ecolera.ecera.bridge.ForgeCompat;
import com.ecolera.ecera.common.fusion.Conduit;
import com.ecolera.ecera.common.fusion.FusionKind;
import com.ecolera.ecera.registry.EceraRegistries;
import com.ecolera.ecera.rules.RuleItems;
import com.machinera.mhera.forge.content.CableBlock;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Reactor, heat exchanger and turbine registrations. */
public final class FusionRegistry {
    private static final List<Supplier<Block>> BLOCKS = new ArrayList<>();

    static {
        for (var kind : Conduit.values()) {
            var block =
                    EceraRegistries.BLOCKS.register(
                            kind.path,
                            () ->
                                    Conduits.create(
                                            ForgeCompat.metalBlockProperties()
                                                    .strength(1.5F, 6)
                                                    .sound(SoundType.METAL)
                                                    .requiresCorrectToolForDrops(),
                                            kind,
                                            CableBlock::insulated));
            EceraRegistries.ITEMS.register(
                    kind.path,
                    () -> RuleItems.block(kind.path, block.get(), EceraRegistries.tabItemProperties()));
        }
        for (var kind : FusionKind.values()) {
            var block =
                    EceraRegistries.BLOCKS.register(
                            kind.path,
                            () -> {
                                var props =
                                        ForgeCompat.metalBlockProperties()
                                                .strength(5.0F, 80.0F)
                                                .sound(SoundType.METAL)
                                                .requiresCorrectToolForDrops();
                                return FusionBlock.create(props, kind);
                            });
            if (kind.machine()) BLOCKS.add(block::get);
            EceraRegistries.ITEMS.register(
                    kind.path,
                    () -> RuleItems.block(kind.path, block.get(), EceraRegistries.tabItemProperties()));
        }
    }

    /** Shared block entity type for active thermal machines. */
    public static final Supplier<BlockEntityType<FusionUnit>> TYPE =
            EceraRegistries.BLOCK_ENTITIES.register(
                    "fusion_plant",
                    () ->
                            BlockEntityType.Builder.of(
                                            FusionUnit::new,
                                            BLOCKS.stream()
                                                    .map(Supplier::get)
                                                    .toArray(Block[]::new))
                                    .build(null));

    /** Server-authoritative fusion controls. */
    public static final Supplier<MenuType<FusionMenu>> MENU =
            EceraRegistries.MENUS.register(
                    "fusion_plant",
                    () -> IForgeMenuType.create((id, inv, buf) -> new FusionMenu(id, inv, null)));

    /** Initialise the deferred registers before connecting the Forge mod bus. */
    public static void bootstrap() {}

    private FusionRegistry() {}
}
