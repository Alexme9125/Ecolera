package com.ecolera.ecera.solar;

import com.ecolera.ecera.bridge.EceraArmorSuitBridge;
import com.ecolera.ecera.bridge.EceraElectricItem;
import com.ecolera.ecera.common.solar.SolarHelmetSpec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * NeoForge 26.x component-equippable Solar Helmet item (Advanced, Hybrid, or Ultimate Hybrid)
 * implementing both {@link EceraElectricItem} and {@link EceraArmorSuitBridge}.
 */
public final class SolarHelmetItem extends Item
        implements EceraElectricItem, EceraArmorSuitBridge {

    private final SolarHelmetSpec spec;

    public SolarHelmetItem(SolarHelmetSpec spec, Properties properties) {
        super(properties);
        this.spec = spec;
    }

    public SolarHelmetSpec spec() {
        return spec;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return SolarHelmetLogic.barWidth(stack, spec);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return SolarHelmetLogic.BAR_COLOR;
    }

    // ---- EceraElectricItem ----

    @Override
    public double eceraCapacity(ItemStack stack) {
        return spec.capacity();
    }

    @Override
    public double eceraTransferLimit(ItemStack stack) {
        return spec.transferLimit();
    }

    @Override
    public int eceraTier(ItemStack stack) {
        return spec.tier();
    }

    @Override
    public boolean eceraCanProvide(ItemStack stack) {
        return false;
    }

    @Override
    public double eceraStored(ItemStack stack) {
        return SolarHelmetLogic.stored(stack, spec);
    }

    @Override
    public void eceraSetStored(ItemStack stack, double eu) {
        SolarHelmetLogic.setStored(stack, spec, eu);
    }

    @Override
    public double eceraCharge(
            ItemStack stack,
            double offer,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate) {
        return SolarHelmetLogic.charge(stack, spec, offer, chargerTier, ignoreLimit, simulate);
    }

    @Override
    public double eceraDischarge(
            ItemStack stack,
            double requested,
            int chargerTier,
            boolean ignoreLimit,
            boolean simulate) {
        return 0.0;
    }

    // ---- EceraArmorSuitBridge ----

    @Override
    public SuitClass eceraSuitClass(ItemStack stack) {
        return SolarHelmetLogic.suitClass(spec);
    }
}
