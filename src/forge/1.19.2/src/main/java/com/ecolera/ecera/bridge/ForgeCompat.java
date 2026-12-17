package com.ecolera.ecera.bridge;

import com.ecolera.ecera.rules.WorldRules;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.resources.ResourceKey;
import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.solar.SolarKineticRegistry;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.Material;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** Forge 1.19.2 version-specific compatibility shim consumed by {@code src/forge/shared}. */
public final class ForgeCompat {

    /** Vanilla loot condition registry for the current Forge generation. */
    public static final ResourceKey<Registry<LootItemConditionType>> LOOT_CONDITIONS =
            Registry.LOOT_ITEM_REGISTRY;

    public static final String TARGET_LABEL = "Forge 1.19.2";

    /** Shared Ecolera creative mode tab populated by all Ecolera items and blocks. */
    public static final CreativeModeTab TAB =
            new CreativeModeTab(Ecolera.MOD_ID) {
                @Override
                public ItemStack makeIcon() {
                    return new ItemStack(SolarKineticRegistry.ULTIMATE_HYBRID_SOLAR_PANEL.get());
                }

                @Override
                public void fillItemList(NonNullList<ItemStack> items) {
                    super.fillItemList(items);
                    items.removeIf(WorldRules::hidden);
                    for (Supplier<ItemStack> supplier : Ecolera.extraCreativeTabItems()) {
                        ItemStack extra = supplier.get();
                        if (extra != null
                                && !extra.isEmpty() && !WorldRules.hidden(extra)
                                && items.stream()
                                        .noneMatch(e -> ItemStack.isSameItemSameTags(e, extra))) {
                            items.add(extra);
                        }
                    }
                }
            };

    private ForgeCompat() {}

    public static Item.Properties tabItemProperties() {
        return new Item.Properties().tab(TAB);
    }

    public static void registerCreativeTab(IEventBus modBus) {
        // Forge 1.19.2 registers CreativeModeTab upon static construction.
    }

    public static Level level(Entity entity) {
        return entity.level;
    }

    public static BlockBehaviour.Properties metalBlockProperties() {
        return BlockBehaviour.Properties.of(Material.METAL);
    }

    public static BlockBehaviour.Properties iceBlockProperties() {
        return BlockBehaviour.Properties.of(Material.ICE_SOLID);
    }

    public static BlockBehaviour.Properties liquidBlockProperties() {
        return BlockBehaviour.Properties.of(Material.WATER);
    }

    public static boolean biomeCanPrecipitate(Biome biome, BlockPos pos) {
        return biome.getPrecipitation() != Biome.Precipitation.NONE;
    }

    public static <C extends Container> ItemStack assembleRecipe(
            Recipe<C> recipe, C container, @Nullable RegistryAccess registryAccess) {
        return recipe.assemble(container);
    }

    public static <C extends Container> ItemStack assembleRecipe(
            Recipe<C> recipe, C container, Level level) {
        return recipe.assemble(container);
    }

    public static ItemStack recipeResultItem(
            Recipe<?> recipe, @Nullable RegistryAccess registryAccess) {
        return recipe.getResultItem();
    }

    public static int fluidRegistryId(Fluid fluid) {
        return fluid == null || fluid == Fluids.EMPTY ? 0 : Registry.FLUID.getId(fluid);
    }

    public static Fluid fluidByRegistryId(int registryId) {
        if (registryId <= 0) {
            return Fluids.EMPTY;
        }
        Fluid fluid = Registry.FLUID.byId(registryId);
        return fluid == null ? Fluids.EMPTY : fluid;
    }

    /** Optionally charges electric items equipped in Curios slots when Curios is installed. */
    public static double chargeCuriosSlots(
            Player player, ItemStack helmetStack, double offerFe, int helmetTier) {
        if (offerFe <= 0.0 || !ModList.get().isLoaded("curios")) {
            return 0.0;
        }
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object helper = api.getMethod("getCuriosHelper").invoke(null);
            Object optHandler =
                    helper.getClass()
                            .getMethod("getEquippedCurios", LivingEntity.class)
                            .invoke(helper, player);
            Object resolved = optHandler.getClass().getMethod("resolve").invoke(optHandler);
            if (!(resolved instanceof Optional<?> optional) || optional.isEmpty()) {
                return 0.0;
            }
            Object itemHandler = optional.get();
            if (!(itemHandler instanceof IItemHandler curiosInv)) {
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
