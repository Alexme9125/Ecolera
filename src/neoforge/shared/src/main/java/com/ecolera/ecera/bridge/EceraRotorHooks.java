package com.ecolera.ecera.bridge;

import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * Rotor specification lookups, wind sampling, and damage application helpers used by Ecolera's
 * Advanced Wind/Water Kinetic Generators — backed by the open {@link EceraRotorRegistry}.
 */
public final class EceraRotorHooks {

    /** Backward-compatible rotor durability and safe operating envelope view. */
    public record RotorEntry(
            String path,
            String itemId,
            int maxDurability,
            int maxSafeWind,
            int rating,
            int windDiameter,
            int waterDiameter,
            boolean waterAllowed) {}

    private EceraRotorHooks() {}

    /** Looks up the open {@link EceraRotorDefinition} for an item stack, or {@code null}. */
    public static EceraRotorDefinition lookupDefinition(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return lookupDefinition(id);
    }

    /** Looks up the open {@link EceraRotorDefinition} by namespaced item ID, or {@code null}. */
    public static EceraRotorDefinition lookupDefinition(String itemId) {
        return EceraRotorRegistry.DEFAULT.byItemId(itemId).orElse(null);
    }

    /** Looks up a {@link RotorEntry} view for an item stack, or {@code null} if not a rotor. */
    public static RotorEntry lookup(ItemStack stack) {
        EceraRotorDefinition def = lookupDefinition(stack);
        if (def == null) {
            return null;
        }
        String itemId = def.itemId();
        int colon = itemId.indexOf(':');
        String path = colon >= 0 ? itemId.substring(colon + 1) : itemId;
        return new RotorEntry(
                path,
                itemId,
                def.maxDurability(),
                def.maxSafeWind(),
                def.rating(),
                def.windDiameter(),
                def.waterDiameter(),
                def.waterAllowed());
    }

    /** Returns {@code true} if {@code stack} is any registered or externally bridged kinetic rotor. */
    public static boolean isRotor(ItemStack stack) {
        return lookupDefinition(stack) != null;
    }

    /** Returns {@code true} if {@code stack} is a rotor allowed inside water kinetic generators. */
    public static boolean isWaterRotor(ItemStack stack) {
        var def = lookupDefinition(stack);
        return def != null && def.waterAllowed();
    }

    /** Returns the max durability of a rotor stack, or {@code 0} if not a rotor. */
    public static int maxDurability(ItemStack stack) {
        var def = lookupDefinition(stack);
        if (def == null) {
            return 0;
        }
        int itemMax = stack.getMaxDamage();
        return itemMax > 0 ? itemMax : def.maxDurability();
    }

    /** Returns the safe maximum wind strength (MCW) before 4x over-wind wear applies. */
    public static int maxSafeWind(ItemStack stack) {
        var def = lookupDefinition(stack);
        return def == null ? 0 : def.maxSafeWind();
    }

    /**
     * Computes Machinera's raw wind strength (MCW) at the rotor center for a wind kinetic generator.
     * Matches {@code WorkshopKinetic#sampleWind} exactly.
     */
    public static int computeWindStrength(ServerLevel level, BlockPos pos, Direction facing) {
        var center = pos.relative(facing.getOpposite());
        long sampled = level.getGameTime() / 200L;
        int variation = 10 * Math.floorMod(sampled + pos.getX() + pos.getZ(), 4) - 10;
        int altitude = Math.max(0, Math.min(200, center.getY() - 64));
        return Math.max(0, altitude + variation);
    }

    /**
     * Deducts {@code damagePoints} from a rotor in {@code inventory[slot]}, breaking and removing
     * the rotor if its remaining durability reaches zero.
     *
     * @return {@code true} if the rotor broke and was cleared from the slot
     */
    public static boolean applyRotorDamage(Container inventory, int slot, int damagePoints) {
        if (damagePoints <= 0) {
            return false;
        }
        var rotor = inventory.getItem(slot);
        int max = maxDurability(rotor);
        if (max <= 0) {
            return false;
        }
        int nextDamage = rotor.getDamageValue() + damagePoints;
        if (nextDamage >= max) {
            inventory.setItem(slot, ItemStack.EMPTY);
            inventory.setChanged();
            return true;
        }
        rotor.setDamageValue(nextDamage);
        inventory.setChanged();
        return false;
    }
}
