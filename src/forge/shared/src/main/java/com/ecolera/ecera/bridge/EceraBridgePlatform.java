package com.ecolera.ecera.bridge;

import com.ecolera.ecera.Ecolera;
import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.gas.GasFuelDefinition;
import com.ecolera.ecera.common.gas.GasFuelRegistry;
import com.ecolera.ecera.common.gas.GasFuelSpec;
import com.ecolera.ecera.common.gas.GasProcessMachine;
import com.ecolera.ecera.common.gas.GasProcessRegistry;
import com.ecolera.ecera.common.gas.ResolvedGasFuel;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.PortAccessMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Forge registry and identifier helpers for Ecolera bridges and gameplay modules. */
public final class EceraBridgePlatform {

    private EceraBridgePlatform() {}

    /** Builds a {@link ResourceLocation} in the {@code ecera} namespace. */
    public static ResourceLocation rl(String path) {
        return new ResourceLocation(Ecolera.MOD_ID, path);
    }

    /** Looks up a registered item by its namespaced ID, or {@code null} if not registered. */
    public static Item findItem(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        var key = ResourceLocation.tryParse(id);
        if (key == null || !ForgeRegistries.ITEMS.containsKey(key)) {
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(key);
        return item == null || item == Items.AIR ? null : item;
    }

    /** Looks up a registered fluid by its namespaced ID, or {@link Fluids#EMPTY} if absent. */
    public static Fluid findFluid(String id) {
        if (id == null || id.isEmpty()) {
            return Fluids.EMPTY;
        }
        var key = ResourceLocation.tryParse(id);
        if (key == null || !ForgeRegistries.FLUIDS.containsKey(key)) {
            return Fluids.EMPTY;
        }
        Fluid fluid = ForgeRegistries.FLUIDS.getValue(key);
        return fluid == null ? Fluids.EMPTY : fluid;
    }

    /** Creates a {@link FluidStack} from a namespaced fluid ID and mB amount. */
    public static FluidStack fluidStack(String id, int amount) {
        if (amount <= 0) {
            return FluidStack.EMPTY;
        }
        Fluid fluid = findFluid(id);
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    /** Returns the namespaced item registry ID of {@code stack}, or {@code ""} if empty. */
    public static String itemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        var key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return key == null ? "" : key.toString();
    }

    /** Returns the namespaced block registry ID of {@code block}, or {@code ""} if unregistered. */
    public static String blockId(Block block) {
        if (block == null) {
            return "";
        }
        var key = ForgeRegistries.BLOCKS.getKey(block);
        return key == null ? "" : key.toString();
    }

    /** Returns the namespaced fluid registry ID of {@code fluid}, or {@code ""} if empty. */
    public static String fluidId(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return "";
        }
        var key = ForgeRegistries.FLUIDS.getKey(fluid);
        return key == null ? "" : key.toString();
    }

    /** Returns the namespaced fluid registry ID of {@code stack}, or {@code ""} if empty. */
    public static String fluidId(FluidStack stack) {
        return stack == null || stack.isEmpty() ? "" : fluidId(stack.getFluid());
    }

