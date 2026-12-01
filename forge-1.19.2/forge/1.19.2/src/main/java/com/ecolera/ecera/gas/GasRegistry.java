package com.ecolera.ecera.gas;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.registry.EceraRegistries;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Material;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/** Forge 1.19.2 registrations for Water Gas, Natural Gas, Biogas fluids, cells, ore, and 5 machines. */
public final class GasRegistry {

    // ---- 3 FluidTypes ----
    public static final RegistryObject<FluidType> WATER_GAS_TYPE =
            EceraRegistries.FLUID_TYPES.register(
                    EceraIds.WATER_GAS,
                    () ->
                            new EceraFluidType(
                                    FluidType.Properties.create()
                                            .density(EceraIds.WATER_GAS_DENSITY)
                                            .viscosity(EceraIds.WATER_GAS_VISCOSITY)
                                            .temperature(EceraIds.WATER_GAS_TEMPERATURE)
                                            .lightLevel(EceraIds.WATER_GAS_LIGHT),
                                    EceraBridgePlatform.rl("block/fluid/water_gas_still"),
                                    EceraBridgePlatform.rl("block/fluid/water_gas_flow"),
                                    EceraIds.WATER_GAS_TINT_ARGB));

    public static final RegistryObject<FluidType> NATURAL_GAS_TYPE =
            EceraRegistries.FLUID_TYPES.register(
                    EceraIds.NATURAL_GAS,
                    () ->
                            new EceraFluidType(
                                    FluidType.Properties.create()
                                            .density(EceraIds.NATURAL_GAS_DENSITY)
                                            .viscosity(EceraIds.NATURAL_GAS_VISCOSITY)
                                            .temperature(EceraIds.NATURAL_GAS_TEMPERATURE)
                                            .lightLevel(EceraIds.NATURAL_GAS_LIGHT),
                                    EceraBridgePlatform.rl("block/fluid/natural_gas_still"),
                                    EceraBridgePlatform.rl("block/fluid/natural_gas_flow"),
                                    EceraIds.NATURAL_GAS_TINT_ARGB));

    public static final RegistryObject<FluidType> CULTURE_MEDIUM_TYPE =
            EceraRegistries.FLUID_TYPES.register(
                    EceraIds.CULTURE_MEDIUM,
                    () ->
                            new EceraFluidType(
                                    FluidType.Properties.create()
                                            .density(EceraIds.CULTURE_MEDIUM_DENSITY)
                                            .viscosity(EceraIds.CULTURE_MEDIUM_VISCOSITY)
                                            .temperature(EceraIds.CULTURE_MEDIUM_TEMPERATURE)
                                            .lightLevel(EceraIds.CULTURE_MEDIUM_LIGHT),
                                    EceraBridgePlatform.rl("block/fluid/culture_medium_still"),
                                    EceraBridgePlatform.rl("block/fluid/culture_medium_flow"),
                                    EceraIds.CULTURE_MEDIUM_TINT_ARGB));

    // ---- 3 Still + 3 Flowing Fluids ----
    public static final RegistryObject<FlowingFluid> WATER_GAS =
            EceraRegistries.FLUIDS.register(
                    EceraIds.WATER_GAS,
                    () -> new ForgeFlowingFluid.Source(waterGasProps()));
    public static final RegistryObject<FlowingFluid> FLOWING_WATER_GAS =
            EceraRegistries.FLUIDS.register(
                    EceraIds.FLOWING_WATER_GAS,
                    () -> new ForgeFlowingFluid.Flowing(waterGasProps()));

    public static final RegistryObject<FlowingFluid> NATURAL_GAS =
            EceraRegistries.FLUIDS.register(
                    EceraIds.NATURAL_GAS,
                    () -> new ForgeFlowingFluid.Source(naturalGasProps()));
    public static final RegistryObject<FlowingFluid> FLOWING_NATURAL_GAS =
            EceraRegistries.FLUIDS.register(
                    EceraIds.FLOWING_NATURAL_GAS,
                    () -> new ForgeFlowingFluid.Flowing(naturalGasProps()));

