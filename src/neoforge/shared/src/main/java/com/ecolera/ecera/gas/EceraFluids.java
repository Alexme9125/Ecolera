package com.ecolera.ecera.gas;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.giant.GiantGasClientPlatform;
import com.ecolera.ecera.giant.GiantGasPlatform;
import com.machinera.mhera.logistics.CellItem;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers Ecolera's 3 new fluids ({@code water_gas}, {@code natural_gas}, {@code
 * culture_medium}), their flowing states, liquid blocks, buckets, client fluid appearance, and all
 * 4 named Machinera-compatible fluid cells ({@link CellItem}). Biogas cells reuse {@code
 * mhera:biogas_cell} directly.
 */
public final class EceraFluids {

    private static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Ecolera.MOD_ID);
    private static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, Ecolera.MOD_ID);
    private static final DeferredRegister.Blocks FLUID_BLOCKS =
            DeferredRegister.createBlocks(Ecolera.MOD_ID);
    private static final DeferredRegister.Items FLUID_ITEMS =
            DeferredRegister.createItems(Ecolera.MOD_ID);

    // ---- Water Gas ----
    public static final DeferredHolder<FluidType, FluidType> WATER_GAS_TYPE =
            registerFluidType(
                    EceraIds.WATER_GAS,
                    EceraIds.WATER_GAS_DENSITY,
                    EceraIds.WATER_GAS_VISCOSITY,
                    EceraIds.WATER_GAS_TEMPERATURE,
                    EceraIds.WATER_GAS_LIGHT);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> WATER_GAS_SOURCE =
            FLUIDS.register(
                    EceraIds.WATER_GAS,
                    () -> new BaseFlowingFluid.Source(waterGasProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> WATER_GAS_FLOWING =
            FLUIDS.register(
                    EceraIds.FLOWING_WATER_GAS,
                    () -> new BaseFlowingFluid.Flowing(waterGasProperties()));
    public static final DeferredBlock<LiquidBlock> WATER_GAS_BLOCK =
            registerLiquidBlock(EceraIds.WATER_GAS, WATER_GAS_SOURCE, EceraIds.WATER_GAS_LIGHT);
    public static final DeferredHolder<Item, BucketItem> WATER_GAS_BUCKET =
            registerBucket(EceraIds.WATER_GAS_BUCKET, WATER_GAS_SOURCE, true);

    // ---- Natural Gas ----
    public static final DeferredHolder<FluidType, FluidType> NATURAL_GAS_TYPE =
            registerFluidType(
                    EceraIds.NATURAL_GAS,
                    EceraIds.NATURAL_GAS_DENSITY,
                    EceraIds.NATURAL_GAS_VISCOSITY,
                    EceraIds.NATURAL_GAS_TEMPERATURE,
                    EceraIds.NATURAL_GAS_LIGHT);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> NATURAL_GAS_SOURCE =
            FLUIDS.register(
                    EceraIds.NATURAL_GAS,
                    () -> new BaseFlowingFluid.Source(naturalGasProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> NATURAL_GAS_FLOWING =
            FLUIDS.register(
                    EceraIds.FLOWING_NATURAL_GAS,
                    () -> new BaseFlowingFluid.Flowing(naturalGasProperties()));
    public static final DeferredBlock<LiquidBlock> NATURAL_GAS_BLOCK =
            registerLiquidBlock(EceraIds.NATURAL_GAS, NATURAL_GAS_SOURCE, EceraIds.NATURAL_GAS_LIGHT);
    public static final DeferredHolder<Item, BucketItem> NATURAL_GAS_BUCKET =
            registerBucket(EceraIds.NATURAL_GAS_BUCKET, NATURAL_GAS_SOURCE, true);

    // ---- Culture Medium ----
    public static final DeferredHolder<FluidType, FluidType> CULTURE_MEDIUM_TYPE =
            registerFluidType(
                    EceraIds.CULTURE_MEDIUM,
                    EceraIds.CULTURE_MEDIUM_DENSITY,
                    EceraIds.CULTURE_MEDIUM_VISCOSITY,
                    EceraIds.CULTURE_MEDIUM_TEMPERATURE,
                    EceraIds.CULTURE_MEDIUM_LIGHT);
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> CULTURE_MEDIUM_SOURCE =
            FLUIDS.register(
                    EceraIds.CULTURE_MEDIUM,
                    () -> new BaseFlowingFluid.Source(cultureMediumProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> CULTURE_MEDIUM_FLOWING =
            FLUIDS.register(
                    EceraIds.FLOWING_CULTURE_MEDIUM,
                    () -> new BaseFlowingFluid.Flowing(cultureMediumProperties()));
    public static final DeferredBlock<LiquidBlock> CULTURE_MEDIUM_BLOCK =
            registerLiquidBlock(
                    EceraIds.CULTURE_MEDIUM, CULTURE_MEDIUM_SOURCE, EceraIds.CULTURE_MEDIUM_LIGHT);
    public static final DeferredHolder<Item, BucketItem> CULTURE_MEDIUM_BUCKET =
            registerBucket(EceraIds.CULTURE_MEDIUM_BUCKET, CULTURE_MEDIUM_SOURCE, false);

    // ---- 4 Named Fluid Cells (Machinera CellItem::new; Biogas reuses mhera:biogas_cell) ----
    public static final DeferredHolder<Item, CellItem> WATER_GAS_CELL =
            FLUID_ITEMS.registerItem(EceraIds.WATER_GAS_CELL, CellItem::new);
    public static final DeferredHolder<Item, CellItem> NATURAL_GAS_CELL =
            FLUID_ITEMS.registerItem(EceraIds.NATURAL_GAS_CELL, CellItem::new);
    public static final DeferredHolder<Item, CellItem> CULTURE_MEDIUM_CELL =
            FLUID_ITEMS.registerItem(EceraIds.CULTURE_MEDIUM_CELL, CellItem::new);
    public static final DeferredHolder<Item, CellItem> BASIC_CULTURE_MEDIUM_CELL =
            FLUID_ITEMS.registerItem(EceraIds.BASIC_CULTURE_MEDIUM_CELL, CellItem::new);

    public static final List<EceraFluidSpec> ALL_SPECS =
            List.of(
                    new EceraFluidSpec(
                            EceraIds.WATER_GAS,
                            "block/fluid/water_gas_still",
                            "block/fluid/water_gas_flow",
                            EceraIds.WATER_GAS_DENSITY,
                            EceraIds.WATER_GAS_VISCOSITY,
                            EceraIds.WATER_GAS_TEMPERATURE,
                            EceraIds.WATER_GAS_LIGHT,
                            EceraIds.WATER_GAS_TINT_ARGB,
                            WATER_GAS_TYPE,
                            WATER_GAS_SOURCE,
                            WATER_GAS_FLOWING),
                    new EceraFluidSpec(
                            EceraIds.NATURAL_GAS,
                            "block/fluid/natural_gas_still",
                            "block/fluid/natural_gas_flow",
                            EceraIds.NATURAL_GAS_DENSITY,
                            EceraIds.NATURAL_GAS_VISCOSITY,
                            EceraIds.NATURAL_GAS_TEMPERATURE,
                            EceraIds.NATURAL_GAS_LIGHT,
                            EceraIds.NATURAL_GAS_TINT_ARGB,
                            NATURAL_GAS_TYPE,
                            NATURAL_GAS_SOURCE,
                            NATURAL_GAS_FLOWING),
                    new EceraFluidSpec(
                            EceraIds.CULTURE_MEDIUM,
                            "block/fluid/culture_medium_still",
                            "block/fluid/culture_medium_flow",
                            EceraIds.CULTURE_MEDIUM_DENSITY,
                            EceraIds.CULTURE_MEDIUM_VISCOSITY,
                            EceraIds.CULTURE_MEDIUM_TEMPERATURE,
                            EceraIds.CULTURE_MEDIUM_LIGHT,
                            EceraIds.CULTURE_MEDIUM_TINT_ARGB,
                            CULTURE_MEDIUM_TYPE,
                            CULTURE_MEDIUM_SOURCE,
                            CULTURE_MEDIUM_FLOWING));

    private EceraFluids() {}

    /** Registers all fluid types, fluids, liquid blocks, buckets, named cells, and client fluid visuals. */
    public static void register(IEventBus modBus, Dist dist) {
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        FLUID_BLOCKS.register(modBus);
        FLUID_ITEMS.register(modBus);
        modBus.addListener(
                RegisterCapabilitiesEvent.class,
                event -> GasBucketItem.registerCapabilities(
                        event, WATER_GAS_BUCKET.get(), NATURAL_GAS_BUCKET.get()));
        if (dist == Dist.CLIENT) {
            GiantGasClientPlatform.registerFluidClientExtensions(modBus, ALL_SPECS);
        }
    }

    private static DeferredHolder<FluidType, FluidType> registerFluidType(
            String path, int density, int viscosity, int temp, int light) {
        return FLUID_TYPES.register(
                path,
                () ->
                        new FluidType(
                                FluidType.Properties.create()
                                        .descriptionId("fluid_type.ecera." + path)
                                        .density(density)
                                        .viscosity(viscosity)
                                        .temperature(temp)
                                        .lightLevel(light)));
    }

    private static DeferredBlock<LiquidBlock> registerLiquidBlock(
            String path,
            DeferredHolder<Fluid, BaseFlowingFluid.Source> source,
            int lightLevel) {
        return FLUID_BLOCKS.registerBlock(
                path,
                props ->
                        new LiquidBlock(
                                source.get(),
                                GiantGasPlatform.fluidNonSolid(props)
                                        .noLootTable()
                                        .liquid()
                                        .replaceable()
                                        .strength(100.0F)
                                        .lightLevel(s -> lightLevel)));
    }

    private static DeferredHolder<Item, BucketItem> registerBucket(
            String path, DeferredHolder<Fluid, BaseFlowingFluid.Source> source, boolean gas) {
        return FLUID_ITEMS.registerItem(
                path,
                props -> {
                    props.stacksTo(1).craftRemainder(Items.BUCKET);
                    return gas ? new GasBucketItem(source.get(), props) : new BucketItem(source.get(), props);
                });
    }

    private static BaseFlowingFluid.Properties waterGasProperties() {
        return new BaseFlowingFluid.Properties(WATER_GAS_TYPE, WATER_GAS_SOURCE, WATER_GAS_FLOWING)
                .bucket(WATER_GAS_BUCKET)
                .tickRate(4);
    }

    private static BaseFlowingFluid.Properties naturalGasProperties() {
        return new BaseFlowingFluid.Properties(
                        NATURAL_GAS_TYPE, NATURAL_GAS_SOURCE, NATURAL_GAS_FLOWING)
                .bucket(NATURAL_GAS_BUCKET)
                .tickRate(3);
    }

    private static BaseFlowingFluid.Properties cultureMediumProperties() {
        return new BaseFlowingFluid.Properties(
                        CULTURE_MEDIUM_TYPE, CULTURE_MEDIUM_SOURCE, CULTURE_MEDIUM_FLOWING)
                .block(CULTURE_MEDIUM_BLOCK)
                .bucket(CULTURE_MEDIUM_BUCKET)
                .tickRate(8);
    }
}
