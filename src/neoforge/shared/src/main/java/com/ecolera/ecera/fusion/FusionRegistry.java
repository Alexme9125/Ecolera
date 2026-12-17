package com.ecolera.ecera.fusion;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.fusion.Conduit;
import com.ecolera.ecera.common.fusion.FusionKind;
import com.ecolera.ecera.solar.SolarPlatform;
import com.machinera.mhera.gameplay.CableBlock;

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

/** Reactor, heat exchanger and turbine registrations. */
public final class FusionRegistry {
    private static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(Ecolera.MOD_ID);
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(Ecolera.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Ecolera.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Ecolera.MOD_ID);
    private static final List<Supplier<Block>> GENERATORS = new ArrayList<>();

    /** Shared block entity type for active thermal machines. */
    public static final Supplier<BlockEntityType<FusionUnit>> TYPE =
            TYPES.register(
                    "fusion_plant",
                    () ->
                            SolarPlatform.createBlockEntityType(
                                    FusionUnit::new,
                                    GENERATORS.stream().map(Supplier::get).toArray(Block[]::new)));

    /** Server-authoritative fusion controls. */
    public static final Supplier<MenuType<FusionMenu>> MENU =
            MENUS.register(
                    "fusion_plant",
                    () ->
                            new MenuType<>(
                                    (id, inv) -> new FusionMenu(id, inv, null),
                                    FeatureFlags.DEFAULT_FLAGS));

    /**
     * Register the reactor parts and heat conversion machines and their shared block entity and
     * menu.
     */
    public static void install(IEventBus bus) {
        for (var kind : Conduit.values()) {
            var block =
                    SolarPlatform.registerBlock(
                            BLOCKS,
                            kind.path,
                            props -> Conduits.create(props, kind, CableBlock::insulated),
                            () ->
                                    BlockBehaviour.Properties.of()
                                            .strength(1.5F, 6)
                                            .sound(SoundType.METAL)
                                            .requiresCorrectToolForDrops());
            var item = SolarPlatform.registerWorldBlockItem(ITEMS, kind.path, block);
            Ecolera.addCreativeTabItems(output -> output.accept(item.get()));
        }
        for (var kind : FusionKind.values()) {
            var block =
                    SolarPlatform.registerBlock(
                            BLOCKS,
                            kind.path,
                            props -> FusionBlock.create(props, kind),
                            () -> {
                                var props =
                                        BlockBehaviour.Properties.of()
                                                .strength(5.0F, 80.0F)
                                                .sound(SoundType.METAL)
                                                .requiresCorrectToolForDrops();
                                return props;
                            });
            if (kind.machine()) GENERATORS.add(block::get);
            var item = SolarPlatform.registerWorldBlockItem(ITEMS, kind.path, block);
            Ecolera.addCreativeTabItems(output -> output.accept(item.get()));
        }
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        MENUS.register(bus);
        com.ecolera.ecera.giant.GiantGasModule.registerCapabilityBlockEntityType(TYPE);
    }

    private FusionRegistry() {}
}