    public static final RegistryObject<FlowingFluid> CULTURE_MEDIUM =
            EceraRegistries.FLUIDS.register(
                    EceraIds.CULTURE_MEDIUM,
                    () -> new ForgeFlowingFluid.Source(cultureMediumProps()));
    public static final RegistryObject<FlowingFluid> FLOWING_CULTURE_MEDIUM =
            EceraRegistries.FLUIDS.register(
                    EceraIds.FLOWING_CULTURE_MEDIUM,
                    () -> new ForgeFlowingFluid.Flowing(cultureMediumProps()));

    // ---- 3 Fluid Blocks (no BlockItems) ----
    public static final RegistryObject<LiquidBlock> WATER_GAS_BLOCK =
            EceraRegistries.BLOCKS.register(
                    EceraIds.WATER_GAS,
                    () ->
                            new LiquidBlock(
                                    WATER_GAS,
                                    BlockBehaviour.Properties.of(Material.WATER)
                                            .noCollission()
                                            .strength(100.0f)
                                            .noLootTable()
                                            .lightLevel(s -> EceraIds.WATER_GAS_LIGHT)));

    public static final RegistryObject<LiquidBlock> NATURAL_GAS_BLOCK =
            EceraRegistries.BLOCKS.register(
                    EceraIds.NATURAL_GAS,
                    () ->
                            new LiquidBlock(
                                    NATURAL_GAS,
                                    BlockBehaviour.Properties.of(Material.WATER)
                                            .noCollission()
                                            .strength(100.0f)
                                            .noLootTable()));

    public static final RegistryObject<LiquidBlock> CULTURE_MEDIUM_BLOCK =
            EceraRegistries.BLOCKS.register(
                    EceraIds.CULTURE_MEDIUM,
                    () ->
                            new LiquidBlock(
                                    CULTURE_MEDIUM,
                                    BlockBehaviour.Properties.of(Material.WATER)
                                            .noCollission()
                                            .strength(100.0f)
                                            .noLootTable()
                                            .lightLevel(s -> EceraIds.CULTURE_MEDIUM_LIGHT)));

    // ---- 3 Buckets ----
    public static final RegistryObject<Item> WATER_GAS_BUCKET =
            EceraRegistries.ITEMS.register(
                    EceraIds.WATER_GAS_BUCKET,
                    () ->
                            new BucketItem(
                                    WATER_GAS,
                                    EceraRegistries.tabItemProperties()
                                            .craftRemainder(Items.BUCKET)
                                            .stacksTo(1)));
    public static final RegistryObject<Item> NATURAL_GAS_BUCKET =
            EceraRegistries.ITEMS.register(
                    EceraIds.NATURAL_GAS_BUCKET,
                    () ->
                            new BucketItem(
                                    NATURAL_GAS,
                                    EceraRegistries.tabItemProperties()
                                            .craftRemainder(Items.BUCKET)
                                            .stacksTo(1)));
    public static final RegistryObject<Item> CULTURE_MEDIUM_BUCKET =
            EceraRegistries.ITEMS.register(
                    EceraIds.CULTURE_MEDIUM_BUCKET,
                    () ->
                            new BucketItem(
                                    CULTURE_MEDIUM,
                                    EceraRegistries.tabItemProperties()
                                            .craftRemainder(Items.BUCKET)
                                            .stacksTo(1)));

    // ---- 4 Named Fluid Cells (Biogas reuses mhera:biogas_cell) ----
    public static final RegistryObject<Item> WATER_GAS_CELL =
            EceraRegistries.ITEMS.register(
                    EceraIds.WATER_GAS_CELL, () -> new EceraNamedCellItem("gui.ecera.gas.water_gas"));
    public static final RegistryObject<Item> NATURAL_GAS_CELL =
            EceraRegistries.ITEMS.register(
                    EceraIds.NATURAL_GAS_CELL,
                    () -> new EceraNamedCellItem("gui.ecera.gas.natural_gas"));
    public static final RegistryObject<Item> CULTURE_MEDIUM_CELL =
            EceraRegistries.ITEMS.register(
                    EceraIds.CULTURE_MEDIUM_CELL,
                    () -> new EceraNamedCellItem("gui.ecera.gas.culture_medium"));
    public static final RegistryObject<Item> BASIC_CULTURE_MEDIUM_CELL =
            EceraRegistries.ITEMS.register(
                    EceraIds.BASIC_CULTURE_MEDIUM_CELL,
                    () -> new EceraNamedCellItem("gui.ecera.gas.culture_medium"));

