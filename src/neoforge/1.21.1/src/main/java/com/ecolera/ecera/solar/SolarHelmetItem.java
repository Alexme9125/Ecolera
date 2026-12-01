package com.ecolera.ecera.solar;

import com.ecolera.ecera.bridge.EceraArmorSuitBridge;
import com.ecolera.ecera.bridge.EceraElectricItem;
import com.ecolera.ecera.common.solar.SolarHelmetSpec;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/**
 * NeoForge 1.21.1 Solar Helmet item (Advanced, Hybrid, or Ultimate Hybrid) implementing both
 * {@link EceraElectricItem} and {@link EceraArmorSuitBridge}.
 */
public final class SolarHelmetItem extends ArmorItem
        implements EceraElectricItem, EceraArmorSuitBridge {

    private final SolarHelmetSpec spec;

    public SolarHelmetItem(
            SolarHelmetSpec spec, Holder<ArmorMaterial> material, Properties properties) {
        super(material, ArmorItem.Type.HELMET, properties.stacksTo(1));
        this.spec = spec;
    }

    public SolarHelmetSpec spec() {
        return spec;
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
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