    /** Returns {@code true} if {@code stack} matches the given item tag ID (with or without {@code '#'}). */
    public static boolean hasItemTag(ItemStack stack, String tagId) {
        if (stack == null || stack.isEmpty() || tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = ResourceLocation.tryParse(raw);
        return key != null && stack.is(ItemTags.create(key));
    }

    /** Returns all registered items currently matching {@code tagId} as stacks of {@code count}. */
    public static List<ItemStack> allItemsInTag(String tagId, int count) {
        if (tagId == null || tagId.isEmpty() || count <= 0) {
            return List.of();
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = ResourceLocation.tryParse(raw);
        if (key == null) {
            return List.of();
        }
        var tags = ForgeRegistries.ITEMS.tags();
        if (tags == null) {
            return List.of();
        }
        var tag = tags.getTag(ItemTags.create(key));
        var result = new ArrayList<ItemStack>();
        for (Item item : tag) {
            if (item != null && item != Items.AIR) {
                result.add(new ItemStack(item, count));
            }
        }
        return result;
    }

    /** Returns {@code true} if {@code fluid} matches the given fluid tag ID (with or without {@code '#'}). */
    public static boolean hasFluidTag(Fluid fluid, String tagId) {
        if (fluid == null || fluid == Fluids.EMPTY || tagId == null || tagId.isEmpty()) {
            return false;
        }
        String raw = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        var key = ResourceLocation.tryParse(raw);
        return key != null && fluid.defaultFluidState().is(FluidTags.create(key));
    }

    /** Returns {@code true} if {@code stack}'s fluid matches the given fluid tag ID. */
    public static boolean hasFluidTag(FluidStack stack, String tagId) {
        return stack != null && !stack.isEmpty() && hasFluidTag(stack.getFluid(), tagId);
    }

    /** Returns {@code true} if {@code fluid} is vanilla water or tagged {@code #minecraft:water}/{@code #forge:water}. */
    public static boolean isWaterFluid(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) {
            return false;
        }
        return fluid == Fluids.WATER
                || fluid.defaultFluidState().is(FluidTags.WATER)
                || hasFluidTag(fluid, EceraIds.commonTag("forge", EceraIds.COMMON_TAG_WATER));
    }

    /** Returns {@code true} if {@code stack} holds water or a water-tagged fluid. */
    public static boolean isWaterFluid(FluidStack stack) {
        return stack != null && !stack.isEmpty() && isWaterFluid(stack.getFluid());
    }

    /** Returns {@code true} if {@code stack} holds culture medium or a {@code #forge:culture_medium} fluid. */
    public static boolean isCultureMediumFluid(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return EceraIds.CULTURE_MEDIUM_ID.equals(fluidId(stack))
                || hasFluidTag(stack, EceraIds.commonTag("forge", EceraIds.COMMON_TAG_CULTURE_MEDIUM));
    }

    /** Resolves a Forge {@link FluidStack} to a {@link GasFuelSpec} via exact ID or Forge/EcC2 fluid tags. */
    public static Optional<GasFuelSpec> resolveGasFuel(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        Fluid fluid = stack.getFluid();
        return GasFuelSpec.resolve(fluidId(fluid), "forge", tag -> hasFluidTag(fluid, tag));
    }

    /**
     * Resolves a Forge {@link FluidStack} against {@link GasFuelRegistry#DEFAULT}, strictly
     * preserving the original fluid ID for third-party {@code #ecera:gas_fuel} and addon fluids.
     */
    public static Optional<ResolvedGasFuel> resolveGasFuelDefinition(FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        Fluid fluid = stack.getFluid();
        return GasFuelRegistry.DEFAULT.resolve(fluidId(fluid), "forge", tag -> hasFluidTag(fluid, tag));
    }

    /** Returns the numeric vanilla registry ID of {@code fluidId}, or {@code 0} if empty. */
    public static int fluidRegistryId(String fluidId) {
        Fluid fluid = findFluid(fluidId);
        return ForgeCompat.fluidRegistryId(fluid);
    }

    /** Looks up a registered {@link Fluid} from its numeric vanilla registry ID. */
    public static Fluid fluidByRegistryId(int registryId) {
        return ForgeCompat.fluidByRegistryId(registryId);
    }

    /** Returns {@code true} if {@code id} resolves to a registered non-air item. */
    public static boolean itemExists(String id) {
        return findItem(id) != null;
    }

    /** Returns {@code true} if {@code id} resolves to a registered non-empty fluid. */
    public static boolean fluidExists(String id) {
        return findFluid(id) != Fluids.EMPTY;
    }

    /** Tests whether any active recipe for {@code machine} accepts {@code fluidId} as input. */
    public static boolean acceptsProcessInputFluid(GasProcessMachine machine, String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return false;
        }
        Fluid fluid = findFluid(fluidId);
        return GasProcessRegistry.DEFAULT.acceptsInputFluid(
                machine, fluidId, "forge", tag -> hasFluidTag(fluid, tag));
    }

    /** Tests whether any active recipe for {@code machine} accepts {@code stack}'s fluid as input. */
    public static boolean acceptsProcessInputFluid(GasProcessMachine machine, FluidStack stack) {
        return stack != null && !stack.isEmpty() && acceptsProcessInputFluid(machine, fluidId(stack));
    }

    /** Returns the localized display label for any fluid ID, favoring Ecolera's built-in gas keys. */
    public static Component fluidLabel(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) {
            return Component.translatable("gui.ecera.gas.empty");
        }
        if (EceraIds.MINECRAFT_WATER_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.water");
        }
        if (EceraIds.WATER_GAS_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.water_gas");
        }
        if (EceraIds.NATURAL_GAS_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.natural_gas");
        }
        if (EceraIds.CULTURE_MEDIUM_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.culture_medium");
        }
        if (EceraIds.MHERA_BIOGAS_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.biogas");
        }
        if (EceraIds.MHERA_HYDROGEN_ID.equals(fluidId)) {
            return Component.translatable("gui.ecera.gas.hydrogen");
        }
        return fluidDisplayName(fluidId);
    }

    /** Returns the localized display name for any registered fluid ID. */
    public static Component fluidDisplayName(String fluidId) {
        Fluid fluid = findFluid(fluidId);
        if (fluid == Fluids.EMPTY) {
            return Component.translatable("gui.ecera.gas.empty");
        }
        return fluid.getFluidType().getDescription();
    }

    /** Returns the localized display name for a resolved gas fuel definition and stored fluid ID. */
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

    /** Returns a copy of {@code stack} with stack count set to {@code count}. */
    public static ItemStack copyWithCount(ItemStack stack, int count) {
        if (stack == null || stack.isEmpty() || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        copy.setCount(count);
        return copy;
    }

    /** Returns the localized display name for a gas fuel (or empty). */
    public static Component fuelName(GasFuelSpec fuel) {
        if (fuel == null) {
            return Component.translatable("gui.ecera.gas.empty");
        }
        return switch (fuel) {
            case WATER_GAS -> Component.translatable("gui.ecera.gas.water_gas");
            case NATURAL_GAS -> Component.translatable("gui.ecera.gas.natural_gas");
            case BIOGAS -> Component.translatable("gui.ecera.gas.biogas");
            case HYDROGEN -> Component.translatable("gui.ecera.gas.hydrogen");
        };
    }

    /** Returns the localized display name for a giant-machine lower-corner access port. */
    public static Component portName(GiantCornerPort port) {
        return Component.translatable("gui.ecera.port." + port.name().toLowerCase(Locale.ROOT));
    }

    /** Returns the localized display name for a giant-machine port access mode. */
    public static Component modeName(PortAccessMode mode) {
        return Component.translatable("gui.ecera.port.mode." + mode.name().toLowerCase(Locale.ROOT));
    }
}
