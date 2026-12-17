package com.ecolera.ecera.solar;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.kinetic.KineticMachineTier;
import com.ecolera.ecera.common.solar.SolarHelmetSpec;
import com.ecolera.ecera.common.solar.SolarTier;
import com.ecolera.ecera.kinetic.AdvancedKineticBlock;
import com.ecolera.ecera.kinetic.AdvancedKineticBlockEntity;
import com.ecolera.ecera.kinetic.AdvancedKineticMenu;
import com.ecolera.ecera.kinetic.IridiumRotorItem;
import com.ecolera.ecera.registry.EceraRegistries;
import com.ecolera.ecera.rules.RuleItems;
import java.util.function.Supplier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

/** Forge 1.19.2 registrations for ASP 2 (panels, helmets, MT, items) and Kinetic Generators. */
public final class SolarKineticRegistry {

    // ---- 4 Solar Panel Blocks ----
    public static final RegistryObject<Block> ADVANCED_SOLAR_PANEL =
            registerBlock(EceraIds.ADVANCED_SOLAR_PANEL, () -> new SolarPanelBlock(SolarTier.ADVANCED));
    public static final RegistryObject<Block> HYBRID_SOLAR_PANEL =
            registerBlock(EceraIds.HYBRID_SOLAR_PANEL, () -> new SolarPanelBlock(SolarTier.HYBRID));
    public static final RegistryObject<Block> ULTIMATE_HYBRID_SOLAR_PANEL =
            registerBlock(
                    EceraIds.ULTIMATE_HYBRID_SOLAR_PANEL,
                    () -> new SolarPanelBlock(SolarTier.ULTIMATE_HYBRID));
    public static final RegistryObject<Block> QUANTUM_SOLAR_PANEL =
            registerBlock(EceraIds.QUANTUM_SOLAR_PANEL, () -> new SolarPanelBlock(SolarTier.QUANTUM));

    // ---- Creative Quantum Generator & Molecular Transformer ----
    public static final RegistryObject<Block> QUANTUM_GENERATOR =
            registerBlock(EceraIds.QUANTUM_GENERATOR, QuantumGeneratorBlock::new);
    public static final RegistryObject<Block> MOLECULAR_TRANSFORMER =
            registerBlock(EceraIds.MOLECULAR_TRANSFORMER, MolecularTransformerBlock::new);

    // ---- Advanced Wind & Water Kinetic Generators ----
    public static final RegistryObject<Block> DURABLE_WIND_KINETIC =
            registerBlock(
                    EceraIds.DURABLE_WIND_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.wind(KineticMachineTier.DURABLE));
    public static final RegistryObject<Block> OVERCLOCKED_WIND_KINETIC =
            registerBlock(
                    EceraIds.OVERCLOCKED_WIND_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.wind(KineticMachineTier.OVERCLOCKED));
    public static final RegistryObject<Block> PRECISION_WIND_KINETIC =
            registerBlock(
                    EceraIds.PRECISION_WIND_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.wind(KineticMachineTier.PRECISION));
    public static final RegistryObject<Block> MAGLEV_WIND_KINETIC =
            registerBlock(
                    EceraIds.MAGLEV_WIND_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.wind(KineticMachineTier.MAGLEV));
    public static final RegistryObject<Block> QUANTUM_WIND_KINETIC =
            registerBlock(
                    EceraIds.QUANTUM_WIND_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.wind(KineticMachineTier.QUANTUM));
    public static final RegistryObject<Block> DURABLE_WATER_KINETIC =
            registerBlock(
                    EceraIds.DURABLE_WATER_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.water(KineticMachineTier.DURABLE));
    public static final RegistryObject<Block> OVERCLOCKED_WATER_KINETIC =
            registerBlock(
                    EceraIds.OVERCLOCKED_WATER_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.water(KineticMachineTier.OVERCLOCKED));
    public static final RegistryObject<Block> PRECISION_WATER_KINETIC =
            registerBlock(
                    EceraIds.PRECISION_WATER_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.water(KineticMachineTier.PRECISION));
    public static final RegistryObject<Block> MAGLEV_WATER_KINETIC =
            registerBlock(
                    EceraIds.MAGLEV_WATER_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.water(KineticMachineTier.MAGLEV));
    public static final RegistryObject<Block> QUANTUM_WATER_KINETIC =
            registerBlock(
                    EceraIds.QUANTUM_WATER_KINETIC_GENERATOR,
                    () -> AdvancedKineticBlock.water(KineticMachineTier.QUANTUM));

