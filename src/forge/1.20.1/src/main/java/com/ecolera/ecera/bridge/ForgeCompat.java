package com.ecolera.ecera.bridge;

import com.ecolera.ecera.rules.WorldRules;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.Registry;
import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.registry.EceraRegistries;
import com.ecolera.ecera.solar.SolarHelmetItem;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

/** Forge 1.20.1 version-specific compatibility shim consumed by {@code src/forge/shared}. */
public final class ForgeCompat {

    /** Vanilla loot condition registry for the current Forge generation. */
    public static final ResourceKey<Registry<LootItemConditionType>> LOOT_CONDITIONS =
            Registries.LOOT_CONDITION_TYPE;

    public static final String TARGET_LABEL = "Forge 1.20.1";

    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Ecolera.MOD_ID);

    /** Shared Ecolera creative mode tab populated by all Ecolera items and blocks. */
    public static final RegistryObject<CreativeModeTab> TAB =
            CREATIVE_TABS.register(
                    "main",
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("itemGroup." + Ecolera.MOD_ID))
                                    .icon(
                                            () ->
                                                    new ItemStack(
                                                            SolarKineticRegistry
                                                                    .ULTIMATE_HYBRID_SOLAR_PANEL
                                                                    .get()))
                                    .displayItems(
                                            (params, output) -> {
                                                List<ItemStack> added = new ArrayList<>();
                                                for (var entry :
                                                        EceraRegistries.ITEMS.getEntries()) {
                                                    Item item = entry.get();
                                                    ItemStack base = new ItemStack(item);
                                                    if (WorldRules.hidden(base)) continue;
                                                    output.accept(base);
                                                    added.add(base);
                                                    if (item instanceof SolarHelmetItem helmet) {
                                                        ItemStack full = new ItemStack(helmet);
                                                        helmet.eceraSetStored(
                                                                full, helmet.eceraCapacity(full));
                                                        output.accept(full);
                                                        added.add(full);
                                                    }
                                                }
                                                for (Supplier<ItemStack> supplier :
                                                        Ecolera.extraCreativeTabItems()) {
                                                    ItemStack extra = supplier.get();
                                                    if (extra != null
                                                            && !extra.isEmpty() && !WorldRules.hidden(extra)
                                                            && added.stream()
                                                                    .noneMatch(
                                                                            e ->
                                                                                    ItemStack
                                                                                            .isSameItemSameTags(
                                                                                                    e,
                                                                                                    extra))) {
                                                        output.accept(extra);
                                                        added.add(extra);
                                                    }
                                                }
                                            })
                                    .build());

    private ForgeCompat() {}

    public static Item.Properties tabItemProperties() {
        return new Item.Properties();
    }

    public static void registerCreativeTab(IEventBus modBus) {
        CREATIVE_TABS.register(modBus);
    }

    public static Level level(Entity entity) {
        return entity.level();
    }

    public static BlockBehaviour.Properties metalBlockProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL);
    }

    public static BlockBehaviour.Properties iceBlockProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.ICE);
    }

    public static BlockBehaviour.Properties liquidBlockProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WATER)
                .replaceable()
                .liquid()
                .pushReaction(PushReaction.DESTROY)
                .sound(SoundType.EMPTY);
    }

    public static boolean biomeCanPrecipitate(Biome biome, BlockPos pos) {
        return biome.hasPrecipitation();
    }

    public static <C extends Container> ItemStack assembleRecipe(
            Recipe<C> recipe, C container, @Nullable RegistryAccess registryAccess) {
        return recipe.assemble(
                container, registryAccess != null ? registryAccess : RegistryAccess.EMPTY);
    }

    public static <C extends Container> ItemStack assembleRecipe(
            Recipe<C> recipe, C container, Level level) {
        return recipe.assemble(container, level.registryAccess());
    }

    public static ItemStack recipeResultItem(
            Recipe<?> recipe, @Nullable RegistryAccess registryAccess) {
        return recipe.getResultItem(
                registryAccess != null ? registryAccess : RegistryAccess.EMPTY);
    }

    public static int fluidRegistryId(Fluid fluid) {
        return fluid == null || fluid == Fluids.EMPTY ? 0 : BuiltInRegistries.FLUID.getId(fluid);
    }

    public static Fluid fluidByRegistryId(int registryId) {
        if (registryId <= 0) {
            return Fluids.EMPTY;
        }
        Fluid fluid = BuiltInRegistries.FLUID.byId(registryId);
        return fluid == null ? Fluids.EMPTY : fluid;
    }

    /** Optionally charges electric items equipped in Curios 5.x slots when Curios is installed. */
    public static double chargeCuriosSlots(
            Player player, ItemStack helmetStack, double offerFe, int helmetTier) {
        if (offerFe <= 0.0 || !ModList.get().isLoaded("curios")) {
            return 0.0;
        }
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object lazyInv =
                    api.getMethod("getCuriosInventory", LivingEntity.class).invoke(null, player);
            Object resolved = lazyInv.getClass().getMethod("resolve").invoke(lazyInv);
            if (!(resolved instanceof Optional<?> optional) || optional.isEmpty()) {
                return 0.0;
            }
            Object curiosHandler = optional.get();
            Object equipped = curiosHandler.getClass().getMethod("getEquippedCurios").invoke(curiosHandler);
            if (!(equipped instanceof IItemHandler curiosInv)) {
                return 0.0;
            }
            double remaining = offerFe;
            double total = 0.0;
            for (int i = 0; i < curiosInv.getSlots() && remaining > 0.0; i++) {
                ItemStack stack = curiosInv.getStackInSlot(i);
                if (stack.isEmpty() || stack == helmetStack || stack.getCount() != 1) {
                    continue;
                }
                double accepted = EceraEnergyHelper.chargeStack(stack, remaining, helmetTier, false);
                remaining -= accepted;
                total += accepted;
            }
            return total;
        } catch (Throwable ignored) {
            return 0.0;
        }
    }
}
