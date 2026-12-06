package com.ecolera.ecera.giant;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.registry.EceraRegistries;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/**
 * Forge 1.19.2 registrations for the Megastructure Component and extensible Giant Machine unit
 * blocks (built-in 5 + third-party addons via {@link #registerGiantUnitBlock}).
 */
public final class GiantRegistry {

    private static final Map<GiantMachineType, Supplier<? extends Block>> GIANT_BLOCKS_MAP =
            new LinkedHashMap<>();
    private static final List<Supplier<? extends Block>> SHARED_BE_GIANT_BLOCKS =
            new CopyOnWriteArrayList<>();

    public static final RegistryObject<Item> MEGASTRUCTURE_COMPONENT =
            EceraRegistries.ITEMS.register(
                    EceraIds.MEGASTRUCTURE_COMPONENT,
                    () ->
                            new Item(EceraRegistries.tabItemProperties()) {
                                @Override
                                public void appendHoverText(
                                        ItemStack stack,
                                        @Nullable Level level,
                                        List<Component> tooltip,
                                        TooltipFlag flag) {
                                    tooltip.add(
                                            Component.translatable(
                                                            "tooltip.ecera.megastructure_component")
                                                    .withStyle(ChatFormatting.GRAY));
                                }
                            });

    public static final RegistryObject<Block> GIANT_MACERATOR_UNIT =
            registerUnit(EceraIds.GIANT_MACERATOR_UNIT, GiantMachineType.MACERATOR);
    public static final RegistryObject<Block> GIANT_COMPRESSOR_UNIT =
            registerUnit(EceraIds.GIANT_COMPRESSOR_UNIT, GiantMachineType.COMPRESSOR);
    public static final RegistryObject<Block> GIANT_RECYCLER_UNIT =
            registerUnit(EceraIds.GIANT_RECYCLER_UNIT, GiantMachineType.RECYCLER);
    public static final RegistryObject<Block> GIANT_EXTRACTOR_UNIT =
            registerUnit(EceraIds.GIANT_EXTRACTOR_UNIT, GiantMachineType.EXTRACTOR);
    public static final RegistryObject<Block> GIANT_ORE_WASHER_UNIT =
            registerUnit(EceraIds.GIANT_ORE_WASHER_UNIT, GiantMachineType.ORE_WASHER);

    public static final RegistryObject<BlockEntityType<GiantMachineBlockEntity>> GIANT_MACHINE_BE =
            EceraRegistries.BLOCK_ENTITIES.register(
                    "giant_machine",
                    () ->
                            BlockEntityType.Builder.of(
                                            GiantMachineBlockEntity::new,
                                            SHARED_BE_GIANT_BLOCKS.stream()
                                                    .map(Supplier::get)
                                                    .toArray(Block[]::new))
                                    .build(null));

    public static final RegistryObject<MenuType<GiantMachineMenu>> GIANT_MACHINE_MENU =
            EceraRegistries.MENUS.register(
                    "giant_machine", () -> IForgeMenuType.create(GiantMachineMenu::new));

    private GiantRegistry() {}

    public static void bootstrap() {}

    /** Exposes the registered unit block supplier for any built-in or addon {@link GiantMachineType}. */
    public static synchronized @Nullable Supplier<? extends Block> giantUnitBlock(
            GiantMachineType type) {
        return GIANT_BLOCKS_MAP.get(type);
    }

    /** Returns an unmodifiable snapshot of all registered giant unit blocks (built-in and addon). */
    public static synchronized Map<GiantMachineType, Supplier<? extends Block>> allGiantUnitBlocks() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(GIANT_BLOCKS_MAP));
    }

    /**
     * Registers an external addon's Giant Machine unit block so it automatically joins the shared
     * {@link #GIANT_MACHINE_BE}, the shared Ecolera Creative Tab, and JEI/EMI overview views.
     */
    public static synchronized void registerGiantUnitBlock(
            GiantMachineType type, Supplier<? extends Block> blockSupplier) {
        registerGiantUnitBlock(type, blockSupplier, true);
    }

    /**
     * Registers an external addon's Giant Machine unit block, optionally attaching it to
     * {@link #GIANT_MACHINE_BE} (pass {@code false} when providing a custom {@link BlockEntityType}).
     */
    public static synchronized void registerGiantUnitBlock(
            GiantMachineType type,
            Supplier<? extends Block> blockSupplier,
            boolean attachToSharedBlockEntity) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(blockSupplier, "blockSupplier");
        if (GiantMachineType.byId(type.id()).isEmpty()) {
            GiantMachineType.register(type);
        }
        GIANT_BLOCKS_MAP.put(type, blockSupplier);
        if (attachToSharedBlockEntity) {
            SHARED_BE_GIANT_BLOCKS.add(blockSupplier);
        }
        Ecolera.addCreativeTabItem(
                () -> {
                    Block b = blockSupplier.get();
                    return b != null && b.asItem() != Items.AIR
                            ? new ItemStack(b)
                            : ItemStack.EMPTY;
                });
    }

    private static RegistryObject<Block> registerUnit(String name, GiantMachineType type) {
        RegistryObject<Block> block =
                EceraRegistries.BLOCKS.register(name, () -> new GiantMachineBlock(type));
        EceraRegistries.ITEMS.register(
                name, () -> new BlockItem(block.get(), EceraRegistries.tabItemProperties()));
        GIANT_BLOCKS_MAP.put(type, block);
        SHARED_BE_GIANT_BLOCKS.add(block);
        return block;
    }
}