    // ---- 13 ASP Crafting Items (Uranium Ingot reuses mhera:uranium_ingot) ----
    public static final RegistryObject<Item> SUNNARIUM = registerSimpleItem(EceraIds.SUNNARIUM);
    public static final RegistryObject<Item> SUNNARIUM_PART =
            registerSimpleItem(EceraIds.SUNNARIUM_PART);
    public static final RegistryObject<Item> SUNNARIUM_ALLOY =
            registerSimpleItem(EceraIds.SUNNARIUM_ALLOY);
    public static final RegistryObject<Item> IRRADIANT_URANIUM =
            registerSimpleItem(EceraIds.IRRADIANT_URANIUM);
    public static final RegistryObject<Item> ENRICHED_SUNNARIUM =
            registerSimpleItem(EceraIds.ENRICHED_SUNNARIUM);
    public static final RegistryObject<Item> ENRICHED_SUNNARIUM_ALLOY =
            registerSimpleItem(EceraIds.ENRICHED_SUNNARIUM_ALLOY);
    public static final RegistryObject<Item> IRRADIANT_GLASS_PANE =
            registerSimpleItem(EceraIds.IRRADIANT_GLASS_PANE);
    public static final RegistryObject<Item> IRIDIUM_IRON_PLATE =
            registerSimpleItem(EceraIds.IRIDIUM_IRON_PLATE);
    public static final RegistryObject<Item> REINFORCED_IRIDIUM_IRON_PLATE =
            registerSimpleItem(EceraIds.REINFORCED_IRIDIUM_IRON_PLATE);
    public static final RegistryObject<Item> IRRADIANT_REINFORCED_PLATE =
            registerSimpleItem(EceraIds.IRRADIANT_REINFORCED_PLATE);
    public static final RegistryObject<Item> IRIDIUM_INGOT =
            registerSimpleItem(EceraIds.IRIDIUM_INGOT);
    public static final RegistryObject<Item> MT_CORE = registerSimpleItem(EceraIds.MT_CORE);
    public static final RegistryObject<Item> QUANTUM_CORE =
            EceraRegistries.ITEMS.register(EceraIds.QUANTUM_CORE, () -> RuleItems.core(EceraRegistries.tabItemProperties()));

    // ---- Late-Game Rotor & High-Flux Nuclear Fuel Rod ----
    public static final RegistryObject<Item> IRIDIUM_ROTOR =
            EceraRegistries.ITEMS.register(
                    EceraIds.IRIDIUM_ROTOR,
                    () ->
                            new IridiumRotorItem(
                                    EceraRegistries.tabItemProperties()
                                            .stacksTo(1)
                                            .durability(
                                                    EceraConfigDefaults
                                                            .IRIDIUM_ROTOR_MAX_DURABILITY)));
    public static final RegistryObject<Item> IRRADIANT_URANIUM_ROD =
            EceraRegistries.ITEMS.register(
                    EceraIds.IRRADIANT_URANIUM_ROD,
                    () ->
                            new IrradiantUraniumRodItem(
                                    EceraRegistries.tabItemProperties().stacksTo(1)));

    // ---- 3 Solar Helmets ----
    public static final RegistryObject<Item> ADVANCED_SOLAR_HELMET =
            EceraRegistries.ITEMS.register(
                    EceraIds.ADVANCED_SOLAR_HELMET,
                    () ->
                            new SolarHelmetItem(
                                    SolarArmorMaterials.ADVANCED_SOLAR,
                                    SolarHelmetSpec.ADVANCED,
                                    "advanced_solar"));
    public static final RegistryObject<Item> HYBRID_SOLAR_HELMET =
            EceraRegistries.ITEMS.register(
                    EceraIds.HYBRID_SOLAR_HELMET,
                    () ->
                            new DyeableSolarHelmetItem(
                                    SolarArmorMaterials.HYBRID_SOLAR,
                                    SolarHelmetSpec.HYBRID,
                                    "hybrid_solar"));
    public static final RegistryObject<Item> ULTIMATE_HYBRID_SOLAR_HELMET =
            EceraRegistries.ITEMS.register(
                    EceraIds.ULTIMATE_HYBRID_SOLAR_HELMET,
                    () ->
                            new DyeableSolarHelmetItem(
                                    SolarArmorMaterials.ULTIMATE_HYBRID_SOLAR,
                                    SolarHelmetSpec.ULTIMATE_HYBRID,
                                    "ultimate_hybrid_solar"));

    // ---- Block Entities ----
    public static final RegistryObject<BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL_BE =
            EceraRegistries.BLOCK_ENTITIES.register(
                    "solar_panel",
                    () ->
                            BlockEntityType.Builder.of(
                                            SolarPanelBlockEntity::new,
                                            ADVANCED_SOLAR_PANEL.get(),
                                            HYBRID_SOLAR_PANEL.get(),
                                            ULTIMATE_HYBRID_SOLAR_PANEL.get(),
                                            QUANTUM_SOLAR_PANEL.get())
                                    .build(null));

