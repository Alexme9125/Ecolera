package com.ecolera.ecera.giant;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.gas.CultureIncubatorBlockEntity;
import com.ecolera.ecera.gas.CultureIncubatorMenu;
import com.ecolera.ecera.gas.EceraFluids;
import com.ecolera.ecera.gas.GasFurnaceBlockEntity;
import com.ecolera.ecera.gas.GasFurnaceMenu;
import com.ecolera.ecera.gas.GasGeneratorBlockEntity;
import com.ecolera.ecera.gas.GasGeneratorMenu;
import com.ecolera.ecera.gas.GasMachineBlock;
import com.ecolera.ecera.gas.MethaneIceClusterBlock;
import com.ecolera.ecera.gas.OrganicFermenterBlockEntity;
import com.ecolera.ecera.gas.OrganicFermenterMenu;
import com.ecolera.ecera.gas.WaterGasMachineBlockEntity;
import com.ecolera.ecera.gas.WaterGasMachineMenu;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Module installer for Ecolera's 3x3x3 Giant Machines ({@code com.ecolera.ecera.giant}) and Water
 * Gas / Natural Gas / Biogas Industry ({@code com.ecolera.ecera.gas}).
 *
 * <p>Automatically discovered and invoked by {@link Ecolera}. Exposes all public registry holders
 * for downstream compat modules (JEI, EMI, Jade, TOP).
 */
public final class GiantGasModule {

    private static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(Ecolera.MOD_ID);
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(Ecolera.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Ecolera.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Ecolera.MOD_ID);

    // ---- Giant Machine Component & 5 Extensible Unit Blocks ----

    public static final DeferredHolder<Item, Item> MEGASTRUCTURE_COMPONENT =
            GiantGasPlatform.registerSimpleItem(ITEMS, EceraIds.MEGASTRUCTURE_COMPONENT);

    public static final DeferredHolder<Item, Item> PV_POWER_UPGRADE =
            ITEMS.registerItem(
                    EceraIds.PV_POWER_UPGRADE_PATH,
                    props ->
                            new Item(
                                    props.stacksTo(
                                            EceraConfigDefaults
                                                    .WATER_GAS_SOLAR_UPGRADE_MAX_EFFECTIVE)));

    private static final Map<GiantMachineType, Supplier<? extends Block>> GIANT_BLOCKS_MAP =
            new LinkedHashMap<>();
    private static final Map<GiantMachineType, DeferredItem<BlockItem>> GIANT_ITEMS_MAP =
            new LinkedHashMap<>();
    private static final List<Supplier<? extends Block>> SHARED_BE_GIANT_BLOCKS =
            new CopyOnWriteArrayList<>();
    private static final List<Supplier<? extends BlockEntityType<?>>> CAPABILITY_BE_TYPES =
            new CopyOnWriteArrayList<>();