    // ---- Seafloor Methane Ice Cluster ----
    public static final RegistryObject<Block> METHANE_ICE_CLUSTER =
            registerBlock(EceraIds.METHANE_ICE_CLUSTER, MethaneIceClusterBlock::new);

    // ---- 5 Gas & Biogas Machine Blocks ----
    public static final RegistryObject<Block> WATER_GAS_MACHINE =
            registerBlock(
                    EceraIds.WATER_GAS_MACHINE,
                    () ->
                            GasMachineBlock.powered(
                                    WaterGasMachineBlockEntity::new,
                                    GasRegistry.WATER_GAS_MACHINE_BE,
                                    "tooltip.ecera.water_gas_machine"));

    public static final RegistryObject<Item> PV_POWER_UPGRADE =
            EceraRegistries.ITEMS.register(
                    EceraIds.PV_POWER_UPGRADE_PATH,
                    () ->
                            new Item(
                                    EceraRegistries.tabItemProperties()
                                            .stacksTo(
                                                    EceraConfigDefaults
                                                            .WATER_GAS_SOLAR_UPGRADE_MAX_EFFECTIVE)) {
                                @Override
                                public void appendHoverText(
                                        ItemStack stack,
                                        @Nullable Level level,
                                        List<Component> tooltip,
                                        TooltipFlag flag) {
                                    tooltip.add(
                                            Component.translatable("tooltip.ecera.pv_power_upgrade")
                                                    .withStyle(ChatFormatting.GRAY));
                                }
                            });

    public static final RegistryObject<Block> GAS_FURNACE =
            registerBlock(
                    EceraIds.GAS_FURNACE,
                    () ->
                            new GasMachineBlock<>(
                                    GasFurnaceBlockEntity::new,
                                    GasRegistry.GAS_FURNACE_BE,
                                    "tooltip.ecera.gas_furnace"));

    public static final RegistryObject<Block> GAS_GENERATOR =
            registerBlock(
                    EceraIds.GAS_GENERATOR,
                    () ->
                            GasMachineBlock.powered(
                                    GasGeneratorBlockEntity::new,
                                    GasRegistry.GAS_GENERATOR_BE,
                                    "tooltip.ecera.gas_generator"));

    public static final RegistryObject<Block> CULTURE_INCUBATOR =
            registerBlock(
                    EceraIds.CULTURE_INCUBATOR,
                    () ->
                            GasMachineBlock.powered(
                                    CultureIncubatorBlockEntity::new,
                                    GasRegistry.CULTURE_INCUBATOR_BE,
                                    "tooltip.ecera.culture_incubator"));

    public static final RegistryObject<Block> ORGANIC_FERMENTER =
            registerBlock(
                    EceraIds.ORGANIC_FERMENTER,
                    () ->
                            GasMachineBlock.powered(
                                    OrganicFermenterBlockEntity::new,
                                    GasRegistry.ORGANIC_FERMENTER_BE,
                                    "tooltip.ecera.organic_fermenter"));