    public static final RegistryObject<BlockEntityType<QuantumGeneratorBlockEntity>>
            QUANTUM_GENERATOR_BE =
                    EceraRegistries.BLOCK_ENTITIES.register(
                            EceraIds.QUANTUM_GENERATOR,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    QuantumGeneratorBlockEntity::new,
                                                    QUANTUM_GENERATOR.get())
                                            .build(null));

    public static final RegistryObject<BlockEntityType<MolecularTransformerBlockEntity>>
            MOLECULAR_TRANSFORMER_BE =
                    EceraRegistries.BLOCK_ENTITIES.register(
                            EceraIds.MOLECULAR_TRANSFORMER,
                            () ->
                                    BlockEntityType.Builder.of(
                                                    MolecularTransformerBlockEntity::new,
                                                    MOLECULAR_TRANSFORMER.get())
                                            .build(null));

    public static final RegistryObject<BlockEntityType<AdvancedKineticBlockEntity>>
            ADVANCED_KINETIC_BE =
                    EceraRegistries.BLOCK_ENTITIES.register(
                            "advanced_kinetic_generator",
                            () ->
                                    BlockEntityType.Builder.of(
                                                    AdvancedKineticBlock::createEntity,
                                                    DURABLE_WIND_KINETIC.get(),
                                                    OVERCLOCKED_WIND_KINETIC.get(),
                                                    PRECISION_WIND_KINETIC.get(),
                                                    MAGLEV_WIND_KINETIC.get(),
                                                    QUANTUM_WIND_KINETIC.get(),
                                                    DURABLE_WATER_KINETIC.get(),
                                                    OVERCLOCKED_WATER_KINETIC.get(),
                                                    PRECISION_WATER_KINETIC.get(),
                                                    MAGLEV_WATER_KINETIC.get(),
                                                    QUANTUM_WATER_KINETIC.get())
                                            .build(null));

    // ---- Menus ----
    public static final RegistryObject<MenuType<SolarPanelMenu>> SOLAR_PANEL_MENU =
            EceraRegistries.MENUS.register(
                    "solar_panel", () -> IForgeMenuType.create(SolarPanelMenu::new));
    public static final RegistryObject<MenuType<QuantumGeneratorMenu>> QUANTUM_GENERATOR_MENU =
            EceraRegistries.MENUS.register(
                    EceraIds.QUANTUM_GENERATOR,
                    () -> IForgeMenuType.create(QuantumGeneratorMenu::new));
    public static final RegistryObject<MenuType<MolecularTransformerMenu>>
            MOLECULAR_TRANSFORMER_MENU =
                    EceraRegistries.MENUS.register(
                            EceraIds.MOLECULAR_TRANSFORMER,
                            () -> IForgeMenuType.create(MolecularTransformerMenu::new));
    public static final RegistryObject<MenuType<AdvancedKineticMenu>> ADVANCED_KINETIC_MENU =
            EceraRegistries.MENUS.register(
                    "advanced_kinetic_generator",
                    () -> IForgeMenuType.create(AdvancedKineticMenu::new));

    // ---- Molecular Transformer Recipe Type & Serializer ----
    public static final RegistryObject<RecipeType<MolecularTransformerRecipe>> MT_RECIPE_TYPE =
            EceraRegistries.RECIPE_TYPES.register(
                    EceraIds.RECIPE_MOLECULAR_TRANSFORMER,
                    () -> RecipeType.simple(EceraBridgePlatform.rl(EceraIds.RECIPE_MOLECULAR_TRANSFORMER)));

    public static final RegistryObject<RecipeSerializer<MolecularTransformerRecipe>>
            MT_RECIPE_SERIALIZER =
                    EceraRegistries.RECIPE_SERIALIZERS.register(
                            EceraIds.RECIPE_MOLECULAR_TRANSFORMER,
                            MolecularTransformerRecipe.Serializer::new);

    public static final RegistryObject<RecipeSerializer<SolarHelmetUpgradeRecipe>>
            SOLAR_HELMET_UPGRADE_SERIALIZER =
                    EceraRegistries.RECIPE_SERIALIZERS.register(
                            "solar_helmet_upgrade",
                            SolarHelmetUpgradeRecipe.Serializer::new);

    private SolarKineticRegistry() {}

    /** Ensures class initialization so all registry entries are queued before bus registration. */
    public static void bootstrap() {}

    private static RegistryObject<Block> registerBlock(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = EceraRegistries.BLOCKS.register(name, factory);
        EceraRegistries.ITEMS.register(
                name, () -> RuleItems.block(name, block.get(), EceraRegistries.tabItemProperties()));
        return block;
    }

    private static RegistryObject<Item> registerSimpleItem(String name) {
        return EceraRegistries.ITEMS.register(name, () -> new Item(EceraRegistries.tabItemProperties()));
    }
}
