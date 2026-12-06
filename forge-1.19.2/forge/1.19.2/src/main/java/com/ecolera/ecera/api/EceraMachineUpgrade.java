package com.ecolera.ecera.api;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Public upgrade item SPI implemented by addon {@link net.minecraft.world.item.Item} classes on
 * Forge 1.19.2 to participate in Ecolera's machine upgrade slots (Giant Machines, Gas/Biogas
 * Machines, and Water Gas Machine photovoltaic slots) without hardcoding item IDs.
 */
public interface EceraMachineUpgrade {

    /**
     * Returns whether this upgrade item may be inserted into a machine with the given capabilities.
     *
     * @param stack upgrade item stack
     * @param allowElectrical whether the machine accepts electrical upgrades (transformer/storage)
     * @param allowFluid whether the machine has fluid tanks and accepts fluid automation upgrades
     * @param allowPvSolar whether the machine supports photovoltaic solar upgrades (Water Gas Machine)
     * @return {@code true} if accepted
     */
    default boolean isAcceptedBy(
            ItemStack stack, boolean allowElectrical, boolean allowFluid, boolean allowPvSolar) {
        if (pvSolarBonusEuPerTick(stack) > 0.0) {
            return allowPvSolar;
        }
        if (isFluidEjector(stack) || isFluidPuller(stack)) {
            return allowFluid;
        }
        if (transformerValue(stack) > 0 || storageValue(stack) > 0) {
            return allowElectrical;
        }
        return overclockerValue(stack) > 0
                || isRedstoneInverter(stack)
                || isItemEjector(stack)
                || isItemPuller(stack);
    }

    /** Equivalent overclocker count contributed by this stack (already accounting for stack size). */
    default int overclockerValue(ItemStack stack) {
        return 0;
    }

    /** Equivalent transformer upgrade count contributed by this stack. */
    default int transformerValue(ItemStack stack) {
        return 0;
    }

    /** Equivalent energy storage upgrade count contributed by this stack. */
    default int storageValue(ItemStack stack) {
        return 0;
    }

    /**
     * Additive daytime photovoltaic bonus in EU/t contributed by this stack to machines supporting
     * PV solar upgrades (such as the Water Gas Machine).
     */
    default double pvSolarBonusEuPerTick(ItemStack stack) {
        return 0.0;
    }

    /** Returns {@code true} if this upgrade inverts redstone run gating. */
    default boolean isRedstoneInverter(ItemStack stack) {
        return false;
    }

    /** Returns {@code true} if this upgrade automatically ejects items. */
    default boolean isItemEjector(ItemStack stack) {
        return false;
    }

    /** Returns {@code true} if this upgrade automatically pulls items. */
    default boolean isItemPuller(ItemStack stack) {
        return false;
    }

    /** Returns {@code true} if this upgrade automatically ejects fluids. */
    default boolean isFluidEjector(ItemStack stack) {
        return false;
    }

    /** Returns {@code true} if this upgrade automatically pulls fluids. */
    default boolean isFluidPuller(ItemStack stack) {
        return false;
    }

    /** Maximum items transferred per automation cycle by this upgrade stack. */
    default int itemTransferLimit(ItemStack stack) {
        return Math.max(1, stack.getCount());
    }

    /** Maximum fluid in mB transferred per automation cycle by this upgrade stack. */
    default int fluidTransferBudgetMb(ItemStack stack) {
        return Math.max(1_000, stack.getCount() * 1_000);
    }

    /**
     * Allowed outward world faces for item/fluid automation, or {@code null} to allow all 6 faces.
     */
    default @Nullable List<Direction> allowedFaces(ItemStack stack) {
        return null;
    }
}
