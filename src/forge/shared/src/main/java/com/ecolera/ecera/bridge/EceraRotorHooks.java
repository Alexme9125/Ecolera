package com.ecolera.ecera.bridge;

import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.common.kinetic.RotorSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Rotor specification lookups, wind sampling, and damage application helpers used by Ecolera's
 * Advanced Wind/Water Kinetic Generators in Forge 1.19.2 — backed by {@link EceraRotorRegistry}.
 */
public final class EceraRotorHooks {

    private EceraRotorHooks() {}

    /** Looks up the open {@link EceraRotorDefinition} for an item stack, or {@code null}. */
    public static @Nullable EceraRotorDefinition lookupDefinition(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return lookupDefinition(EceraBridgePlatform.itemId(stack));
    }

    /** Looks up the open {@link EceraRotorDefinition} by item registry ID, or {@code null}. */
    public static @Nullable EceraRotorDefinition lookupDefinition(String itemId) {
        return EceraRotorRegistry.DEFAULT.byItemId(itemId).orElse(null);
    }

    /** Looks up the legacy {@link RotorSpec} for an item stack, or {@code null} for custom/non-rotors. */
    public static @Nullable RotorSpec lookup(ItemStack stack) {
        EceraRotorDefinition def = lookupDefinition(stack);
        return def == null ? null : def.legacySpec();
    }

    public static boolean isRotor(ItemStack stack) {
        return lookupDefinition(stack) != null;
    }

    public static boolean isWaterRotor(ItemStack stack) {
        var def = lookupDefinition(stack);
        return def != null && def.waterAllowed();
    }

    public static int maxDurability(ItemStack stack) {
        var def = lookupDefinition(stack);
        if (def == null) {
            return 0;
        }
        int itemMax = stack.getMaxDamage();
        return itemMax > 0 ? itemMax : def.maxDurability();
    }

    public static int maxSafeWind(ItemStack stack) {
        var def = lookupDefinition(stack);
        return def == null ? 0 : def.maxSafeWind();
    }

    /**
     * Computes Machinera's raw wind strength (MCW) at the rotor center for a wind kinetic generator.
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
