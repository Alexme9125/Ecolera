package com.ecolera.ecera.solar;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.config.EceraConfigDefaults;
import com.ecolera.ecera.common.solar.MolecularTransformerRecipeDefinition;
import com.ecolera.ecera.common.solar.MolecularTransformerRegistry;
import com.ecolera.ecera.common.solar.SolarHelmetSpec;
import com.ecolera.ecera.kinetic.IridiumRotorItem;
import com.ecolera.ecera.rules.RuleItems;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachinePorts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** NeoForge 1.21.1 platform bindings for {@link SolarKineticModule}. */
public final class SolarPlatform {

    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, Ecolera.MOD_ID);

    private static final Map<SolarHelmetSpec, DeferredHolder<ArmorMaterial, ArmorMaterial>>
            HELMET_MATERIALS = new HashMap<>();

    static {
        HELMET_MATERIALS.put(
                SolarHelmetSpec.ADVANCED,
                ARMOR_MATERIALS.register(
                        "advanced_solar", () -> helmetMaterial("advanced_solar", false)));
        HELMET_MATERIALS.put(
                SolarHelmetSpec.HYBRID,
                ARMOR_MATERIALS.register(
                        "hybrid_solar", () -> helmetMaterial("hybrid_solar", true)));
        HELMET_MATERIALS.put(
                SolarHelmetSpec.ULTIMATE_HYBRID,
                ARMOR_MATERIALS.register(
                        "ultimate_hybrid_solar",
                        () -> helmetMaterial("ultimate_hybrid_solar", true)));
    }

    private SolarPlatform() {}

    private static ArmorMaterial helmetMaterial(String name, boolean dyeable) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Ecolera.MOD_ID, name);
        List<ArmorMaterial.Layer> layers =
                dyeable
                        ? List.of(
                                new ArmorMaterial.Layer(id, "", true),
                                new ArmorMaterial.Layer(id, "_overlay", false))
                        : List.of(new ArmorMaterial.Layer(id));
        return new ArmorMaterial(
                Map.of(),
                10,
                SoundEvents.ARMOR_EQUIP_DIAMOND,
                () -> Ingredient.EMPTY,
                layers,
                0.0F,
                0.0F);
    }

    public static void registerArmorMaterials(IEventBus modBus) {
        ARMOR_MATERIALS.register(modBus);
    }

    public static boolean isClient(Level level) {
        return level.isClientSide;
    }

    public static boolean isDay(Level level) {
        return level.isDay();
    }

    public static Item findItem(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
    }

    public static boolean isInItemTag(ItemStack stack, String tagId) {
        if (stack == null || stack.isEmpty() || tagId == null || tagId.isEmpty()) {
            return false;
        }
        ResourceLocation rl = ResourceLocation.tryParse(tagId);
        return rl != null && stack.is(TagKey.create(Registries.ITEM, rl));
    }

    public static ItemStack firstItemInTag(String tagId, int count) {
        ResourceLocation rl = ResourceLocation.tryParse(tagId);
        if (rl == null) {
            return ItemStack.EMPTY;
        }
        TagKey<Item> key = TagKey.create(Registries.ITEM, rl);
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(key)) {
            Item item = holder.value();
            if (item != Items.AIR) {
                return new ItemStack(item, Math.max(1, count));
            }
        }
        return ItemStack.EMPTY;
    }

    public static List<ItemStack> allItemsInTag(String tagId, int count) {
        ResourceLocation rl = ResourceLocation.tryParse(tagId);
        if (rl == null) {
            return List.of();
        }
        TagKey<Item> key = TagKey.create(Registries.ITEM, rl);
        var result = new ArrayList<ItemStack>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(key)) {
            Item item = holder.value();
            if (item != Items.AIR) {
                result.add(new ItemStack(item, Math.max(1, count)));
            }
        }
        return result;
    }

    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(
            String path) {
        return new CustomPacketPayload.Type<>(
                ResourceLocation.fromNamespaceAndPath(Ecolera.MOD_ID, path));
    }

    public static AttributeModifier armorModifier(String path, double amount) {
        return new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath(Ecolera.MOD_ID, path),
                amount,
                AttributeModifier.Operation.ADD_VALUE);
    }

    public static <T extends Block> DeferredBlock<T> registerBlock(
            DeferredRegister.Blocks blocks,
            String path,
            Function<BlockBehaviour.Properties, T> factory,
            Supplier<BlockBehaviour.Properties> props) {
        return blocks.registerBlock(path, factory, props.get());
    }

    /** Applies the same block-item display name convention as the platform registrar. */
    public static DeferredItem<BlockItem> registerWorldBlockItem(
            DeferredRegister.Items items, String path, java.util.function.Supplier<? extends Block> block) {
        return items.registerItem(path, props -> RuleItems.block(path, block.get(), props));
    }

    public static DeferredItem<Item> registerSimpleItem(DeferredRegister.Items items, String path) {
        return items.registerSimpleItem(path, new Item.Properties());
    }

    public static DeferredItem<IridiumRotorItem> registerIridiumRotor(
            DeferredRegister.Items items, String path) {
        return items.registerItem(
                path,
                IridiumRotorItem::new,
                new Item.Properties()
                        .stacksTo(1)
                        .durability(EceraConfigDefaults.IRIDIUM_ROTOR_MAX_DURABILITY));
    }

    public static DeferredItem<IrradiantUraniumRodItem> registerIrradiantUraniumRod(
            DeferredRegister.Items items, String path) {
        return items.registerItem(
                path, IrradiantUraniumRodItem::new, new Item.Properties().stacksTo(1));
    }

    public static DeferredItem<SolarHelmetItem> registerHelmet(
            DeferredRegister.Items items, String path, SolarHelmetSpec spec) {
        return items.registerItem(
                path,
                props -> new SolarHelmetItem(spec, HELMET_MATERIALS.get(spec), props),
                new Item.Properties().stacksTo(1));
    }

    public static <T extends BlockEntity> BlockEntityType<T> createBlockEntityType(
            BlockEntityType.BlockEntitySupplier<T> factory, Block... blocks) {
        return BlockEntityType.Builder.of(factory, blocks).build(null);
    }

    public static <T extends net.minecraft.world.item.crafting.Recipe<?>>
            RecipeType<T> createRecipeType(String path) {
        return RecipeType.simple(ResourceLocation.fromNamespaceAndPath(Ecolera.MOD_ID, path));
    }

    public static RecipeSerializer<MolecularTransformerRecipe>
            createMolecularTransformerSerializer() {
        return new MolecularTransformerRecipe.Serializer();
    }

    public static RecipeSerializer<SolarHelmetUpgradeRecipe> createSolarHelmetUpgradeSerializer() {
        return new SolarHelmetUpgradeRecipe.Serializer();
    }

    public static void registerPayloads(IEventBus modBus) {
        modBus.addListener(
                RegisterPayloadHandlersEvent.class,
                event -> {
                    var registrar =
                            event.registrar("4").executesOn(HandlerThread.MAIN);
                    registrar.playToServer(
                            QuantumGeneratorButtonPayload.TYPE,
                            QuantumGeneratorButtonPayload.STREAM_CODEC,
                            QuantumGeneratorButtonPayload::handleServer);
                });
    }

    public static void registerCapabilities(IEventBus modBus) {
        modBus.addListener(
                RegisterCapabilitiesEvent.class,
                event -> {
                    event.registerBlockEntity(
                            Capabilities.EnergyStorage.BLOCK,
                            SolarKineticModule.KINETIC_GENERATOR_BE.get(),
                            (be, side) ->
                                    be
                                                    instanceof
                                                    com.ecolera.ecera.kinetic
                                                                    .IntegratedKineticBlockEntity
                                                            generator
                                            ? com.machinera.mhera.access.MachinePorts.energy(
                                                    generator, side)
                                            : null);
                    event.registerBlockEntity(
                            Capabilities.EnergyStorage.BLOCK,
                            com.ecolera.ecera.dynamo.DynamoRegistry.TYPE.get(),
                            (be, side) -> com.machinera.mhera.access.MachinePorts.energy(be, side));
                    event.registerBlockEntity(
                            Capabilities.EnergyStorage.BLOCK,
                            SolarKineticModule.SOLAR_PANEL_BE.get(),
                            (be, side) -> com.machinera.mhera.access.MachinePorts.energy(be, side));
                    event.registerBlockEntity(
                            Capabilities.EnergyStorage.BLOCK,
                            SolarKineticModule.QUANTUM_GENERATOR_BE.get(),
                            (be, side) -> com.machinera.mhera.access.MachinePorts.energy(be, side));
                    event.registerBlockEntity(
                            Capabilities.EnergyStorage.BLOCK,
                            SolarKineticModule.MOLECULAR_TRANSFORMER_BE.get(),
                            (be, side) -> com.machinera.mhera.access.MachinePorts.energy(be, side));
                    event.registerBlockEntity(
                            Capabilities.ItemHandler.BLOCK,
                            SolarKineticModule.SOLAR_PANEL_BE.get(),
                            (be, side) -> wrapWorldly(be, side));
                    event.registerBlockEntity(
                            Capabilities.ItemHandler.BLOCK,
                            SolarKineticModule.MOLECULAR_TRANSFORMER_BE.get(),
                            (be, side) -> wrapWorldly(be, side));
                    event.registerBlockEntity(
                            Capabilities.ItemHandler.BLOCK,
                            SolarKineticModule.KINETIC_GENERATOR_BE.get(),
                            (be, side) -> wrapWorldly(be, side));
                });
    }

    private static net.neoforged.neoforge.items.IItemHandler wrapWorldly(
            BlockEntity be, Direction side) {
        if (!(be instanceof WorldlyContainer container) || !MachineAccess.connects(be, side)) {
            return null;
        }
        return MachinePorts.item(
                be, side, new SidedInvWrapper(container, side == null ? Direction.UP : side));
    }

    public static void registerRecipeSyncAndFilter(IEventBus gameBus) {
        gameBus.addListener(
                ServerStartedEvent.class, event -> filterDisabledRecipes(event.getServer()));
        gameBus.addListener(
                OnDatapackSyncEvent.class,
                event -> {
                    if (event.getPlayer() == null) {
                        filterDisabledRecipes(event.getPlayerList().getServer());
                    }
                });
    }

    private static void filterDisabledRecipes(MinecraftServer server) {
        if (server == null) {
            return;
        }
        var manager = server.getRecipeManager();
        var current = manager.getRecipes();
        List<RecipeHolder<?>> filtered = new ArrayList<>(current.size());
        boolean removedAny = false;
        for (RecipeHolder<?> holder : current) {
            if (SolarConfigRecipeCondition.isRecipeDisabledByConfig(holder.id().toString())) {
                removedAny = true;
            } else {
                filtered.add(holder);
            }
        }
        if (removedAny) {
            manager.replaceRecipes(filtered);
        }
    }

    public static SolarKineticModule.MatchedMtRecipe findMolecularTransformerRecipe(
            ServerLevel level, ItemStack input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        var type = SolarKineticModule.MOLECULAR_TRANSFORMER_RECIPE_TYPE.get();
        for (RecipeHolder<MolecularTransformerRecipe> holder :
                level.getRecipeManager().getAllRecipesFor(type)) {
            MolecularTransformerRecipe recipe = holder.value();
            if (recipe.matchesStack(input)) {
                return new SolarKineticModule.MatchedMtRecipe(holder.id().toString(), recipe);
            }
        }
        for (SolarKineticModule.MatchedMtRecipe addon : addonMolecularTransformerRecipes()) {
            if (addon.recipe().matchesStack(input)) {
                return addon;
            }
        }
        return null;
    }

    public static List<SolarKineticModule.MatchedMtRecipe> allMolecularTransformerRecipes(
            Level level) {
        Map<String, SolarKineticModule.MatchedMtRecipe> byId = new LinkedHashMap<>();
        if (level != null) {
            var type = SolarKineticModule.MOLECULAR_TRANSFORMER_RECIPE_TYPE.get();
            for (RecipeHolder<MolecularTransformerRecipe> holder :
                    level.getRecipeManager().getAllRecipesFor(type)) {
                if (holder.value().isAvailable()) {
                    byId.put(
                            holder.id().toString(),
                            new SolarKineticModule.MatchedMtRecipe(
                                    holder.id().toString(), holder.value()));
                }
            }
        }
        for (SolarKineticModule.MatchedMtRecipe addon : addonMolecularTransformerRecipes()) {
            if (addon.recipe().isAvailable()) {
                byId.putIfAbsent(addon.id(), addon);
            }
        }
        return new ArrayList<>(byId.values());
    }

    private static List<SolarKineticModule.MatchedMtRecipe> addonMolecularTransformerRecipes() {
        List<MolecularTransformerRecipeDefinition> defs =
                MolecularTransformerRegistry.DEFAULT.addonRecipes();
        if (defs.isEmpty()) {
            return List.of();
        }
        var result = new ArrayList<SolarKineticModule.MatchedMtRecipe>(defs.size());
        for (MolecularTransformerRecipeDefinition def : defs) {
            if (def.hasRequiredMod() && !ModList.get().isLoaded(def.requiredMod())) {
                continue;
            }
            var recipe =
                    new MolecularTransformerRecipe(MolecularTransformerSpec.fromDefinition(def));
            result.add(new SolarKineticModule.MatchedMtRecipe(def.id(), recipe));
        }
        return result;
    }
}
