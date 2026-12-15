package com.ecolera.ecera.giant;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.gas.ResolvedGasFuel;
import com.ecolera.ecera.gas.GasDatapackLoader;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.access.MachinePorts;
import com.machinera.mhera.access.ProcessingItemPort;
import com.machinera.mhera.access.ProcessingSlots;
import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.zip.ZipFile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** NeoForge 1.21.1 platform bindings for {@code com.ecolera.ecera.giant} and {@code com.ecolera.ecera.gas}. */
public final class GiantGasPlatform {

    private static final String NETWORK_VERSION = "4";

    private GiantGasPlatform() {}

    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(
            String path) {
        return new CustomPacketPayload.Type<>(
                ResourceLocation.fromNamespaceAndPath(Ecolera.MOD_ID, path));
    }

    public static <T extends Block> DeferredBlock<T> registerBlock(
            DeferredRegister.Blocks blocks,
            String path,
            Function<BlockBehaviour.Properties, T> factory,
            Supplier<BlockBehaviour.Properties> properties) {
        return blocks.registerBlock(path, factory, properties.get());
    }

    public static <T extends Item> DeferredHolder<Item, T> registerItem(
            DeferredRegister.Items items,
            String path,
            Function<Item.Properties, T> factory,
            Supplier<Item.Properties> properties) {
        return items.registerItem(path, factory, properties.get());
    }

    public static DeferredHolder<Item, Item> registerSimpleItem(
            DeferredRegister.Items items, String path) {
        return items.registerSimpleItem(path);
    }

    public static <T extends BlockEntity> BlockEntityType<T> blockEntityType(
            BlockEntityType.BlockEntitySupplier<T> factory, Block... blocks) {
        return BlockEntityType.Builder.of(factory, blocks).build(null);
    }