    // ---- 5 Block Entities ----
    public static final RegistryObject<BlockEntityType<WaterGasMachineBlockEntity>>
            WATER_GAS_MACHINE_BE =
                    EceraRegistries.BLOCK_ENTITIES.register(
                            EceraIds.WATER_GAS_MACHINE,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    WaterGasMachineBlockEntity::new,
                                                    WATER_GAS_MACHINE.get())
                                            .build(null));

    public static final RegistryObject<BlockEntityType<GasFurnaceBlockEntity>> GAS_FURNACE_BE =
            EceraRegistries.BLOCK_ENTITIES.register(
                    EceraIds.GAS_FURNACE,
                    () ->
                            BlockEntityType.Builder.of(
                                            GasFurnaceBlockEntity::new, GAS_FURNACE.get())
                                    .build(null));

    public static final RegistryObject<BlockEntityType<GasGeneratorBlockEntity>> GAS_GENERATOR_BE =
            EceraRegistries.BLOCK_ENTITIES.register(
                    EceraIds.GAS_GENERATOR,
                    () ->
                            BlockEntityType.Builder.of(
                                            GasGeneratorBlockEntity::new, GAS_GENERATOR.get())
                                    .build(null));

    public static final RegistryObject<BlockEntityType<CultureIncubatorBlockEntity>>
            CULTURE_INCUBATOR_BE =
                    EceraRegistries.BLOCK_ENTITIES.register(
                            EceraIds.CULTURE_INCUBATOR,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    CultureIncubatorBlockEntity::new,
                                                    CULTURE_INCUBATOR.get())
                                            .build(null));

    public static final RegistryObject<BlockEntityType<OrganicFermenterBlockEntity>>
            ORGANIC_FERMENTER_BE =
                    EceraRegistries.BLOCK_ENTITIES.register(
                            EceraIds.ORGANIC_FERMENTER,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    OrganicFermenterBlockEntity::new,
                                                    ORGANIC_FERMENTER.get())
                                            .build(null));

    // ---- 5 Menus ----
    public static final RegistryObject<MenuType<WaterGasMachineMenu>> WATER_GAS_MACHINE_MENU =
            EceraRegistries.MENUS.register(
                    EceraIds.WATER_GAS_MACHINE,
                    () -> IForgeMenuType.create(WaterGasMachineMenu::new));
    public static final RegistryObject<MenuType<GasFurnaceMenu>> GAS_FURNACE_MENU =
            EceraRegistries.MENUS.register(
                    EceraIds.GAS_FURNACE, () -> IForgeMenuType.create(GasFurnaceMenu::new));
    public static final RegistryObject<MenuType<GasGeneratorMenu>> GAS_GENERATOR_MENU =
            EceraRegistries.MENUS.register(
                    EceraIds.GAS_GENERATOR, () -> IForgeMenuType.create(GasGeneratorMenu::new));
    public static final RegistryObject<MenuType<CultureIncubatorMenu>> CULTURE_INCUBATOR_MENU =
            EceraRegistries.MENUS.register(
                    EceraIds.CULTURE_INCUBATOR,
                    () -> IForgeMenuType.create(CultureIncubatorMenu::new));
    public static final RegistryObject<MenuType<OrganicFermenterMenu>> ORGANIC_FERMENTER_MENU =
            EceraRegistries.MENUS.register(
                    EceraIds.ORGANIC_FERMENTER,
                    () -> IForgeMenuType.create(OrganicFermenterMenu::new));

    private GasRegistry() {}

    public static void bootstrap() {}

    private static ForgeFlowingFluid.Properties waterGasProps() {
        return new ForgeFlowingFluid.Properties(WATER_GAS_TYPE, WATER_GAS, FLOWING_WATER_GAS)
                .slopeFindDistance(3)
                .levelDecreasePerBlock(2)
                .block(WATER_GAS_BLOCK)
                .bucket(WATER_GAS_BUCKET);
    }

    private static ForgeFlowingFluid.Properties naturalGasProps() {
        return new ForgeFlowingFluid.Properties(NATURAL_GAS_TYPE, NATURAL_GAS, FLOWING_NATURAL_GAS)
                .slopeFindDistance(3)
                .levelDecreasePerBlock(2)
                .block(NATURAL_GAS_BLOCK)
                .bucket(NATURAL_GAS_BUCKET);
    }

    private static ForgeFlowingFluid.Properties cultureMediumProps() {
        return new ForgeFlowingFluid.Properties(
                        CULTURE_MEDIUM_TYPE, CULTURE_MEDIUM, FLOWING_CULTURE_MEDIUM)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .block(CULTURE_MEDIUM_BLOCK)
                .bucket(CULTURE_MEDIUM_BUCKET);
    }

    private static RegistryObject<Block> registerBlock(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = EceraRegistries.BLOCKS.register(name, factory);
        EceraRegistries.ITEMS.register(
                name, () -> new BlockItem(block.get(), EceraRegistries.tabItemProperties()));
        return block;
    }
}
