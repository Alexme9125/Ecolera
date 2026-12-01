package com.ecolera.ecera.bridge;

import net.minecraft.world.item.ItemStack;

/**
 * Implemented by Ecolera rechargeable electric items (such as the three Solar Helmets) so
 * Machinera's energy storage charging slots, charge pads, battery packs, and armor absorption interact
 * with them natively.
 *
 * <p>Hooked into {@code com.machinera.mhera.forge.equipment.ForgeGear} via Mixin.
 */
public interface EceraElectricItem {

    /** Returns the maximum EU storage capacity of this item stack. */
    double eceraCapacity(ItemStack stack);

    /** Returns the per-tick EU transfer limit of this item stack. */
    double eceraTransferLimit(ItemStack stack);

    /** Returns the IC2 voltage tier (1=LV, 2=MV, 3=HV, 4=EV, 5=IV) of this item stack. */
    int eceraTier(ItemStack stack);

    /** Returns {@code true} if this item can discharge into machines or other items. */
    boolean eceraCanProvide(ItemStack stack);

    /** Returns the currently stored EU of this item stack. */
    double eceraStored(ItemStack stack);

    /** Sets the stored EU of this item stack, clamped to {@code [0, eceraCapacity(stack)]}. */
    void eceraSetStored(ItemStack stack, double eu);

    /** Charges this item stack by up to {@code offer} EU and returns accepted EU. */
    double eceraCharge(
            ItemStack stack,
            double offer,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate);

    /** Discharges up to {@code requested} EU from this item stack and returns extracted EU. */
    double eceraDischarge(
            ItemStack stack,
            double requested,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate);
}