    public static BlockBehaviour.Properties fluidNonSolid(BlockBehaviour.Properties properties) {
        return properties.noCollission();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerCapabilities(
            IEventBus modBus, List<Supplier<? extends BlockEntityType<?>>> beTypes) {
        modBus.addListener(
                RegisterCapabilitiesEvent.class,
                event -> {
                    for (var supplier : beTypes) {
                        BlockEntityType type = supplier.get();
                        event.registerBlockEntity(
                                Capabilities.EnergyStorage.BLOCK,
                                type,
                                (be, side) -> be instanceof com.machinera.mhera.power.WorldPowerPort
                                        ? com.machinera.mhera.access.MachinePorts.energy(be, side) : null);
                        event.registerBlockEntity(
                                Capabilities.ItemHandler.BLOCK,
                                type,
                                (be, side) -> {
                                    if (!(be instanceof EceraCapabilityProvider provider)) {
                                        return null;
                                    }
                                    var slots = provider.itemCapabilitySlots(side);
                                    if (slots == null) {
                                        return null;
                                    }
                                    if (provider.usesMachineAccess()) {
                                        if (!MachineAccess.connects(be, side)) {
                                            return null;
                                        }
                                        return MachinePorts.item(
                                                be, side, new ProcessingItemPort(slots, side));
                                    }
                                    return new PortGatedItemHandler(
                                            provider,
                                            side,
                                            slots,
                                            new ProcessingItemPort(slots, side));
                                });
                        event.registerBlockEntity(
                                Capabilities.FluidHandler.BLOCK,
                                type,
                                (be, side) -> {
                                    if (!(be instanceof EceraCapabilityProvider provider)) {
                                        return null;
                                    }
                                    var view = provider.fluidCapabilityTank(side);
                                    if (view == null || view.tankCount() <= 0) {
                                        return null;
                                    }
                                    if (provider.usesMachineAccess()) {
                                        if (!MachineAccess.connects(be, side)) {
                                            return null;
                                        }
                                        return MachinePorts.fluid(be, side, new TankHandler(view));
                                    }
                                    return new TankHandler(view);
                                });
                    }
                });
    }

    public static <T extends CustomPacketPayload> void registerServerboundPayload(
            IEventBus modBus,
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler) {
        modBus.addListener(
                RegisterPayloadHandlersEvent.class,
                event -> {
                    var registrar =
                            event.registrar(NETWORK_VERSION).executesOn(HandlerThread.MAIN);
                    registrar.playToServer(type, codec, handler);
                });
    }

    public static Item findItem(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        var key = ResourceLocation.tryParse(id);
        return key == null ? null : BuiltInRegistries.ITEM.getOptional(key).orElse(null);
    }

    public static ItemStack itemStack(String id, int count) {
        if (count <= 0) {
            return ItemStack.EMPTY;
        }
        Item item = findItem(id);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    public static Fluid findFluid(String id) {
        if (id == null || id.isEmpty()) {
            return Fluids.EMPTY;
        }
        var key = ResourceLocation.tryParse(id);
        return key == null
                ? Fluids.EMPTY
                : BuiltInRegistries.FLUID.getOptional(key).orElse(Fluids.EMPTY);
    }

    public static FluidStack fluidStack(String id, int amount) {
        if (amount <= 0) {
            return FluidStack.EMPTY;
        }
        Fluid fluid = findFluid(id);
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    public static String itemId(ItemStack stack) {
        return stack == null || stack.isEmpty()
                ? ""
                : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static String fluidId(Fluid fluid) {
        return fluid == null || fluid == Fluids.EMPTY
                ? ""
                : BuiltInRegistries.FLUID.getKey(fluid).toString();
    }

    public static String fluidId(FluidStack stack) {
        return stack == null || stack.isEmpty() ? "" : fluidId(stack.getFluid());
    }

    public static boolean hasItemTag(ItemStack stack, String tagId) {
        if (stack == null || stack.isEmpty() || tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = ResourceLocation.tryParse(raw);
        return key != null && stack.is(TagKey.create(Registries.ITEM, key));
    }

    public static boolean hasFluidTag(Fluid fluid, String tagId) {
        if (fluid == null || fluid == Fluids.EMPTY || tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = ResourceLocation.tryParse(raw);
        return key != null && fluid.defaultFluidState().is(TagKey.create(Registries.FLUID, key));
    }

    public static boolean hasFluidTag(String fluidId, String tagId) {
        return hasFluidTag(findFluid(fluidId), tagId);
    }

    public static boolean isWaterFluid(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        if (EceraIds.MINECRAFT_WATER_ID.equals(fluidId)) {
            return true;
        }
        Fluid fluid = findFluid(fluidId);
        return fluid != Fluids.EMPTY
                && (fluid.defaultFluidState().is(FluidTags.WATER)
                        || hasFluidTag(fluid, EceraIds.commonTag("c", EceraIds.COMMON_TAG_WATER)));
    }

    public static boolean isCultureMediumFluid(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        return EceraIds.CULTURE_MEDIUM_ID.equals(fluidId)
                || hasFluidTag(fluidId, EceraIds.commonTag("c", EceraIds.COMMON_TAG_CULTURE_MEDIUM));
    }

    public static boolean isBiogasFluid(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        return EceraIds.MHERA_BIOGAS_ID.equals(fluidId)
                || hasFluidTag(fluidId, EceraIds.commonTag("c", EceraIds.COMMON_TAG_BIOGAS));
    }

    public static Optional<GasFuelSpec> resolveGasFuel(String fluidId) {
        return GasFuelSpec.resolve(fluidId, "c", tag -> hasFluidTag(fluidId, tag));
    }

    /**
     * Resolves a fluid ID against {@link GasFuelRegistry#DEFAULT}, strictly preserving the original
     * {@code fluidId} for addon, datapack, and generic {@code #ecera:gas_fuel} fluids.
     */
    public static Optional<ResolvedGasFuel> resolveGasFuelDefinition(String fluidId) {
        return GasFuelRegistry.DEFAULT.resolve(fluidId, "c", tag -> hasFluidTag(fluidId, tag));
    }

    public static boolean isGasFuel(String fluidId) {
        return resolveGasFuelDefinition(fluidId).isPresent();
    }

    public static boolean itemExists(String itemId) {
        return findItem(itemId) != null;
    }

    public static boolean fluidExists(String fluidId) {
        return findFluid(fluidId) != Fluids.EMPTY;
    }

    public static boolean acceptsProcessInputFluid(GasProcessMachine machine, String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        return GasProcessRegistry.DEFAULT.acceptsInputFluid(
                machine, fluidId, "c", tag -> hasFluidTag(fluidId, tag));
    }

    public static boolean isFillableProcessOutputContainer(
            ItemStack stack, GasProcessMachine machine, String currentOutputFluidId) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (currentOutputFluidId != null && !currentOutputFluidId.isEmpty()) {
            return isFillableContainer(stack, currentOutputFluidId);
        }
        Set<String> checked = new LinkedHashSet<>();
        for (var recipe : GasProcessRegistry.DEFAULT.byMachine(machine)) {
            String outId = recipe.outputFluidId();
            if (checked.add(outId) && isFillableContainer(stack, outId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Scans {@code data/<any_namespace>/<folder>/*.json} across all loaded mod files (JARs and
     * exploded directories) for startup preloading on both client and dedicated server.
     */
    public static Map<String, String> scanAllModDataFolder(String folder) {
        Map<String, String> entries = new LinkedHashMap<>();
        if (folder == null || folder.isBlank()) {
            return entries;
        }
        for (var modFileInfo : ModList.get().getModFiles()) {
            var modFile = modFileInfo.getFile();
            try {
                Path dataRoot = modFile.findResource("data");
                if (dataRoot != null && Files.isDirectory(dataRoot)) {
                    scanDataRootPath(dataRoot, folder, entries);
                }
            } catch (Exception ignored) {
            }
            try {
                Path filePath = modFile.getFilePath();
                if (filePath != null && Files.isRegularFile(filePath)) {
                    scanZipDataFolder(filePath, folder, entries);
                } else if (filePath != null && Files.isDirectory(filePath)) {
                    Path dataDir = filePath.resolve("data");
                    if (Files.isDirectory(dataDir)) {
                        scanDataRootPath(dataDir, folder, entries);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return entries;
    }

    private static void scanDataRootPath(Path dataRoot, String folder, Map<String, String> out)
            throws IOException {
        try (var nsStream = Files.list(dataRoot)) {
            for (Path nsDir : nsStream.sorted().toList()) {
                if (!Files.isDirectory(nsDir)) {
                    continue;
                }
                String ns = nsDir.getFileName().toString();
                Path targetDir = nsDir.resolve(folder);
                if (!Files.isDirectory(targetDir)) {
                    continue;
                }
                try (var walk = Files.walk(targetDir)) {
                    for (Path file : walk.sorted().toList()) {
                        if (!Files.isRegularFile(file)) {
                            continue;
                        }
                        String rel = targetDir.relativize(file).toString().replace('\\', '/');
                        if (!rel.endsWith(".json")) {
                            continue;
                        }
                        String id = ns + ":" + rel.substring(0, rel.length() - 5);
                        out.putIfAbsent(id, Files.readString(file, StandardCharsets.UTF_8));
                    }
                }
            }
        }
    }

    private static void scanZipDataFolder(Path zipPath, String folder, Map<String, String> out)
            throws IOException {
        String marker = "/" + folder + "/";
        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            var it = zip.entries();
            while (it.hasMoreElements()) {
                var entry = it.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if (!name.startsWith("data/") || !name.endsWith(".json")) {
                    continue;
                }
                int idx = name.indexOf(marker, 5);
                if (idx <= 5) {
                    continue;
                }
                String ns = name.substring(5, idx);
                if (ns.contains("/")) {
                    continue;
                }
                String rel = name.substring(idx + marker.length(), name.length() - 5);
                if (rel.isEmpty()) {
                    continue;
                }
                String id = ns + ":" + rel;
                if (!out.containsKey(id)) {
                    try (InputStream is = zip.getInputStream(entry)) {
                        out.put(id, new String(is.readAllBytes(), StandardCharsets.UTF_8));
                    }
                }
            }
        }
    }

    public static String blockId(Block block) {
        return block == null ? "" : BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    public static String fluidIdByRegistryId(int registryId) {
        if (registryId <= 0) {
            return "";
        }
        Fluid fluid = BuiltInRegistries.FLUID.byId(registryId);
        return fluid == null || fluid == Fluids.EMPTY ? "" : fluidId(fluid);
    }

    public static Component fuelDisplayName(GasFuelDefinition def, String actualFluidId) {
        if (actualFluidId != null && !actualFluidId.isEmpty()) {
            if (def != null && def.hasDisplayNameKey() && actualFluidId.equals(def.fluidId())) {
                return Component.translatable(def.displayNameKey());
            }
            Fluid fluid = findFluid(actualFluidId);
            if (fluid != Fluids.EMPTY) {
                return fluid.getFluidType().getDescription();
            }
        }
        if (def != null && def.hasDisplayNameKey()) {
            return Component.translatable(def.displayNameKey());
        }
        return Component.translatable("gui.ecera.gas.empty");
    }

    public static void registerDatapackReloadListeners(IEventBus gameBus) {
        gameBus.addListener(
                AddReloadListenerEvent.class,
                event ->
                        event.addListener(
                                (ResourceManagerReloadListener) GiantGasPlatform::reloadGasDatapacks));
    }

    private static void reloadGasDatapacks(ResourceManager manager) {
        GasDatapackLoader.applyGasFuels(collectJsonReaders(manager, GasDatapackLoader.GAS_FUELS_FOLDER));
        GasDatapackLoader.applyGasProcesses(
                collectJsonReaders(manager, GasDatapackLoader.GAS_RECIPES_FOLDER));
    }

    private static Map<String, Reader> collectJsonReaders(ResourceManager manager, String folder) {
        Map<String, Reader> readers = new LinkedHashMap<>();
        for (var entry :
                manager.listResources(folder, rl -> rl.getPath().endsWith(".json")).entrySet()) {
            String derivedId =
                    GasDatapackLoader.deriveEntryId(
                            entry.getKey().getNamespace(), entry.getKey().getPath(), folder);
            try {
                readers.put(derivedId, entry.getValue().openAsReader());
            } catch (Exception ignored) {
                // Skip unreadable datapack resource.
            }
        }
        return readers;
    }

    public static boolean isRedstoneDust(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && (stack.is(Items.REDSTONE)
                        || hasItemTag(stack, EceraIds.commonTag("c", EceraIds.COMMON_TAG_DUSTS_REDSTONE)));
    }

    public static int fluidRegistryId(String fluidId) {
        Fluid fluid = findFluid(fluidId);
        return fluid == Fluids.EMPTY ? 0 : BuiltInRegistries.FLUID.getId(fluid);
    }

    public static Component fluidDisplayName(String fluidId) {
        Fluid fluid = findFluid(fluidId);
        if (fluid == Fluids.EMPTY) {
            return Component.translatable("gui.ecera.gas.empty");
        }
        return fluid.getFluidType().getDescription();
    }

    public static ItemStack smeltingResult(ServerLevel level, ItemStack input) {
        if (input == null || input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        var single = new SingleRecipeInput(input);
        return level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, single, level)
                .map(holder -> holder.value().assemble(single, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    public static int foodNutrition(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        // Use NeoForge's per-stack hook so a reloaded food profile can also withdraw nutrition.
        var food = stack.getFoodProperties(null);
        return food == null ? 0 : Math.max(0, food.nutrition());
    }

    public static ItemStack foodContainerRemainder(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        var food = stack.getFoodProperties(null);
        if (food != null && food.usingConvertsTo().isPresent()) {
            var converted = food.usingConvertsTo().get();
            if (!converted.isEmpty()) {
                return converted.copy();
            }
        }
        var craftingRemainder = stack.getCraftingRemainingItem();
        return craftingRemainder.isEmpty() ? ItemStack.EMPTY : craftingRemainder.copy();
    }

    public static boolean isDaytime(ServerLevel level) {
        return level.isDay();
    }

    public static void sendActionBar(Player player, Component message) {
        player.displayClientMessage(message, true);
    }

    public static boolean isDrainableContainer(ItemStack stack, Predicate<String> fluidFilter) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        var handler = stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) {
            return false;
        }
        for (int i = 0; i < handler.getTanks(); i++) {
            var stored = handler.getFluidInTank(i);
            if (!stored.isEmpty()
                    && stored.getComponentsPatch().isEmpty()
                    && fluidFilter.test(fluidId(stored))) {
                return true;
            }
        }
        return false;
    }

    public static boolean isFillableContainer(ItemStack stack, String fluidId) {
        if (stack == null || stack.isEmpty() || fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        var handler = stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) {
            return false;
        }
        var probe = fluidStack(fluidId, CellFamily.CAPACITY);
        if (probe.isEmpty()) {
            return false;
        }
        return handler.fill(probe, IFluidHandler.FluidAction.SIMULATE) > 0;
    }

    public static EceraFluidContainerResult drainFluidContainer(
            ItemStack containerStack, Predicate<String> fluidFilter, int maxSpaceMb) {
        if (containerStack == null || containerStack.isEmpty() || maxSpaceMb <= 0) {
            return null;
        }
        var handler = containerStack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) {
            return null;
        }
        String matchedId = "";
        int totalAmount = 0;
        for (int i = 0; i < handler.getTanks(); i++) {
            var stored = handler.getFluidInTank(i);
            if (stored.isEmpty()) {
                continue;
            }
            if (!stored.getComponentsPatch().isEmpty()) {
                return null;
            }
            String fid = fluidId(stored);
            if (!fluidFilter.test(fid)) {
                return null;
            }
            if (matchedId.isEmpty()) {
                matchedId = fid;
            } else if (!matchedId.equals(fid)) {
                return null;
            }
            totalAmount += stored.getAmount();
        }
        if (matchedId.isEmpty() || totalAmount <= 0 || totalAmount > maxSpaceMb) {
            return null;
        }
        var drained =
                handler.drain(
                        fluidStack(matchedId, totalAmount), IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()
                || !drained.getComponentsPatch().isEmpty()
                || drained.getAmount() != totalAmount
                || !matchedId.equals(fluidId(drained))) {
            return null;
        }
        return new EceraFluidContainerResult(handler.getContainer().copy(), matchedId, totalAmount);
    }

    public static EceraFluidContainerResult fillFluidContainer(
            ItemStack containerStack, String fluidId, int availableMb) {
        if (containerStack == null
                || containerStack.isEmpty()
                || fluidId == null
                || fluidId.isEmpty()
                || availableMb <= 0) {
            return null;
        }
        boolean requireFullUnit =
                containerStack.getItem() instanceof CellItem || containerStack.is(Items.BUCKET);
        if (requireFullUnit && availableMb < CellFamily.CAPACITY) {
            return null;
        }
        var handler = containerStack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) {
            return null;
        }
        int offer = requireFullUnit ? CellFamily.CAPACITY : availableMb;
        var fluid = fluidStack(fluidId, offer);
        if (fluid.isEmpty()) {
            return null;
        }
        int sim = handler.fill(fluid, IFluidHandler.FluidAction.SIMULATE);
        if (sim <= 0 || (requireFullUnit && sim != CellFamily.CAPACITY)) {
            return null;
        }
        int filled = handler.fill(fluidStack(fluidId, sim), IFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0) {
            return null;
        }
        return new EceraFluidContainerResult(handler.getContainer().copy(), fluidId, filled);
    }

    public static boolean interactPlayerFluid(
            BlockEntity be,
            Player player,
            InteractionHand hand,
            Direction side,
            EceraFluidTankView view) {
        if (view == null || view.tankCount() <= 0) {
            return false;
        }
        if (player.getItemInHand(hand).getCapability(Capabilities.FluidHandler.ITEM) == null) {
            return false;
        }
        if (!(be.getLevel() instanceof ServerLevel)) {
            return true;
        }
        return FluidUtil.interactWithFluidHandler(player, hand, new TankHandler(view));
    }

    public static int pushItemToNeighbor(
            ServerLevel level, BlockPos neighborPos, Direction targetFace, ItemStack stack) {
        if (stack.isEmpty() || !level.hasChunkAt(neighborPos)) {
            return 0;
        }
        var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, targetFace);
        if (handler == null) {
            return 0;
        }
        var remainder = ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
        return stack.getCount() - remainder.getCount();
    }

    public static ItemStack pullItemFromNeighbor(
            ServerLevel level,
            BlockPos neighborPos,
            Direction targetFace,
            int maxAmount,
            Predicate<ItemStack> filter) {
        if (maxAmount <= 0 || !level.hasChunkAt(neighborPos)) {
            return ItemStack.EMPTY;
        }
        var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, targetFace);
        if (handler == null) {
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            var preview = handler.extractItem(slot, maxAmount, true);
            if (!preview.isEmpty() && filter.test(preview)) {
                return handler.extractItem(
                        slot, Math.min(maxAmount, preview.getMaxStackSize()), false);
            }
        }
        return ItemStack.EMPTY;
    }

    public static int pushFluidToNeighbor(
            ServerLevel level,
            BlockPos neighborPos,
            Direction targetFace,
            String fluidId,
            int amount) {
        if (amount <= 0 || fluidId == null || fluidId.isEmpty() || !level.hasChunkAt(neighborPos)) {
            return 0;
        }
        var handler = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, targetFace);
        if (handler == null) {
            return 0;
        }
        var stack = fluidStack(fluidId, amount);
        return stack.isEmpty() ? 0 : handler.fill(stack, IFluidHandler.FluidAction.EXECUTE);
    }

    public static EceraFluidContainerResult pullFluidFromNeighbor(
            ServerLevel level,
            BlockPos neighborPos,
            Direction targetFace,
            Predicate<String> fluidFilter,
            int maxAmount) {
        if (maxAmount <= 0 || !level.hasChunkAt(neighborPos)) {
            return null;
        }
        var handler = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, targetFace);
        if (handler == null) {
            return null;
        }
        for (int i = 0; i < handler.getTanks(); i++) {
            var stored = handler.getFluidInTank(i);
            if (stored.isEmpty() || !stored.getComponentsPatch().isEmpty()) {
                continue;
            }
            String fid = fluidId(stored);
            if (!fluidFilter.test(fid)) {
                continue;
            }
            var drained =
                    handler.drain(
                            fluidStack(fid, Math.min(maxAmount, stored.getAmount())),
                            IFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty() && drained.getComponentsPatch().isEmpty()) {
                return new EceraFluidContainerResult(
                        ItemStack.EMPTY, fluidId(drained), drained.getAmount());
            }
        }
        return null;
    }

    public static boolean isInTransaction() {
        return false;
    }

    private record PortGatedItemHandler(
            EceraCapabilityProvider provider,
            Direction side,
            ProcessingSlots slots,
            IItemHandler delegate)
            implements IItemHandler {

        @Override
        public int getSlots() {
            return delegate.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return delegate.getStackInSlot(slot);
        }

        @Override
        public int getSlotLimit(int slot) {
            return delegate.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return provider.allowsItemInput(side) && delegate.isItemValid(slot, stack);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!provider.allowsItemInput(side)) {
                return stack;
            }
            int offered = stack.getCount();
            ItemStack remainder = delegate.insertItem(slot, stack, simulate);
            if (!simulate && offered > 0 && remainder.getCount() < offered) {
                int[] faceSlots = slots.getSlotsForFace(side);
                if (slot >= 0 && slot < faceSlots.length) {
                    provider.onAutomationInputInserted(faceSlots[slot]);
                }
            }
            return remainder;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return provider.allowsItemOutput(side)
                    ? delegate.extractItem(slot, amount, simulate)
                    : ItemStack.EMPTY;
        }
    }

    private record TankHandler(EceraFluidTankView view) implements IFluidHandler {

        @Override
        public int getTanks() {
            return view.tankCount();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            var stack = fluidStack(view.fluidId(tank), view.fluidAmount(tank));
            if (!stack.isEmpty()) stack.applyComponents(view.components(tank));
            return stack;
        }

        @Override
        public int getTankCapacity(int tank) {
            return view.tankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return view.allowsInput()
                    && !stack.isEmpty()
                    && view.acceptsFluid(tank, fluidId(stack), stack.getComponentsPatch());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!view.allowsInput() || resource.isEmpty()) return 0;
            int filled = view.fillFluid(-1, fluidId(resource), resource.getComponentsPatch(),
                    resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                view.markChanged();
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!view.allowsOutput()
                    || resource.isEmpty()
                    || !resource.getComponentsPatch().equals(view.components(-1))) {
                return FluidStack.EMPTY;
            }
            String fid = fluidId(resource);
            int drained = view.drainFluid(-1, fid, resource.getAmount(), action.simulate());
            if (drained > 0 && action.execute()) {
                view.markChanged();
            }
            return drained <= 0 ? FluidStack.EMPTY : resource.copyWithAmount(drained);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!view.allowsOutput() || maxDrain <= 0) {
                return FluidStack.EMPTY;
            }
            String fid = view.defaultDrainFluidId();
            if (fid.isEmpty()) {
                return FluidStack.EMPTY;
            }
            var request = fluidStack(fid, maxDrain);
            if (request.isEmpty()) return FluidStack.EMPTY;
            request.applyComponents(view.components(-1));
            return drain(request, action);
        }
    }
}
