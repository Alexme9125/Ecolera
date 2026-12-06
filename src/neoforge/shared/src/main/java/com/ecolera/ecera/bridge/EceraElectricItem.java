package com.ecolera.ecera.bridge;

import com.machinera.mhera.power.EuItem;
import net.minecraft.world.item.ItemStack;

/**
 * Implemented by Ecolera rechargeable electric items (such as the Solar Helmets) so Machinera's
 * energy storage charging slots, charge pads, battery packs, and armor absorption interact with
 * them natively via {@link EuItem}.
 */
public interface EceraElectricItem extends EuItem {

    /** Returns the maximum EU storage capacity of this item stack. */
    double eceraCapacity(ItemStack stack);

    /** Returns the per-tick EU transfer limit of this item stack. */
    double eceraTransferLimit(ItemStack stack);

    /** Returns the voltage tier (1=LV, 2=MV, 3=HV, 4=EV, 5=IV) of this item stack. */
    int eceraTier(ItemStack stack);

    /** Returns {@code true} if this item can discharge into machines or other items. */
    boolean eceraCanProvide(ItemStack stack);

    /** Returns the currently stored EU of this item stack. */
    double eceraStored(ItemStack stack);

    /** Sets the stored EU of this item stack, clamped to {@code [0, eceraCapacity(stack)]}. */
    void eceraSetStored(ItemStack stack, double eu);

    /**
     * Charges this item stack by up to {@code offer} EU.
     *
     * @param stack the target item stack
     * @param offer offered EU amount
     * @param chargerTier voltage tier of the charger
     * @param ignoreLimit when {@code true}, bypasses per-tick transfer limit
     * @param simulate when {@code true}, computes accepted EU without mutating {@code stack}
     * @return accepted EU amount
     */
    double eceraCharge(
            ItemStack stack,
            double offer,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate);

    /**
     * Discharges up to {@code requested} EU from this item stack.
     *
     * @param stack the source item stack
     * @param requested requested EU amount
     * @param chargerTier voltage tier of the consumer
     * @param ignoreLimit when {@code true}, bypasses per-tick transfer limit
     * @param simulate when {@code true}, computes extracted EU without mutating {@code stack}
     * @return extracted EU amount
     */
    double eceraDischarge(
            ItemStack stack,
            double requested,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate);

    // ---- Machinera EuItem bridge ----

    @Override
    default double getStoredEu(ItemStack stack) {
        return eceraStored(stack);
    }

    @Override
    default void setStoredEu(ItemStack stack, double eu) {
        eceraSetStored(stack, eu);
    }

    @Override
    default double getMaxEu(ItemStack stack) {
        return eceraCapacity(stack);
    }

    @Override
    default double getTransferLimit(ItemStack stack) {
        return eceraTransferLimit(stack);
    }

    @Override
    default int getEuTier(ItemStack stack) {
        return eceraTier(stack);
    }

    @Override
    default boolean canProvideEu(ItemStack stack) {
        return eceraCanProvide(stack);
    }

    @Override
    default double chargeEu(ItemStack stack, double offer, int tier) {
        return eceraCharge(stack, offer, tier, false, false);
    }

    @Override
    default double dischargeEu(ItemStack stack, double requested, double bufferCapacity, int tier) {
        return eceraDischarge(stack, requested, tier, false, false);
    }
}