    public static final DeferredBlock<GiantUnitBlock> GIANT_MACERATOR_UNIT =
            registerGiantUnit(GiantMachineType.MACERATOR);
    public static final DeferredBlock<GiantUnitBlock> GIANT_COMPRESSOR_UNIT =
            registerGiantUnit(GiantMachineType.COMPRESSOR);
    public static final DeferredBlock<GiantUnitBlock> GIANT_RECYCLER_UNIT =
            registerGiantUnit(GiantMachineType.RECYCLER);
    public static final DeferredBlock<GiantUnitBlock> GIANT_EXTRACTOR_UNIT =
            registerGiantUnit(GiantMachineType.EXTRACTOR);
    public static final DeferredBlock<GiantUnitBlock> GIANT_ORE_WASHER_UNIT =
            registerGiantUnit(GiantMachineType.ORE_WASHER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GiantUnitBlockEntity>>
            GIANT_UNIT_BE =
                    BLOCK_ENTITIES.register(
                            "giant_unit",
                            () ->
                                    GiantGasPlatform.blockEntityType(
                                            GiantUnitBlockEntity::new,
                                            SHARED_BE_GIANT_BLOCKS.stream()
                                                    .map(Supplier::get)
                                                    .toArray(Block[]::new)));

    // ---- Gas & Biogas Blocks & BlockEntities ----

    public static final DeferredBlock<MethaneIceClusterBlock> METHANE_ICE_CLUSTER =
            GiantGasPlatform.registerBlock(
                    BLOCKS,
                    EceraIds.METHANE_ICE_CLUSTER,
                    MethaneIceClusterBlock::new,
                    MethaneIceClusterBlock::defaultProperties);
    public static final DeferredItem<BlockItem> METHANE_ICE_CLUSTER_ITEM =
            ITEMS.registerSimpleBlockItem(METHANE_ICE_CLUSTER);

    public static final DeferredBlock<GasMachineBlock.Electric> WATER_GAS_MACHINE =
            GiantGasPlatform.registerBlock(
                    BLOCKS,
                    EceraIds.WATER_GAS_MACHINE,
                    props ->
                            new GasMachineBlock.Electric(
                                    props,
                                    WaterGasMachineBlockEntity::new,
                                    () -> GiantGasModule.WATER_GAS_MACHINE_BE.get()),
                    GasMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> WATER_GAS_MACHINE_ITEM =
            ITEMS.registerSimpleBlockItem(WATER_GAS_MACHINE);

    public static final DeferredBlock<GasMachineBlock> GAS_FURNACE =
            GiantGasPlatform.registerBlock(
                    BLOCKS,
                    EceraIds.GAS_FURNACE,
                    props ->
                            new GasMachineBlock(
                                    props,
                                    GasFurnaceBlockEntity::new,
                                    () -> GiantGasModule.GAS_FURNACE_BE.get()),
                    GasMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> GAS_FURNACE_ITEM =
            ITEMS.registerSimpleBlockItem(GAS_FURNACE);

    public static final DeferredBlock<GasMachineBlock.Electric> GAS_GENERATOR =
            GiantGasPlatform.registerBlock(
                    BLOCKS,
                    EceraIds.GAS_GENERATOR,
                    props ->
                            new GasMachineBlock.Electric(
                                    props,
                                    GasGeneratorBlockEntity::new,
                                    () -> GiantGasModule.GAS_GENERATOR_BE.get()),
                    GasMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> GAS_GENERATOR_ITEM =
            ITEMS.registerSimpleBlockItem(GAS_GENERATOR);

    public static final DeferredBlock<GasMachineBlock.Electric> CULTURE_INCUBATOR =
            GiantGasPlatform.registerBlock(
                    BLOCKS,
                    EceraIds.CULTURE_INCUBATOR,
                    props ->
                            new GasMachineBlock.Electric(
                                    props,
                                    CultureIncubatorBlockEntity::new,
                                    () -> GiantGasModule.CULTURE_INCUBATOR_BE.get()),
                    GasMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> CULTURE_INCUBATOR_ITEM =
            ITEMS.registerSimpleBlockItem(CULTURE_INCUBATOR);

    public static final DeferredBlock<GasMachineBlock.Electric> ORGANIC_FERMENTER =
            GiantGasPlatform.registerBlock(
                    BLOCKS,
                    EceraIds.ORGANIC_FERMENTER,
                    props ->
                            new GasMachineBlock.Electric(
                                    props,
                                    OrganicFermenterBlockEntity::new,
                                    () -> GiantGasModule.ORGANIC_FERMENTER_BE.get()),
                    GasMachineBlock::defaultProperties);
    public static final DeferredItem<BlockItem> ORGANIC_FERMENTER_ITEM =
            ITEMS.registerSimpleBlockItem(ORGANIC_FERMENTER);

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<WaterGasMachineBlockEntity>>
            WATER_GAS_MACHINE_BE =
                    BLOCK_ENTITIES.register(
                            EceraIds.WATER_GAS_MACHINE,
                            () ->
                                    GiantGasPlatform.blockEntityType(
                                            WaterGasMachineBlockEntity::new,
                                            WATER_GAS_MACHINE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GasFurnaceBlockEntity>>
            GAS_FURNACE_BE =
                    BLOCK_ENTITIES.register(
                            EceraIds.GAS_FURNACE,
                            () ->
                                    GiantGasPlatform.blockEntityType(
                                            GasFurnaceBlockEntity::new, GAS_FURNACE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GasGeneratorBlockEntity>>
            GAS_GENERATOR_BE =
                    BLOCK_ENTITIES.register(
                            EceraIds.GAS_GENERATOR,
                            () ->
                                    GiantGasPlatform.blockEntityType(
                                            GasGeneratorBlockEntity::new, GAS_GENERATOR.get()));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<CultureIncubatorBlockEntity>>
            CULTURE_INCUBATOR_BE =
                    BLOCK_ENTITIES.register(
                            EceraIds.CULTURE_INCUBATOR,
                            () ->
                                    GiantGasPlatform.blockEntityType(
                                            CultureIncubatorBlockEntity::new,
                                            CULTURE_INCUBATOR.get()));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<OrganicFermenterBlockEntity>>
            ORGANIC_FERMENTER_BE =
                    BLOCK_ENTITIES.register(
                            EceraIds.ORGANIC_FERMENTER,
                            () ->
                                    GiantGasPlatform.blockEntityType(
                                            OrganicFermenterBlockEntity::new,
                                            ORGANIC_FERMENTER.get()));

    // ---- Menus ----

    public static final DeferredHolder<MenuType<?>, MenuType<GiantMachineMenu>> GIANT_MACHINE_MENU =
            MENUS.register(
                    "giant_machine",
                    () ->
                            new MenuType<>(
                                    (IContainerFactory<GiantMachineMenu>)
                                            GiantMachineMenu::fromNetwork,
                                    FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<WaterGasMachineMenu>>
            WATER_GAS_MACHINE_MENU =
                    MENUS.register(
                            EceraIds.WATER_GAS_MACHINE,
                            () ->
                                    new MenuType<>(
                                            (IContainerFactory<WaterGasMachineMenu>)
                                                    WaterGasMachineMenu::fromNetwork,
                                            FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<GasFurnaceMenu>> GAS_FURNACE_MENU =
            MENUS.register(
                    EceraIds.GAS_FURNACE,
                    () ->
                            new MenuType<>(
                                    (IContainerFactory<GasFurnaceMenu>) GasFurnaceMenu::fromNetwork,
                                    FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<GasGeneratorMenu>> GAS_GENERATOR_MENU =
            MENUS.register(
                    EceraIds.GAS_GENERATOR,
                    () ->
                            new MenuType<>(
                                    (IContainerFactory<GasGeneratorMenu>)
                                            GasGeneratorMenu::fromNetwork,
                                    FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<CultureIncubatorMenu>>
            CULTURE_INCUBATOR_MENU =
                    MENUS.register(
                            EceraIds.CULTURE_INCUBATOR,
                            () ->
                                    new MenuType<>(
                                            (IContainerFactory<CultureIncubatorMenu>)
                                                    CultureIncubatorMenu::fromNetwork,
                                            FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<OrganicFermenterMenu>>
            ORGANIC_FERMENTER_MENU =
                    MENUS.register(
                            EceraIds.ORGANIC_FERMENTER,
                            () ->
                                    new MenuType<>(
                                            (IContainerFactory<OrganicFermenterMenu>)
                                                    OrganicFermenterMenu::fromNetwork,
                                            FeatureFlags.DEFAULT_FLAGS));

    private static volatile boolean installed;

    private GiantGasModule() {}

    /** Entry point invoked automatically by {@link Ecolera}. */
    public static synchronized void install(
            IEventBus modBus, IEventBus gameBus, ModContainer container, Dist dist) {
        if (installed) {
            return;
        }
        installed = true;

        EceraFluids.register(modBus, dist);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);

        CAPABILITY_BE_TYPES.add(GIANT_UNIT_BE);
        CAPABILITY_BE_TYPES.add(WATER_GAS_MACHINE_BE);
        CAPABILITY_BE_TYPES.add(GAS_FURNACE_BE);
        CAPABILITY_BE_TYPES.add(GAS_GENERATOR_BE);
        CAPABILITY_BE_TYPES.add(CULTURE_INCUBATOR_BE);
        CAPABILITY_BE_TYPES.add(ORGANIC_FERMENTER_BE);
        GiantGasPlatform.registerCapabilities(modBus, CAPABILITY_BE_TYPES);
        GiantGasPlatform.registerDatapackReloadListeners(gameBus);

        GiantGasPlatform.registerServerboundPayload(
                modBus,
                GiantPortTogglePayload.TYPE,
                GiantPortTogglePayload.STREAM_CODEC,
                GiantPortTogglePayload::handleServer);

        GiantGasPlatform.registerServerboundPayload(
                modBus,
                GiantAutoSpreadTogglePayload.TYPE,
                GiantAutoSpreadTogglePayload.STREAM_CODEC,
                GiantAutoSpreadTogglePayload::handleServer);

        Ecolera.addCreativeTabItems(
                output -> {
                    output.accept(MEGASTRUCTURE_COMPONENT.get());
                    for (var item : GIANT_ITEMS_MAP.values()) {
                        output.accept(item.get());
                    }
                    output.accept(WATER_GAS_MACHINE_ITEM.get());
                    output.accept(PV_POWER_UPGRADE.get());
                    output.accept(GAS_FURNACE_ITEM.get());
                    output.accept(GAS_GENERATOR_ITEM.get());
                    output.accept(METHANE_ICE_CLUSTER_ITEM.get());
                    output.accept(CULTURE_INCUBATOR_ITEM.get());
                    output.accept(ORGANIC_FERMENTER_ITEM.get());
                    output.accept(EceraFluids.WATER_GAS_CELL.get());
                    output.accept(EceraFluids.NATURAL_GAS_CELL.get());
                    output.accept(EceraFluids.CULTURE_MEDIUM_CELL.get());
                    output.accept(EceraFluids.BASIC_CULTURE_MEDIUM_CELL.get());
                    output.accept(EceraFluids.WATER_GAS_BUCKET.get());
                    output.accept(EceraFluids.NATURAL_GAS_BUCKET.get());
                    output.accept(EceraFluids.CULTURE_MEDIUM_BUCKET.get());
                });

        gameBus.addListener(ItemTooltipEvent.class, GiantGasModule::appendTooltips);

        if (dist == Dist.CLIENT) {
            GiantGasClientScreens.install(modBus);
        }
    }

    /**
     * Public helper exposing the registered unit block supplier for any built-in or addon
     * {@link GiantMachineType}.
     */
    public static synchronized Supplier<? extends Block> giantUnitBlock(GiantMachineType type) {
        return GIANT_BLOCKS_MAP.get(type);
    }

    /** Returns an unmodifiable snapshot of all registered giant unit blocks (built-in and addon). */
    public static synchronized Map<GiantMachineType, Supplier<? extends Block>> allGiantUnitBlocks() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(GIANT_BLOCKS_MAP));
    }

    /**
     * Registers an external addon's Giant Machine unit block so it automatically joins the shared
     * {@link #GIANT_UNIT_BE} block entity type, Creative Mode Tab, and JEI/EMI overview categories.
     *
     * <p>Invoke during mod construction or {@code EceraModule#install} before {@code RegisterEvent}.
     */
    public static synchronized void registerGiantUnitBlock(
            GiantMachineType type, Supplier<? extends Block> blockSupplier) {
        registerGiantUnitBlock(type, blockSupplier, null);
    }

    /**
     * Registers an external addon's Giant Machine unit block with an optional custom
     * {@link BlockEntityType} supplier (when subclassing {@link GiantUnitBlockEntity}).
     *
     * <p>The block is automatically added to JEI/EMI giant machine views, the shared Ecolera
     * Creative Mode Tab, and NeoForge item/fluid capability registration.
     */
    public static synchronized void registerGiantUnitBlock(
            GiantMachineType type,
            Supplier<? extends Block> blockSupplier,
            Supplier<? extends BlockEntityType<?>> customBeTypeSupplier) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(blockSupplier, "blockSupplier");
        if (GiantMachineType.byId(type.id()).isEmpty()) {
            GiantMachineType.register(type);
        }
        GIANT_BLOCKS_MAP.put(type, blockSupplier);
        if (customBeTypeSupplier != null) {
            registerCapabilityBlockEntityType(customBeTypeSupplier);
        } else {
            SHARED_BE_GIANT_BLOCKS.add(blockSupplier);
        }
        Ecolera.addCreativeTabItems(
                output -> {
                    Block block = blockSupplier.get();
                    if (block != null && block.asItem() != Items.AIR) {
                        output.accept(block);
                    }
                });
    }

    /**
     * Registers an addon {@link BlockEntityType} implementing {@link EceraCapabilityProvider} so
     * Ecolera automatically wires its item and fluid capabilities during {@code RegisterCapabilitiesEvent}.
     */
    public static void registerCapabilityBlockEntityType(
            Supplier<? extends BlockEntityType<?>> beTypeSupplier) {
        if (beTypeSupplier != null && !CAPABILITY_BE_TYPES.contains(beTypeSupplier)) {
            CAPABILITY_BE_TYPES.add(beTypeSupplier);
        }
    }

    private static DeferredBlock<GiantUnitBlock> registerGiantUnit(GiantMachineType type) {
        DeferredBlock<GiantUnitBlock> block =
                GiantGasPlatform.registerBlock(
                        BLOCKS,
                        type.unitBlockPath(),
                        props -> new GiantUnitBlock(props, type),
                        GiantGasModule::giantUnitProperties);
        DeferredItem<BlockItem> item = ITEMS.registerSimpleBlockItem(block);
        GIANT_BLOCKS_MAP.put(type, block);
        GIANT_ITEMS_MAP.put(type, item);
        SHARED_BE_GIANT_BLOCKS.add(block);
        return block;
    }

    private static BlockBehaviour.Properties giantUnitProperties() {
        return BlockBehaviour.Properties.of()
                .strength(3.5F, 12.0F)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops();
    }

    private static void appendTooltips(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        Item item = stack.getItem();
        if (item == MEGASTRUCTURE_COMPONENT.get()) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.megastructure_component")
                                    .withStyle(ChatFormatting.GRAY));
        } else if (item instanceof BlockItem bi && bi.getBlock() instanceof GiantUnitBlock) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.giant_unit")
                                    .withStyle(ChatFormatting.GRAY));
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.giant_unit.ports")
                                    .withStyle(ChatFormatting.AQUA));
        } else if (item == WATER_GAS_MACHINE_ITEM.get()) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.water_gas_machine")
                                    .withStyle(ChatFormatting.GRAY));
        } else if (item == PV_POWER_UPGRADE.get()) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.pv_power_upgrade")
                                    .withStyle(ChatFormatting.GRAY));
        } else if (item == GAS_FURNACE_ITEM.get()) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.gas_furnace")
                                    .withStyle(ChatFormatting.GRAY));
        } else if (item == GAS_GENERATOR_ITEM.get()) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.gas_generator")
                                    .withStyle(ChatFormatting.GRAY));
        } else if (item == METHANE_ICE_CLUSTER_ITEM.get()) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.methane_ice_cluster")
                                    .withStyle(ChatFormatting.AQUA));
        } else if (item == CULTURE_INCUBATOR_ITEM.get()) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.culture_incubator")
                                    .withStyle(ChatFormatting.GRAY));
        } else if (item == ORGANIC_FERMENTER_ITEM.get()) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.ecera.organic_fermenter")
                                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
